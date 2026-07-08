import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * デモ用GUIクライアント（v5：洗練UI）。
 *
 * v4 と同じ CRM 型（マスター・ディテール型）＝「場所を検索 → 結果リストから選ぶ →
 * その場所の全属性が1枚のレコードとして表示される」構成のまま、見た目を全面的に
 * 洗練した版。テーマ（配色・フォント・部品）は {@link Ui} に集約している。
 *
 * 画面構成:
 *   最上部: ブランドヘッダー（アプリ名＋接続先＋あなたの名前）
 *   上:     検索バー（条件＋検索ボタン）
 *   左:     検索結果リスト（ランクバッジ＋店名＋点数・カテゴリの2行表示）
 *   右:     場所レコード（基本情報／今の状況／みんなの声を色付きで整形）＋操作ボタン
 *   下:     通知・操作ログ（タイムスタンプ付き。ウォッチのプッシュ通知が流れる）
 *
 * サーバ・通信プロトコルは v3 から一切変更していない（このクラスはUIのみ）。
 * ボタンが呼ぶ処理は public メソッドに分離してあり、GuiSmokeTest が検証する。
 *
 * 実行例: java DemoGui [host] [port]   （省略時 127.0.0.1 8080）
 */
public class DemoGui {

    private static final String[] CATEGORIES = {
            "カフェ", "食事", "散歩", "買い物", "娯楽（カラオケ・ゲーム等）", "勉強・作業"};
    private static final String[] ATMOSPHERES = {"静か", "にぎやか", "こだわらない"};

    private final String host;
    private final int port;
    private final JFrame frame;

    // ---------- 検索バー ----------
    private final JSpinner freeTimeSpin = new JSpinner(new SpinnerNumberModel(90, 10, 600, 10));
    private final JComboBox<String> categoryBox = new JComboBox<>(CATEGORIES);
    private final JSpinner budgetSpin = new JSpinner(new SpinnerNumberModel(1000, 0, 10000, 100));
    private final JComboBox<String> atmosphereBox = new JComboBox<>(ATMOSPHERES);
    private final JComboBox<String> companionBox = new JComboBox<>(new String[]{"一人", "友達と"});
    private final JTextField userName = new JTextField("", 8);

    // ---------- 結果リスト（マスター） ----------
    private final DefaultListModel<SpotItem> listModel = new DefaultListModel<>();
    private final JList<SpotItem> resultList = new JList<>(listModel);
    private volatile boolean suppressListEvents = false;

    // ---------- 場所レコード（ディテール） ----------
    private final JLabel titleLabel = new JLabel("場所レコード");
    private final JEditorPane recordPane = makeRecordPane();
    private final JTextField commentField = new JTextField("", 18);
    private final JButton watchToggle = Ui.button("ウォッチ開始", Ui.INFO);
    /** テスト・読み上げ用のプレーンテキスト版レコード（画面はHTMLで表示）。 */
    private volatile String plainDetail = "";

    // ---------- 通知・操作ログ ----------
    private final JTextArea logArea = makeLogArea();

    // ---------- 状態 ----------
    /** 表示中レコードの spotId。 */
    private volatile String currentSpotId;
    /** 検索結果の静的属性（score・予算など。spotInfo には無いので検索時に控えておく）。 */
    private final Map<String, Map<String, Object>> baseInfo = new HashMap<>();
    private volatile Socket watchSocket;

