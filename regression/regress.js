// 回帰テスト: 仕様(採点規則)を独立に再実装し、SpotServer の出力と完全一致するか照合する。
// 使い方: node regress.js <port>
const net = require('net');
const fs = require('fs');
const PORT = parseInt(process.argv[2] || '8139', 10);

// ---- マスタ100件を読み、サーバ側 SpotData と同じ変換を適用 ----
const raw = JSON.parse(fs.readFileSync('spots.json', 'utf8'));
const CAT = {
  'カフェ':'カフェ','スイーツ':'カフェ',
  '定食':'食事','麺類':'食事','カレー':'食事','中華':'食事','焼肉':'食事',
  '韓国料理':'食事','イタリアン':'食事','洋食':'食事','ハンバーガー':'食事','牛丼':'食事','ベーカリー':'食事',
  '散歩':'散歩','神社仏閣':'散歩','娯楽':'娯楽（カラオケ・ゲーム等）','ショッピング':'買い物'
};
const ATMO = {'静か':'静か','カジュアル':'にぎやか','賑やか':'にぎやか'};
// 登録順(=配列順)を保持。サーバの SpotData.all() と同じ並び。
const SPOTS = raw.map((s, i) => ({
  order: i,
  name: s.name,
  category: CAT[s.category],
  oneWay: s.walkMinutes,
  stay: s.stayMinutes,
  minBudget: s.budget,
  atmospheres: [ATMO[s.atmosphere]],
}));

// ---- Recommender.java と同じ採点ロジックを再実装 ----
const BUDGET_SLIGHT_OVER_RATE = 1.2;
const TOP_N = 3;
function pairKey(a, b) { return a <= b ? a + '|' + b : b + '|' + a; }
const NEAR = new Set([
  pairKey('カフェ','勉強・作業'), pairKey('カフェ','食事'),
  pairKey('食事','娯楽（カラオケ・ゲーム等）'), pairKey('散歩','買い物'),
]);
function atmosphereIsAny(a){ return a == null || a.trim() === '' || a === 'こだわらない'; }

function scoreOne(req, sp) {
  const stay = sp.stay; // stayTime 未送信 → 推奨滞在で代用
  const requiredTime = sp.oneWay * 2 + stay;
  const margin = req.freeTime - requiredTime;
  if (margin < 0) return null;                                  // 足切り①
  if (sp.minBudget > req.budget * BUDGET_SLIGHT_OVER_RATE) return null; // 足切り②

  let cat;
  if (sp.category === req.category) cat = 35;
  else if (NEAR.has(pairKey(req.category, sp.category))) cat = 20;
  else cat = 0;

  let time;
  if (margin >= 30) time = 25; else if (margin >= 15) time = 20;
  else if (margin >= 5) time = 12; else time = 5;

  let bud;
  if (sp.minBudget <= Math.floor(req.budget / 2)) bud = 15;
  else if (sp.minBudget <= req.budget) bud = 10; else bud = 3;

  let atmo;
  if (atmosphereIsAny(req.atmosphere)) atmo = 8;
  else if (sp.atmospheres.length === 1 && sp.atmospheres[0] === req.atmosphere) atmo = 15;
  else if (sp.atmospheres.includes(req.atmosphere)) atmo = 10; else atmo = 0;

  const io = 3; // place 未送信 → 指定なし

  let travel;
  if (sp.oneWay <= 15) travel = 5; else if (sp.oneWay <= 30) travel = 4;
  else if (sp.oneWay <= 45) travel = 2; else travel = 1;

  return { sp, score: cat + time + bud + atmo + io + travel, requiredTime };
}

function recommend(req) {
  const cands = [];
  for (const sp of SPOTS) { const r = scoreOne(req, sp); if (r) cands.push(r); }
  cands.sort((a, b) => {
    if (a.score !== b.score) return b.score - a.score;          // ① 高い順
    if (a.sp.oneWay !== b.sp.oneWay) return a.sp.oneWay - b.sp.oneWay; // ② 片道短い順
    if (a.sp.minBudget !== b.sp.minBudget) return a.sp.minBudget - b.sp.minBudget; // ③ 予算安い順
    return a.sp.order - b.sp.order;                             // ④ 登録順(安定)
  });
  return cands.slice(0, TOP_N);
}

// ---- サーバへ問い合わせ ----
function ask(req) {
  return new Promise((res, rej) => {
    const s = net.connect(PORT, '127.0.0.1', () => s.write(JSON.stringify(req) + '\n'));
    let b = ''; s.on('data', d => b += d);
    s.on('end', () => { try { res(JSON.parse(b.trim())); } catch (e) { rej(e); } });
    s.on('error', rej);
  });
}

// ---- テスト条件を網羅生成 ----
const CATS = ['カフェ','食事','勉強・作業','散歩','買い物','娯楽（カラオケ・ゲーム等）'];
const ATMOS = ['静か','にぎやか','こだわらない'];
const TIMES = [30, 40, 60, 90, 120, 180];
const BUDGETS = [0, 500, 600, 1000, 1500, 2000, 3000];

(async () => {
  let total = 0, pass = 0;
  const fails = [];
  for (const category of CATS)
  for (const atmosphere of ATMOS)
  for (const freeTime of TIMES)
  for (const budget of BUDGETS) {
    const req = { freeTime, category, budget, atmosphere, companion: '一人' };
    const expected = recommend(req);
    const got = await ask(req);
    total++;

    // 照合: 件数・順位・名前・点数・必要時間
    const gotR = got.results || [];
    let ok = gotR.length === expected.length;
    if (ok) {
      for (let i = 0; i < expected.length; i++) {
        const e = expected[i], g = gotR[i];
        if (g.rank !== i + 1 || g.name !== e.sp.name || g.score !== e.score
            || g.requiredTime !== e.requiredTime
            || g.category !== e.sp.category || g.budget !== e.sp.minBudget) { ok = false; break; }
      }
    }
    // 付随する不変条件
    if (ok) {
      if (gotR.length > 3) ok = false;
      for (let i = 1; i < gotR.length; i++) if (gotR[i].score > gotR[i-1].score) ok = false;
      for (const g of gotR) if (g.score < 0 || g.score > 100) ok = false;
    }

    if (ok) pass++;
    else fails.push({ req,
      expected: expected.map(e => `${e.sp.name}(${e.score})`),
      got: gotR.map(g => `${g.name}(${g.score})`) });
  }

  console.log(`\n=== 回帰テスト結果 ===`);
  console.log(`条件総数: ${total} / 合格: ${pass} / 不合格: ${fails.length}`);
  if (fails.length) {
    console.log('\n--- 不合格ケース(最大20件) ---');
    fails.slice(0, 20).forEach(f => {
      console.log(`COND ${JSON.stringify(f.req)}`);
      console.log(`  expected: ${JSON.stringify(f.expected)}`);
      console.log(`  got     : ${JSON.stringify(f.got)}`);
    });
    process.exit(1);
  } else {
    console.log('全条件で SpotServer の出力が仕様再実装と完全一致しました。');
    process.exit(0);
  }
})();
