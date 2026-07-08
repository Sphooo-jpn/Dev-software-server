import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * スポットごとの「みんなの声」を集める掲示板。
 *
 * 保持するもの:
 *   - 投票カウント: good=行ってよかった / empty=空いていた / crowded=混んでいた
 *   - コメント: {user, text} を投稿された順（古い順）に保持
 *
 * 複数ユーザーが同時に書き込んでも壊れないよう、公開メソッドはすべて
 * synchronized（1人ずつ順番に処理）にしている。
 *
 * saveFile を指定すると、書き込みのたびに JSON で保存し、
 * サーバを再起動しても内容が復元される（null ならメモリのみ＝テスト用）。
 */
public class SpotBoard {

    /** 投票の種別（この3つ以外は受け付けない）。 */
    public static final List<String> KINDS = List.of("good", "empty", "crowded");

    /** コメント本文の最大文字数。 */
    public static final int MAX_COMMENT_LENGTH = 200;

    /** user 省略時に使う表示名。 */
    public static final String ANONYMOUS = "匿名";

    private final Set<String> validIds;
    private final Path saveFile;

    /** spotId → (kind → 回数) */
    private final Map<String, Map<String, Integer>> feedback = new HashMap<>();
    /** spotId → コメント一覧（古い順）。各要素は {user, text}。 */
    private final Map<String, List<Map<String, String>>> comments = new HashMap<>();

    public SpotBoard(Set<String> validIds, Path saveFile) {
        this.validIds = validIds;
        this.saveFile = saveFile;
        load();
    }

    // ---------- 投票 ----------

    /** 投票を1件加算する。不明な spotId / kind は IllegalArgumentException。 */
    public synchronized void addFeedback(String spotId, String kind) {
        requireSpot(spotId);
        if (kind == null || !KINDS.contains(kind)) {
            throw new IllegalArgumentException("不明な投票種別です: " + kind
                    + "（good / empty / crowded のいずれか）");
        }
        feedback.computeIfAbsent(spotId, k -> new HashMap<>())
                .merge(kind, 1, Integer::sum);
        save();
    }

    /** 3種別すべてのカウントを {good, empty, crowded} の順で返す（未投票は0）。 */
    public synchronized Map<String, Integer> feedbackCounts(String spotId) {
        requireSpot(spotId);
        Map<String, Integer> src = feedback.getOrDefault(spotId, Map.of());
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String k : KINDS) {
            out.put(k, src.getOrDefault(k, 0));
        }
        return out;
    }

    // ---------- コメント ----------

    /**
     * コメントを追加する。text は必須・トリム後200文字以内。
     * user が空なら「匿名」。不正なら IllegalArgumentException。
     */
    public synchronized void addComment(String spotId, String user, String text) {
        requireSpot(spotId);
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("コメント本文が空です");
        }
        String t = text.trim();
        if (t.length() > MAX_COMMENT_LENGTH) {
            throw new IllegalArgumentException(
                    "コメントは" + MAX_COMMENT_LENGTH + "文字以内にしてください");
        }
        String u = (user == null || user.trim().isEmpty()) ? ANONYMOUS : user.trim();
        Map<String, String> c = new LinkedHashMap<>();
        c.put("user", u);
        c.put("text", t);
        comments.computeIfAbsent(spotId, k -> new ArrayList<>()).add(c);
        save();
    }

    /** コメント全件（古い順）のコピーを返す。 */
    public synchronized List<Map<String, String>> comments(String spotId) {
        requireSpot(spotId);
        return new ArrayList<>(comments.getOrDefault(spotId, List.of()));
    }

    /** 末尾（＝新しい方）n 件を、古い順のまま返す。 */
    public synchronized List<Map<String, String>> recentComments(String spotId, int n) {
        List<Map<String, String>> all = comments(spotId);
        int from = Math.max(0, all.size() - n);
        return new ArrayList<>(all.subList(from, all.size()));
    }

    public synchronized int commentCount(String spotId) {
        requireSpot(spotId);
        return comments.getOrDefault(spotId, List.of()).size();
    }

    // ---------- 内部処理 ----------

    private void requireSpot(String spotId) {
        if (spotId == null || !validIds.contains(spotId)) {
            throw new IllegalArgumentException("不明なスポットIDです: " + spotId);
        }
    }

    /** 現在の内容を JSON ファイルへ保存する（失敗しても運転は続ける）。 */
    private void save() {
        if (saveFile == null) {
            return;
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("feedback", feedback);
        root.put("comments", comments);
        try {
            Files.write(saveFile, JsonUtil.toJson(root).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.out.println("掲示板の保存に失敗しました（続行します）: " + e.getMessage());
        }
    }

    /** 保存ファイルがあれば読み込んで復元する。 */
    @SuppressWarnings("unchecked")
    private void load() {
        if (saveFile == null || !Files.exists(saveFile)) {
            return;
        }
        try {
            String json = new String(Files.readAllBytes(saveFile), StandardCharsets.UTF_8);
            Map<String, Object> root = JsonUtil.parseObject(json);

            Object fb = root.get("feedback");
            if (fb instanceof Map<?, ?> fbMap) {
                for (Map.Entry<?, ?> e : fbMap.entrySet()) {
                    String spotId = String.valueOf(e.getKey());
                    if (!(e.getValue() instanceof Map<?, ?> kinds)) {
                        continue;
                    }
                    Map<String, Integer> counts = new HashMap<>();
                    for (Map.Entry<?, ?> k : kinds.entrySet()) {
                        counts.put(String.valueOf(k.getKey()),
                                ((Number) k.getValue()).intValue());
                    }
                    feedback.put(spotId, counts);
                }
            }

            Object cm = root.get("comments");
            if (cm instanceof Map<?, ?> cmMap) {
                for (Map.Entry<?, ?> e : cmMap.entrySet()) {
                    String spotId = String.valueOf(e.getKey());
                    if (!(e.getValue() instanceof List<?> list)) {
                        continue;
                    }
                    List<Map<String, String>> cs = new ArrayList<>();
                    for (Object o : list) {
                        if (o instanceof Map<?, ?> m) {
                            Map<String, String> c = new LinkedHashMap<>();
                            c.put("user", String.valueOf(m.get("user")));
                            c.put("text", String.valueOf(m.get("text")));
                            cs.add(c);
                        }
                    }
                    comments.put(spotId, cs);
                }
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("掲示板の読み込みに失敗しました（空の状態で開始します）: "
                    + e.getMessage());
        }
    }
}
