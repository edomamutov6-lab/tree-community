# Руководство пользователя: исходник и сборка PDF

- `USER_GUIDE.md` — текст руководства (картинки из `../screenshots/`).
- `style.css` — вид страниц A4 для печати.
- `pdf.js` — печать HTML в PDF через Chromium (Playwright).

Сборка (нужны pandoc и Node.js с Playwright):
```
pandoc USER_GUIDE.md -s --css style.css -o guide.html
node pdf.js "$PWD/guide.html" ../UserGuide.pdf
```
Готовый файл: [`docs/UserGuide.pdf`](../UserGuide.pdf) (10 страниц, версия 1.1.0).
