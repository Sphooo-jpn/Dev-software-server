/**
 * 採点が終わったスポット 1 件分（スポット本体＋点数＋計算に使った必要時間）。
 * Recommender が並び替えて上位 3 件を選ぶときに使う。
 *
 * breakdown は「35+20+…」のような内訳メモで、ログやレポートで
 * 「なぜこの点数になったか」を確認するために持っている（応答 JSON には含めない）。
 */
public class ScoredSpot {

    private final Spot spot;
    private final int score;
    private final int requiredTime; // 往復移動 ＋（希望 or 推奨）滞在 … 分
    private final String breakdown;

    public ScoredSpot(Spot spot, int score, int requiredTime, String breakdown) {
        this.spot = spot;
        this.score = score;
        this.requiredTime = requiredTime;
        this.breakdown = breakdown;
    }

    public Spot getSpot() {
        return spot;
    }

    public int getScore() {
        return score;
    }

    public int getRequiredTime() {
        return requiredTime;
    }

    public String getBreakdown() {
        return breakdown;
    }
}
