import java.io.BufferedReader;
import java.io.Closeable;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * デモ用の自動シナリオ第2弾（v3：ユースケース準拠版）。
 * ユースケース「①探す → ②決める → ③向かう → ⑤感想を残す」を
 * 花子・太郎・次郎の3人の物語として通しで実演する。
 *
 *   ② 混雑ウォッチ＋プッシュ（Observer）
 *   ③ 「今から行く」宣言＝向かっている人数の共有（混みそうかの先行指標）
 *   ⑤ 投票・コメント → 次の人の②に効く（循環）
 *
 * 実行例: java DemoScenario2 [host] [port]   （省略時 127.0.0.1 8080）
 */
public class DemoScenario2 {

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
        System.out.println(" デモ第2弾: 空きコマの西早稲田（①探す→②決める→③向かう→⑤感想）");
        System.out.println(" サーバ: " + host + ":" + port);
        System.out.println("================================================================");

        // ---------- ① 花子: 探す ----------
        System.out.println();
        System.out.println("【1】① 花子: 空きコマ90分でカフェを検索");
        String searchJson = "{\"freeTime\":90,\"category\":\"カフェ\",\"budget\":2000,"
                + "\"atmosphere\":\"静か\",\"companion\":\"一人\"}";
        Map<String, Object> res = oneShot(searchJson);
        List<?> results = (List<?>) res.get("results");
        Map<String, Object> cafe = obj(results.get(0));
        Map<String, Object> another = obj(results.get(1));
        System.out.println("    1位 " + cafe.get("name") + " / 2位 " + another.get("name"));

        // ---------- ② 決める: ウォッチ＋プッシュ ----------
        System.out.println();
        System.out.println("【2】② 花子: 1位「" + cafe.get("name") + "」が気になるのでウォッチ開始（常時接続）");
        Live watch = new Live("{\"type\":\"watch\",\"spotId\":\"" + cafe.get("spotId") + "\"}",
                push -> System.out.println("    ★花子にプッシュ到着: 「" + push.get("name")
                        + "」が " + jpStatus(String.valueOf(push.get("status")))
                        + "（報告: " + push.get("user") + "さん）"));
        System.out.println("    サーバ応答: ok=" + watch.first.get("ok") + "（ウォッチ中…）");

        System.out.println();
        System.out.println("【3】② 太郎: 現地に着いた →「混んでいる」を報告（別の接続）");
        oneShot("{\"type\":\"congestion\",\"spotId\":\"" + cafe.get("spotId")
                + "\",\"status\":\"crowded\",\"user\":\"太郎\"}");
        Thread.sleep(600);
        watch.close();
        System.out.println("    → ウォッチ中の花子へ、サーバが能動的に通知した（Observerパターン）");

        // ---------- ③ 向かう: 「今から行く」宣言 ----------
        System.out.println();
        System.out.println("【4】③ 花子: 混んでいるなら2位の店へ。「今から行く」を宣言");
        Map<String, Object> go1 = oneShot("{\"type\":\"going\",\"spotId\":\""
                + another.get("spotId") + "\",\"user\":\"花子\"}");
        System.out.println("    サーバ応答: ok=" + go1.get("ok") + " → "
                + goingText(obj(go1.get("going"))) + "（30分で自動解除）");

        System.out.println();
        System.out.println("【5】② 次郎: 同じ条件で検索 → 2位の店に「向かっている人」が見える");
        Map<String, Object> res2 = oneShot(searchJson);
        Map<String, Object> viewJiro = null;
        for (Object o : (List<?>) res2.get("results")) {
            if (obj(o).get("spotId").equals(another.get("spotId"))) {
                viewJiro = obj(o);
            }
        }
        System.out.println("    次郎の画面: " + viewJiro.get("name") + " … "
                + goingText(obj(viewJiro.get("going"))));
        System.out.println("    → 「これから混みそうか」の先行指標として役立つ");

