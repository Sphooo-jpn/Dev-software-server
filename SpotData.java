import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * スポットのデータ集（本番のデータ作成担当が用意する部分の仮置き）。
 * リストに「登録した順番」がそのまま残る（ArrayList）。
 * この順番は、点数も移動時間も予算も同じになったときの
 * 最終的な並び替えの決め手（仕様書「同点時の処理」の3段目）に使う。
 *
 * 雰囲気はユーザーが選べる「静か / にぎやか」に加え、
 * データ側だけが持つ補助タグ（自然 など）も入れてよい。
 * 屋内/屋外は「屋内」または「屋外」で統一する。
 */
public final class SpotData {

    private SpotData() {
    }

    /** 登録順のスポット一覧を返す。 */
    public static List<Spot> all() {
        List<Spot> list = new ArrayList<>();
        list.add(new Spot("戸山公園", "散歩", 5, 30, 0,
                Arrays.asList("自然", "静か"), "屋外", "短時間で気分転換できる"));
        list.add(new Spot("カフェ・ド・早稲田", "カフェ", 8, 40, 600,
                Arrays.asList("静か"), "屋内", "落ち着いて作業できる"));
        list.add(new Spot("学生ラーメン横丁", "食事", 6, 30, 800,
                Arrays.asList("にぎやか"), "屋内", "がっつり食べたいときに"));
        list.add(new Spot("中央図書館", "勉強・作業", 10, 60, 0,
                Arrays.asList("静か"), "屋内", "集中して勉強できる"));
        list.add(new Spot("カラオケ西早稲田店", "娯楽（カラオケ・ゲーム等）", 7, 60, 500,
                Arrays.asList("にぎやか"), "屋内", "友達と盛り上がれる"));
        list.add(new Spot("早稲田商店街", "買い物", 9, 40, 1000,
                Arrays.asList("にぎやか"), "屋外", "ちょっとした買い物に便利"));
        list.add(new Spot("西早稲田ブックカフェ", "カフェ", 12, 50, 700,
                Arrays.asList("静か"), "屋内", "本を読みながらくつろげる"));
        list.add(new Spot("神田川遊歩道", "散歩", 15, 20, 0,
                Arrays.asList("自然", "静か"), "屋外", "川沿いをのんびり歩ける"));
        return list;
    }
}
