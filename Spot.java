import java.util.List;

/**
 * 1 つのスポット（おすすめ候補地）のデータを表すクラス。
 * 仕様書「スポット側に必要な条件」に対応する。
 *
 * 例:
 *   spot_001 / Tully's Coffee 大久保 / カテゴリ:カフェ / 片道移動 5分 /
 *   推奨滞在 40分 / 最低予算 500円 / 雰囲気:[静か] / 利用形態:[一人] /
 *   緯度経度:(35.706042, 139.7085567) / 説明:キャンパスから徒歩5分。静かで一人作業に最適
 *
 * すべて「読み取り専用（final）」にして、作った後は変わらないようにしている。
 *
 * companion（利用形態）と lat/lng（緯度経度）は元データ（マスタJSON）を保持するために
 * 持つが、採点（Recommender）では用いない（仕様書の配点規則に無いため）。
 * 屋内/屋外は元データに無く、かつ Client から place（室内/屋外）が送られてこないため
 * スポット側には保持しない（採点では「指定なし＝3点」として扱う。Recommender 参照）。
 */
public class Spot {

    private final String id;              // スポット一意ID（例: spot_001）
    private final String name;            // 場所名
    private final String category;        // カテゴリ（カフェ／食事／…）
    private final int oneWayMinutes;      // 片道移動時間（分）
    private final int recommendedStay;    // 推奨滞在時間（分）
    private final int minBudget;          // 最低予算（円）
    private final List<String> atmospheres; // 雰囲気（例: [静か] / [にぎやか]）
    private final List<String> companion; // 利用形態（例: [一人, 友達と]）… 採点には未使用
    private final double lat;              // 緯度 … 採点には未使用
    private final double lng;              // 経度 … 採点には未使用
    private final String description;      // 説明文（おすすめ理由として使う）

    public Spot(String id, String name, String category, int oneWayMinutes,
                int recommendedStay, int minBudget, List<String> atmospheres,
                List<String> companion, double lat, double lng, String description) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.oneWayMinutes = oneWayMinutes;
        this.recommendedStay = recommendedStay;
        this.minBudget = minBudget;
        this.atmospheres = atmospheres;
        this.companion = companion;
        this.lat = lat;
        this.lng = lng;
        this.description = description;
    }

    public String getId() {
        return id;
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

    /** 利用形態（一人/友達と）。データとして保持するのみで採点には使わない。 */
    public List<String> getCompanion() {
        return companion;
    }

    public double getLat() {
        return lat;
    }

    public double getLng() {
        return lng;
    }

    public String getDescription() {
        return description;
    }

    /** 雰囲気を「、」でつないだ表示用文字列（例: "静か"）。 */
    public String atmosphereText() {
        return String.join("、", atmospheres);
    }
}
