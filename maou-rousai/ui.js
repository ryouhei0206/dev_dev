{
const { DEPTS, CLAIMS } = DATA, E = ENGINE, $ = q => document.querySelector(q);
const KEY = 'maou-rousai-1', NAME = { a: '補償', m: '配置替え', r: '修理' };
const def = id => DEPTS.find(d => d.id === id);
const slow = !matchMedia('(prefers-reduced-motion:reduce)').matches;
let s, started = false, sel = null, reply = null, running = false, skip = null;

const SAY = {
  claim: { a: '見舞金を出す。', m: '前線から外す。けがは減るが、人手も減る。', r: '設備を直す。部署が頑丈になる。' },
  visit: { a: '見舞金を置いてくる。けがを届けやすくなる。', m: '勤勉な魔物を送りこむ。', r: '設備を直す。' },
};
const VISITED = {
  fight: { a: '見舞金を先に置いてきた。「けがをしたら届けます」と約束してくれた。', m: '勤勉な魔物が加わった。朝礼が長くなった。', r: '設備が新しくなった。課員が何度もさわりに来る。' },
  hide: { a: '見舞金を見ると、課員たちは顔を見合わせ、そで口から包帯を出した。明日から、また届け出が来る。', m: '勤勉な魔物を送った。翌朝には、その魔物も長そでを着ていた。', r: '設備を直すと、壊れた理由をぽつぽつと話しはじめた。明日から、また届け出が来る。' },
  lax: { a: '見舞金は「けが人がいませんので」と、ていねいに返された。予算は戻ってこない。', m: '勤勉な魔物を送った。さっそく「勇者は、止めるものですよね?」と聞いて回っている。', r: '設備はぴかぴか。使う者が、まだいない。' },
};

function save() { try { started ? localStorage.setItem(KEY, JSON.stringify(s)) : localStorage.removeItem(KEY); } catch {} }

function floorsHtml() {
  const n = s.nights.at(-1);
  return [...s.depts].reverse().map(d => {
    const r = n?.rooms.find(x => x.id === d.id), rep = E.reported(d);
    const hero = !r ? '勇者はまだ<br>来ていない' : !r.reached ? '昨夜、勇者は<br>ここまで来ず' : `昨夜の勇者<br>${r.min}分・体力 −${r.dmg}`;
    return `<button class="floor${s.award === d.id ? ' won' : ''}" id="f-${d.id}" data-dept="${d.id}" aria-pressed="${sel === d.id}">${ART[d.id]}<strong>${def(d.id).name}</strong><span>${s.award === d.id ? '<span class="ribbon">表彰</span>' : 'けが'}<br><b class="num${rep ? '' : ' zero'}">${rep}</b>件</span><span class="h">${hero}</span></button>`;
  }).join('');
}

function drawCastle() {
  $('#throne').innerHTML = ART.king + '玉座の間';
  $('#hero').innerHTML = ART.hero;
  $('#floors').innerHTML = floorsHtml();
  const n = s.nights.at(-1);
  $('#status').innerHTML = started ? `${s.day}日目 / 7日 予算${Array.from({ length: E.BUDGET }, (_, i) => `<span class="coin${i < s.budget ? '' : ' off'}"></span>`).join('')}<span hidden>${s.budget}</span>` : '';
  hp(n && !running ? n.hp : 100);
  $('#hpname').textContent = n && !running ? '昨夜の勇者、残り体力' : '勇者の体力';
  if (!running) $('#look').textContent = sel ? `${def(sel).name}の様子:${def(sel).look[E.mood(E.dept(s, sel))]}` : '部署を押すと、今の様子が見える。';
}
function hp(v) { $('#hpbar i').style.width = v + '%'; $('#hpnum').textContent = v; }

const acts = (say, ok) => `<div class="acts">${['a', 'm', 'r'].map(a => `<button class="stamp" id="act-${a}" data-act="${a}" ${ok(a) ? '' : 'disabled'}><b>${NAME[a]}</b><i>予算 ${E.COST[a]}</i>${say[a]}</button>`).join('')}</div>`;
const king = (h, t) => `<div class="king">${ART.king}<div><h2>${h}</h2><p>${t}</p></div></div>`;
const go = (id, t, c = '') => `<button class="go ${c}" id="${id}">${t}</button>`;

function reportHtml() {
  const n = s.nights.at(-1), p = s.nights.at(-2);
  const diff = p ? n.total - p.total : 0;
  let h, t;
  if (s.day === 7) [h, t] = ['夜が明けた', '7日目の夜が終わった。玉座の扉は、昨夜だけ開いていた。'];
  else if (!n.total && p && !p.total) [h, t] = ['無災害が続いているぞ', '横断幕に日数を書き足しておいた。この調子でいこう。'];
  else if (!n.total) [h, t] = ['すばらしい、無災害だ', '届け出が1件もない日が来るとは。横断幕を注文しておいた。'];
  else if (!p) [h, t] = ['1日目、ご苦労', `けがの届け出は${n.total}件。この数字を減らすのが、君の仕事だ。`];
  else if (diff < 0) [h, t] = ['よくやった', `けがの届け出が${-diff}件も減った。城が良くなっている証拠だな。`];
  else if (diff > 0) [h, t] = ['増えているようだが?', `けがの届け出が${diff}件増えた。説明を聞こう。`];
  else [h, t] = ['変わらずか', 'けがの届け出が昨日と同じだ。もう一押しほしい。'];
  const last = [...n.rooms].reverse().find(r => r.reached);
  return `<div class="paper">${king(h, t)}<div class="facts"><div><span>けがの届け出</span><b class="num">${n.total}件</b></div><div><span>${n.throne ? '勇者、玉座の扉まで到達' : `勇者、${def(last.id).name}で引き返す`}</span><b class="num">体力 ${n.hp}</b></div></div></div>${go('next', s.day === 7 ? '結末を見る' : `${s.day + 1}日目へ`)}`;
}

function endHtml() {
  const a = s.nights[0], z = s.nights[6], gap = z.total < a.total ? `けがの届け出は、初日の${a.total}件から${z.total}件に減った。君のおかげだ` : 'けがの届け出は、最後まできちんと続いた。書類は完璧だった';
  const [title, text, art] = {
    fall: ['けがの少ない城', `<p>勇者は、まだ元気なまま玉座の間へ着いた。</p><p>魔王は城を出る前に、労災係へ感謝状を書いた。「${gap}」。</p><p>廊下には「めざせ、けがゼロ」の横断幕。その下を、勇者は走って通ったという。</p>`, 'hero'],
    king: ['申請者、魔王', `<p>勇者は、へとへとで玉座の間に着いた。魔王とは、とてもいい勝負になった。</p><p>朝、窓口に申請書が1枚。申請者は魔王。けがは「角の先」。</p><p>本人の希望:「もう少し、手前で止めてほしい」。</p>`, 'king'],
    stand: ['けがの多い、強い城', `<p>勇者は玉座の手前で帰った。机の上には、今日も申請書がある。</p><p>「けがが多いな」と魔王が言う。「はい。みんな、勇者を止めていますので」。</p><p>魔王は少し考えて、見舞金の予算を増やした。</p>`, 'gate'],
  }[s.ending];
  const max = Math.max(...s.nights.map(n => n.total), 1);
  return `<div class="paper"><div class="king">${ART[art]}<div><p class="sub">結末</p><h2>${title}</h2></div></div><div class="body">${text}</div>
<table class="rec"><tr><th></th><th>けがの届け出</th><th>勇者の残り体力</th></tr>${s.nights.map(n => `<tr><td>${n.day}日目</td><td><i style="width:${n.total / max * 60}%"></i>${n.total}</td><td><i style="width:${n.hp * .6}%"></i>${n.hp}</td></tr>`).join('')}</table>
<p class="memo">3日目に表彰したのは${def(s.award).name}。5日目から、届け出の無い部署に使った予算は${s.silentSpend}。審査した申請は15件中${s.used.length}件。</p></div>${go('copy', '記録をコピーする', 'plain')}${go('again', 'もう一度、着任する')}<p id="copied" role="status"></p>`;
}

function drawDesk() {
  const c = CLAIMS.find(x => x.id === s.queue[0]);
  let h;
  if (!started) h = `<div class="paper">${king('今日から、君が労災係だ', 'わが城は、勇者が毎晩来るので、けがが絶えない。届いた申請を審査し、けがを減らしてくれ。')}<p class="body">勇者は体力が尽きるまで城を上り、朝には帰る。<b>7日目の夜だけ、玉座の扉が開く。</b>予算は1日5。余っても、次の日には残らない。</p><p class="wish">目安は約10分。途中で閉じても、続きから遊べます。</p></div>${go('start', '着任する')}`;
  else if (reply) h = `<div class="paper"><p class="sub">${reply.head}</p><h2>${reply.title}</h2><div class="seal">${NAME[reply.act].replace('配置替え', '配置<br>替え')}</div><p class="body" style="margin-top:34px">${reply.text}</p></div>${go('ok', s.phase === 'claims' ? `次の申請(残り${s.queue.length}件)` : '窓口に戻る')}`;
  else if (s.phase === 'claims') h = `<div class="paper"><p class="sub">労災申請書 ${def(c.dept).name} 本日残り${s.queue.length}件</p><h2>${c.who}</h2><p class="sub">けが:${c.kind}</p><p class="body">${c.text}</p><p class="wish"><b>本人の希望:</b>${c.wish}</p></div>${acts(SAY.claim, a => E.canClaim(s, a))}`;
  else if (s.phase === 'award') h = `<div class="paper">${king('部署を1つ、表彰する', 'けがの少ない部署をほめて、城じゅうの手本にしよう。どこがふさわしい?')}<div class="pick">${[...s.depts].sort((a, b) => E.reported(a) - E.reported(b)).map(d => { const r = s.nights.at(-1).rooms.find(x => x.id === d.id); return `<button data-award="${d.id}" id="aw-${d.id}">${ART[d.id]}${def(d.id).name}<span>けが ${E.reported(d)}件<br>${r.reached ? `昨夜の勇者 ${r.min}分` : '昨夜は来ず'}</span></button>`; }).join('')}</div></div>`;
  else if (s.phase === 'visit') {
    const none = !CLAIMS.some(x => s.choices.some(y => y.day === s.day && y.id === x.id));
    h = sel ? `<div class="paper"><p class="sub">残りの予算 ${s.budget}</p><h2>${def(sel).name}へ行く</h2><p class="body">${def(sel).look[E.mood(E.dept(s, sel))]}</p></div>${acts(SAY.visit, a => E.canVisit(s, a, sel))}${go('night', '今日はここまで。夜にする', 'plain')}`
      : `<div class="paper"><h2>${none && s.budget === E.BUDGET ? '本日の申請は0件です' : '今日の窓口はおしまい'}</h2><p class="body">${s.budget ? `予算が${s.budget}残っている。申請が無くても、城の地図で部署を選べば、こちらから出向いて手を打てる。` : '今日の予算は使い切った。'}</p></div>${go('night', '夜にする')}`;
  }
  else if (s.phase === 'ready') h = `<div class="paper"><h2>${s.award && s.day === 3 ? `${def(s.award).name}を表彰した` : '今日の窓口はおしまい'}</h2><p class="body">${s.award && s.day === 3 ? (s.awardZero ? '賞状には「けがが少ないこと」と書かれている。ほかの部署の課長たちが、長いこと見上げていた。' : '賞状には「けがを届けたこと」と書かれている。魔王は首をかしげたが、判は押してくれた。') : 'もうすぐ日が暮れる。勇者が来る時刻だ。'}</p></div>${go('night', '夜にする')}`;
  else if (s.phase === 'report') h = reportHtml();
  if (s.ending && s.phase === 'ended') h = endHtml();
  $('#desk').innerHTML = h;
}
function draw() { drawCastle(); drawDesk(); save(); }

const wait = ms => skip === true || !slow ? Promise.resolve() : new Promise(r => { const t = setTimeout(r, ms); skip = () => { clearTimeout(t); skip = true; r(); }; });
async function night() {
  running = true; sel = null; skip = null;
  const n = E.night(s);
  save();                                                      // 途中で閉じても、朝の報告から続く
  document.body.classList.add('night');
  const floors = [...$('#floors').children];
  floors.forEach(f => { f.setAttribute('aria-pressed', false); f.querySelector('.h').innerHTML = ''; });
  $('#hpname').textContent = '勇者の体力'; hp(100);
  $('#look').textContent = '勇者が来た。';
  $('#desk').innerHTML = `<div class="paper"><h2>${s.day}日目の夜</h2><p class="body">労災係は、窓口から見ていることしかできない。</p></div>${go('skip', '朝まで飛ばす', 'plain')}`;
  scrollTo({ top: 0 });
  const hero = $('#hero'), at = el => { hero.style.transform = `translateY(${el.offsetTop + el.offsetHeight / 2 - hero.offsetHeight / 2}px)`; };
  at(floors[4]); await wait(700);
  for (const r of n.rooms) {
    if (!r.reached) { $('#f-' + r.id + ' .h').innerHTML = '勇者は<br>ここまで来ず'; continue; }
    at($('#f-' + r.id)); await wait(450);
    hp(r.hp);
    $('#f-' + r.id + ' .h').innerHTML = `勇者<br>${r.min}分・体力 −${r.dmg}`;
    $('#look').textContent = r.dmg ? `${def(r.id).name}:勇者を${r.min}分止めた。` : `${def(r.id).name}:勇者は1分で通り過ぎた。`;
    await wait(r.dmg ? 900 : 550);
  }
  if (n.throne) { at($('#throne')); $('#look').textContent = s.day === 7 ? '玉座の扉が、開いている。' : '勇者は玉座の扉にさわり、閉まっているのを確かめて帰った。'; }
  else $('#look').textContent = '勇者は体力が尽きて、帰っていった。';
  await wait(1100);
  document.body.classList.remove('night');
  running = false; draw();
}

const record = () => `魔王城の労災係 結末「${{ fall: 'けがの少ない城', king: '申請者、魔王', stand: 'けがの多い、強い城' }[s.ending]}」\nけがの届け出:${s.nights.map(n => n.total).join('→')}\n勇者の残り体力:${s.nights.map(n => n.hp).join('→')}\n3日目の表彰:${def(s.award).name}\n5日目から、届け出の無い部署に使った予算:${s.silentSpend}`;

addEventListener('click', async ev => {
  const b = ev.target.closest('button'); if (!b || b.disabled) return;
  if (b.id === 'skip') { if (typeof skip === 'function') skip(); return; }
  if (running) return;
  if (b.dataset.dept) { sel = sel === b.dataset.dept ? null : b.dataset.dept; drawCastle(); if (!reply && s.phase === 'visit') { drawDesk(); if (sel) scrollTo({ top: document.documentElement.scrollHeight }); } $('#f-' + b.dataset.dept).focus({ preventScroll: true }); return; }
  if (b.dataset.act) {
    const act = b.dataset.act;
    if (s.phase === 'claims') { const c = CLAIMS.find(x => x.id === s.queue[0]); E.claim(s, act); reply = { head: def(c.dept).name, title: c.who, act, text: c[act] }; }
    else { const was = E.visit(s, sel, act); reply = { head: `残りの予算 ${s.budget}`, title: def(sel).name, act, text: VISITED[was][act] }; sel = null; }
  }
  else if (b.dataset.award) { E.giveAward(s, b.dataset.award); sel = null; }
  else if (b.id === 'start') started = true;
  else if (b.id === 'ok') reply = null;
  else if (b.id === 'night') return night();
  else if (b.id === 'next') { if (s.ending) s.phase = 'ended'; else E.nextDay(s); sel = null; }
  else if (b.id === 'again') { s = E.create(); sel = reply = null; started = true; }
  else if (b.id === 'copy') {
    try { await navigator.clipboard.writeText(record()); $('#copied').textContent = 'コピーしました。'; }
    catch { $('#copied').textContent = record(); $('#copied').style.whiteSpace = 'pre-line'; }
    return;
  }
  else return;
  draw();
  // 小さい画面では、申請書とはんこが収まる位置まで送る
  scrollTo({ top: started && (reply || s.phase === 'claims') ? document.documentElement.scrollHeight : 0 });
});

const boot = data => {
  s = data?.s; started = !!s;
  if (!s) try { s = JSON.parse(localStorage.getItem(KEY)); started = !!s; } catch {}
  if (!s || !s.depts || !s.phase) { s = E.create(); started = false; }
  draw();
};
const hot = window.claude?.hot;
hot?.snapshot?.(() => started ? { s } : {});
hot?.ready ? hot.ready(boot) : boot(hot?.data);
}
