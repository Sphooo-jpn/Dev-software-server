import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * デモ用の自動シナリオ。サーバに向かって「ユーザーA」「ユーザーB」の
 * 2人分の操作を順に実行し、投票・コメントがサーバ経由で共有される様子を
 * 物語形式で表示する。
 *
 * 実行例: java DemoScenario [host] [port]   （省略時 127.0.0.1 8080）
 */
public class DemoScenario {

    private static String host = "127.0.0.1";
    private static int port = 8080;

    public static void main(String[] args) throws Exception {
        if (args.length >= 1) {
            host = args[0];
        }
        if (args.length >= 2) {
            port = Integer.parseInt(args[1]);
        }

        System.out.println("================================================================");
        System.out.println(" デモ: 投票ボタン＆コメント機能（サーバで全ユーザー共有）");
        System.out.println(" サーバ: " + host + ":" + port);
        System.out.println("================================================================");

        // ---------- ユーザーA: 検索 ----------
        System.out.println();
        System.out.println("【1】ユーザーA: 空きコマ90分・カフェ・予算2000円・静かな店を検索");
        String searchJson = "{\"freeTime\":90,\"category\":\"カフェ\",\"budget\":2000,"
                + "\"atmosphere\":\"静か\",\"companion\":\"一人\"}";
        Map<String, Object> resA = obj(send(searchJson));
        List<?> results = (List<?>) resA.get("results");
        printResults(results);

        Map<String, Object> top = obj(results.get(0));
        String spotId = str(top, "spotId");
        String name = str(top, "name");

        // ---------- ユーザーA: 投票 ----------
        System.out.println();
        System.out.println("【2】ユーザーA: 1位の「" + name + "」に行ってきた →「空いていた」を投票");
        Map<String, Object> vote1 = obj(send("{\"type\":\"feedback\",\"spotId\":\"" + spotId
                + "\",\"kind\":\"empty\"}"));
        System.out.println("    サーバ応答: " + feedbackText(obj(vote1.get("feedback"))));

        // ---------- ユーザーA: コメント ----------
        System.out.println();
        System.out.println("【3】ユーザーA: コメント「空いていて快適でした。窓際の席がおすすめ」を投稿");
        Map<String, Object> com1 = obj(send("{\"type\":\"comment\",\"spotId\":\"" + spotId
                + "\",\"user\":\"ユーザーA\",\"text\":\"空いていて快適でした。窓際の席がおすすめ\"}"));
        System.out.println("    サーバ応答: ok=" + com1.get("ok")
                + " / この店のコメント数: " + com1.get("commentCount") + "件");

        // ---------- ユーザーB: 検索（別の接続＝別の人） ----------
        System.out.println();
        System.out.println("【4】ユーザーB: 別の端末から同じ条件で検索（別接続＝別ユーザー）");
        Map<String, Object> resB = obj(send(searchJson));
        printResults((List<?>) resB.get("results"));
        System.out.println("    → Aの投票とコメントが、Bの検索結果にも表示されている！（サーバで共有）");

        // ---------- ユーザーB: 追加投票 ----------
        System.out.println();
        System.out.println("【5】ユーザーB: 掲示板を見て「行ってよかった」を追加投票");
        Map<String, Object> vote2 = obj(send("{\"type\":\"feedback\",\"spotId\":\"" + spotId
                + "\",\"kind\":\"good\"}"));
        System.out.println("    サーバ応答: " + feedbackText(obj(vote2.get("feedback"))));

        // ---------- ユーザーA: 掲示板確認 ----------
        System.out.println();
        System.out.println("【6】ユーザーA: 掲示板（spotInfo）で最新状態を確認");
        Map<String, Object> info = obj(send("{\"type\":\"spotInfo\",\"spotId\":\"" + spotId + "\"}"));
        System.out.println("    " + info.get("name"));
        System.out.println("    投票: " + feedbackText(obj(info.get("feedback"))));
        System.out.println("    コメント:");
        for (Object o : (List<?>) info.get("comments")) {
            Map<String, Object> c = obj(o);
            System.out.println("      [" + c.get("user") + "] " + c.get("text"));
        }
        System.out.println("    → Bの投票もAから見えている（双方向の共有）");

        // ---------- 異常系 ----------
        System.out.println();
        System.out.println("【7】おまけ: 存在しない店に投票してみる（エラー処理の確認）");
        Map<String, Object> bad = obj(send("{\"type\":\"feedback\",\"spotId\":\"spot_999\",\"kind\":\"good\"}"));
        System.out.println("    サーバ応答: ok=" + bad.get("ok") + " / " + bad.get("error"));
        System.out.println("    → エラーでもサーバは落ちず、理由を返す");

        System.out.println();
        System.out.println("================================================================");
        System.out.println(" デモ完了！ 続けて対話操作するには: java DemoClient");
        System.out.println("================================================================");
    }

    // ---------- 補助 ----------

    /** 1行送って1行受け取る（毎回新しい接続＝別ユーザーの操作を再現）。 */
    private static Map<String, Object> send(String line) throws Exception {
        try (Socket s = new Socket(host, port)) {
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.println(line);
            String res = in.readLine();
            return JsonUtil.parseObject(res);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object o) {
        return (Map<String, Object>) o;
    }

    private static String str(Map<String, Object> m, String key) {
        return String.valueOf(m.get(key));
    }

    private static String feedbackText(Map<String, Object> f) {
        return "行ってよかった" + f.get("good")
                + " / 空いていた" + f.get("empty")
                + " / 混んでいた" + f.get("crowded");
    }

    private static void printResults(List<?> results) {
        for (Object o : results) {
            Map<String, Object> r = obj(o);
            System.out.println("    " + r.get("rank") + "位 " + r.get("name")
                    + "（" + r.get("score") + "点）");
            Map<String, Object> f = obj(r.get("feedback"));
            System.out.println("        みんなの声: " + feedbackText(f)
                    + " / コメント" + ((List<?>) r.get("comments")).size() + "件");
            for (Object co : (List<?>) r.get("comments")) {
                Map<String, Object> c = obj(co);
                System.out.println("        └ [" + c.get("user") + "] " + c.get("text"));
            }
        }
    }
}
