import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ユニットテスト（SpotBoard 単体）。JUnit 等の外部ライブラリに依存しない自前ランナー。
 *
 * 実行: java UnitTests
 * 終了コード: 0 = 全PASS / 1 = FAILあり
 *
 * テスト対象の仕様（このテストが SpotBoard の仕様書を兼ねる）:
 *   - 投票（good=行ってよかった / empty=空いていた / crowded=混んでいた）を
 *     スポットごとに集計できる
 *   - 不明な spotId / kind は IllegalArgumentException で拒否する
 *   - コメントは古い順に保持。user 省略時は「匿名」。空文字・201文字以上は拒否
 *   - 保存ファイルを指定すると、別インスタンスで読み直しても内容が復元される
 */
public class UnitTests {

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

    public static void main(String[] args) throws IOException {
        Set<String> ids = Set.of("spot_001", "spot_002");

        // ---------- 投票 ----------
        SpotBoard b = new SpotBoard(ids, null); // 保存ファイルなし＝メモリのみ
        Map<String, Integer> c0 = b.feedbackCounts("spot_001");
        check(c0.get("good") == 0 && c0.get("empty") == 0 && c0.get("crowded") == 0,
                "U01 初期カウントは全て0");

        b.addFeedback("spot_001", "good");
        check(b.feedbackCounts("spot_001").get("good") == 1, "U02 good投票で+1");

        b.addFeedback("spot_001", "good");
        b.addFeedback("spot_001", "empty");
        b.addFeedback("spot_001", "crowded");
        Map<String, Integer> c1 = b.feedbackCounts("spot_001");
        check(c1.get("good") == 2 && c1.get("empty") == 1 && c1.get("crowded") == 1,
                "U03 種別ごとに集計される");

        check(b.feedbackCounts("spot_002").get("good") == 0, "U04 他スポットに影響しない");

        checkThrows(() -> b.addFeedback("spot_999", "good"), "U05 不明spotIdは拒否");
        checkThrows(() -> b.addFeedback("spot_001", "banana"), "U06 不明kindは拒否");

        // ---------- コメント ----------
        check(b.commentCount("spot_001") == 0, "U07 初期コメントは0件");

        b.addComment("spot_001", "けいすけ", "静かで良かった");
        b.addComment("spot_001", null, "また行きたい");
        check(b.commentCount("spot_001") == 2, "U08 コメントが2件になる");

        List<Map<String, String>> cs = b.comments("spot_001");
        check(cs.get(0).get("text").equals("静かで良かった")
                && cs.get(1).get("text").equals("また行きたい"), "U09 古い順に並ぶ");
        check(cs.get(1).get("user").equals("匿名"), "U10 user省略時は匿名");

        checkThrows(() -> b.addComment("spot_001", "x", ""), "U11 空コメントは拒否");
        checkThrows(() -> b.addComment("spot_001", "x", "  "), "U12 空白だけも拒否");
        checkThrows(() -> b.addComment("spot_001", "x", "あ".repeat(201)), "U13 201文字は拒否");
        b.addComment("spot_001", "x", "あ".repeat(200)); // 200文字ちょうどはOK
        check(b.commentCount("spot_001") == 3, "U14 200文字ちょうどは受理");

        b.addComment("spot_001", "4人目", "4件目です");
        List<Map<String, String>> recent = b.recentComments("spot_001", 2);
        check(recent.size() == 2 && recent.get(1).get("text").equals("4件目です"),
                "U15 recentComments は末尾n件（古い順のまま）");

        checkThrows(() -> b.addComment("spot_999", "x", "こんにちは"), "U16 不明spotIdへのコメントは拒否");

        // ---------- 永続化 ----------
        Path f = Paths.get("test-board.json");
        Files.deleteIfExists(f);
        SpotBoard p1 = new SpotBoard(ids, f);
        p1.addFeedback("spot_001", "good");
        p1.addComment("spot_001", "保存太郎", "保存されるか");

        SpotBoard p2 = new SpotBoard(ids, f); // 別インスタンスで読み直す
        check(p2.feedbackCounts("spot_001").get("good") == 1, "U17 投票が永続化される");
        check(p2.commentCount("spot_001") == 1
                && p2.comments("spot_001").get(0).get("user").equals("保存太郎"),
                "U18 コメントが永続化される");
        Files.deleteIfExists(f);

        System.out.println("---- ユニットテスト: PASS " + passed + " / FAIL " + failed);
        System.exit(failed == 0 ? 0 : 1);
    }
}
