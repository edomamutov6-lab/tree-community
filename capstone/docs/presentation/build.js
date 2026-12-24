// Собирает PDF: node build.js [файл.pdf]. Нужен playwright (Chromium).
// Скриншоты берутся из shots/*.png: замените файл с тем же именем и запустите ещё раз.
const { chromium } = require('playwright');
const path = require('path');
(async () => {
  const out = process.argv[2] || path.join(__dirname, 'Presentation.pdf');
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 1280, height: 720 } });
  await page.goto('file://' + path.join(__dirname, 'slides.html'), { waitUntil: 'load' });
  await page.emulateMedia({ media: 'screen' }); // у WebSlides свои стили печати, они ломают слайды
  await page.evaluate(() => document.fonts.ready);
  // проверка: ничего не вылезает за края слайда и карточек, все картинки на месте
  const bad = await page.evaluate(() => {
    const r = [];
    document.querySelectorAll('section.slide').forEach((s, n) => {
      const b = s.getBoundingClientRect();
      s.querySelectorAll('h1,h2,h3,p,li,pre,td,.card').forEach(e => {
        const q = e.getBoundingClientRect();
        if (q.right > b.right - 30 || q.bottom > b.bottom - 14 || q.left < b.left) r.push(`слайд ${n + 1}: за краем «${e.textContent.trim().slice(0, 50)}»`);
        if (e.scrollWidth > e.clientWidth + 1 && getComputedStyle(e).display !== 'inline') r.push(`слайд ${n + 1}: широкий текст «${e.textContent.trim().slice(0, 50)}»`);
        if (e.matches('.card') && !e.matches('.crop') && e.scrollHeight > e.clientHeight + 1) r.push(`слайд ${n + 1}: карточка переполнена «${e.textContent.trim().slice(0, 50)}»`);
      });
    });
    document.querySelectorAll('img').forEach(i => { if (!i.naturalWidth) r.push('нет картинки ' + i.src); });
    return r;
  });
  bad.forEach(x => console.log('!', x));
  await page.pdf({ path: out, printBackground: true, preferCSSPageSize: true });
  await browser.close();
  console.log('готово:', out);
})();
