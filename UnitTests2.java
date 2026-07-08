import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * ユニットテスト第2弾（v3：ユースケース準拠ブラッシュアップ後）。
 * 対象: CongestionBoard（混雑共有・維持） / GoingBoard（「今から行く」宣言・新設）
 *
 * 時刻依存のテストは「偽物の時計」（fake clock）を注入して行う。
 *
 * 実行: java UnitTests2
 * 終了コード: 0 = 全PASS / 1 = FAILあり
 */
public class UnitTests2 {

    static int passed = 0;
    static int failed = 0;

    static void check(boolean cond, String name) {
        if (cond) {
            passed++;
            System.out.println("  PASS " + name);
        } else {
            failed++;
            System.out.println("  FAIL " + name);
        }
    }

    static void checkThrows(Runnable r, String name) {
        try {
            r.run();
            failed++;
            System.out.println("  FAIL " + name + " (例外が出ませんでした)");
        } catch (IllegalArgumentException e) {
            passed++;
            System.out.println("  PASS " + name);
        }
    }

    static long MIN = 60_000L; // 1分（ミリ秒）

    @SuppressWarnings("unchecked")
    static List<String> users(Map<String, Object> info) {
        return (List<String>) info.get("users");
    }

    public static void main(String[] args) {
        Set<String> ids = Set.of("spot_001", "spot_002");

        // ================= CongestionBoard（維持機能） =================
        long[] now = {0L};
        LongSupplier clock = () -> now[0];
        CongestionBoard cb = new CongestionBoard(ids, clock);
        check("unknown".equals(cb.status("spot_001").get("status")), "C01 初期状態はunknown");

        cb.report("spot_001", "crowded", "ユーザーA");
        Map<String, Object> st = cb.status("spot_001");
        check("crowded".equals(st.get("status"))
                && ((Number) st.get("minutesAgo")).intValue() == 0, "C02 報告が反映され経過0分");

        now[0] += 10 * MIN;
        check(((Number) cb.status("spot_001").get("minutesAgo")).intValue() == 10,
                "C03 経過時間が分で分かる");

        now[0] += 51 * MIN; // 計61分
        check("unknown".equals(cb.status("spot_001").get("status")),
                "C04 60分を過ぎた古い情報は失効してunknown");

        checkThrows(() -> cb.report("spot_001", "banana", "x"), "C05 不明statusは拒否");
        checkThrows(() -> cb.report("spot_999", "empty", "x"), "C06 不明spotIdは拒否");

        List<String> got1 = new ArrayList<>();
        List<String> got2 = new ArrayList<>();
        CongestionBoard.Listener l1 = (spotId, status, user) -> got1.add(spotId + ":" + status);
        CongestionBoard.Listener l2 = (spotId, status, user) -> got2.add(spotId + ":" + status);
        cb.addWatcher("spot_001", l1);
        cb.addWatcher("spot_002", l2);
        cb.report("spot_001", "empty", "ユーザーB");
        check(got1.equals(List.of("spot_001:empty")), "C07 ウォッチャーに変更が通知される");
        check(got2.isEmpty(), "C08 別スポットのウォッチャーには通知されない");
        cb.removeWatcher("spot_001", l1);
        cb.report("spot_001", "normal", "ユーザーB");
        check(got1.size() == 1, "C09 解除したウォッチャーには通知されない");

        // ================= GoingBoard（「今から行く」宣言・新設） =================
        long[] now2 = {0L};
        GoingBoard gb = new GoingBoard(ids, () -> now2[0]);

        Map<String, Object> g0 = gb.info("spot_001");
        check(((Number) g0.get("count")).intValue() == 0 && users(g0).isEmpty(),
                "G01 初期状態は「行く人」0人");

        gb.declare("spot_001", "花子");
        Map<String, Object> g1 = gb.info("spot_001");
        check(((Number) g1.get("count")).intValue() == 1 && users(g1).contains("花子"),
                "G02 宣言すると人数と名前が載る");

        gb.declare("spot_001", "次郎");
        check(((Number) gb.info("spot_001").get("count")).intValue() == 2,
                "G03 2人目の宣言で2人になる（拒否されない＝ロックではない）");

        gb.declare("spot_001", "花子"); // 同じ人がもう一度
        check(((Number) gb.info("spot_001").get("count")).intValue() == 2,
                "G04 同じ人の再宣言は重複カウントしない");

        gb.declare("spot_002", "花子"); // 花子は別の店に乗り換え
        check(((Number) gb.info("spot_001").get("count")).intValue() == 1
                && ((Number) gb.info("spot_002").get("count")).intValue() == 1,
                "G05 別の店に宣言し直すと前の宣言は自動で外れる（同時に向かえるのは1か所）");

        now2[0] += 31 * MIN;
        check(((Number) gb.info("spot_001").get("count")).intValue() == 0
                && ((Number) gb.info("spot_002").get("count")).intValue() == 0,
                "G06 30分過ぎた宣言は自動失効");

        gb.declare("spot_001", "三郎");
        gb.cancel("三郎");
        check(((Number) gb.info("spot_001").get("count")).intValue() == 0,
                "G07 本人が取消できる");

        gb.declare("spot_001", "A");
        gb.declare("spot_001", "B");
        List<String> order = users(gb.info("spot_001"));
        check(order.equals(List.of("A", "B")), "G08 宣言した順に名前が並ぶ");

        checkThrows(() -> gb.declare("spot_999", "x"), "G09 不明spotIdは拒否");
        checkThrows(() -> gb.declare("spot_001", "  "), "G10 名前が空の宣言は拒否");
        checkThrows(() -> gb.info("spot_999"), "G11 不明spotIdの参照も拒否");

        System.out.println("---- ユニットテスト2: PASS " + passed + " / FAIL " + failed);
        System.exit(failed == 0 ? 0 : 1);
    }
}
