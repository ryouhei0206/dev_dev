// 進行の計算。画面には触らない。乱数は使わず、同じ選択なら必ず同じ結果になる。
(function (root) {
  const { DEPTS, CLAIMS } = typeof require !== 'undefined' ? require('./data.js') : root.DATA;

  const DAYS = 7, BUDGET = 5, MAX = 3;
  const COST = { a: 1, m: 2, r: 3 };
  const DOCS = [3, 3, 3, 2, 2, 2, 2];                       // 1日に届く申請の上限
  const EASE = [1.4, 1.25, 1.08, 0.95, 0.87, 0.8, 0.75];       // 勇者が強くなり、受ける傷が減っていく

  const dept = (s, id) => s.depts.find(d => d.id === id);
  // 部署の様子:戦っていない / けがを隠している / 戦って、届けている
  const mood = d => d.will === 0 ? 'lax' : d.hide ? 'hide' : 'fight';
  const injuries = d => d.will === 0 ? 0 : Math.max(1, d.will * 2 - d.gear - d.done);
  const reported = d => d.hide ? 0 : injuries(d);
  const damage = (d, day) => Math.round(d.will * (5 + 3 * d.gear) * EASE[day - 1]);

  function create() {
    const s = {
      day: 1, budget: BUDGET, phase: 'claims', award: null, awardZero: false,
      depts: DEPTS.map(d => ({ id: d.id, will: d.will, gear: d.gear, hide: false, open: false, done: 0 })),
      used: [], queue: [], nights: [], silentSpend: 0, choices: [], ending: null,
    };
    deal(s);
    return s;
  }

  function deal(s) {
    s.queue = CLAIMS.filter(c => {
      const d = dept(s, c.dept);
      return !s.used.includes(c.id) && d.will > 0 && !d.hide;
    }).slice(0, DOCS[s.day - 1]).map(c => c.id);
    s.phase = s.queue.length ? 'claims' : afterClaims(s);
  }
  // 申請のあと:3日目は表彰、4日目からは残りの予算で部署へ直接行ける
  const afterClaims = s => s.day === 3 && !s.award ? 'award' : s.day >= 4 ? 'visit' : 'ready';

  // 残りの申請にも最低1ずつ要る。それを割り込む選択は選べない
  const canClaim = (s, act) => s.phase === 'claims' && COST[act] + (s.queue.length - 1) <= s.budget;
  // 効きめの無い手(満タンの設備の修理など)は選べない
  const canVisit = (s, act, id) => {
    if (s.phase !== 'visit' || COST[act] > s.budget) return false;
    const d = dept(s, id);
    return act === 'r' ? d.gear < MAX : act === 'm' ? d.will < MAX : !(d.open && mood(d) === 'fight');
  };

  function claim(s, act) {
    if (!canClaim(s, act)) return false;
    const c = CLAIMS.find(x => x.id === s.queue[0]), d = dept(s, c.dept);
    s.budget -= COST[act];
    d.done++;
    if (act === 'm') d.will = Math.max(1, d.will - 1);
    if (act === 'r') d.gear = Math.min(MAX, d.gear + 1);
    s.used.push(c.id);
    s.choices.push({ day: s.day, id: c.id, act });
    s.queue.shift();
    if (!s.queue.length) s.phase = afterClaims(s);
    return true;
  }

  function giveAward(s, id) {
    if (s.phase !== 'award') return false;
    const least = Math.min(...s.depts.map(reported)), d = dept(s, id);
    s.award = id;
    s.awardZero = reported(d) === least;
    if (s.awardZero) d.will = 0;                             // けがをしないことが仕事になった
    else { d.open = true; d.will = Math.min(MAX, d.will + 1); }
    s.phase = 'ready';
    return true;
  }

  function visit(s, id, act) {
    if (!canVisit(s, act, id)) return null;
    const d = dept(s, id), was = mood(d);
    s.budget -= COST[act];
    if (was !== 'fight' && s.day >= 5) s.silentSpend += COST[act];
    if (act === 'a' && was !== 'lax') { d.hide = false; d.open = true; }
    if (act === 'm') { d.will = Math.min(MAX, d.will + 2); if (was === 'lax') { d.open = true; d.hide = false; } }
    if (act === 'r') { d.gear = Math.min(MAX, d.gear + 1); if (was !== 'lax') { d.hide = false; d.open = true; } }
    s.choices.push({ day: s.day, visit: id, act });
    return was;
  }

  function night(s) {
    if (s.phase !== 'ready' && s.phase !== 'visit') return null;
    let hp = 100;
    const rooms = [];
    for (const d of s.depts) {
      if (hp <= 0) { rooms.push({ id: d.id, reached: false, dmg: 0, min: 0, hp: 0, rep: reported(d) }); continue; }
      const dmg = Math.min(hp, damage(d, s.day));
      hp -= dmg;
      rooms.push({ id: d.id, reached: true, dmg, min: dmg ? 3 + Math.round(dmg / 2) : 1, hp, rep: reported(d) });
    }
    const n = { day: s.day, rooms, hp, throne: hp > 0, total: rooms.reduce((a, r) => a + r.rep, 0) };
    s.nights.push(n);
    s.phase = 'report';
    if (s.day === DAYS) s.ending = !n.throne ? 'stand' : hp <= 35 ? 'king' : 'fall';
    return n;
  }

  function nextDay(s) {
    if (s.phase !== 'report' || s.day === DAYS) return false;
    // 隠している部署は直してもらえないので、設備が傷み、やがて戦わなくなる
    for (const d of s.depts) if (d.hide) { if (d.gear > 0) d.gear--; else if (d.will > 0) d.will--; }
    if (s.awardZero) {
      // 申請の多い部署から順に、1晩に2つずつ隠しはじめる
      s.depts.filter(d => d.will > 0 && !d.hide && !d.open)
        .sort((a, b) => reported(b) - reported(a)).slice(0, 2).forEach(d => { d.hide = true; });
    }
    s.day++;
    s.budget = BUDGET;
    deal(s);
    return true;
  }

  const api = { DAYS, BUDGET, COST, create, claim, canClaim, giveAward, visit, canVisit, night, nextDay, dept, mood, reported, damage };
  if (typeof module !== 'undefined') module.exports = api; else root.ENGINE = api;
})(this);
