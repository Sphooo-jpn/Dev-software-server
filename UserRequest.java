import java.util.Map;

/**
 * ユーザーがフロントエンドから送ってきた検索条件を、
 * 使いやすい形に取り出して持っておくクラス。
 *
 * 受信 JSON（1 行）の例:
 *   {"freeTime":90,"category":"カフェ","budget":2000,
 *    "atmosphere":"こだわらない","companion":"一人"}
 *
 * 仕様書では「希望滞在時間」「室内/屋外」も条件に入っているが、
 * 現在のフロントエンドはまだ送っていない。
 * そこで、これらは「あれば使う・無ければ既定値」という任意項目として扱う:
 *   - stayTime（希望滞在時間）が無い   → null（各スポットの推奨滞在時間で代用する）
 *   - place（室内/屋外）が無い          → null（「指定なし」として扱う）
 */
public class UserRequest {

    private final int freeTime;        // 空き時間（分）… 必須
    private final String category;     // 目的・カテゴリ … 必須
    private final int budget;          // 予算（円）    … 必須
    private final String atmosphere;   // 雰囲気        … 必須（こだわらない の場合もある）
    private final Integer stayTime;    // 希望滞在時間（分）… 任意（無ければ null）
    private final String place;        // 室内/屋外     … 任意（無ければ null）

    public UserRequest(int freeTime, String category, int budget, String atmosphere,
                       Integer stayTime, String place) {
        this.freeTime = freeTime;
        this.category = category;
        this.budget = budget;
        this.atmosphere = atmosphere;
        this.stayTime = stayTime;
        this.place = place;
    }

    /**
     * 受信した JSON 文字列（1 行）から UserRequest を作る。
     * 必須項目が欠けていたら例外になる（サーバ側で捕まえてエラー応答にする）。
     */
    public static UserRequest fromJson(String json) {
        Map<String, Object> m = JsonUtil.parseObject(json);

        int freeTime = JsonUtil.getInt(m, "freeTime");
        String category = JsonUtil.getString(m, "category");
        int budget = JsonUtil.getInt(m, "budget");
        String atmosphere = JsonUtil.getString(m, "atmosphere");

        // 任意項目: キーがある時だけ読む
        Integer stayTime = m.containsKey("stayTime") ? JsonUtil.getInt(m, "stayTime") : null;
        String place = JsonUtil.getString(m, "place"); // 無ければ null

        return new UserRequest(freeTime, category, budget, atmosphere, stayTime, place);
    }

    public int getFreeTime() {
        return freeTime;
    }

    public String getCategory() {
        return category;
    }

    public int getBudget() {
        return budget;
    }

    public String getAtmosphere() {
        return atmosphere;
    }

    /** 希望滞在時間。指定が無ければ null。 */
    public Integer getStayTime() {
        return stayTime;
    }

    /** 室内/屋外。指定が無ければ null。 */
    public String getPlace() {
        return place;
    }

    /** 雰囲気を「こだわらない（＝指定なし）」と見なすか。 */
    public boolean atmosphereIsAny() {
        return atmosphere == null || atmosphere.isBlank() || "こだわらない".equals(atmosphere);
    }
}
