const test = require('node:test'), assert = require('node:assert');
const E = require('../engine.js'), { CLAIMS, DEPTS } = require('../data.js');
const { play, P, random } = require('./sim.js');

test('申請は15件、部署は5つ、各部署3件ずつ', () => {
  assert.equal(CLAIMS.length, 15); assert.equal(DEPTS.length, 5);
  for (const d of DEPTS) assert.equal(CLAIMS.filter(c => c.dept === d.id).length, 3);
  for (const c of CLAIMS) for (const k of ['who', 'kind', 'text', 'wish', 'a', 'm', 'r']) assert.ok(c[k], c.id + k);
});

test('3つの結末すべてに届く', () => {
  assert.equal(play(P['補償だけ・0件を表彰']).ending, 'fall');
  assert.equal(play(P['門を表彰・見回りは放置']).ending, 'king');
  assert.equal(play(P['門を表彰・直して回る']).ending, 'stand');
});

test('0件の部署を表彰しても、4日目に気づけば城を守れる', () => {
  assert.equal(play(P['0件を表彰→4日目に気づく']).ending, 'stand');
});

test('1日目から、見回り課だけが「1分・体力そのまま」で通られている', () => {
  const s = E.create();
  while (s.phase === 'claims') E.claim(s, 'a');
  const n = E.night(s), p = n.rooms.find(r => r.id === 'patrol');
  assert.deepEqual([p.reached, p.dmg, p.min, p.rep], [true, 0, 1, 0]);
  for (const r of n.rooms) if (r.id !== 'patrol') assert.ok(r.rep > 0);
});

test('0件を表彰すると、ほかの部署の届け出も数日で0になる', () => {
  const s = play(P['補償だけ・0件を表彰']);
  assert.equal(s.nights[5].total, 0);
  assert.ok(s.nights[5].hp > s.nights[3].hp);
});

test('でたらめに5万回遊んでも、行き止まりも予算の赤字も無い', () => {
  for (let i = 0; i < 50000; i++) {
    const s = E.create(); let guard = 0;
    while (!s.ending) {
      assert.ok(++guard < 200);
      while (s.phase === 'claims') {
        assert.ok(E.canClaim(s, 'a'), '補償は必ず選べる');
        assert.ok(E.claim(s, random.claim(s)));
      }
      if (s.phase === 'award') assert.ok(E.giveAward(s, random.award(s)));
      if (s.phase === 'visit') random.visit(s);
      assert.ok(s.budget >= 0);
      assert.ok(E.night(s));
      for (const d of s.depts) assert.ok(d.will >= 0 && d.will <= 3 && d.gear >= 0 && d.gear <= 3);
      E.nextDay(s);
    }
    assert.equal(s.nights.length, 7);
  }
});
