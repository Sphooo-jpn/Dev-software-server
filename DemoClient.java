import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * デモ用の対話CUIクライアント（v3：ユースケース準拠版）。
 * 検索・投票・コメント・掲示板に加え、混雑報告／ウォッチ（プッシュ受信）／
 * 「今から行く」宣言を試せる。
 *
 * v2 からの変更: 席予約→「今から行く」、マッチング・チャットは廃止。
 *
 * 通信はフロントの SpotClient と同じ約束事（TCP / UTF-8 / 1行JSON / 基本1接続1往復）。
 *
 * 実行例: java DemoClient [host] [port]   （省略時 127.0.0.1 8080）
 */
public class DemoClient {

    private static String host = "127.0.0.1";
    private static int port = 8080;

    private static final String[] CATEGORIES = {
            "カフェ", "食事", "散歩", "買い物", "娯楽（カラオケ・ゲーム等）", "勉強・作業"};
    private static final String[] ATMOSPHERES = {"静か", "にぎやか", "こだわらない"};
    private static final String[] KIND_KEYS = {"good", "empty", "crowded"};
    private static final String[] KIND_NAMES = {"行ってよかった", "空いていた", "混んでいた"};

    /** 直前の検索結果（spotId と名前）。各操作の選択に使う。 */
    private static String[] lastIds = new String[0];
    private static String[] lastNames = new String[0];

