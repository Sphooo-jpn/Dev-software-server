import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本番用のスポット推薦サーバ（v3：ユースケース準拠ブラッシュアップ版）。
 *
 * ユースケース（ユースケース整理_v1.md）:
 *   空きコマの学生が「①探す → ②決める → ③向かう → ⑤感想を残す」を回すアプリ。
 *   ②と⑤が循環する（誰かの感想が次の人の判断材料になる）ことが
 *   「複数ユーザーの情報をサーバで集めて共有する」＝ソケット通信を使う意義。
 *
 * ■ 基本のやり取り（従来どおり・後方互換）
 *   受信: {"freeTime":90,"category":"カフェ","budget":2000,"atmosphere":"こだわらない", ...}（1行）
 *   送信: {"results":[{"rank":1,"name":"…","score":88, ...}, ...]}（1行）
 *   文字コードは送受信とも UTF-8。基本は1リクエストごとに接続を開いて閉じる。
 *
 * ■ 追加メッセージ（"type" フィールドで振り分け）
 *   [みんなの声（⑤→②の循環。永続化あり: board-data.json）]
 *     投票     : {"type":"feedback","spotId","kind":"good|empty|crowded"}
 *     コメント : {"type":"comment","spotId","user","text"}
 *     掲示板   : {"type":"spotInfo","spotId"}
 *   [今の状況（②③。サーバ再起動でリセット）]
 *     混雑報告 : {"type":"congestion","spotId","status":"empty|normal|crowded","user"}
 *     ウォッチ : {"type":"watch","spotId"}   … 常時接続。混雑が変わるたびサーバからプッシュ
 *     今から行く: {"type":"going","spotId","user"} / {"type":"goingCancel","user"}
 *                … 向かっている人数の共有（混みそうかの先行指標。誰も拒否しない）
 *
 * ■ v2 からの変更（ユースケース整理の結論）
 *   - 席予約ロック（reserve/release）→「今から行く」宣言（going）に再設計
 *   - マッチング（match系）・グループチャット（chat系）は廃止（実装は v2 フォルダに温存）
 *
 * ■ アーキテクチャ
 *   接続ごとにスレッドを立てる（1接続1スレッド）。共有データは各クラスが synchronized で排他。
 *
 * 実行例: java SpotServer [port]   （省略時はポート 8080）
 */
public class SpotServer {

    public static final int DEFAULT_PORT = 8080;

    // スポットデータと推薦ロジックは起動時に1回だけ用意する
    private static final Recommender RECOMMENDER = new Recommender(SpotData.all());

    // spotId → Spot の索引（店名の逆引きに使う）
    private static final Map<String, Spot> BY_ID = buildIndex();

    // ---- 共有データ（全クライアント・全スレッドで共有）----
    private static final SpotBoard BOARD =
            new SpotBoard(BY_ID.keySet(), Paths.get("board-data.json"));           // 投票・コメント
    private static final CongestionBoard CONGESTION =
            new CongestionBoard(BY_ID.keySet(), System::currentTimeMillis);        // 混雑状況
    private static final GoingBoard GOING =
            new GoingBoard(BY_ID.keySet(), System::currentTimeMillis);             // 今から行く

    /** 検索結果に載せるコメントの件数（最新n件）。 */
    private static final int COMMENTS_IN_RESULT = 3;

