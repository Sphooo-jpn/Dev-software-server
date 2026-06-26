import java.util.List;

/**
 * 1 つのスポット（おすすめ候補地）のデータを表すクラス。
 * 仕様書「スポット側に必要な条件」に対応する。
 *
 * 例:
 *   戸山公園 / カテゴリ:散歩 / 片道移動 5分 / 推奨滞在 30分 /
 *   最低予算 0円 / 雰囲気:[自然, 静か] / 屋外 / 説明:短時間で気分転換できる
 *
 * すべて「読み取り専用（final）」にして、作った後は変わらないようにしている。
 */
public class Spot {

    private final String name;            // 場所名
    private final String category;        // カテゴリ（カフェ／食事／…）
    private final int oneWayMinutes;      // 片道移動時間（分）
    private final int recommendedStay;    // 推奨滞在時間（分）
    private final int minBudget;          // 最低予算（円）
    private final List<String> atmospheres; // 雰囲気（複数可。例: [自然, 静か]）
    private final String indoorOutdoor;   // 屋内 / 屋外
    private final String description;      // 説明文（おすすめ理由として使う）

    public Spot(String name, String category, int oneWayMinutes, int recommendedStay,
                int minBudget, List<String> atmospheres, String indoorOutdoor,
                String description) {
        this.name = name;
        this.category = category;
        this.oneWayMinutes = oneWayMinutes;
        this.recommendedStay = recommendedStay;
        this.minBudget = minBudget;
        this.atmospheres = atmospheres;
        this.indoorOutdoor = indoorOutdoor;
        this.description = description;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public int getOneWayMinutes() {
        return oneWayMinutes;
    }

    public int getRecommendedStay() {
        return recommendedStay;
    }

    public int getMinBudget() {
        return minBudget;
    }

    public List<String> getAtmospheres() {
        return atmospheres;
    }

    public String getIndoorOutdoor() {
        return indoorOutdoor;
    }

    public String getDescription() {
        return description;
    }

    /** 雰囲気を「、」でつないだ表示用文字列（例: "自然、静か"）。 */
    public String atmosphereText() {
        return String.join("、", atmospheres);
    }
}
