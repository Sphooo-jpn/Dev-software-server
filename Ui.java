import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.Border;

/**
 * UIテーマ（v6：デザイン刷新版）。
 *
 * コンセプトは「喫茶店のメニュー札 × 大学の学報」。
 * 生成り（きなり＝未晒しの紙）色の背景に白いカードを置き、見出しは游明朝、
 * ブランド色は早稲田の臙脂（えんじ）。混雑などの状態は機能色（緑・鼠・柿・藍）で
 * 塗り分け、臙脂は「ブランドと主操作」だけに使う。
 *
 * ボタンは Look&Feel に依存せず自前で角丸を描く（{@link RoundButton}）。
 * Windows 標準 L&F が setBackground を無視する問題もこれで根絶している。
 */
public final class Ui {

    private Ui() {
    }

    // ---------- 配色（紙と墨と臙脂） ----------
    /** 画面全体の背景（生成りの紙）。 */
    public static final Color BG = new Color(0xF7F5F1);
    /** カード（白い板）の背景。 */
    public static final Color CARD = Color.WHITE;
    /** カードの枠線（紙になじむ暖色グレー）。 */
    public static final Color BORDER = new Color(0xE4DFD6);
    /** 本文の文字色（墨）。 */
    public static final Color TEXT = new Color(0x211D1A);
    /** 補足の文字色（薄墨）。 */
    public static final Color MUTED = new Color(0x8A8378);
    /** アクセント（早稲田の臙脂）。ブランドと主操作だけに使う。 */
    public static final Color ACCENT = new Color(0x9E1B32);
    /** アクセントの濃い版（ホバー・押下時）。 */
    public static final Color ACCENT_DARK = new Color(0x7C1023);
    /** 状態色：空いている（深緑）。 */
    public static final Color GOOD = new Color(0x2E7D4F);
    /** 状態色：普通（藍鼠＝あいねず）。 */
    public static final Color NEUTRAL = new Color(0x5B6470);
    /** 状態色：混んでいる（柿色。臙脂と見分けがつく赤）。 */
    public static final Color BAD = new Color(0xC0452F);
    /** 状態色：見守り・更新など情報系（藍）。 */
    public static final Color INFO = new Color(0x2B5EA7);
    /** リスト選択行の背景（臙脂のごく薄い版）。 */
    public static final Color SELECT_BG = new Color(0xF6E9EB);

    // ---------- フォント（見出しは明朝、本文はゴシック） ----------
    public static final String FONT_NAME = "Yu Gothic UI";
    /** 見出し用の明朝体（メニュー札の趣を作る）。 */
    public static final String DISPLAY_FONT = "Yu Mincho";
    public static final Font DISPLAY = new Font(DISPLAY_FONT, Font.BOLD, 24);
    public static final Font DISPLAY_SMALL = new Font(DISPLAY_FONT, Font.BOLD, 19);
    public static final Font HEADING = new Font(FONT_NAME, Font.BOLD, 15);
    public static final Font BODY = new Font(FONT_NAME, Font.PLAIN, 14);
    public static final Font SMALL = new Font(FONT_NAME, Font.PLAIN, 12);
    public static final Font SMALL_BOLD = new Font(FONT_NAME, Font.BOLD, 12);

    // ---------- 角丸ボタン ----------

    /**
     * 角丸のフラットボタン。背景は自前で描くので、どの Look&Feel でも
     * 指定した色が確実に塗られる。押下で濃く、ホバーで少し濃くなる。
     */
    public static final class RoundButton extends JButton {
        private final Color base;
        private final Color hover;
        private final Color pressed;
        private final boolean outline;

        RoundButton(String text, Color base, Color fg, boolean outline) {
            super(text);
            this.base = base;
            this.hover = mix(base, Color.BLACK, 0.12);
            this.pressed = mix(base, Color.BLACK, 0.24);
            this.outline = outline;
            setForeground(fg);
            setFont(SMALL_BOLD);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = getModel().isPressed() ? pressed
                    : getModel().isRollover() ? hover : base;
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            if (outline) {
                g2.setColor(BORDER);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            }
            // キーボード操作でも今どこにいるか分かるように、フォーカス枠を描く
            if (isFocusOwner()) {
                g2.setColor(mix(fill, Color.BLACK, 0.35));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 色付きの角丸ボタン（白文字）。状態色・主操作に使う。 */
    public static JButton button(String text, Color bg) {
        RoundButton b = new RoundButton(text, bg, Color.WHITE, false);
        b.setRolloverEnabled(true);
        return b;
    }

    /** 白地の角丸ボタン（墨文字＋枠線）。副次的な操作に使う。 */
    public static JButton ghostButton(String text) {
        RoundButton b = new RoundButton(text, CARD, TEXT, true);
        b.setRolloverEnabled(true);
        return b;
    }

    /** 2色を weight（0〜1）で混ぜる。 */
    private static Color mix(Color a, Color b, double w) {
        return new Color(
                (int) (a.getRed() * (1 - w) + b.getRed() * w),
                (int) (a.getGreen() * (1 - w) + b.getGreen() * w),
                (int) (a.getBlue() * (1 - w) + b.getBlue() * w));
    }

    // ---------- カード・ラベル ----------

    /** カード（白い板＋薄い枠＋内側余白）。 */
    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(8, 12, 8, 12));
    }

    /** カードに「見出し付きの枠」を付ける版。 */
    public static Border titledCard(String title) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createLineBorder(BORDER, 1), " " + title + " ",
                        javax.swing.border.TitledBorder.LEFT,
                        javax.swing.border.TitledBorder.TOP, SMALL_BOLD, MUTED),
                BorderFactory.createEmptyBorder(2, 8, 6, 8));
    }

    /** 補足用の小さいラベル。 */
    public static JLabel caption(String text) {
        JLabel l = new JLabel(text);
        l.setFont(SMALL);
        l.setForeground(MUTED);
        return l;
    }

    /** パネルをカード化する（背景白＋枠）。 */
    public static JPanel card(JPanel p) {
        p.setBackground(CARD);
        p.setBorder(cardBorder());
        return p;
    }

    /** 子部品まで背景色をそろえる。 */
    public static void tint(JPanel p, Color color) {
        p.setBackground(color);
        for (Component c : p.getComponents()) {
            if (c instanceof JPanel child) {
                tint(child, color);
            }
        }
    }

    /**
     * 円形のランクメダリオン（結果リストのシグネチャ要素）。
     * 1位は臙脂、それ以外は藍鼠で塗った円に白い数字を載せる。
     */
    public static final class Medallion extends JLabel {
        private Color fill = NEUTRAL;

        public Medallion() {
            super("", CENTER);
            setFont(new Font(DISPLAY_FONT, Font.BOLD, 15));
            setForeground(Color.WHITE);
            setPreferredSize(new java.awt.Dimension(34, 34));
            setOpaque(false);
        }

        public void setRank(String rank) {
            setText(rank);
            fill = "1".equals(rank) ? ACCENT : NEUTRAL;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int d = Math.min(getWidth(), getHeight()) - 2;
            int x = (getWidth() - d) / 2;
            int y = (getHeight() - d) / 2;
            g2.setColor(fill);
            g2.fillOval(x, y, d, d);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
