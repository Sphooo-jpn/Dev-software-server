// 結合テスト第2弾（v3）: 混雑共有/ウォッチ・「今から行く」宣言・廃止typeの拒否。
// 使い方: node integration2.js <port>
const net = require('net');
const PORT = parseInt(process.argv[2] || '8210', 10);

let passed = 0, failed = 0;
function check(cond, name) {
  if (cond) { passed++; console.log('  PASS ' + name); }
  else { failed++; console.log('  FAIL ' + name); }
}

// ---- 1往復ヘルパ ----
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

// ---- 常時接続ヘルパ（watch 用） ----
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
  const spot = 'spot_010';
  const spot2 = 'spot_020';
  const spot3 = 'spot_030';

  // ---------- 混雑共有（維持機能） ----------
  const c1 = await send({ type: 'congestion', spotId: spot, status: 'crowded', user: '報告者X' });
  check(c1.ok === true && c1.congestion.status === 'crowded' && c1.congestion.minutesAgo === 0,
    'R01 混雑を報告でき、状態と経過0分が返る');
  const cBad = await send({ type: 'congestion', spotId: spot, status: 'banana' });
  check(cBad.ok === false, 'R02 不明statusはok:false');
  const info1 = await send({ type: 'spotInfo', spotId: spot });
  check(info1.congestion && info1.congestion.status === 'crowded',
    'R03 spotInfoに混雑状況が載る');
  const sr = await send({ freeTime: 300, category: 'カフェ', budget: 5000, atmosphere: 'こだわらない', companion: '一人' });
  const anyResult = sr.results[0];
  check(anyResult.congestion && typeof anyResult.congestion.status === 'string'
    && anyResult.going && typeof anyResult.going.count === 'number'
    && Array.isArray(anyResult.going.users),
    'R04 検索結果の各件に congestion と going（行く人数）が載る');

  // ---------- ウォッチ（プッシュ・維持機能） ----------
  const pushes = [];
  const watcher = await openPersistent({ type: 'watch', spotId: spot2 }, o => pushes.push(o));
  check(watcher.firstResponse.ok === true && watcher.firstResponse.watching === spot2,
    'R05 ウォッチを開始できる');
  await send({ type: 'congestion', spotId: spot2, status: 'empty', user: '現地の人' });
  await sleep(300);
  check(pushes.length === 1 && pushes[0].type === 'congestionUpdate'
    && pushes[0].spotId === spot2 && pushes[0].status === 'empty',
    'R06 混雑報告がウォッチャーにサーバからプッシュされる');
  await send({ type: 'congestion', spotId: spot, status: 'normal', user: 'y' });
  await sleep(300);
  check(pushes.length === 1, 'R07 別スポットの報告はプッシュされない');
  watcher.sock.destroy();
  await sleep(300);
  await send({ type: 'congestion', spotId: spot2, status: 'crowded', user: 'z' });
  await sleep(300);
  check(pushes.length === 1, 'R08 切断後はプッシュされない（解除される）');

  // ---------- 「今から行く」宣言（新設） ----------
  const g1 = await send({ type: 'going', spotId: spot, user: '花子' });
  check(g1.ok === true && g1.going.count === 1 && g1.going.users.includes('花子'),
    'R09 「今から行く」を宣言でき、人数と名前が返る');
  const g2 = await send({ type: 'going', spotId: spot, user: '次郎' });
  check(g2.ok === true && g2.going.count === 2,
    'R10 2人目も歓迎される（拒否しない＝ロックではない）');
  const g3 = await send({ type: 'going', spotId: spot, user: '花子' });
  check(g3.going.count === 2, 'R11 同じ人の再宣言は重複カウントしない');
  const g4 = await send({ type: 'going', spotId: spot2, user: '花子' });
  const infoOld = await send({ type: 'spotInfo', spotId: spot });
  check(g4.going.count === 1 && infoOld.going.count === 1
    && !infoOld.going.users.includes('花子'),
    'R12 別の店に宣言し直すと前の宣言は自動で外れる');
  const gc = await send({ type: 'goingCancel', user: '花子' });
  const infoNew = await send({ type: 'spotInfo', spotId: spot2 });
  check(gc.ok === true && infoNew.going.count === 0, 'R13 取消で人数が減る');
  await send({ type: 'goingCancel', user: '次郎' });

  // 同時アクセス: 8人が同じ店に同時宣言 → 全員成功し、人数はちょうど8
  const users = ['u1', 'u2', 'u3', 'u4', 'u5', 'u6', 'u7', 'u8'];
  const race = await Promise.all(users.map(u => send({ type: 'going', spotId: spot3, user: u })));
  const allOk = race.every(r => r.ok === true);
  const finalInfo = await send({ type: 'spotInfo', spotId: spot3 });
  check(allOk && finalInfo.going.count === 8,
    'R14 8人同時宣言でも全員受理され人数がちょうど8（synchronizedで正しく集計）');
  await Promise.all(users.map(u => send({ type: 'goingCancel', user: u })));

  // ---------- 異常系・廃止type ----------
  const bad1 = await send({ type: 'going', spotId: 'spot_999', user: 'x' });
  check(bad1.ok === false, 'R15 不明spotIdの宣言はok:false');
  const bad2 = await send({ type: 'going', spotId: spot, user: '   ' });
  check(bad2.ok === false, 'R16 名前が空の宣言はok:false');
  const retired1 = await send({ type: 'reserve', spotId: spot, user: 'x' });
  const retired2 = await send({ type: 'match', user: 'x', category: 'カフェ', freeTime: 60 });
  const retired3 = await send({ type: 'chatJoin', spotId: spot, user: 'x' });
  check(retired1.ok === false && retired2.ok === false && retired3.ok === false,
    'R17 廃止した type（reserve/match/chatJoin）は不明typeとして拒否される');
  const after = await send({ freeTime: 90, category: 'カフェ', budget: 2000, atmosphere: '静か', companion: '一人' });
  check(after.results.length === 3, 'R18 一連の操作の後も普通に検索できる（サーバ生存）');

  console.log('---- 結合テスト2: PASS ' + passed + ' / FAIL ' + failed);
  process.exit(failed === 0 ? 0 : 1);
})().catch(e => { console.error('結合テスト2実行エラー:', e.message); process.exit(1); });
