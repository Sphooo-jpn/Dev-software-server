import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * 「今から行く」宣言の共有（v3 でユースケースに合わせて再設計した機能）。
 *
 * v2 の「席予約ロック」との違い：
 *   - 誰も拒否しない（席は店のもの。アプリが確保できるかのような嘘をつかない）
 *   - 代わりに「そのスポットへ向かっている人数」を全員に共有する
 *     → 「これから混みそうか」の先行指標として検索結果・掲示板に出す
 *
 * ルール：
 *   - 宣言は30分で自動失効（「向かっている」状態は長続きしない）
 *   - 1人が同時に向かえるのは1スポットだけ（別の店に宣言し直すと前の宣言は外れる）
 *   - 本人はいつでも取消できる
 *
 * 「今」の情報なので永続化しない。
 * 複数スレッドから同時に呼ばれるため synchronized で排他する
 * （同時に宣言が来ても人数が正しく数えられる）。
 */
public class GoingBoard {

    /** 宣言の有効時間（分）。 */
    public static final int GOING_MINUTES = 30;

    private final Set<String> validIds;
    private final LongSupplier clock;

    private static final class Going {
        final String spotId;
        final long expiresAt;

        Going(String spotId, long expiresAt) {
            this.spotId = spotId;
            this.expiresAt = expiresAt;
        }
    }

    /** user → 宣言（挿入順を保持 ＝ 宣言した順に表示できる）。 */
    private final Map<String, Going> declarations = new LinkedHashMap<>();

    public GoingBoard(Set<String> validIds, LongSupplier clock) {
        this.validIds = validIds;
        this.clock = clock;
    }

    /**
     * 「今からこの店に行く」を宣言する。
     * 既に別の店へ宣言していた場合は、そちらを外してこちらに付け替える。
     */
    public synchronized void declare(String spotId, String user) {
        requireSpot(spotId);
        if (user == null || user.trim().isEmpty()) {
            throw new IllegalArgumentException("名前（user）が必要です");
        }
        sweepExpired();
        String u = user.trim();
        declarations.remove(u); // 前の宣言（別の店を含む）を外して付け替え
        declarations.put(u, new Going(spotId, clock.getAsLong() + GOING_MINUTES * 60_000L));
    }

    /** 宣言を取り消す。 */
    public synchronized void cancel(String user) {
        if (user != null) {
            declarations.remove(user.trim());
        }
    }

    /**
     * そのスポットへ向かっている人を返す。
     * {"count":2,"users":["花子","次郎"]}（宣言した順）
     */
    public synchronized Map<String, Object> info(String spotId) {
        requireSpot(spotId);
        sweepExpired();
        List<String> users = new ArrayList<>();
        for (Map.Entry<String, Going> e : declarations.entrySet()) {
            if (e.getValue().spotId.equals(spotId)) {
                users.add(e.getKey());
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", users.size());
        out.put("users", users);
        return out;
    }

    /** 期限切れの宣言を掃除する。 */
    private void sweepExpired() {
        long now = clock.getAsLong();
        Iterator<Map.Entry<String, Going>> it = declarations.entrySet().iterator();
        while (it.hasNext()) {
            if (now >= it.next().getValue().expiresAt) {
                it.remove();
            }
        }
    }

    private void requireSpot(String spotId) {
        if (spotId == null || !validIds.contains(spotId)) {
            throw new IllegalArgumentException("不明なスポットIDです: " + spotId);
        }
    }
}