    public static void main(String[] args) {
        if (args.length >= 1) {
            host = args[0];
        }
        if (args.length >= 2) {
            port = Integer.parseInt(args[1]);
        }
        Scanner sc = new Scanner(System.in);
        System.out.println("==== 西早稲田おすすめスポット検索（みんなの声・今の状況つき） ====");
        System.out.println("サーバ: " + host + ":" + port);

        while (true) {
            System.out.println();
            System.out.println("[1] 検索  [2] 投票  [3] コメント投稿  [4] 掲示板を見る");
            System.out.println("[5] 混雑を報告  [6] 混雑ウォッチ  [7] 今から行く/取消  [0] 終了");
            System.out.print("> ");
            String choice = sc.nextLine().trim();
            try {
                switch (choice) {
                    case "1" -> search(sc);
                    case "2" -> vote(sc);
                    case "3" -> comment(sc);
                    case "4" -> board(sc);
                    case "5" -> congestion(sc);
                    case "6" -> watch(sc);
                    case "7" -> going(sc);
                    case "0" -> {
                        System.out.println("終了します。");
                        return;
                    }
                    default -> System.out.println("1〜7 か 0 を入力してください。");
                }
            } catch (ConnectException e) {
                System.out.println("サーバに接続できません（起動していますか？）: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("エラー: " + e.getMessage());
            }
        }
    }

    // ---------- 各メニュー ----------

    private static void search(Scanner sc) throws Exception {
        int freeTime = askInt(sc, "空き時間（分）", 90);
        String category = pick(sc, "カテゴリ", CATEGORIES, 0);
        int budget = askInt(sc, "予算（円）", 1000);
        String atmosphere = pick(sc, "雰囲気", ATMOSPHERES, 2);
        String companion = pick(sc, "利用形態", new String[]{"一人", "友達と"}, 0);

        String json = "{\"freeTime\":" + freeTime
                + ",\"category\":\"" + category + "\""
                + ",\"budget\":" + budget
                + ",\"atmosphere\":\"" + atmosphere + "\""
                + ",\"companion\":\"" + companion + "\"}";
        Map<String, Object> res = send(json);
        List<?> results = (List<?>) res.get("results");
        if (results == null || results.isEmpty()) {
            System.out.println("条件に合うスポットがありませんでした。");
            lastIds = new String[0];
            lastNames = new String[0];
            return;
        }
        lastIds = new String[results.size()];
        lastNames = new String[results.size()];
        System.out.println();
        for (int i = 0; i < results.size(); i++) {
            Map<String, Object> r = obj(results.get(i));
            lastIds[i] = String.valueOf(r.get("spotId"));
            lastNames[i] = String.valueOf(r.get("name"));
            System.out.println(r.get("rank") + "位  " + r.get("name") + "（" + r.get("score") + "点）");
            System.out.println("    カテゴリ:" + r.get("category")
                    + " / 必要時間:" + r.get("requiredTime") + "分"
                    + " / 予算:" + r.get("budget") + "円"
                    + " / 雰囲気:" + r.get("atmosphere"));
            System.out.println("    おすすめ理由: " + r.get("reason"));
            System.out.println("    みんなの声: " + feedbackText(obj(r.get("feedback"))));
            System.out.println("    " + congestionText(obj(r.get("congestion")))
                    + " / " + goingText(obj(r.get("going"))));
            for (Object co : (List<?>) r.get("comments")) {
                Map<String, Object> c = obj(co);
                System.out.println("      └ [" + c.get("user") + "] " + c.get("text"));
            }
        }
    }

    private static void vote(Scanner sc) throws Exception {
        String spotId = pickSpot(sc);
        if (spotId == null) {
            return;
        }
        System.out.println("どうでしたか？");
        for (int i = 0; i < KIND_NAMES.length; i++) {
            System.out.println("  [" + (i + 1) + "] " + KIND_NAMES[i]);
        }
        System.out.print("> ");
        int k = parseIntOr(sc.nextLine(), 1) - 1;
        if (k < 0 || k >= KIND_KEYS.length) {
            k = 0;
        }
        Map<String, Object> res = send("{\"type\":\"feedback\",\"spotId\":\"" + spotId
                + "\",\"kind\":\"" + KIND_KEYS[k] + "\"}");
        if (Boolean.TRUE.equals(res.get("ok"))) {
            System.out.println("投票しました → " + res.get("name") + " : "
                    + feedbackText(obj(res.get("feedback"))));
        } else {
            System.out.println("投票できませんでした: " + res.get("error"));
        }
    }

    private static void comment(Scanner sc) throws Exception {
        String spotId = pickSpot(sc);
        if (spotId == null) {
            return;
        }
        System.out.print("お名前（Enterで匿名）> ");
        String user = sc.nextLine().trim();
        System.out.print("コメント（200文字以内）> ");
        String text = sc.nextLine();
        String json = JsonUtil.toJson(Map.of(
                "type", "comment", "spotId", spotId, "user", user, "text", text));
        Map<String, Object> res = send(json);
        if (Boolean.TRUE.equals(res.get("ok"))) {
            System.out.println("投稿しました → " + res.get("name")
                    + " のコメントは現在 " + res.get("commentCount") + " 件");
        } else {
            System.out.println("投稿できませんでした: " + res.get("error"));
        }
    }

    private static void board(Scanner sc) throws Exception {
        String spotId = pickSpot(sc);
        if (spotId == null) {
            return;
        }
        Map<String, Object> res = send("{\"type\":\"spotInfo\",\"spotId\":\"" + spotId + "\"}");
        if (!Boolean.TRUE.equals(res.get("ok"))) {
            System.out.println("取得できませんでした: " + res.get("error"));
            return;
        }
        System.out.println("---- " + res.get("name") + " のみんなの声・今の状況 ----");
        System.out.println("投票: " + feedbackText(obj(res.get("feedback"))));
        System.out.println(congestionText(obj(res.get("congestion"))));
        System.out.println(goingText(obj(res.get("going"))));
        List<?> comments = (List<?>) res.get("comments");
        if (comments.isEmpty()) {
            System.out.println("コメントはまだありません。");
        } else {
            for (Object o : comments) {
                Map<String, Object> c = obj(o);
                System.out.println("  [" + c.get("user") + "] " + c.get("text"));
            }
        }
    }

    private static void congestion(Scanner sc) throws Exception {
        String spotId = pickSpot(sc);
        if (spotId == null) {
            return;
        }
        System.out.println("今の混雑は？  [1] 空いている  [2] 普通  [3] 混んでいる");
        System.out.print("> ");
        String[] statuses = {"empty", "normal", "crowded"};
        int k = parseIntOr(sc.nextLine(), 2) - 1;
        if (k < 0 || k >= statuses.length) {
            k = 1;
        }
        System.out.print("お名前（Enterで匿名）> ");
        String user = sc.nextLine().trim();
        Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                "type", "congestion", "spotId", spotId, "status", statuses[k], "user", user)));
        if (Boolean.TRUE.equals(res.get("ok"))) {
            System.out.println("報告しました → " + res.get("name") + " : "
                    + congestionText(obj(res.get("congestion"))));
        } else {
            System.out.println("報告できませんでした: " + res.get("error"));
        }
    }

    private static void watch(Scanner sc) throws Exception {
        String spotId = pickSpot(sc);
        if (spotId == null) {
            return;
        }
        try (Socket s = new Socket(host, port)) {
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.println("{\"type\":\"watch\",\"spotId\":\"" + spotId + "\"}");
            Map<String, Object> first = JsonUtil.parseObject(in.readLine());
            if (!Boolean.TRUE.equals(first.get("ok"))) {
                System.out.println("ウォッチできませんでした: " + first.get("error"));
                return;
            }
            System.out.println("「" + first.get("name") + "」をウォッチ中。現在: "
                    + congestionText(obj(first.get("congestion"))));
            System.out.println("（誰かが混雑を報告すると、ここに通知が届きます。Enterで終了）");
            Thread reader = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        Map<String, Object> p = JsonUtil.parseObject(line);
                        System.out.println("★通知: 「" + p.get("name") + "」が "
                                + jpStatus(String.valueOf(p.get("status")))
                                + " になりました（報告: " + p.get("user") + "さん）");
                    }
                } catch (Exception e) {
                    // 切断で終了
                }
            });
            reader.setDaemon(true);
            reader.start();
            sc.nextLine(); // Enter待ち
        }
        System.out.println("ウォッチを終了しました。");
    }

    private static void going(Scanner sc) throws Exception {
        System.out.println("[1] 今から行く！を宣言  [2] 宣言を取り消す");
        System.out.print("> ");
        boolean declare = parseIntOr(sc.nextLine(), 1) != 2;
        System.out.print("お名前 > ");
        String user = sc.nextLine().trim();
        if (declare) {
            String spotId = pickSpot(sc);
            if (spotId == null) {
                return;
            }
            Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                    "type", "going", "spotId", spotId, "user", user)));
            if (Boolean.TRUE.equals(res.get("ok"))) {
                System.out.println("宣言しました → " + res.get("name") + " : "
                        + goingText(obj(res.get("going"))) + "（30分で自動解除）");
            } else {
                System.out.println("宣言できませんでした: " + res.get("error"));
            }
        } else {
            send(JsonUtil.toJson(Map.of("type", "goingCancel", "user", user)));
            System.out.println("「今から行く」を取り消しました。");
        }
    }

    // ---------- 入力の補助 ----------

    private static String pickSpot(Scanner sc) {
        if (lastIds.length == 0) {
            System.out.println("先に [1] 検索 を実行してください。");
            return null;
        }
        System.out.println("どのスポット？");
        for (int i = 0; i < lastIds.length; i++) {
            System.out.println("  [" + (i + 1) + "] " + lastNames[i]);
        }
        System.out.print("> ");
        int n = parseIntOr(sc.nextLine(), 1) - 1;
        if (n < 0 || n >= lastIds.length) {
            n = 0;
        }
        return lastIds[n];
    }

    private static int askInt(Scanner sc, String label, int defaultValue) {
        System.out.print(label + "（Enterで" + defaultValue + "）> ");
        return parseIntOr(sc.nextLine(), defaultValue);
    }

    private static String pick(Scanner sc, String label, String[] options, int defaultIndex) {
        System.out.println(label + ":");
        for (int i = 0; i < options.length; i++) {
            System.out.println("  [" + (i + 1) + "] " + options[i]);
        }
        System.out.print("（Enterで" + options[defaultIndex] + "）> ");
        int n = parseIntOr(sc.nextLine(), defaultIndex + 1) - 1;
        if (n < 0 || n >= options.length) {
            n = defaultIndex;
        }
        return options[n];
    }

    private static int parseIntOr(String s, int defaultValue) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    // ---------- 通信 ----------

    /** 1行送って1行受け取る（サーバとの約束事: TCP / UTF-8 / 1接続1往復）。 */
    private static Map<String, Object> send(String line) throws Exception {
        try (Socket s = new Socket(host, port)) {
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.println(line);
            String res = in.readLine();
            if (res == null) {
                throw new RuntimeException("サーバから応答がありませんでした");
            }
            return JsonUtil.parseObject(res);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object o) {
        return (Map<String, Object>) o;
    }

    private static String feedbackText(Map<String, Object> f) {
        return "行ってよかった" + f.get("good")
                + " / 空いていた" + f.get("empty")
                + " / 混んでいた" + f.get("crowded");
    }

    private static String jpStatus(String s) {
        return switch (s) {
            case "empty" -> "空いている";
            case "normal" -> "普通";
            case "crowded" -> "混んでいる";
            default -> "情報なし";
        };
    }

    private static String congestionText(Map<String, Object> c) {
        String status = String.valueOf(c.get("status"));
        if ("unknown".equals(status)) {
            return "今の混雑: 情報なし";
        }
        return "今の混雑: " + jpStatus(status) + "（" + c.get("minutesAgo") + "分前の情報）";
    }

    private static String goingText(Map<String, Object> g) {
        int count = ((Number) g.get("count")).intValue();
        if (count == 0) {
            return "今から行く: なし";
        }
        List<?> users = (List<?>) g.get("users");
        StringBuilder names = new StringBuilder();
        for (Object u : users) {
            if (names.length() > 0) {
                names.append("、");
            }
            names.append(u).append("さん");
        }
        return "今から行く: " + count + "人（" + names + "）";
    }
}
