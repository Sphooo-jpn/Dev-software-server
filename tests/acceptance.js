// 受入テスト: 実際の利用シナリオ（＝デモと同じ筋書き）が最初から最後まで通るかを検証する。
//
// シナリオ:
//   ユーザーA: 空きコマにカフェを検索 → 1位の店に行く → 「空いていた」を投票し、コメントを残す
//   ユーザーB: （別の接続＝別の人）同じ条件で検索 → Aの投票数とコメントが見える
//   ユーザーB: 掲示板（spotInfo）で詳細を確認 → 「行ってよかった」を追加投票
//   ユーザーA: 再度掲示板を見る → Bの投票も合算されている（双方向の共有）
//
// 使い方: node acceptance.js <port>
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

(async () => {
  // --- ユーザーA: 検索して1位の店へ ---
  const searchA = await send({ freeTime: 90, category: 'カフェ', budget: 2000, atmosphere: '静か', companion: '一人' });
  check(searchA.results.length === 3, 'A01 ユーザーAが検索し、おすすめ3件を受け取る');
  const spot = searchA.results[0];
  const beforeEmpty = spot.feedback.empty;
  const beforeGood = spot.feedback.good;

  // --- ユーザーA: 「空いていた」投票 ＋ コメント ---
  const voteA = await send({ type: 'feedback', spotId: spot.spotId, kind: 'empty' });
  check(voteA.ok === true && voteA.feedback.empty === beforeEmpty + 1,
    'A02 Aが「空いていた」を投票できる');
  const commentA = await send({ type: 'comment', spotId: spot.spotId, user: 'ユーザーA', text: '空いていて快適でした' });
  check(commentA.ok === true, 'A03 Aがコメントを投稿できる');

  // --- ユーザーB: 別接続で同じ検索 → Aの情報が見える ---
  const searchB = await send({ freeTime: 90, category: 'カフェ', budget: 2000, atmosphere: '静か', companion: '一人' });
  const spotForB = searchB.results.find(r => r.spotId === spot.spotId);
  check(!!spotForB, 'B01 ユーザーBの検索にも同じ店が出る');
  check(spotForB.feedback.empty === beforeEmpty + 1,
    'B02 BにAの「空いていた」投票数が見える（サーバで共有）');
  check(spotForB.comments.some(c => c.text === '空いていて快適でした' && c.user === 'ユーザーA'),
    'B03 BにAのコメントが見える');

  // --- ユーザーB: 掲示板で確認し「行ってよかった」を追加投票 ---
  const infoB = await send({ type: 'spotInfo', spotId: spot.spotId });
  check(infoB.ok === true && infoB.name === spot.name, 'B04 Bが掲示板で店の詳細を見られる');
  const voteB = await send({ type: 'feedback', spotId: spot.spotId, kind: 'good' });
  check(voteB.ok === true && voteB.feedback.good === beforeGood + 1,
    'B05 Bが「行ってよかった」を追加投票できる');

  // --- ユーザーA: 再度確認 → Bの投票も合算されている ---
  const infoA = await send({ type: 'spotInfo', spotId: spot.spotId });
  check(infoA.feedback.good === beforeGood + 1 && infoA.feedback.empty === beforeEmpty + 1,
    'A04 AからもBの投票が合算されて見える（双方向共有）');

  console.log('---- 受入テスト: PASS ' + passed + ' / FAIL ' + failed);
  process.exit(failed === 0 ? 0 : 1);
})().catch(e => { console.error('受入テスト実行エラー:', e.message); process.exit(1); });
