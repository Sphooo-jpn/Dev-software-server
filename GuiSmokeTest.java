import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import javax.swing.SwingUtilities;

/**
 * GUIスモークテスト（v4：CRM型UI）。
 * DemoGui（マスター・ディテール型）を画面に出さずに組み立て、
 * 「検索 → 結果リスト → 場所レコード表示 → レコード上の操作 → レコードへの反映」
 * という新UIの流れを、ボタンが呼ぶのと同じ public メソッド経由で検証する。
 *
 * 前提: SpotServer が起動していること。
 * 実行: java GuiSmokeTest <port>   （省略時 8210）
 * 終了コード: 0 = 全PASS / 1 = FAILあり
 */
public class GuiSmokeTest {

    static int passed = 0;
    static int failed = 0;
    static String host = "127.0.0.1";
    static int port = 8210;

    static void check(boolean cond, String name) {
        if (cond) {
            passed++;
            System.out.println("  PASS " + name);
        } else {
            failed++;
            System.out.println("  FAIL " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }

        DemoGui gui = new DemoGui(host, port); // 画面は表示しない（組み立てのみ）

        // ---------- 検索 → 結果リスト ----------
        List<Map<String, Object>> results = gui.doSearch(90, "カフェ", 2000, "静か", "一人");
        check(results.size() == 3, "G01 検索で3件返り、結果リストに入る");
        flushEdt();
        check(gui.resultCount() == 3, "G02 結果リストに3件表示される");

        // ---------- 場所レコード（全属性の表示） ----------
        String name1 = String.valueOf(results.get(0).get("name"));
        String detail = gui.detailText();
        check(detail.contains(name1), "G03 1位の場所レコードが自動で開く");
        check(detail.contains("予算") && detail.contains("雰囲気")
                && detail.contains("おすすめ理由") && detail.contains("今の混雑")
                && detail.contains("今から行く") && detail.contains("投票"),
                "G04 レコードに基本情報・今の状況・みんなの声の属性がまとまって出る");

        String name2 = String.valueOf(results.get(1).get("name"));
        gui.selectResult(1);
        flushEdt();
        check(gui.detailText().contains(name2),
                "G05 リストで別の場所を選ぶとレコードが切り替わる");
        gui.selectResult(0);
        flushEdt();

        // ---------- レコード上の操作 → 自動でレコードに反映 ----------
        gui.setUserName("GUI花子");

        Map<String, Object> v = gui.doVote("good");
        flushEdt();
        check(Boolean.TRUE.equals(v.get("ok")) && gui.detailText().contains("行ってよかった"),
                "G06 レコード上の投票ボタンで投票でき、集計がレコードに出る");

        Map<String, Object> c = gui.doComment("CRM型UIからのコメントです");
        flushEdt();
        check(Boolean.TRUE.equals(c.get("ok"))
                && gui.detailText().contains("CRM型UIからのコメントです"),
                "G07 コメント投稿が即レコードに反映される");

        Map<String, Object> g = gui.doCongestion("crowded");
        flushEdt();
        check(Boolean.TRUE.equals(g.get("ok")) && gui.detailText().contains("混んでいる"),
                "G08 混雑報告が即レコードに反映される");

        // ---------- ウォッチ（プッシュが通知ログに流れる） ----------
        check(gui.startWatch(), "G09 レコードからウォッチを開始できる");
        check(gui.isWatching(), "G15 ウォッチ中の状態を画面が把握している（トグル表示用）");
        oneShot("{\"type\":\"congestion\",\"spotId\":\"" + gui.selectedSpotId()
                + "\",\"status\":\"empty\",\"user\":\"現地の人\"}"); // 別ユーザーが報告
        Thread.sleep(700);
        flushEdt();
        check(gui.logText().contains("空いている"),
                "G10 プッシュ通知が画面下の通知ログに即時表示される");
        gui.stopWatch();
        flushEdt();
        check(!gui.isWatching(), "G16 ウォッチ停止で状態が解除され、ログに時刻が付く");
        check(gui.logText().matches("(?s).*\\[\\d{2}:\\d{2}:\\d{2}\\].*"),
                "G17 通知ログの各行にタイムスタンプ [HH:mm:ss] が付く");

        // ---------- 今から行く ----------
        Map<String, Object> go1 = gui.doGoing();
        flushEdt();
        check(Boolean.TRUE.equals(go1.get("ok")) && gui.detailText().contains("GUI花子"),
                "G11 「今から行く」宣言が即レコードに反映される（名前つき）");

        oneShot("{\"type\":\"going\",\"spotId\":\"" + gui.selectedSpotId()
                + "\",\"user\":\"GUI次郎\"}"); // 別ユーザーも宣言
        gui.refreshDetail();
        flushEdt();
        check(gui.detailText().contains("GUI次郎"),
                "G12 他のユーザーの宣言も更新でレコードに出る（共有）");

        gui.doGoingCancel();
        oneShot("{\"type\":\"goingCancel\",\"user\":\"GUI次郎\"}");
        gui.refreshDetail();
        flushEdt();
        check(gui.detailText().contains("今から行く: なし"),
                "G13 取消でレコードの「今から行く」が「なし」に戻る");

        // ---------- 廃止機能が復活していないこと ----------
        Map<String, Object> retired = oneShot("{\"type\":\"match\",\"user\":\"x\","
                + "\"category\":\"カフェ\",\"freeTime\":60}");
        check(Boolean.FALSE.equals(retired.get("ok")),
                "G14 廃止したtype（match）はサーバが拒否する");

        System.out.println("---- GUIスモークテスト: PASS " + passed + " / FAIL " + failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    /** EDT（画面更新スレッド）に積まれた更新を全部処理させてから読む。 */
    private static void flushEdt() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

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
}
