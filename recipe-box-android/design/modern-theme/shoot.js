const { chromium } = require('playwright');
(async () => {
  const dir = process.argv[2];
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1400, height: 1000 }, deviceScaleFactor: 2 });
  await p.goto('file://' + dir + '/mockups.html');
  await p.evaluate(() => document.fonts.ready);
  const names = { 'home-light': '1-home', 'card': '2-card', 'books': '3-books', 'settings': '4-settings', 'home-dark': '5-home-dark', 'buttons': '6-buttons' };
  for (const [id, n] of Object.entries(names)) {
    await p.locator('section#' + id).screenshot({ path: `${dir}/modern-${n}.png`, omitBackground: true });
  }
  await b.close();
})();