        System.out.println();
        System.out.println("【6】③ 次郎: 自分も「今から行く」を宣言（誰も拒否されない）");
        Map<String, Object> go2 = oneShot("{\"type\":\"going\",\"spotId\":\""
                + another.get("spotId") + "\",\"user\":\"次郎\"}");
        System.out.println("    サーバ応答: " + goingText(obj(go2.get("going"))));

        // ---------- ⑤ 感想を残す → 次の人の② ----------
        System.out.println();
        System.out.println("【7】⑤ 花子: 到着したので宣言を取消し、「空いていた」投票＋コメント");
        oneShot("{\"type\":\"goingCancel\",\"user\":\"花子\"}");
        oneShot("{\"type\":\"feedback\",\"spotId\":\"" + another.get("spotId")
                + "\",\"kind\":\"empty\"}");
        oneShot("{\"type\":\"comment\",\"spotId\":\"" + another.get("spotId")
                + "\",\"user\":\"花子\",\"text\":\"2階は空いてました。おすすめ\"}");
        System.out.println("    → 宣言取消・投票・コメントを送信");

        System.out.println();
        System.out.println("【8】② 次郎: 掲示板で確認 → 花子の声が次の判断材料になる（⑤→②の循環）");
        Map<String, Object> info = oneShot("{\"type\":\"spotInfo\",\"spotId\":\""
                + another.get("spotId") + "\"}");
        System.out.println("    " + info.get("name"));
        Map<String, Object> fb = obj(info.get("feedback"));
        System.out.println("    投票: 行ってよかった" + fb.get("good")
                + " / 空いていた" + fb.get("empty") + " / 混んでいた" + fb.get("crowded"));
        System.out.println("    " + goingText(obj(info.get("going"))));
        for (Object o : (List<?>) info.get("comments")) {
            Map<String, Object> c = obj(o);
            System.out.println("    コメント: [" + c.get("user") + "] " + c.get("text"));
        }

        // ---------- 異常系 ----------
        System.out.println();
        System.out.println("【9】おまけ: 存在しない店に宣言してみる（エラー処理の確認）");
        Map<String, Object> bad = oneShot("{\"type\":\"going\",\"spotId\":\"spot_999\",\"user\":\"x\"}");
        System.out.println("    サーバ応答: ok=" + bad.get("ok") + " / " + bad.get("error"));
        System.out.println("    → エラーでもサーバは落ちず、理由を返す");

        // 後片付け
        oneShot("{\"type\":\"goingCancel\",\"user\":\"次郎\"}");

        System.out.println();
        System.out.println("================================================================");
        System.out.println(" デモ第2弾 完了！ GUIでデモするには: demo_gui.ps1（または java DemoGui）");
        System.out.println("================================================================");
    }

    // ---------- 補助 ----------

    private static String jpStatus(String s) {
        return switch (s) {
            case "empty" -> "空いている";
            case "normal" -> "普通";
            case "crowded" -> "混んでいる";
            default -> "情報なし";
        };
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

    /** 1行送って1行受け取る（毎回新しい接続＝別ユーザーの操作を再現）。 */
    private static Map<String, Object> oneShot(String line) throws Exception {
        try (Socket s = new Socket(host, port)) {
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.println(line);
            return JsonUtil.parseObject(in.readLine());
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object o) {
        return (Map<String, Object>) o;
    }

    /** 常時接続（watch 用）。プッシュ行を裏スレッドで受けてコールバックに渡す。 */
    private static final class Live implements Closeable {
        final Socket sock;
        final Map<String, Object> first;

        Live(String firstLine, Consumer<Map<String, Object>> onPush) throws Exception {
            sock = new Socket(host, port);
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
            out.println(firstLine);
            first = JsonUtil.parseObject(in.readLine());
            Thread reader = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        onPush.accept(JsonUtil.parseObject(line));
                    }
                } catch (Exception e) {
                    // 切断で終了
                }
            });
            reader.setDaemon(true);
            reader.start();
        }

        @Override
        public void close() {
            try {
                sock.close();
            } catch (Exception e) {
                // 閉じ損ねは無視
            }
        }
    }
}
