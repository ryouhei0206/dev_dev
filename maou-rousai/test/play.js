// 実際の画面をスマホ幅で最後まで操作する。使い方:node test/play.js [画像の保存先]
const { chromium } = require('playwright'), path = require('path'), assert = require('assert');
const out = process.argv[2], url = 'file://' + path.resolve(__dirname, '../index.html');
const PLANS = {
  fall: { claim: ['a'], award: 'patrol', visits: () => [] },
  king: { claim: ['r', 'a'], award: 'gate', visits: () => [] },
  stand: { claim: ['r', 'a'], award: 'patrol', visits: d => d >= 4 ? [['patrol', 'm'], ['gate', 'a'], ['trap', 'a'], ['kitchen', 'a'], ['vault', 'a'], ['gate', 'r'], ['vault', 'r'], ['kitchen', 'r'], ['patrol', 'r']] : [] },
};
(async () => {
  const br = await chromium.launch();
  for (const [want, plan] of Object.entries(PLANS)) for (const [w, h] of want === 'fall' ? [[360, 740], [390, 844], [1100, 800]] : [[390, 844]]) {
    const p = await br.newPage({ viewport: { width: w, height: h } }), errs = [];
    p.on('pageerror', e => errs.push(e.message));
    await p.goto(url);
    const shot = n => out && p.screenshot({ path: `${out}/${want}-${w}-${n}.png`, fullPage: true });
    const fit = async () => assert.ok(await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth), '横にはみ出した');
    await shot('0title'); await p.click('#start');
    for (let d = 1; d <= 7; d++) {
      while (await p.$('.paper .wish')) {
        if (d === 1) await shot('1claim');
        for (const a of plan.claim) if (await p.$(`#act-${a}:not([disabled])`)) { await p.click('#act-' + a); break; }
        await p.waitForSelector('.seal'); if (d === 1) await shot('2stamp');
        await fit(); await p.click('#ok');
      }
      if (d === 3) { await shot('3award'); await p.click('#aw-' + plan.award); await shot('4awarded'); }
      if (d === 4) await shot('5visit');
      if (d === 2) { await p.reload(); await p.click('#f-patrol'); await shot('6look'); }  // 途中で読み直しても続く
      for (const [id, a] of plan.visits(d)) {
        if ((await p.getAttribute('#f-' + id, 'aria-pressed')) !== 'true') await p.click('#f-' + id);
        if (await p.$(`#act-${a}:not([disabled])`)) { if (d === 4) await shot('7go'); await p.click('#act-' + a); await p.click('#ok'); }
      }
      await p.click('#night');
      if (d === 4 && w === 390) { await p.waitForTimeout(2600); await shot('8night'); }
      await p.click('#skip', { timeout: 5000 });
      await p.waitForSelector('#next'); await fit();
      if ([1, 5].includes(d)) await shot('9report' + d);
      await p.click('#next');
    }
    const got = await p.evaluate(() => JSON.parse(localStorage.getItem('maou-rousai-1')).ending);
    await fit(); await shot('end');
    console.log(want, w, '→', got); assert.equal(got, want); assert.deepEqual(errs, []);
    await p.click('#again'); assert.ok(await p.$('.paper .wish'));
    await p.close();
  }
  await br.close();
})().catch(e => { console.error(e); process.exit(1); });
