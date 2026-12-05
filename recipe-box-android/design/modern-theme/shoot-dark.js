const { chromium } = require('playwright');
(async () => {
  const dir = process.argv[2];
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1400, height: 1000 }, deviceScaleFactor: 2 });
  await p.goto('file://' + dir + '/mockups.html');
  await p.evaluate(() => {
    for (const id of ['card','books','settings','buttons']) document.querySelector('section#' + id).classList.add('dark');
    document.querySelectorAll('section.dark .bat').forEach(e => e.style.borderColor = '#F4F1EC');
    const sw = document.querySelector('section#settings .switch'); sw.classList.add('on');
    sw.closest('.row').querySelector('small').textContent = 'On';

    const dk = { '#FDEBE5':'#3A2620', '#E8EEFB':'#1F2740', '#EEE7F8':'#2C2238', '#E6F3EC':'#1C3026', '#FDF1DE':'#3A2D18' };
    const lt = { '#C94B2A':'#FF8E6C', '#4C6FD1':'#8FA6EC', '#9B6BD3':'#C3A0EE', '#3E9C6B':'#6CC596', '#E9972B':'#F2B65F' };
    const hex = c => '#' + c.match(/\d+/g).slice(0,3).map(n => (+n).toString(16).padStart(2,'0')).join('').toUpperCase();
    document.querySelectorAll('section#settings .sq').forEach(e => {
      const bg = hex(getComputedStyle(e).backgroundColor), fg = hex(getComputedStyle(e).color);
      if (dk[bg]) e.style.background = dk[bg]; if (lt[fg]) e.style.color = lt[fg];
    });
    const m = document.querySelector('section#settings .swatches div.on');
    m.style.background = 'linear-gradient(90deg,#F7F5F1 50%,#141312 50%) 0 0/100% 30% no-repeat, #F7F5F1'; m.style.color = '#1E1C19';
    const sws = document.querySelectorAll('section#buttons .swatch-row div');
    const pal = [['#F07450','Coral','Main actions'],['#3A2620','Coral tint','Soft buttons'],['#F4F1EC','Ink','Text, selected'],['#141312','Charcoal','Background'],['#1F1D1B','Graphite','Cards']];
    pal.forEach(([c,n,u],k) => { const i = sws[k].querySelector('i'); i.style.background = c; i.style.boxShadow = 'inset 0 0 0 1px #2E2B28'; sws[k].querySelector('b').textContent = n; sws[k].querySelector('span').textContent = u; });
    document.querySelector('section#buttons h1').textContent = 'Modern theme · Buttons & controls (dark)';
  });
  await p.evaluate(() => document.fonts.ready);
  const names = { card: '7-card-dark', books: '8-books-dark', settings: '9-settings-dark', buttons: '10-buttons-dark' };
  for (const [id, n] of Object.entries(names))
    await p.locator('section#' + id).screenshot({ path: `${dir}/modern-${n}.png` });
  await b.close();
})();
