import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * スポットのデータ集（西早稲田キャンパス周辺スポット 統合マスタ・計100件）。
 * リストに「登録した順番」がそのまま残る（ArrayList）。
 * この順番は、点数も移動時間も予算も同じになったときの
 * 最終的な並び替えの決め手（仕様書「同点時の処理」の3段目）に使う。
 *
 * 元データ（マスタJSON）からの変換ルール:
 *   ・カテゴリは UI の6種に寄せた（例: 定食/麺類/中華… → 食事、神社仏閣 → 散歩、
 *     ショッピング → 買い物、娯楽 → 娯楽（カラオケ・ゲーム等）、スイーツ → カフェ）。
 *   ・雰囲気は単一値で、表記は UI に合わせ「賑やか・カジュアル」→「にぎやか」に統一した。
 *   ・companion（一人/友達と）と緯度経度（lat/lng）はデータとして保持するが、採点には用いない。
 *   ・屋内/屋外はマスタに無く、採点項目からも外したため保持しない。
 */
public final class SpotData {

    private SpotData() {
    }

    /** 登録順のスポット一覧を返す。 */
    public static List<Spot> all() {
        List<Spot> list = new ArrayList<>();
        list.add(new Spot("spot_001", "Tully's Coffee 大久保", "カフェ", 5, 40, 500,
                Arrays.asList("静か"), Arrays.asList("一人"), 35.706042, 139.7085567,
                "キャンパスから徒歩5分。静かで一人作業に最適"));
        list.add(new Spot("spot_002", "橙子猫(村上春樹ライブラリー)", "カフェ", 20, 40, 900,
                Arrays.asList("静か"), Arrays.asList("一人"), 35.7096773, 139.7198299,
                "村上春樹ライブラリー併設。静かで勉強や読書に向く"));
        list.add(new Spot("spot_003", "Kitchen Miki", "食事", 19, 30, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人"), 35.7108264, 139.7192489,
                "550円〜の激安定食。サッと食べたい時に"));
        list.add(new Spot("spot_004", "ごんべえ", "食事", 16, 30, 700,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.706433, 139.7185691,
                "学生人気の老舗うどん。回転が速い"));
        list.add(new Spot("spot_005", "Ramen Shizuku", "食事", 21, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7111877, 139.721894,
                "評価4.7の人気ラーメン。塩・醤油が秀逸"));
        list.add(new Spot("spot_006", "横浜家系赤家 西早稲田店", "食事", 7, 30, 900,
                Arrays.asList("にぎやか"), Arrays.asList("一人"), 35.7087136, 139.7094263,
                "24時まで営業。一人でガッツリ家系"));
        list.add(new Spot("spot_007", "Thariya 西早稲田", "食事", 18, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7079563, 139.7200004,
                "学生向けで安く大盛のインドカレー"));
        list.add(new Spot("spot_008", "甘泉園公園", "散歩", 16, 25, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7118554, 139.7159806,
                "池のある静かな庭園。短時間の気分転換に"));
        list.add(new Spot("spot_009", "戸山公園(大久保地区)", "散歩", 3, 30, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7074909, 139.7053094,
                "キャンパス至近。散歩・ジョギング向き"));
        list.add(new Spot("spot_010", "BigBox 高田馬場", "買い物", 10, 40, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7125948, 139.704288,
                "駅前の商業施設。買い物・ゲームで時間調整"));
        list.add(new Spot("spot_011", "白井珈琲店", "カフェ", 14, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7120417, 139.6990291,
                "個人経営の落ち着いた珈琲店。朝8時開店"));
        list.add(new Spot("spot_012", "Coffee Journey & Bake", "カフェ", 14, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7132227, 139.7075569,
                "木目調の落ち着いた空間。焼き菓子も充実"));
        list.add(new Spot("spot_013", "NEW YORKER'S Cafe 高田馬場1丁目", "カフェ", 10, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.711492, 139.704035,
                "朝7時〜夜10時。電源ありで勉強向き"));
        list.add(new Spot("spot_014", "CAFE IN THE HOUSE", "カフェ", 9, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7092567, 139.709159,
                "レトロな内装で映画上映も。作業向き"));
        list.add(new Spot("spot_015", "Tasse Coffee Roastery", "カフェ", 11, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7114943, 139.7076838,
                "自家焙煎の高品質コーヒー。静かな名店"));
        list.add(new Spot("spot_016", "10°Cafe", "カフェ", 16, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7147555, 139.705522,
                "3階建てで作業向き。3階はコワーキング"));
        list.add(new Spot("spot_017", "Black Duck Coffee", "カフェ", 20, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7152571, 139.6970305,
                "神田川沿いの開放的なカフェ。電源あり"));
        list.add(new Spot("spot_018", "Good Rack(本に没頭できるカフェ)", "カフェ", 10, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7108749, 139.7017076,
                "読書に没頭できる静かな空間"));
        list.add(new Spot("spot_019", "Zanka_haru", "カフェ", 13, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7122492, 139.7000576,
                "台湾式ラテが評判のおしゃれカフェ"));
        list.add(new Spot("spot_020", "喫処 珈琲10", "カフェ", 26, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7058676, 139.7221851,
                "早稲田駅前。朝8時開店でモーニング向き"));
        list.add(new Spot("spot_021", "AKHA AMA COFFEE ROASTERY", "カフェ", 29, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.708068, 139.7242297,
                "タイ系スペシャルティ。テラス席あり"));
        list.add(new Spot("spot_022", "Cafe Renoir 早稲田駅前店", "カフェ", 22, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7065403, 139.7192815,
                "電源付き一人席で勉強向き。夜10時まで"));
        list.add(new Spot("spot_023", "Ammonite Coffee Market 早稲田", "カフェ", 24, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7059861, 139.720607,
                "早稲田駅すぐ。スペシャルティと焼き菓子"));
        list.add(new Spot("spot_024", "forucafe", "カフェ", 19, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7085842, 139.7169241,
                "西早稲田の小さなカフェ。90分制"));
        list.add(new Spot("spot_025", "CARESS Cafe & Bar", "カフェ", 15, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7103625, 139.7129862,
                "ジャズが流れるおしゃれカフェ"));
        list.add(new Spot("spot_026", "Cohaze Coffee Waseda", "カフェ", 25, 40, 600,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7107232, 139.7199881,
                "キャンパス横の居心地良いコーヒー店"));
        list.add(new Spot("spot_027", "Sora Cafe Takadanobaba", "カフェ", 5, 30, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7087625, 139.7046312,
                "焼き菓子が評判。キャンパス至近"));
        list.add(new Spot("spot_028", "芋喜糖水 高田馬場", "カフェ", 13, 30, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7128386, 139.7063392,
                "台湾デザートの専門店"));
        list.add(new Spot("spot_029", "LENJEN連珍", "カフェ", 14, 30, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7135961, 139.7033019,
                "タロイモ尽くしの台湾甘味"));
        list.add(new Spot("spot_030", "Tigercool シンジキ", "カフェ", 10, 30, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7110678, 139.703917,
                "390円〜の安いタピオカ"));
        list.add(new Spot("spot_031", "LA VIGNE AKIKO", "食事", 9, 15, 500,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7085512, 139.7093472,
                "ヴィーガン対応のパン屋。西早稲田駅前"));
        list.add(new Spot("spot_032", "Itoh Bakery", "食事", 27, 15, 500,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7111846, 139.721798,
                "カツサンドが人気の町のパン屋"));
        list.add(new Spot("spot_033", "Baba FLAT", "食事", 5, 15, 500,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7085742, 139.7051917,
                "スーパー隣接。テラスでパンとコーヒー"));
        list.add(new Spot("spot_034", "Kandagawa Bakery", "食事", 25, 15, 500,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7134705, 139.7186591,
                "神田川沿いの人気ベーカリー。手頃"));
        list.add(new Spot("spot_035", "Milk Hall", "食事", 20, 15, 500,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7056641, 139.717879,
                "戸山キャンパス内。100〜200円の学内パン"));
        list.add(new Spot("spot_036", "Ramen Shion", "食事", 15, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7134548, 139.7090188,
                "鶏清湯の上品な塩ラーメン"));
        list.add(new Spot("spot_037", "Watanabe", "食事", 13, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.711922, 139.709637,
                "馬場の定番。濃厚豚骨魚介"));
        list.add(new Spot("spot_038", "BABA NOODLE HOUSE", "食事", 16, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7147261, 139.7024653,
                "清湯系が評判のモダンな店"));
        list.add(new Spot("spot_039", "Sanpoichi", "食事", 14, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7133661, 139.7063024,
                "濃厚鶏白湯。提供が早い"));
        list.add(new Spot("spot_040", "Kageyamarou", "食事", 13, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7114672, 139.7095972,
                "評判の鶏醤油ラーメン。23時まで"));
        list.add(new Spot("spot_041", "Hyōri 高田馬場", "食事", 14, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7131125, 139.7073424,
                "500円の学生ラーメン。深夜まで営業"));
        list.add(new Spot("spot_042", "Edo noodles GOODLE", "食事", 14, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7129776, 139.7011383,
                "受賞歴ありの鶏白湯。少人数席"));
        list.add(new Spot("spot_043", "11区担担麺", "食事", 8, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7101223, 139.7032234,
                "手作り感のある絶品担担麺"));
        list.add(new Spot("spot_044", "つけ麺屋ひまわり", "食事", 16, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7146145, 139.7028492,
                "広めの店内で量も選べるつけ麺"));
        list.add(new Spot("spot_045", "Abura Soba Zuboshi", "食事", 23, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7074397, 139.7197408,
                "あっさり系の油そば。無料ライスあり"));
        list.add(new Spot("spot_046", "図星 はなれ", "食事", 22, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7072857, 139.7194017,
                "もちもち麺の油そば。ライス無料"));
        list.add(new Spot("spot_047", "武蔵野油学会 早稲田本店", "食事", 24, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.711528, 139.7194,
                "深夜2時まで。学生に人気の油そば"));
        list.add(new Spot("spot_048", "東京麺珍亭本舗 西早稲田", "食事", 19, 30, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7080972, 139.7172598,
                "キャンパス近くで安い油そば"));
        list.add(new Spot("spot_049", "食堂ひろ", "食事", 13, 30, 800,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7123558, 139.7004298,
                "550円の絶品定食。昼のみ営業"));
        list.add(new Spot("spot_050", "めし処 和來", "食事", 13, 30, 800,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7119654, 139.7083897,
                "家庭的な和食定食。映画館の向かい"));
        list.add(new Spot("spot_051", "Ichizen", "食事", 12, 30, 800,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7119117, 139.7074461,
                "駅近の老舗定食居酒屋。深夜まで"));
        list.add(new Spot("spot_052", "うなぎ定食 炊きたてあります", "食事", 13, 30, 800,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7128271, 139.7051383,
                "土鍋ご飯が自慢の和定食。おかわり無料"));
        list.add(new Spot("spot_053", "Yobocho", "食事", 16, 30, 800,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7143961, 139.7037097,
                "学生街らしい洋食定食の老舗"));
        list.add(new Spot("spot_054", "Wasedaya", "食事", 15, 30, 800,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7106968, 139.7123864,
                "生姜焼き＆唐揚げ定食が看板"));
        list.add(new Spot("spot_055", "kitchen green peace", "食事", 20, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7085065, 139.7173768,
                "丁寧な洋食ランチが評判の隠れ名店"));
        list.add(new Spot("spot_056", "Monster's Kitchen", "食事", 25, 30, 800,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.710252, 139.7203885,
                "チキン南蛮が人気。提供が早い"));
        list.add(new Spot("spot_057", "兄弟羊湯館", "食事", 11, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7103639, 139.7095423,
                "羊料理専門の本格中華"));
        list.add(new Spot("spot_058", "老四川麺館 鑫満軒", "食事", 14, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7132054, 139.7016615,
                "本格四川の刀削麺。辛党向け"));
        list.add(new Spot("spot_059", "Ton Koh", "食事", 9, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7107714, 139.7040444,
                "町中華の定番。餃子が名物"));
        list.add(new Spot("spot_060", "牛腩麺館 新仙", "食事", 14, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.713432, 139.7021125,
                "香港式の牛バラ麺が絶品"));
        list.add(new Spot("spot_061", "Sensei Menkan", "食事", 14, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7129216, 139.7006622,
                "ハラル対応の陝西麺。ビャンビャン麺"));
        list.add(new Spot("spot_062", "羊貴妃羊湯館 高田馬場", "食事", 10, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7113101, 139.7029243,
                "臭みのない羊料理が満足"));
        list.add(new Spot("spot_063", "Minpuku 北京ダック 高田馬場", "食事", 13, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7130533, 139.705115,
                "北京ダックとバイキングが楽しめる"));
        list.add(new Spot("spot_064", "Sukiya 高田馬場", "食事", 10, 20, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人"), 35.7115198, 139.7043832,
                "深夜3時まで。安く早い牛丼"));
        list.add(new Spot("spot_065", "Densetsu no Sutadon'ya", "食事", 12, 20, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人"), 35.7122654, 139.7073524,
                "がっつり系のスタミナ丼。23時まで"));
        list.add(new Spot("spot_066", "Matsuya 高田馬場3丁目", "食事", 15, 20, 600,
                Arrays.asList("にぎやか"), Arrays.asList("一人"), 35.71414, 139.703878,
                "24時間営業の牛丼・カレー"));
        list.add(new Spot("spot_067", "牛蔵焼肉 うしひし", "食事", 13, 60, 3000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7128057, 139.7051261,
                "コスパの良い和牛焼肉"));
        list.add(new Spot("spot_068", "Enma", "食事", 12, 60, 3000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7123149, 139.7067062,
                "上質な肉が評判の焼肉店。夜営業"));
        list.add(new Spot("spot_069", "たまには焼肉 高田馬場", "食事", 12, 60, 3000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7123439, 139.7018752,
                "炭火で楽しむ深夜営業の焼肉"));
        list.add(new Spot("spot_070", "Shinsho-en", "食事", 13, 60, 3000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7120793, 139.7002194,
                "1963年創業の老舗焼肉。自家製タレ"));
        list.add(new Spot("spot_071", "焼肉サムギョプサル海雲台", "食事", 8, 50, 1500,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7101023, 139.7034788,
                "食べ放題が人気の韓国焼肉"));
        list.add(new Spot("spot_072", "焼肉韓国料理アルム", "食事", 16, 50, 1500,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7145802, 139.7029843,
                "大盛りの韓国料理。チーズカルビ"));
        list.add(new Spot("spot_073", "匠サムギョプサル 高田馬場", "食事", 13, 50, 1500,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7125778, 139.7069036,
                "本格サムギョプサル。席広め"));
        list.add(new Spot("spot_074", "Ristorante 文流 高田馬場", "食事", 13, 50, 1500,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7128981, 139.7050124,
                "雰囲気の良い老舗イタリアン"));
        list.add(new Spot("spot_075", "Ristorante En エン", "食事", 13, 50, 1500,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.712876, 139.7067098,
                "オーガニック野菜のランチコース"));
        list.add(new Spot("spot_076", "RICCIO", "食事", 14, 50, 1500,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7133934, 139.7024468,
                "薄焼きピザが評判のワインバル"));
        list.add(new Spot("spot_077", "Trattoria dai Paesani", "食事", 14, 50, 1500,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.711044, 139.711241,
                "本格派トラットリア。自家製サラミ"));
        list.add(new Spot("spot_078", "san-rin-sya", "食事", 12, 40, 1200,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7123778, 139.7017915,
                "ジャズの流れるオムライスの名店"));
        list.add(new Spot("spot_079", "homeys", "食事", 12, 40, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7120138, 139.7078541,
                "種類豊富な本格バーガー。手頃"));
        list.add(new Spot("spot_080", "HALAL MASTER CHICKEN 高田馬場", "食事", 14, 40, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("一人", "友達と"), 35.7127557, 139.7007141,
                "ハラル対応のチキンバーガー。深夜まで"));
        list.add(new Spot("spot_081", "戸山公園(箱根山地区)", "散歩", 13, 25, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7048822, 139.7134613,
                "都内最高峰の箱根山。静かな散策路"));
        list.add(new Spot("spot_082", "Nishi-Toyama Park", "散歩", 6, 25, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7076677, 139.7012432,
                "スポーツもできる公園。キャンパス至近"));
        list.add(new Spot("spot_083", "戸山公園 多目的運動広場", "散歩", 16, 25, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7051248, 139.7154757,
                "球技もできる広場。気分転換に"));
        list.add(new Spot("spot_084", "Sports Court(百人町)", "散歩", 6, 25, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7079919, 139.7015301,
                "懸垂バーやミニコート。軽い運動に"));
        list.add(new Spot("spot_085", "穴八幡宮", "散歩", 19, 20, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7073282, 139.7172495,
                "金運・商売繁盛で有名な歴史ある神社"));
        list.add(new Spot("spot_086", "Shinjuku Suwa Shrine", "散歩", 8, 20, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7090446, 139.7076507,
                "喧騒を離れた静かな神社"));
        list.add(new Spot("spot_087", "法輪寺", "散歩", 20, 20, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7067629, 139.7177512,
                "四国八十八ヶ所巡りができるモダンな寺"));
        list.add(new Spot("spot_088", "玄国寺", "散歩", 7, 20, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.709233, 139.707034,
                "御朱印が評判の小さな寺院"));
        list.add(new Spot("spot_089", "水稲荷神社", "散歩", 19, 20, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7114746, 139.7152704,
                "甘泉園公園隣。桜が美しい稲荷神社"));
        list.add(new Spot("spot_090", "大悲山 観音寺", "散歩", 17, 20, 0,
                Arrays.asList("静か"), Arrays.asList("一人", "友達と"), 35.7110075, 139.6951358,
                "江戸八十八ヶ所霊場の真言宗寺院"));
        list.add(new Spot("spot_091", "タイトーステーション 高田馬場", "娯楽（カラオケ・ゲーム等）", 12, 60, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.712632, 139.704282,
                "駅前のゲーセン。深夜0時まで"));
        list.add(new Spot("spot_092", "高田馬場ミカド", "娯楽（カラオケ・ゲーム等）", 13, 60, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7127351, 139.7034548,
                "レトロゲームの聖地。格ゲー充実"));
        list.add(new Spot("spot_093", "カラオケBanBan 高田馬場", "娯楽（カラオケ・ゲーム等）", 13, 60, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.712847, 139.7055021,
                "駅近のカラオケ。スタッフ親切"));
        list.add(new Spot("spot_094", "高田馬場グランドボウル", "娯楽（カラオケ・ゲーム等）", 12, 60, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7126004, 139.7042802,
                "BIGBOX内のボウリング場"));
        list.add(new Spot("spot_095", "Books 芳林堂書店", "娯楽（カラオケ・ゲーム等）", 13, 60, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.712863, 139.7051928,
                "品揃え豊富な書店。漫画も充実"));
        list.add(new Spot("spot_096", "eSPORTS CAFE AIM 高田馬場", "娯楽（カラオケ・ゲーム等）", 14, 60, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7135626, 139.7034416,
                "高スペックPCのeスポーツカフェ"));
        list.add(new Spot("spot_097", "Create SD 新宿早稲田", "買い物", 24, 40, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7057323, 139.7206958,
                "スーパー＋ドラッグの大型店。早稲田駅近"));
        list.add(new Spot("spot_098", "Tsuruha Drug Waseda", "買い物", 24, 40, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7059961, 139.7210217,
                "夜10時まで営業のドラッグストア"));
        list.add(new Spot("spot_099", "Sugi Drug 高田馬場", "買い物", 12, 40, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7114214, 139.7091302,
                "薬局併設のドラッグストア"));
        list.add(new Spot("spot_100", "Takadanobaba Metropia", "買い物", 13, 40, 1000,
                Arrays.asList("にぎやか"), Arrays.asList("友達と"), 35.7132514, 139.7048551,
                "高田馬場駅構内の商業施設"));
        return list;
    }
}
