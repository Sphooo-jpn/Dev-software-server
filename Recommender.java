import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 推薦ロジックの本体。仕様書の
 *   「足切り条件」→「配点（合計100点）」→「同点時の処理」→「上位3件」
 * をそのまま順番に実装している。
 *
 * 使い方:
 *   List&lt;ScoredSpot&gt; top = new Recommender(SpotData.all()).recommend(req);
 *
 * 全体の流れ（1スポットごとに）:
 *   1. 足切り（時間オーバー / 予算を大きく超える）に当たれば候補から外す
 *   2. 6つの観点で加点して合計点を出す（最大100点）
 *   3. 全候補を「点数の高い順 → 片道が短い順 → 予算が安い順 → 登録順」で並べる
 *   4. 上位3件を返す
 */
public class Recommender {

    // ===== 調整できる定数（仕様書で曖昧な所はここで決めている）=====

    /** 予算が「少し超える」と見なせる上限の倍率。これを超えたら「大きく超える」＝除外。 */
    private static final double BUDGET_SLIGHT_OVER_RATE = 1.2;

    /** 上位何件を返すか。 */
    private static final int TOP_N = 3;

    /**
     * 「近いカテゴリ」の組（順不同）。完全一致でなくても、ここに載っていれば 20点。
     * データ作成の都合に合わせて自由に増減してよい。
     */
    private static final Set<String> NEAR_CATEGORY_PAIRS = new HashSet<>(Arrays.asList(
            pairKey("カフェ", "勉強・作業"),  // カフェで作業する人が多い
            pairKey("カフェ", "食事"),        // どちらも飲食
            pairKey("食事", "娯楽（カラオケ・ゲーム等）"), // 外食と遊びは近い目的
            pairKey("散歩", "買い物")         // どちらも外を歩いて回る
    ));

    private final List<Spot> spots;

    public Recommender(List<Spot> spots) {
        this.spots = spots;
    }

    /** 条件に合うスポットを採点し、上位 TOP_N 件を順位どおりに返す。 */
    public List<ScoredSpot> recommend(UserRequest req) {
        List<ScoredSpot> candidates = new ArrayList<>();

        for (Spot spot : spots) {
            ScoredSpot scored = scoreOne(req, spot);
            if (scored != null) {       // null は「足切りで除外」
                candidates.add(scored);
            }
        }

        // 同点時の処理（仕様書）:
        //   ① 点数の高い順
        //   ② 同点なら片道移動時間が短い順
        //   ③ それも同じなら最低予算が安い順
        //   ④ それも同じなら登録順（spots の並び順）
        // ※ Java の sort は安定ソートなので、④は「元の順番を保つ」だけで自動的に満たせる。
        candidates.sort((a, b) -> {
            if (a.getScore() != b.getScore()) {
                return b.getScore() - a.getScore();                 // ① 高い順
            }
            int ta = a.getSpot().getOneWayMinutes();
            int tb = b.getSpot().getOneWayMinutes();
            if (ta != tb) {
                return ta - tb;                                     // ② 片道が短い順
            }
            return a.getSpot().getMinBudget() - b.getSpot().getMinBudget(); // ③ 予算が安い順
            // ④ ここで 0 を返すと、sort が安定なので登録順のまま残る
        });

        // 上位 TOP_N 件だけ取り出す
        List<ScoredSpot> top = new ArrayList<>();
        for (int i = 0; i < candidates.size() && i < TOP_N; i++) {
            top.add(candidates.get(i));
        }
        return top;
    }

    /**
     * スポット 1 件を採点する。足切りに当たったら null を返す。
     */
    private ScoredSpot scoreOne(UserRequest req, Spot spot) {
        // --- 計算に使う滞在時間を決める ---
        // 希望滞在時間が送られていればそれを使い、無ければスポットの推奨滞在時間で代用。
        int stay = (req.getStayTime() != null) ? req.getStayTime() : spot.getRecommendedStay();
        int roundTripTravel = spot.getOneWayMinutes() * 2; // 往復移動時間
        int requiredTime = roundTripTravel + stay;         // 必要時間（往復＋滞在）
        int margin = req.getFreeTime() - requiredTime;     // 余裕時間

        // ===== 足切り① 時間オーバー（往復＋滞在 が空き時間を超える）=====
        if (margin < 0) {
            return null;
        }

        // ===== 足切り② 予算を大きく超える =====
        // 最低予算が「予算 × 1.2」を超えたら除外。
        if (spot.getMinBudget() > req.getBudget() * BUDGET_SLIGHT_OVER_RATE) {
            return null;
        }

        // ===== 配点（合計100点）=====
        int cat = categoryScore(req.getCategory(), spot.getCategory());     // 最大35
        int time = timeScore(margin);                                       // 最大25
        int bud = budgetScore(req.getBudget(), spot.getMinBudget());        // 最大15
        int atmo = atmosphereScore(req, spot);                              // 最大15
        int io = indoorOutdoorScore(req.getPlace());                        // 最大5
        int travel = travelScore(spot.getOneWayMinutes());                  // 最大5

        int total = cat + time + bud + atmo + io + travel;

        String breakdown = String.format(
                "カテゴリ%d + 時間%d + 予算%d + 雰囲気%d + 屋内外%d + 移動%d = %d",
                cat, time, bud, atmo, io, travel, total);

        return new ScoredSpot(spot, total, requiredTime, breakdown);
    }

