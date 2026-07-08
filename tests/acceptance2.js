// 受入テスト第2弾（v3）: ユースケース「①探す→②決める→③向かう→⑤感想を残す」の通しシナリオ。
//
// シナリオ「空きコマの西早稲田」:
//   ① 花子: 空きコマ90分でカフェを検索
//   ② 花子: 1位が気になるのでウォッチ開始 → 太郎（現地）が「混んでいる」を報告 → プッシュで知る
//   ③ 花子: それなら2位へ。「今から行く」を宣言（向かっている人数として共有される）
//   ② 次郎: 検索すると2位に「今から行く1人」が見える（混みそうかの先行指標）→ 自分も宣言（2人）
//   ⑤ 花子: 到着したので宣言を取消し、「空いていた」投票とコメントを残す
//   ② 次郎: 再検索すると花子の投票・コメントが見える（⑤→②の循環）
//
// 使い方: node acceptance2.js <port>
const net = require('net');
const PORT = parseInt(process.argv[2] || '8210', 10);

let passed = 0, failed = 0;
function check(cond, name) {
  if (cond) { passed++; console.log('  PASS ' + name); }
  else { failed++; console.log('  FAIL ' + name); }
}
function sendLine(line) {
  return new Promise((resolve, reject) => {
    const sock = net.createConnection({ port: PORT, host: '127.0.0.1' }, () => sock.write(line + '\n'));
    let buf = '';
    sock.setEncoding('utf8');
    sock.setTimeout(5000, () => { sock.destroy(); reject(new Error('timeout')); });
    sock.on('data', d => {
      buf += d;
      const i = buf.indexOf('\n');
      if (i >= 0) { sock.end(); resolve(buf.slice(0, i)); }
    });
    sock.on('error', reject);
  });
}
async function send(obj) { return JSON.parse(await sendLine(JSON.stringify(obj))); }
function openPersistent(firstMsg, onLine) {
  return new Promise((resolve, reject) => {
    const sock = net.createConnection({ port: PORT, host: '127.0.0.1' }, () => {
      sock.write(JSON.stringify(firstMsg) + '\n');
    });
    let buf = '';
    let first = true;
    sock.setEncoding('utf8');
    sock.on('data', d => {
      buf += d;
      let i;
      while ((i = buf.indexOf('\n')) >= 0) {
        const line = buf.slice(0, i);
        buf = buf.slice(i + 1);
        const obj = JSON.parse(line);
        if (first) { first = false; resolve({ sock, firstResponse: obj }); }
        else if (onLine) { onLine(obj); }
      }
    });
    sock.on('error', reject);
  });
}
const sleep = ms => new Promise(r => setTimeout(r, ms));

(async () => {
  const SEARCH = { freeTime: 90, category: 'カフェ', budget: 2000, atmosphere: '静か', companion: '一人' };

  // ① 花子: 検索
  const s1 = await send(SEARCH);
  check(s1.results.length === 3, 'S01 ①花子が検索し、おすすめ3件を受け取る');
  const cafe = s1.results[0];
  const another = s1.results[1];

  // ② 花子: 1位をウォッチ → 太郎の報告がプッシュで届く
  const pushes = [];
  const watch = await openPersistent({ type: 'watch', spotId: cafe.spotId }, o => pushes.push(o));
  check(watch.firstResponse.ok === true, 'S02 ②花子が1位のウォッチを開始（常時接続）');
  const rep = await send({ type: 'congestion', spotId: cafe.spotId, status: 'crowded', user: '太郎' });
  check(rep.ok === true, 'S03 ②太郎が現地から「混んでいる」を報告できる');
  await sleep(400);
  check(pushes.some(p => p.type === 'congestionUpdate' && p.status === 'crowded' && p.user === '太郎'),
    'S04 ③花子にサーバからプッシュ通知が届く（Observer）');
  watch.sock.destroy();

  // ③ 花子: 2位へ「今から行く」を宣言
  const go1 = await send({ type: 'going', spotId: another.spotId, user: '花子' });
  check(go1.ok === true && go1.going.count === 1,
    'S05 ③花子が「今から行く」を宣言できる（誰も拒否されない）');

  // ② 次郎: 検索に「今から行く1人」が見える → 自分も宣言
  const s2 = await send(SEARCH);
  const anotherForJiro = s2.results.find(r => r.spotId === another.spotId);
  check(anotherForJiro && anotherForJiro.going.count === 1
    && anotherForJiro.going.users.includes('花子'),
    'S06 ②次郎の検索結果に「今から行く: 花子さん」が見える（先行指標）');
  const go2 = await send({ type: 'going', spotId: another.spotId, user: '次郎' });
  check(go2.ok === true && go2.going.count === 2,
    'S07 ②次郎も宣言でき、2人になる（ロックではなく共有）');

  // ⑤ 花子: 到着 → 宣言取消 → 投票＋コメント
  const gc = await send({ type: 'goingCancel', user: '花子' });
  const infoAfter = await send({ type: 'spotInfo', spotId: another.spotId });
  check(gc.ok === true && infoAfter.going.count === 1,
    'S08 ⑤到着した花子が宣言を取り消すと人数が減る');
  const vote = await send({ type: 'feedback', spotId: another.spotId, kind: 'empty' });
  check(vote.ok === true, 'S09 ⑤花子が「空いていた」を投票できる');
  const com = await send({ type: 'comment', spotId: another.spotId, user: '花子', text: '2階は空いてました。おすすめ' });
  check(com.ok === true, 'S10 ⑤花子がコメントを残せる');

  // ② 次郎: 再検索で花子の声が見える（循環）
  const s3 = await send(SEARCH);
  const finalView = s3.results.find(r => r.spotId === another.spotId);
  check(finalView.feedback.empty >= 1
    && finalView.comments.some(c => c.text === '2階は空いてました。おすすめ' && c.user === '花子'),
    'S11 ②次郎の再検索に花子の投票とコメントが見える（⑤→②の循環）');

  // 後片付け
  await send({ type: 'goingCancel', user: '次郎' });

  console.log('---- 受入テスト2: PASS ' + passed + ' / FAIL ' + failed);
  process.exit(failed === 0 ? 0 : 1);
})().catch(e => { console.error('受入テスト2実行エラー:', e.message); process.exit(1); });