    private static Map<String, Spot> buildIndex() {
        Map<String, Spot> m = new LinkedHashMap<>();
        for (Spot s : SpotData.all()) {
            m.put(s.getId(), s);
        }
        return m;
    }

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }
        try (ServerSocket server = new ServerSocket(port)) {
            System.out.println("SpotServer started on port " + port);
            while (true) {
                Socket socket = server.accept();              // 接続が来るまで待つ
                new Thread(() -> handle(socket)).start();     // 1接続1スレッドで処理
            }
        }
    }

    /** 1 接続を処理する。通常は1往復、watch はつなぎっぱなし。 */
    private static void handle(Socket socket) {
        try (Socket s = socket) {
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(
                    new BufferedWriter(
                            new OutputStreamWriter(s.getOutputStream(),
                                    StandardCharsets.UTF_8)), true);

            String line = in.readLine();
            if (line == null) {
                return; // 何も送られてこなければ何もしない
            }
            System.out.println("受信: " + line);

            String type = null;
            Map<String, Object> msg = null;
            try {
                msg = JsonUtil.parseObject(line);
                type = JsonUtil.getString(msg, "type");
            } catch (RuntimeException e) {
                // JSONですらない → 従来どおり空のresultsを返す
                System.out.println("リクエスト処理エラー: " + e.getMessage());
                reply(out, emptyResultJson());
                return;
            }

            // ---- 常時接続モード（接続を閉じずに続ける）----
            if ("watch".equals(type)) {
                watchMode(in, out, msg);
                return;
            }

            // ---- 1往復モード ----
            String response;
            try {
                if (type == null) {
                    UserRequest req = UserRequest.fromJson(line);      // 従来の検索
                    List<ScoredSpot> top = RECOMMENDER.recommend(req);
                    response = buildResultJson(top);
                } else {
                    response = handleTyped(type, msg);
                }
            } catch (RuntimeException e) {
                System.out.println("リクエスト処理エラー: " + e.getMessage());
                response = emptyResultJson();
            }
            reply(out, response);
        } catch (IOException e) {
            System.out.println("通信エラー: " + e.getMessage());
        }
    }

    private static void reply(PrintWriter out, String response) {
        System.out.println("送信: " + response);
        out.println(response);
    }

    // ================= 常時接続: 混雑ウォッチ（サーバからのプッシュ） =================

    /**
     * 混雑ウォッチ。Observer パターン:
     * このクライアント（の出力）を CongestionBoard のウォッチャーとして登録し、
     * 誰かが混雑を報告するたび、サーバ側から能動的に1行プッシュする。
     * クライアントが切断（readLine が null）したら解除する。
     */
    private static void watchMode(BufferedReader in, PrintWriter out, Map<String, Object> msg)
            throws IOException {
        String spotId = JsonUtil.getString(msg, "spotId");
        CongestionBoard.Listener listener = (id, status, user) -> {
            Map<String, Object> push = new LinkedHashMap<>();
            push.put("type", "congestionUpdate");
            push.put("spotId", id);
            push.put("name", BY_ID.get(id).getName());
            push.put("status", status);
            push.put("user", user);
            out.println(JsonUtil.toJson(push)); // ← サーバからの能動的送信
        };
        try {
            CONGESTION.addWatcher(spotId, listener); // 不明spotIdはここで例外
        } catch (RuntimeException e) {
            reply(out, errorJson(e.getMessage()));
            return;
        }
        Map<String, Object> okMsg = new LinkedHashMap<>();
        okMsg.put("ok", true);
        okMsg.put("watching", spotId);
        okMsg.put("name", BY_ID.get(spotId).getName());
        okMsg.put("congestion", CONGESTION.status(spotId));
        reply(out, JsonUtil.toJson(okMsg));
        try {
            while (in.readLine() != null) {
                // ウォッチ中はクライアントから何か来ても無視。切断まで待つ。
            }
        } finally {
            CONGESTION.removeWatcher(spotId, listener);
            System.out.println("ウォッチ解除: " + spotId);
        }
    }

    // ================= 1往復のメッセージ =================

    /** "type" 付きメッセージを処理して応答 JSON を返す。 */
    private static String handleTyped(String type, Map<String, Object> msg) {
        try {
            switch (type) {
                // ---- みんなの声（⑤→②の循環） ----
                case "feedback": {
                    String spotId = JsonUtil.getString(msg, "spotId");
                    String kind = JsonUtil.getString(msg, "kind");
                    BOARD.addFeedback(spotId, kind);
                    Map<String, Object> root = okBase(spotId);
                    root.put("feedback", BOARD.feedbackCounts(spotId));
                    return JsonUtil.toJson(root);
                }
                case "comment": {
                    String spotId = JsonUtil.getString(msg, "spotId");
                    BOARD.addComment(spotId, JsonUtil.getString(msg, "user"),
                            JsonUtil.getString(msg, "text"));
                    Map<String, Object> root = okBase(spotId);
                    root.put("commentCount", BOARD.commentCount(spotId));
                    return JsonUtil.toJson(root);
                }
                case "spotInfo": {
                    String spotId = JsonUtil.getString(msg, "spotId");
                    Map<String, Object> root = okBase(spotId); // 不明IDはここで例外
                    root.put("feedback", BOARD.feedbackCounts(spotId));
                    root.put("comments", BOARD.comments(spotId));
                    root.put("congestion", CONGESTION.status(spotId));
                    root.put("going", GOING.info(spotId));
                    return JsonUtil.toJson(root);
                }
                // ---- 今の状況（②③） ----
                case "congestion": {
                    String spotId = JsonUtil.getString(msg, "spotId");
                    CONGESTION.report(spotId, JsonUtil.getString(msg, "status"),
                            JsonUtil.getString(msg, "user"));
                    Map<String, Object> root = okBase(spotId);
                    root.put("congestion", CONGESTION.status(spotId));
                    return JsonUtil.toJson(root);
                }
                case "going": {
                    String spotId = JsonUtil.getString(msg, "spotId");
                    String user = JsonUtil.getString(msg, "user");
                    GOING.declare(spotId, user);
                    Map<String, Object> root = okBase(spotId);
                    root.put("going", GOING.info(spotId));
                    root.put("message", "「今から行く」を共有しました（30分で自動解除）");
                    return JsonUtil.toJson(root);
                }
                case "goingCancel": {
                    GOING.cancel(JsonUtil.getString(msg, "user"));
                    Map<String, Object> root = new LinkedHashMap<>();
                    root.put("ok", true);
                    root.put("message", "「今から行く」を取り消しました");
                    return JsonUtil.toJson(root);
                }
                default:
                    return errorJson("不明なtypeです: " + type);
            }
        } catch (RuntimeException e) {
            // 不明spotId・不正な値など → ok:false で理由を返す（サーバは落ちない）
            return errorJson(e.getMessage() == null ? "処理に失敗しました" : e.getMessage());
        }
    }

    /** ok:true + spotId + name の共通部分。 */
    private static Map<String, Object> okBase(String spotId) {
        Spot spot = BY_ID.get(spotId);
        if (spot == null) {
            throw new IllegalArgumentException("不明なスポットIDです: " + spotId);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("ok", true);
        root.put("spotId", spotId);
        root.put("name", spot.getName());
        return root;
    }

    /** ok:false のエラー応答 JSON。 */
    private static String errorJson(String message) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("ok", false);
        root.put("error", message);
        return JsonUtil.toJson(root);
    }

    /**
     * 上位スポットのリストを、フロントが期待する結果 JSON（1行）に変換する。
     * 従来の8項目（rank, name, score, category, requiredTime, budget, atmosphere, reason）は
     * フロントの SpotResult.fromMap と完全に対応している（＝後方互換）。
     * v3 では spotId / feedback / comments / congestion / going を追加している。
     * フロントの fromMap は知っているキーしか読まないため、追加項目があっても従来どおり動く。
     */
    private static String buildResultJson(List<ScoredSpot> top) {
        List<Map<String, Object>> results = new ArrayList<>();
        int rank = 1;
        for (ScoredSpot scored : top) {
            Spot spot = scored.getSpot();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rank", rank);
            m.put("name", spot.getName());
            m.put("score", scored.getScore());
            m.put("category", spot.getCategory());
            m.put("requiredTime", scored.getRequiredTime()); // 往復移動＋滞在（分）
            m.put("budget", spot.getMinBudget());
            m.put("atmosphere", spot.atmosphereText());       // 例: "自然、静か"
            m.put("reason", spot.getDescription());           // 説明文をおすすめ理由として返す
            // ---- 追加: みんなの声＋今の状況 ----
            m.put("spotId", spot.getId());
            m.put("feedback", BOARD.feedbackCounts(spot.getId()));
            m.put("comments", BOARD.recentComments(spot.getId(), COMMENTS_IN_RESULT));
            m.put("congestion", CONGESTION.status(spot.getId()));
            m.put("going", GOING.info(spot.getId()));
            results.add(m);
            rank++;
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("results", results);
        return JsonUtil.toJson(root);
    }

    /** 結果が無い／エラー時に返す空の結果 JSON。 */
    private static String emptyResultJson() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("results", new ArrayList<>());
        return JsonUtil.toJson(root);
    }
}