    // ===== 6つの観点ごとの採点（仕様書「配点の詳細案」）=====

    /** 目的・カテゴリ一致: 完全一致35 / 近いカテゴリ20 / 不一致0。 */
    private int categoryScore(String userCat, String spotCat) {
        if (spotCat.equals(userCat)) {
            return 35;
        }
        if (NEAR_CATEGORY_PAIRS.contains(pairKey(userCat, spotCat))) {
            return 20;
        }
        return 0;
    }

    /** 時間条件: 余裕30分以上25 / 15〜29分20 / 5〜14分12 / 0〜4分5。 */
    private int timeScore(int margin) {
        if (margin >= 30) {
            return 25;
        }
        if (margin >= 15) {
            return 20;
        }
        if (margin >= 5) {
            return 12;
        }
        return 5; // 0〜4分（margin<0 は呼ばれる前に足切り済み）
    }

    /**
     * 予算条件: 予算の半分以下15 / 予算以内10 / 少し超える3。
     * 「大きく超える」場合は scoreOne の足切りで既に除外されている。
     */
    private int budgetScore(int userBudget, int minBudget) {
        if (minBudget <= userBudget / 2) {
            return 15;
        }
        if (minBudget <= userBudget) {
            return 10;
        }
        return 3; // 予算は超えるが「少し」だけ（×1.2 以内）
    }

    /**
     * 雰囲気一致: 完全一致15 / 一部一致10 / 指定なし8 / 不一致0。
     *   - ユーザーが「こだわらない」→ 指定なし(8)
     *   - スポットの雰囲気がユーザーの希望ただ1つだけ → 完全一致(15)
     *   - スポットが複数の雰囲気を持ち、その中に希望が含まれる → 一部一致(10)
     *   - どれにも当てはまらない → 不一致(0)
     */
    private int atmosphereScore(UserRequest req, Spot spot) {
        if (req.atmosphereIsAny()) {
            return 8; // 指定なし
        }
        String want = req.getAtmosphere();
        List<String> have = spot.getAtmospheres();
        if (have.size() == 1 && have.get(0).equals(want)) {
            return 15; // 完全一致（そのスポットはまさにその雰囲気だけ）
        }
        if (have.contains(want)) {
            return 10; // 一部一致（複数のうちの1つが合う）
        }
        return 0;
    }

    /**
     * 屋内/屋外一致: 一致5 / 指定なし3 / 不一致0。
     *
     * 現在の Client が送る入力は freeTime / category / budget / atmosphere / companion の
     * 5 項目で、place（室内/屋外）は送られてこない。またスポット側のマスタデータにも
     * 屋内/屋外の情報は無い。そのため本項目は常に「指定なし＝3点」となる
     * （全スポットに一律 3 点が入るだけで、順位には影響しない）。
     *
     * 仕様書の配点（満点100点）を保つため項目自体は残している。将来 place が送られて
     * くるようになり、かつスポット側に屋内/屋外を持たせる場合は、引数に spotPlace を
     * 追加して userPlace.equals(spotPlace) で 5/0 を判定すればよい。
     */
    private int indoorOutdoorScore(String userPlace) {
        if (userPlace == null || userPlace.isBlank()) {
            return 3; // 指定なし（現状は常にこちら）
        }
        // place は送られてくるが照合すべきスポット側データが無いため、一致とは断定できず 0 点。
        return 0;
    }

    /** 移動時間の短さ: 片道15分以内5 / 30分以内4 / 45分以内2 / それ超は1。 */
    private int travelScore(int oneWay) {
        if (oneWay <= 15) {
            return 5;
        }
        if (oneWay <= 30) {
            return 4;
        }
        if (oneWay <= 45) {
            return 2;
        }
        return 1; // 46分以上（仕様書の「61分以上1点」と地続きで扱う）
    }

    // ===== 補助 =====

    /** カテゴリ2つを「順不同の1つのキー」にまとめる（A|B でも B|A でも同じになる）。 */
    private static String pairKey(String a, String b) {
        return (a.compareTo(b) <= 0) ? a + "|" + b : b + "|" + a;
    }
}
