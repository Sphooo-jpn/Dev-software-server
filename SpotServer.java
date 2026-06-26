import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本番用のスポット推薦サーバ（仕様書の計算規則に基づく実装）。
 *
 * フロントエンドの MockSpotServer と「通信プロトコル」は完全に同じ:
 *   受信: {"freeTime":90,"category":"カフェ","budget":2000,"atmosphere":"こだわらない", ...}（1行）
 *   送信: {"results":[{"rank":1,"name":"…","score":88, ...}, ...]}（1行）
 * 文字コードは送受信とも UTF-8。1リクエストごとに接続を開いて閉じる。
 *
 * 違いは「中身（足切り・採点・並び替え）」が仕様書どおりに作り込まれている点。
 * フロント側は MockSpotServer をこのサーバに差し替えるだけで、そのまま使える。
 *
 * 実行例: java SpotServer [port]   （省略時はポート 8080）
 */
public class SpotServer {

    public static final int DEFAULT_PORT = 8080;

    // スポットデータと推薦ロジックは起動時に1回だけ用意する
    private static final Recommender RECOMMENDER = new Recommender(SpotData.all());

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }
        try (ServerSocket server = new ServerSocket(port)) {
            System.out.println("SpotServer started on port " + port);
            while (true) {
                Socket socket = server.accept(); // 接続が来るまで待つ
                handle(socket);                  // 1件処理して接続を閉じる
            }
        }
    }

    /** 1 接続を処理する（1 行受信 → 採点 → 1 行送信）。 */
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

            String response;
            try {
                UserRequest req = UserRequest.fromJson(line);   // JSON → 条件
                List<ScoredSpot> top = RECOMMENDER.recommend(req); // 採点して上位3件
                response = buildResultJson(top);                // 結果 → JSON
            } catch (RuntimeException e) {
                // 条件の形がおかしい等。空の結果を返して、フロントを落とさない。
                System.out.println("リクエスト処理エラー: " + e.getMessage());
                response = emptyResultJson();
            }

            System.out.println("送信: " + response);
            out.println(response);
        } catch (IOException e) {
            System.out.println("通信エラー: " + e.getMessage());
        }
    }

    /**
     * 上位スポットのリストを、フロントが期待する結果 JSON（1行）に変換する。
     * 各要素の項目（rank, name, score, category, requiredTime, budget, atmosphere, reason）は
     * フロントの SpotResult.fromMap と完全に対応している。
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
