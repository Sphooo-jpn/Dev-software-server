import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * スポットの「今の混雑状況」を共有する掲示板（リアルタイム情報）。
 *
 *   - report: ユーザーが「空いている(empty)/普通(normal)/混んでいる(crowded)」を報告する
 *   - status: 最新の報告と経過時間（分）を返す。60分より古い情報は失効して unknown
 *   - addWatcher: Observer パターン。報告が来るたび、そのスポットのウォッチャー全員に通知する
 *     （SpotServer はこの通知を使って、常時接続クライアントへプッシュ送信する）
 *
 * 「今」の情報なので永続化はしない（サーバ再起動でリセット）。
 * 複数スレッドから同時に呼ばれるため、公開メソッドは synchronized。
 */
public class CongestionBoard {

    /** 混雑報告の通知を受け取る人（Observer）。 */
    public interface Listener {
        void onUpdate(String spotId, String status, String user);
    }

    /** 受け付ける状態（この3つ以外は拒否）。 */
    public static final List<String> STATUSES = List.of("empty", "normal", "crowded");

    /** 報告がこの分数より古くなったら「情報なし」に戻す。 */
    public static final int STALE_MINUTES = 60;

    private final Set<String> validIds;
    private final LongSupplier clock; // 現在時刻（ミリ秒）を返す時計。テストでは偽物を注入する

    private static final class Report {
        final String status;
        final String user;
        final long atMillis;

        Report(String status, String user, long atMillis) {
            this.status = status;
            this.user = user;
            this.atMillis = atMillis;
        }
    }

    private final Map<String, Report> latest = new HashMap<>();
    private final Map<String, List<Listener>> watchers = new HashMap<>();

    public CongestionBoard(Set<String> validIds, LongSupplier clock) {
        this.validIds = validIds;
        this.clock = clock;
    }

    /** 混雑状況を報告し、そのスポットのウォッチャー全員に通知する。 */
    public synchronized void report(String spotId, String status, String user) {
        requireSpot(spotId);
        if (status == null || !STATUSES.contains(status)) {
            throw new IllegalArgumentException("不明な混雑状態です: " + status
                    + "（empty / normal / crowded のいずれか）");
        }
        latest.put(spotId, new Report(status, user == null ? "匿名" : user, clock.getAsLong()));
        for (Listener l : new ArrayList<>(watchers.getOrDefault(spotId, List.of()))) {
            l.onUpdate(spotId, status, user == null ? "匿名" : user);
        }
    }

    /**
     * 最新の混雑状況を返す。
     * 報告あり: {"status":"crowded","minutesAgo":10,"user":"…"}
     * 報告なし・失効: {"status":"unknown"}
     */
    public synchronized Map<String, Object> status(String spotId) {
        requireSpot(spotId);
        Map<String, Object> out = new LinkedHashMap<>();
        Report r = latest.get(spotId);
        if (r == null) {
            out.put("status", "unknown");
            return out;
        }
        long minutesAgo = (clock.getAsLong() - r.atMillis) / 60_000L;
        if (minutesAgo > STALE_MINUTES) {
            out.put("status", "unknown"); // 古すぎる情報は当てにならないので出さない
            return out;
        }
        out.put("status", r.status);
        out.put("minutesAgo", minutesAgo);
        out.put("user", r.user);
        return out;
    }

    /** ウォッチャー（Observer）を登録する。 */
    public synchronized void addWatcher(String spotId, Listener l) {
        requireSpot(spotId);
        watchers.computeIfAbsent(spotId, k -> new ArrayList<>()).add(l);
    }

    /** ウォッチャーを解除する。 */
    public synchronized void removeWatcher(String spotId, Listener l) {
        List<Listener> list = watchers.get(spotId);
        if (list != null) {
            list.remove(l);
        }
    }

    private void requireSpot(String spotId) {
        if (spotId == null || !validIds.contains(spotId)) {
            throw new IllegalArgumentException("不明なスポットIDです: " + spotId);
        }
    }
}