    public static void main(String[] args) {
        String h = args.length >= 1 ? args[0] : "127.0.0.1";
        int p = args.length >= 2 ? Integer.parseInt(args[1]) : 8080;
        // 引数なし＝ダブルクリック起動（配布版）。接続先をダイアログで聞く。
        // スクリプトやテストから引数付きで起動した場合はダイアログを出さない。
        if (args.length == 0) {
            String input = (String) javax.swing.JOptionPane.showInputDialog(null,
                    "サーバのアドレスを入力してください\n"
                            + "（例: 192.168.10.5 ／ ポートも変えるなら 192.168.10.5:8080）\n"
                            + "同じPCでサーバが動いているならこのままOK",
                    "西早稲田おすすめスポット検索 — サーバへ接続",
                    javax.swing.JOptionPane.QUESTION_MESSAGE, null, null, "127.0.0.1:8080");
            if (input == null) {
                return; // キャンセル＝起動しない
            }
            input = input.trim();
            if (!input.isEmpty()) {
                int colon = input.lastIndexOf(':');
                if (colon > 0) {
                    h = input.substring(0, colon).trim();
                    try {
                        p = Integer.parseInt(input.substring(colon + 1).trim());
                    } catch (NumberFormatException e) {
                        p = 8080;
                    }
                } else {
                    h = input;
                }
            }
        }
        final String host = h;
        final int port = p;
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // 標準のままでよい
        }
        SwingUtilities.invokeLater(() -> new DemoGui(host, port).show());
    }

    public DemoGui(String host, int port) {
        this.host = host;
        this.port = port;
        frame = new JFrame("西早稲田おすすめスポット検索 — サーバ " + host + ":" + port);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.getContentPane().setBackground(Ui.BG);

        // ===== 最上部: ブランドヘッダー（1行の極狭バンド） =====
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Ui.ACCENT);
        header.setBorder(BorderFactory.createEmptyBorder(3, 14, 3, 14));
        JLabel appTitle = new JLabel("西早稲田おすすめスポット検索");
        appTitle.setFont(new java.awt.Font(Ui.DISPLAY_FONT, java.awt.Font.BOLD, 16));
        appTitle.setForeground(Color.WHITE);
        appTitle.setToolTipText("空きコマの過ごし方を、みんなの「今」と一緒に探す");
        header.add(appTitle, BorderLayout.WEST);

        JPanel me = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        me.setOpaque(false);
        JLabel server = new JLabel("接続先 " + host + ":" + port);
        server.setFont(Ui.SMALL);
        server.setForeground(new Color(0xE8CBD1));
        me.add(server);
        JLabel nameLabel = new JLabel("あなたの名前:");
        nameLabel.setFont(Ui.SMALL_BOLD);
        nameLabel.setForeground(Color.WHITE);
        me.add(nameLabel);
        userName.setFont(Ui.BODY);
        userName.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xC77A89), 1),
                BorderFactory.createEmptyBorder(3, 8, 3, 8)));
        userName.setToolTipText("コメント・混雑報告・「今から行く」に共通で使う名前です（空欄は匿名）");
        me.add(userName);
        header.add(me, BorderLayout.EAST);

        // ===== 上: 検索バー（コンパクトなカード） =====
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 1));
        bar.add(Ui.caption("空き時間(分)"));
        bar.add(styled(freeTimeSpin));
        bar.add(Ui.caption("カテゴリ"));
        bar.add(styled(categoryBox));
        bar.add(Ui.caption("予算(円)"));
        bar.add(styled(budgetSpin));
        bar.add(Ui.caption("雰囲気"));
        bar.add(styled(atmosphereBox));
        bar.add(Ui.caption("利用形態"));
        bar.add(styled(companionBox));
        JButton searchBtn = Ui.button("この条件で検索", Ui.ACCENT);
        searchBtn.addActionListener(e -> inBackground(() ->
                doSearch((Integer) freeTimeSpin.getValue(), (String) categoryBox.getSelectedItem(),
                        (Integer) budgetSpin.getValue(), (String) atmosphereBox.getSelectedItem(),
                        (String) companionBox.getSelectedItem())));
        bar.add(searchBtn);
        JPanel searchCard = new JPanel(new BorderLayout());
        searchCard.add(bar, BorderLayout.CENTER);
        searchCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER, 1),
                BorderFactory.createEmptyBorder(1, 6, 1, 6)));
        Ui.tint(searchCard, Ui.CARD);

        JPanel north = new JPanel();
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        north.setBackground(Ui.BG);
        north.add(header);
        north.add(pad(searchCard, 4, 10, 2, 10));

        // ===== 左: 結果リスト =====
        resultList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultList.setCellRenderer(new SpotCellRenderer());
        resultList.setBackground(Ui.CARD);
        resultList.addListSelectionListener(e -> {
            if (suppressListEvents || e.getValueIsAdjusting()) {
                return;
            }
            SpotItem it = resultList.getSelectedValue();
            if (it != null) {
                inBackground(() -> openRecord(it.id));
            }
        });
        JScrollPane listScroll = new JScrollPane(resultList);
        listScroll.setBorder(Ui.titledCard("検索結果（クリックで詳細を表示）"));
        listScroll.setBackground(Ui.CARD);
        listScroll.getViewport().setBackground(Ui.CARD);

        // ===== 右: 場所レコード =====
        // 店名は明朝＋臙脂の罫線＝喫茶店のメニュー札の趣（このUIのシグネチャ）
        titleLabel.setFont(Ui.DISPLAY_SMALL);
        titleLabel.setForeground(Ui.TEXT);
        titleLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(10, 14, 0, 14),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 2, 0, Ui.ACCENT),
                        BorderFactory.createEmptyBorder(0, 0, 6, 0))));
        JScrollPane recordScroll = new JScrollPane(recordPane);
        recordScroll.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        recordScroll.getViewport().setBackground(Ui.CARD);
        showWelcome();

        JPanel detail = new JPanel(new BorderLayout());
        detail.setBackground(Ui.CARD);
        detail.setBorder(BorderFactory.createLineBorder(Ui.BORDER, 1));
        detail.add(titleLabel, BorderLayout.NORTH);
        detail.add(recordScroll, BorderLayout.CENTER);
        detail.add(buildActions(), BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listScroll, detail);
        split.setDividerLocation(420);
        split.setDividerSize(6);
        split.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        split.setBackground(Ui.BG);

        // ===== 下: 通知・操作ログ =====
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(Ui.titledCard("通知・操作ログ（ウォッチのプッシュ通知もここに流れます）"));
        logScroll.getViewport().setBackground(Ui.CARD);
        JPanel south = new JPanel(new BorderLayout());
        south.setBackground(Ui.BG);
        south.setBorder(BorderFactory.createEmptyBorder(0, 10, 8, 10));
        south.add(logScroll, BorderLayout.CENTER);

        frame.setLayout(new BorderLayout());
        frame.add(north, BorderLayout.NORTH);
        frame.add(split, BorderLayout.CENTER);
        frame.add(south, BorderLayout.SOUTH);
        // 画面より大きくならないようにする（小さいディスプレイでも全体が見える）
        Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        frame.setSize(Math.min(1180, screen.width - 40), Math.min(780, screen.height - 60));
        frame.setMinimumSize(new Dimension(
                Math.min(960, screen.width - 40), Math.min(640, screen.height - 60)));
        frame.setLocationByPlatform(true);
    }

    /** レコード下の操作ボタン群（セクションごとに整理）。 */
    private JPanel buildActions() {
        JPanel actions = new JPanel();
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        actions.setBackground(Ui.CARD);
        actions.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(4, 8, 8, 8)));

        // --- 今の状況を共有する ---
        JPanel nowRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 1));
        nowRow.setOpaque(false);
        nowRow.setAlignmentX(0f);
        nowRow.add(Ui.caption("混雑を報告:"));
        addAction(nowRow, Ui.button("空いている", Ui.GOOD), () -> doCongestion("empty"));
        addAction(nowRow, Ui.button("普通", Ui.NEUTRAL), () -> doCongestion("normal"));
        addAction(nowRow, Ui.button("混んでいる", Ui.BAD), () -> doCongestion("crowded"));
        nowRow.add(Ui.caption("　見守る:"));
        watchToggle.addActionListener(e -> {
            if (isWatching()) {
                stopWatch();
            } else {
                inBackground(this::startWatch);
            }
        });
        nowRow.add(watchToggle);
        nowRow.add(Ui.caption("　行き先:"));
        addAction(nowRow, Ui.button("今から行く！", Ui.ACCENT), this::doGoing);
        addAction(nowRow, Ui.ghostButton("行くのをやめる"), this::doGoingCancel);
        actions.add(sectionLabel("今の状況を共有する"));
        actions.add(nowRow);

        // --- みんなの声に参加する ---
        JPanel voiceRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 1));
        voiceRow.setOpaque(false);
        voiceRow.setAlignmentX(0f);
        voiceRow.add(Ui.caption("感想を投票:"));
        addAction(voiceRow, Ui.button("行ってよかった", Ui.GOOD), () -> doVote("good"));
        addAction(voiceRow, Ui.button("空いていた", Ui.INFO), () -> doVote("empty"));
        addAction(voiceRow, Ui.button("混んでいた", Ui.BAD), () -> doVote("crowded"));
        voiceRow.add(Ui.caption("　コメント:"));
        commentField.setFont(Ui.BODY);
        commentField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER, 1),
                BorderFactory.createEmptyBorder(3, 8, 3, 8)));
        voiceRow.add(commentField);
        JButton postBtn = Ui.button("投稿", Ui.ACCENT);
        Runnable postComment = () -> inBackground(() -> {
            doComment(commentField.getText());
            SwingUtilities.invokeLater(() -> commentField.setText(""));
        });
        postBtn.addActionListener(e -> postComment.run());
        commentField.addActionListener(e -> postComment.run());
        voiceRow.add(postBtn);
        JButton refreshBtn = Ui.ghostButton("最新の情報に更新");
        refreshBtn.addActionListener(e -> inBackground(this::refreshDetail));
        voiceRow.add(refreshBtn);
        actions.add(sectionLabel("みんなの声に参加する"));
        actions.add(voiceRow);

        return actions;
    }

    private void addAction(JPanel row, JButton b, NetworkAction action) {
        b.addActionListener(e -> inBackground(action));
        row.add(b);
    }

    private JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Ui.SMALL_BOLD);
        l.setForeground(Ui.ACCENT);
        l.setBorder(BorderFactory.createEmptyBorder(4, 4, 0, 0));
        l.setAlignmentX(0f); // BoxLayout内で行と左端をそろえる
        return l;
    }

    public void show() {
        frame.setVisible(true);
    }

    // ================= 検索（マスター側） =================

    /** 検索して結果リストを入れ替え、1位の場所レコードを開く。 */
    public List<Map<String, Object>> doSearch(int freeTime, String category, int budget,
            String atmosphere, String companion) throws Exception {
        Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                "freeTime", freeTime, "category", category, "budget", budget,
                "atmosphere", atmosphere, "companion", companion)));
        List<Map<String, Object>> results = new ArrayList<>();
        for (Object o : (List<?>) res.get("results")) {
            results.add(obj(o));
        }
        baseInfo.clear();
        for (Map<String, Object> r : results) {
            baseInfo.put(String.valueOf(r.get("spotId")), r);
        }
        onEdt(() -> {
            suppressListEvents = true;
            listModel.clear();
            for (Map<String, Object> r : results) {
                listModel.addElement(new SpotItem(
                        String.valueOf(r.get("spotId")),
                        String.valueOf(r.get("rank")),
                        String.valueOf(r.get("name")),
                        String.valueOf(r.get("score")),
                        String.valueOf(r.get("category"))));
            }
            if (!listModel.isEmpty()) {
                resultList.setSelectedIndex(0);
            }
            suppressListEvents = false;
        });
        log(results.isEmpty() ? "条件に合う場所がありませんでした。"
                : "検索しました（" + results.size() + "件）。");
        if (!results.isEmpty()) {
            openRecord(String.valueOf(results.get(0).get("spotId")));
        } else {
            currentSpotId = null;
            onEdt(() -> {
                titleLabel.setText("（条件に合う場所がありませんでした）");
                plainDetail = "";
                recordPane.setText(htmlBody("<p style=\"color:#8A8378\">"
                        + "条件を変えて、もう一度検索してみてください。</p>"));
            });
        }
        return results;
    }

    /** リストの index 番目の場所レコードを開く（テスト用にも使う）。 */
    public void selectResult(int index) throws Exception {
        final String[] id = new String[1];
        onEdt(() -> {
            suppressListEvents = true;
            resultList.setSelectedIndex(index);
            suppressListEvents = false;
            id[0] = listModel.get(index).id;
        });
        openRecord(id[0]);
    }

    // ================= 場所レコード（ディテール側） =================

    /** 指定した場所のレコードを最新情報で開く。 */
    public Map<String, Object> openRecord(String spotId) throws Exception {
        currentSpotId = spotId;
        return refreshDetail();
    }

    /** 表示中レコードをサーバから取り直して描き直す。 */
    public Map<String, Object> refreshDetail() throws Exception {
        String spotId = requireSpot();
        Map<String, Object> info = send(JsonUtil.toJson(Map.of("type", "spotInfo", "spotId", spotId)));
        if (!Boolean.TRUE.equals(info.get("ok"))) {
            log("レコードを取得できませんでした: " + info.get("error"));
            return info;
        }
        // 古いバージョンのサーバ（going 等を返さない）に繋がっていないかを確認する。
        // 落ちずに「何が起きているか」をユーザーに伝える。
        Map<String, Object> congestion = asMap(info.get("congestion"));
        Map<String, Object> going = asMap(info.get("going"));
        Map<String, Object> feedback = asMap(info.get("feedback"));
        if (congestion == null || going == null || feedback == null) {
            log("接続先のサーバが古いバージョンです（応答に不足があります）。"
                    + "古いサーバのウィンドウを閉じて、demo_gui.ps1 を実行し直してください。");
        }

        Map<String, Object> base = baseInfo.get(spotId);
        StringBuilder plain = new StringBuilder();
        StringBuilder html = new StringBuilder();

        // --- 基本情報 ---
        plain.append("── 基本情報 ─────────────────────────\n");
        html.append(sectionHtml("基本情報"));
        if (base != null) {
            plain.append("カテゴリ: ").append(base.get("category"))
                    .append("　　おすすめ度: ").append(base.get("score"))
                    .append("点（検索").append(base.get("rank")).append("位）\n");
            plain.append("必要時間: ").append(base.get("requiredTime"))
                    .append("分（往復移動＋滞在）　　予算目安: ").append(base.get("budget"))
                    .append("円　　雰囲気: ").append(base.get("atmosphere")).append("\n");
            plain.append("おすすめ理由: ").append(base.get("reason")).append("\n");
            html.append("<table cellspacing=\"0\" cellpadding=\"3\">")
                    .append(kv("カテゴリ", esc(base.get("category"))))
                    .append(kv("おすすめ度", "<b>" + esc(base.get("score")) + "点</b>（検索"
                            + esc(base.get("rank")) + "位）"))
                    .append(kv("必要時間", esc(base.get("requiredTime")) + "分（往復移動＋滞在）"))
                    .append(kv("予算目安", esc(base.get("budget")) + "円"))
                    .append(kv("雰囲気", esc(base.get("atmosphere"))))
                    .append(kv("おすすめ理由", esc(base.get("reason"))))
                    .append("</table>");
        } else {
            plain.append("（検索し直すと基本情報が表示されます）\n");
            html.append("<p style=\"color:#8A8378\">（検索し直すと基本情報が表示されます）</p>");
        }

        // --- 今の状況 ---
        plain.append("\n── 今の状況 ─────────────────────────\n");
        html.append(sectionHtml("今の状況"));
        String congPlain = congestion == null ? "今の混雑: （取得できません）"
                : congestionText(congestion);
        plain.append(congPlain).append("\n");
        String goPlain = going == null ? "今から行く: （取得できません）" : goingText(going);
        plain.append(goPlain).append("\n");
        html.append("<table cellspacing=\"0\" cellpadding=\"3\">")
                .append(kv("今の混雑", congestion == null ? "（取得できません）"
                        : congestionHtml(congestion)))
                .append(kv("今から行く", going == null ? "（取得できません）"
                        : esc(goPlain.replace("今から行く: ", ""))))
                .append("</table>");

        // --- みんなの声 ---
        plain.append("\n── みんなの声 ────────────────────────\n");
        html.append(sectionHtml("みんなの声"));
        String fbPlain = feedback == null ? "（取得できません）" : feedbackText(feedback);
        plain.append("投票: ").append(fbPlain).append("\n");
        html.append("<table cellspacing=\"0\" cellpadding=\"3\">")
                .append(kv("投票", feedback == null ? "（取得できません）" : feedbackHtml(feedback)))
                .append("</table>");
        List<?> comments = info.get("comments") instanceof List<?> list ? list : List.of();
        if (comments.isEmpty()) {
            plain.append("コメントはまだありません。\n");
            html.append("<p style=\"color:#8A8378\">コメントはまだありません。"
                    + "最初の1件を投稿してみましょう。</p>");
        } else {
            plain.append("コメント（").append(comments.size()).append("件）:\n");
            html.append("<p style=\"color:#8A8378\">コメント（最新")
                    .append(comments.size()).append("件）</p><table cellspacing=\"0\" cellpadding=\"3\">");
            for (Object o : comments) {
                Map<String, Object> c = obj(o);
                plain.append("  [").append(c.get("user")).append("] ")
                        .append(c.get("text")).append("\n");
                html.append("<tr><td style=\"color:#9E1B32\"><b>")
                        .append(esc(c.get("user"))).append("</b></td><td>")
                        .append(esc(c.get("text"))).append("</td></tr>");
            }
            html.append("</table>");
        }

        String title = String.valueOf(info.get("name"));
        onEdt(() -> {
            titleLabel.setText(title);
            plainDetail = plain.toString();
            recordPane.setText(htmlBody(html.toString()));
            recordPane.setCaretPosition(0);
        });
        return info;
    }

    // ================= レコード上の操作（操作後は自動でレコード再取得） =================

    /** 投票（kind: good / empty / crowded）。 */
    public Map<String, Object> doVote(String kind) throws Exception {
        String spotId = requireSpot();
        Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                "type", "feedback", "spotId", spotId, "kind", kind)));
        log(Boolean.TRUE.equals(res.get("ok"))
                ? "投票しました → " + res.get("name")
                : "投票できませんでした: " + res.get("error"));
        refreshDetail();
        return res;
    }

    /** コメント投稿（名前は上の共通欄を使う）。 */
    public Map<String, Object> doComment(String text) throws Exception {
        String spotId = requireSpot();
        Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                "type", "comment", "spotId", spotId, "user", userName.getText(), "text", text)));
        log(Boolean.TRUE.equals(res.get("ok"))
                ? "コメントを投稿しました（現在 " + res.get("commentCount") + " 件）"
                : "投稿できませんでした: " + res.get("error"));
        refreshDetail();
        return res;
    }

    /** 混雑報告（status: empty / normal / crowded）。 */
    public Map<String, Object> doCongestion(String status) throws Exception {
        String spotId = requireSpot();
        Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                "type", "congestion", "spotId", spotId, "status", status,
                "user", userName.getText())));
        log(Boolean.TRUE.equals(res.get("ok"))
                ? "混雑を報告しました → " + res.get("name")
                : "報告できませんでした: " + res.get("error"));
        refreshDetail();
        return res;
    }

    /** 「今から行く」宣言（名前は上の共通欄を使う）。 */
    public Map<String, Object> doGoing() throws Exception {
        String spotId = requireSpot();
        Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                "type", "going", "spotId", spotId, "user", userName.getText())));
        log(Boolean.TRUE.equals(res.get("ok"))
                ? "「今から行く」を共有しました（30分で自動解除）"
                : "宣言できませんでした: " + res.get("error"));
        refreshDetail();
        return res;
    }

    /** 宣言の取消。 */
    public Map<String, Object> doGoingCancel() throws Exception {
        Map<String, Object> res = send(JsonUtil.toJson(Map.of(
                "type", "goingCancel", "user", userName.getText())));
        log("「今から行く」を取り消しました。");
        if (currentSpotId != null) {
            refreshDetail();
        }
        return res;
    }

    /** ウォッチ開始（常時接続。プッシュは通知ログに流れる）。 */
    public boolean startWatch() throws Exception {
        if (watchSocket != null) {
            log("すでにウォッチ中です（停止してから開始してください）");
            return false;
        }
        String spotId = requireSpot();
        Socket s = new Socket(host, port);
        PrintWriter out = new PrintWriter(
                new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
        BufferedReader in = new BufferedReader(
                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        out.println("{\"type\":\"watch\",\"spotId\":\"" + spotId + "\"}");
        Map<String, Object> first = JsonUtil.parseObject(in.readLine());
        if (!Boolean.TRUE.equals(first.get("ok"))) {
            s.close();
            log("ウォッチできませんでした: " + first.get("error"));
            return false;
        }
        watchSocket = s;
        SwingUtilities.invokeLater(() -> watchToggle.setText("ウォッチ停止"));
        log("「" + first.get("name") + "」をウォッチ開始（混雑の変化がここに通知されます）");
        Thread reader = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    Map<String, Object> p = JsonUtil.parseObject(line);
                    log("★通知: 「" + p.get("name") + "」が "
                            + jpStatus(String.valueOf(p.get("status")))
                            + " になりました（報告: " + p.get("user") + "さん）");
                    if (String.valueOf(p.get("spotId")).equals(currentSpotId)) {
                        try {
                            refreshDetail(); // 表示中レコードなら画面も追従
                        } catch (Exception ignore) {
                            // 更新失敗は通知のみ
                        }
                    }
                }
            } catch (Exception e) {
                // 切断で終了
            }
        });
        reader.setDaemon(true);
        reader.start();
        return true;
    }

    /** ウォッチ停止。 */
    public void stopWatch() {
        Socket s = watchSocket;
        watchSocket = null;
        if (s != null) {
            try {
                s.close();
            } catch (Exception e) {
                // 無視
            }
            SwingUtilities.invokeLater(() -> watchToggle.setText("ウォッチ開始"));
            log("ウォッチを停止しました。");
        }
    }

    /** ウォッチ中かどうか（トグルボタンの表示にも使う）。 */
    public boolean isWatching() {
        return watchSocket != null;
    }

    // ================= テスト用の読み出し =================

    public int resultCount() {
        return listModel.size();
    }

    public String selectedSpotId() {
        return currentSpotId;
    }

    /** レコード全文（タイトル＋本文のプレーンテキスト版）。 */
    public String detailText() {
        return titleLabel.getText() + "\n" + plainDetail;
    }

    public String logText() {
        return logArea.getText();
    }

    public void setUserName(String name) throws Exception {
        onEdt(() -> userName.setText(name));
    }

    // ================= 内部処理 =================

    private String requireSpot() {
        String id = currentSpotId;
        if (id == null) {
            throw new IllegalStateException("先に検索して場所を選んでください。");
        }
        return id;
    }

    /** 1行送って1行受け取る（1接続1往復）。 */
    private Map<String, Object> send(String line) throws Exception {
        try (Socket s = new Socket(host, port)) {
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.println(line);
            String res = in.readLine();
            if (res == null) {
                throw new RuntimeException("サーバから応答がありませんでした");
            }
            return JsonUtil.parseObject(res);
        } catch (ConnectException e) {
            throw new RuntimeException("サーバ（" + host + ":" + port + "）に接続できません。"
                    + "サーバのウィンドウを閉じていませんか？ demo_gui.ps1 を実行し直してください。");
        }
    }

    /** ボタン用：ネットワーク処理を裏スレッドで実行し、失敗はログに表示する。 */
    private void inBackground(NetworkAction action) {
        new Thread(() -> {
            try {
                action.run();
            } catch (Exception ex) {
                String msg = ex.getMessage();
                log("エラー: " + (msg == null ? ex.getClass().getSimpleName() : msg));
            }
        }).start();
    }

    @FunctionalInterface
    private interface NetworkAction {
        void run() throws Exception;
    }

    private void onEdt(Runnable r) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            r.run();
        } else {
            SwingUtilities.invokeAndWait(r);
        }
    }

    /** タイムスタンプ付きで通知ログに1行追記する。 */
    private void log(String line) {
        String stamp = new SimpleDateFormat("HH:mm:ss").format(new Date());
        SwingUtilities.invokeLater(() -> {
            logArea.append("[" + stamp + "] " + line + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    // ---------- 画面部品・表示の補助 ----------

    private static JTextArea makeLogArea() {
        JTextArea a = new JTextArea();
        a.setEditable(false);
        a.setLineWrap(true);
        a.setFont(Ui.SMALL);
        a.setForeground(Ui.TEXT);
        a.setBackground(Ui.CARD);
        a.setRows(4);
        a.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        return a;
    }

    private static JEditorPane makeRecordPane() {
        JEditorPane p = new JEditorPane();
        p.setContentType("text/html");
        p.setEditable(false);
        p.setBackground(Ui.CARD);
        p.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        p.setFont(Ui.BODY);
        return p;
    }

    private static <T extends javax.swing.JComponent> T styled(T c) {
        c.setFont(Ui.BODY);
        return c;
    }

    private static JPanel pad(JPanel inner, int top, int left, int bottom, int right) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Ui.BG);
        p.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
        p.add(inner, BorderLayout.CENTER);
        return p;
    }

    private void showWelcome() {
        titleLabel.setText("場所レコード");
        recordPane.setText(htmlBody("<p style=\"color:#8A8378\">"
                + "上の検索バーで条件を選んで「この条件で検索」を押すと、<br>"
                + "おすすめの場所が左のリストに並び、ここに詳細（レコード）が表示されます。</p>"));
    }

    // ---------- HTML整形の補助 ----------

    private static String htmlBody(String inner) {
        return "<html><body style=\"font-family:'" + Ui.FONT_NAME
                + "'; font-size:13px; color:#211D1A; margin:6px 10px;\">" + inner + "</body></html>";
    }

    private static String sectionHtml(String title) {
        // 見出しは明朝＋臙脂（メニュー札の品書き風）
        return "<div style=\"font-family:'" + Ui.DISPLAY_FONT
                + "'; color:#9E1B32; font-size:14px; margin-top:12px;\"><b>― "
                + title + " ―</b></div>";
    }

    /** key-value 1行（テーブルの1行）。 */
    private static String kv(String key, String valueHtml) {
        return "<tr><td style=\"color:#8A8378\" width=\"90\">" + key + "</td><td>"
                + valueHtml + "</td></tr>";
    }

    /** HTMLに埋め込む値のエスケープ（ユーザー入力を安全に表示する）。 */
    private static String esc(Object o) {
        String s = String.valueOf(o);
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** 結果リストの1項目。 */
    private static final class SpotItem {
        final String id;
        final String rank;
        final String name;
        final String score;
        final String category;

        SpotItem(String id, String rank, String name, String score, String category) {
            this.id = id;
            this.rank = rank;
            this.name = name;
            this.score = score;
            this.category = category;
        }
    }

    /** 結果リストのカスタム描画（円形ランクメダリオン＋店名＋点数・カテゴリ）。 */
    private static final class SpotCellRenderer extends JPanel
            implements ListCellRenderer<SpotItem> {
        private final Ui.Medallion medallion = new Ui.Medallion();
        private final JLabel name = new JLabel();
        private final JLabel sub = new JLabel();

        SpotCellRenderer() {
            setLayout(new BorderLayout(10, 0));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER),
                    BorderFactory.createEmptyBorder(9, 12, 9, 12)));
            name.setFont(Ui.HEADING);
            sub.setFont(Ui.SMALL);
            JPanel text = new JPanel();
            text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
            text.setOpaque(false);
            text.add(name);
            text.add(sub);
            JPanel west = new JPanel(new java.awt.GridBagLayout());
            west.setOpaque(false);
            west.add(medallion);
            add(west, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends SpotItem> list,
                SpotItem it, int index, boolean isSelected, boolean cellHasFocus) {
            medallion.setRank(it.rank);
            name.setText(it.name);
            sub.setText(it.score + "点 ・ " + it.category);
            setBackground(isSelected ? Ui.SELECT_BG : Ui.CARD);
            name.setForeground(isSelected ? Ui.ACCENT : Ui.TEXT);
            sub.setForeground(Ui.MUTED);
            return this;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object o) {
        return (Map<String, Object>) o;
    }

    /** Map なら Map として返し、違う型・null なら null（古いサーバ応答への防御）。 */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        return (o instanceof Map) ? (Map<String, Object>) o : null;
    }

    private static String feedbackText(Map<String, Object> f) {
        return "行ってよかった" + f.get("good")
                + " / 空いていた" + f.get("empty")
                + " / 混んでいた" + f.get("crowded");
    }

    private static String feedbackHtml(Map<String, Object> f) {
        return "<span style=\"color:#2E7D4F\"><b>行ってよかった " + esc(f.get("good"))
                + "</b></span>　<span style=\"color:#2B5EA7\">空いていた " + esc(f.get("empty"))
                + "</span>　<span style=\"color:#C0452F\">混んでいた " + esc(f.get("crowded"))
                + "</span>";
    }

    private static String jpStatus(String s) {
        return switch (s) {
            case "empty" -> "空いている";
            case "normal" -> "普通";
            case "crowded" -> "混んでいる";
            default -> "情報なし";
        };
    }

    private static String congestionText(Map<String, Object> c) {
        String status = String.valueOf(c.get("status"));
        if ("unknown".equals(status)) {
            return "今の混雑: 情報なし";
        }
        return "今の混雑: " + jpStatus(status) + "（" + c.get("minutesAgo") + "分前の情報）";
    }

    private static String congestionHtml(Map<String, Object> c) {
        String status = String.valueOf(c.get("status"));
        if ("unknown".equals(status)) {
            return "<span style=\"color:#8A8378\">情報なし（最初の報告を待っています）</span>";
        }
        String color = switch (status) {
            case "empty" -> "#2E7D4F";
            case "crowded" -> "#C0452F";
            default -> "#5B6470";
        };
        return "<span style=\"color:" + color + "\"><b>" + jpStatus(status) + "</b></span>（"
                + esc(c.get("minutesAgo")) + "分前の情報）";
    }

    private static String goingText(Map<String, Object> g) {
        int count = ((Number) g.get("count")).intValue();
        if (count == 0) {
            return "今から行く: なし";
        }
        List<?> users = (List<?>) g.get("users");
        StringBuilder names = new StringBuilder();
        for (Object u : users) {
            if (names.length() > 0) {
                names.append("、");
            }
            names.append(u).append("さん");
        }
        return "今から行く: " + count + "人（" + names + "）";
    }
}
