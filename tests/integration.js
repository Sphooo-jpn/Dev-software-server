// 結合テスト: 起動済みの SpotServer に対し、ソケット越しに全メッセージ型を検証する。
// 使い方: node integration.js <port>   （サーバは run_tests.ps1 が起動する）
const net = require('net');
const PORT = parseInt(process.argv[2] || '8210', 10);

let passed = 0, failed = 0;
function check(cond, name) {
  if (cond) { passed++; console.log('  PASS ' + name); }
  else { failed++; console.log('  FAIL ' + name); }
}

// 1行送って1行受け取る（サーバと同じ約束事: UTF-8 / 1接続1往復）
function sendLine(line) {
  return new Promise((resolve, reject) => {
    const sock = net.createConnection({ port: PORT, host: '127.0.0.1' }, () => {
      sock.write(line + '\n');
    });
    let buf = '';
    sock.setEncoding('utf8');
    sock.setTimeout(5000, () => { sock.destroy(); reject(new Error('timeout')); });
    sock.on('data', d => {
      buf += d;
      const i = buf.indexOf('\n');
      if (i >= 0) { sock.end(); resolve(buf.slice(0, i)); }
    });
    sock.on('error', reject);
    sock.on('close', () => { if (buf.indexOf('\n') < 0) resolve(buf); });
  });
}
async function send(obj) { return JSON.parse(await sendLine(JSON.stringify(obj))); }

const SEARCH = { freeTime: 90, category: 'カフェ', budget: 2000, atmosphere: '静か', companion: '一人' };

(async () => {
  // ---------- I01-I04: 検索の後方互換 ----------
  const res1 = await send(SEARCH);
  check(Array.isArray(res1.results) && res1.results.length === 3, 'I01 検索で3件返る');
  const r0 = res1.results[0];
  const legacyOk = ['rank', 'name', 'score', 'category', 'requiredTime', 'budget', 'atmosphere', 'reason']
    .every(k => r0[k] !== undefined);
  check(legacyOk, 'I02 従来の8項目がすべて残っている（後方互換）');
  check(typeof r0.spotId === 'string' && r0.spotId.startsWith('spot_'), 'I03 spotId が追加されている');
  check(r0.feedback && ['good', 'empty', 'crowded'].every(k => typeof r0.feedback[k] === 'number')
    && Array.isArray(r0.comments), 'I04 feedback集計とcommentsが追加されている');

  const target = r0.spotId; // 以降このスポットに投票・コメントする

  // ---------- I05-I08: 投票 ----------
  const before = r0.feedback.good;
  const f1 = await send({ type: 'feedback', spotId: target, kind: 'good' });
  check(f1.ok === true && f1.feedback.good === before + 1, 'I05 good投票でカウント+1が返る');
  const f2 = await send({ type: 'feedback', spotId: target, kind: 'empty' });
  check(f2.ok === true && f2.feedback.good === before + 1, 'I06 別種別の投票でgoodは増えない');
  const fBad1 = await send({ type: 'feedback', spotId: 'spot_999', kind: 'good' });
  check(fBad1.ok === false && typeof fBad1.error === 'string', 'I07 不明spotIdはok:false');
  const fBad2 = await send({ type: 'feedback', spotId: target, kind: 'banana' });
  check(fBad2.ok === false, 'I08 不明kindはok:false');

  // ---------- I09-I11: コメント ----------
  const c1 = await send({ type: 'comment', spotId: target, user: '統合テスト', text: '結合テストからのコメント' });
  check(c1.ok === true && c1.commentCount >= 1, 'I09 コメント投稿がok:true');
  const cBad1 = await send({ type: 'comment', spotId: target, user: 'x', text: '' });
  check(cBad1.ok === false, 'I10 空コメントはok:false');
  const cBad2 = await send({ type: 'comment', spotId: target, user: 'x', text: 'あ'.repeat(201) });
  check(cBad2.ok === false, 'I11 201文字コメントはok:false');

  // ---------- I12: spotInfo ----------
  const info = await send({ type: 'spotInfo', spotId: target });
  check(info.ok === true && info.feedback.good === before + 1
    && info.comments.some(c => c.text === '結合テストからのコメント' && c.user === '統合テスト'),
    'I12 spotInfoで投票数とコメントが見える');

  // ---------- I13: 投票・コメントが「検索結果」にも共有される ----------
  const res2 = await send(SEARCH);
  const hit = res2.results.find(r => r.spotId === target);
  check(hit && hit.feedback.good === before + 1
    && hit.comments.some(c => c.text === '結合テストからのコメント'),
    'I13 再検索すると他ユーザーにも投票・コメントが見える');

  // ---------- I14-I16: 異常系でも落ちない ----------
  const unk = await send({ type: 'party', spotId: target });
  check(unk.ok === false, 'I14 不明typeはok:false');
  const garbage = JSON.parse(await sendLine('こんにちはサーバさん'));
  check(Array.isArray(garbage.results) && garbage.results.length === 0,
    'I15 壊れた入力は従来どおり空のresults');
  const res3 = await send(SEARCH);
  check(res3.results.length === 3, 'I16 異常入力の後も普通に検索できる（サーバ生存）');

  console.log('---- 結合テスト: PASS ' + passed + ' / FAIL ' + failed);
  process.exit(failed === 0 ? 0 : 1);
})().catch(e => { console.error('結合テスト実行エラー:', e.message); process.exit(1); });
