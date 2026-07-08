# フロントエンドと組み合わせた連携テスト手順

このサーバ（`SpotServer`）と、別リポジトリのフロントエンド
（[Dev-software-frontend](https://github.com/Igakg/Dev-software-frontend)）を
組み合わせて、**実際に動かして確認する**ための手順書。

サーバとクライアントは「同じ通信プロトコル（JSON 1 行を送受信）」で会話する。
フロント側は接続先の `MockSpotServer` を、この `SpotServer` に **差し替えるだけ** で動く
（フロントのコードは 1 行も変えなくてよい）。

```
┌─────────────────────┐   JSON1行(UTF-8)   ┌──────────────────┐
│ フロント            │ ─────────────────▶ │ サーバ            │
│ ConsoleUI / InputFrame│  条件 {freeTime…} │ SpotServer        │
│ (Dev-software-frontend)│                  │ (このリポジトリ)  │
│                     │ ◀───────────────── │ 足切り→採点→上位3件│
└─────────────────────┘  結果 {results:[…]} └──────────────────┘
        ↑ ポート 8080 で TCP 接続（1リクエストごとに開いて閉じる）
```

---

## 0. 前提（必要なもの）

- **JDK 17 以上**（`switch` 式・`record` 等を使用。動作確認は JDK 24）
  - 確認: `java -version` と `javac -version` が表示されればOK
- **Git**（リポジトリの取得に使用）
- Windows / macOS / Linux いずれでも可（コマンドは PowerShell 例も併記）

> 文字コードは送受信とも UTF-8。日本語が文字化けする環境（特に日本語版 Windows の
> コンソール）では、各 `java` コマンドに `-Dstdout.encoding=UTF-8` を付けると直る。

---

## 1. 2 つのリポジトリを取得する

サーバとフロントを **隣り合うフォルダ** に置くと分かりやすい。

```bash
# 作業用フォルダの中で
git clone https://github.com/Igakg/Dev-software-frontend.git
git clone https://github.com/<あなた>/Dev-software-server.git
```

```
作業フォルダ/
├── Dev-software-frontend/   ← 画面（CUI / GUI）
└── Dev-software-server/     ← このリポジトリ（推薦サーバ）
```

---

## 2. それぞれコンパイルする

```bash
# サーバ
cd Dev-software-server
javac -encoding UTF-8 *.java

# フロント（別のターミナル、または続けて）
cd ../Dev-software-frontend
javac -encoding UTF-8 *.java
```

`*.class` が各フォルダにできれば成功。

---

## 3. サーバを起動する（ターミナル①）

```bash
cd Dev-software-server
java SpotServer
# 文字化けするなら: java -Dstdout.encoding=UTF-8 SpotServer
```

次のように出れば待ち受け開始（このターミナルは占有されたままでよい）:

```
SpotServer started on port 8080
```

ポートを変えたいとき: `java SpotServer 8099`

---

## 4. フロントを起動する（ターミナル②）

サーバを起動したまま、**別のターミナル** で実行する。

### 4-a. CUI（ターミナルで対話入力）

```bash
cd Dev-software-frontend
java ConsoleUI
# 文字化けするなら: java -Dstdout.encoding=UTF-8 ConsoleUI
```

画面の案内に従って 空き時間 → カテゴリ番号 → 予算 → 雰囲気番号 → 利用形態番号 を入力する。

### 4-b. GUI（画面で操作）

```bash
java InputFrame
```

### 4-c. GUI（条件を指定して、起動と同時に自動検索）

```bash
java InputFrame 90 "カフェ" 2000 "静か" "一人"
```

> サーバの待ち受けポートを変えた場合は、末尾に host port を付ける:
> `java ConsoleUI localhost 8099` / `java InputFrame 90 "カフェ" 2000 "静か" "一人" localhost 8099`

---

## 5. 期待される結果（動作確認の目安）

条件: 空き時間 **90分** / カテゴリ **カフェ** / 予算 **2000円** / 雰囲気 **静か** のとき、
ランキングは次のようになる（サーバ同梱データ `SpotData.java`・計100件 の場合）:

| 順位 | 場所 | 点数 | カテゴリ | 必要時間 | 予算 | 雰囲気 |
|---|---|---|---|---|---|---|
| 1位 | Tully's Coffee 大久保 | 98点 | カフェ | 50分 | 500円 | 静か |
| 2位 | CAFE IN THE HOUSE | 98点 | カフェ | 58分 | 600円 | 静か |
| 3位 | NEW YORKER'S Cafe 高田馬場1丁目 | 98点 | カフェ | 60分 | 600円 | 静か |

1位の 98点 の内訳（仕様書の配点どおり）:

```
カテゴリ一致 35 ＋ 時間条件 25 ＋ 予算条件 15 ＋ 雰囲気一致 15 ＋ 屋内外(指定なし) 3 ＋ 移動の短さ 5 ＝ 98
```

この条件では上位3件がいずれも **98点で同点** になる。仕様書「同点時の処理」に従い、
**片道移動時間が短い順**（Tully's 5分 → CAFE IN THE HOUSE 9分 → NEW YORKER'S 10分）で
順位が決まっている。

**足切りの確認**: 空き時間を **40分**・予算を **0円** にして「散歩」で検索すると、
往復移動＋滞在が 40分 を超えるスポットが除外され、近場の短時間で回れるもの（例: 玄国寺 34分・
戸山公園(大久保地区) 36分・Nishi-Toyama Park 37分）だけが残る。空き時間をさらに 30分 に
すると、より多くが時間オーバーで除外され、候補が減っていくことを確認できる。

---

## 6. サーバ側のログで送受信を確認する

サーバを起動したターミナル①には、1 リクエストごとに次が表示される:

```
受信: {"freeTime":90,"category":"カフェ","budget":2000,"atmosphere":"静か","companion":"一人"}
送信: {"results":[{"rank":1,"name":"Tully's Coffee 大久保","score":98, ...}]}
```

「受信」がフロントから来た条件、「送信」がサーバが返したランキング。
これが表示されていれば、**フロントとサーバが正しく通信できている**。

---

## 7. うまくいかないとき

| 症状 | 原因 / 対処 |
|---|---|
| フロントに「サーバに接続できませんでした」 | サーバ（手順3）を起動していない／ポート違い。①を先に起動する |
| `Address already in use` | 既に別の `SpotServer` か `MockSpotServer` が 8080 を使用中。古い方を終了するか、`java SpotServer 8099` で別ポートに |
| 日本語が文字化け（豆腐・���） | コンソールの文字コード。`-Dstdout.encoding=UTF-8` を付ける（GUI は通常問題なし） |
| `javac` でエラー | JDK が 17 未満。`java -version` を確認し 17 以上を入れる |
| 結果が 0 件 | 足切りで全除外（空き時間が短すぎ／予算が低すぎ）。条件をゆるめる |

---

## 補足：プロトコル仕様（送受信 JSON）

- 送信（フロント → サーバ・1 行）
  - 必須: `freeTime`(分), `category`, `budget`(円), `atmosphere`
  - 任意: `stayTime`(希望滞在・分), `place`("室内"/"屋外")  ※現フロントは未送信。省略時は既定値で処理
  - `companion`(一人/友達と) は受け取るが採点には未使用
- 受信（サーバ → フロント・1 行）
  - `{"results":[{"rank","name","score","category","requiredTime","budget","atmosphere","reason"}, …]}`

採点規則の詳細は [`README.md`](README.md) を参照。
