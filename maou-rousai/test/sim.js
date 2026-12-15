// 数字の調整用:いろいろな遊び方の結末と、夜ごとの勇者の残り体力を出す
const E = require('../engine.js');
const pick = (s, order) => order.find(a => E.canClaim(s, a));
function play(p) {
  const s = E.create();
  while (!s.ending) {
    while (s.phase === 'claims') E.claim(s, p.claim(s));
    if (s.phase === 'award') E.giveAward(s, p.award(s));
    if (s.phase === 'visit' && p.visit) p.visit(s);
    E.night(s); E.nextDay(s);
  }
  return s;
}
const rnd = (seed => () => (seed = seed * 16807 % 2147483647) / 2147483647)(7);
const any = a => a[Math.floor(rnd() * a.length)];
const R = s => pick(s, ['r', 'a']), A = s => 'a', M = s => pick(s, ['m', 'a']);
const wake = s => { // 静かな部署を先に直す
  for (const k of ['lax', 'hide']) for (const d of s.depts) if (E.mood(d) === k) E.visit(s, d.id, k === 'lax' ? 'm' : 'a');
  for (const d of [...s.depts].sort((a, b) => a.gear - b.gear)) if (d.gear < 3) E.visit(s, d.id, 'r');
};
const late = n => s => { if (s.day >= n) wake(s); };
const random = { claim: s => any(['a', 'm', 'r'].filter(a => E.canClaim(s, a))), award: s => any(s.depts).id,
  visit: s => { while (s.budget && rnd() < .7) E.visit(s, any(s.depts).id, any(['a', 'm', 'r'])); } };
const P = {
  '補償だけ・0件を表彰': { claim: A, award: () => 'patrol' },
  '修理優先・0件を表彰': { claim: R, award: () => 'patrol' },
  '配置替え優先・0件を表彰': { claim: M, award: () => 'patrol' },
  '0件を表彰→4日目に気づく': { claim: R, award: () => 'patrol', visit: late(4) },
  '0件を表彰→5日目に気づく': { claim: R, award: () => 'patrol', visit: late(5) },
  '0件を表彰→6日目に気づく': { claim: R, award: () => 'patrol', visit: late(6) },
  '0件を表彰→7日目に気づく': { claim: R, award: () => 'patrol', visit: late(7) },
  '補償だけ→5日目に気づく': { claim: A, award: () => 'patrol', visit: late(5) },
  '門を表彰・見回りは放置': { claim: R, award: () => 'gate' },
  '門を表彰・直して回る': { claim: R, award: () => 'gate', visit: late(4) },
};
if (require.main === module) {
  for (const [k, p] of Object.entries(P)) {
    const s = play(p);
    console.log(s.ending.padEnd(6), k, '| 残り体力', s.nights.map(n => n.hp).join(' '), '| 申請', s.nights.map(n => n.total).join(' '), '| 審査', s.used.length);
  }
  const c = {};
  for (let i = 0; i < 20000; i++) { const s = play(random); c[s.ending] = (c[s.ending] || 0) + 1; }
  console.log('でたらめ2万回', c);
}
module.exports = { play, P, random };
