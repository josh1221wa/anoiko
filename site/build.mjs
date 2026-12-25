// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Joshua Varghese Thomji
//
// Assembles the website into site/build/. Fonts, the wall drawing and the privacy
// policy come from their one source in the repository, so they can't drift apart.
// Usage: node site/build.mjs
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const site = path.dirname(fileURLToPath(import.meta.url));
const root = path.join(site, '..');
const out = path.join(site, 'build');
const read = (...p) => fs.readFileSync(path.join(root, ...p), 'utf8');

fs.rmSync(out, { recursive: true, force: true });
fs.mkdirSync(path.join(out, 'fonts'), { recursive: true });
for (const f of ['index.html', 'style.css', 'wall.js', 'icon.svg', 'social.png']) fs.copyFileSync(path.join(site, f), path.join(out, f));

const fontDir = path.join(root, 'shared/ui/src/commonMain/composeResources/font');
for (const f of fs.readdirSync(fontDir)) fs.copyFileSync(path.join(fontDir, f), path.join(out, 'fonts', f));
for (const f of ['Inter-OFL.txt', 'Literata-OFL.txt']) {
  fs.copyFileSync(path.join(root, 'third_party/fonts', f), path.join(out, 'fonts', f));
}

const data = /^const DATA = (\{.*\});\r?$/m.exec(read('design', 'wall-by-day.html'));
if (!data) throw new Error('No wall data found in design/wall-by-day.html');
fs.writeFileSync(path.join(out, 'wall-data.js'), `window.WALL_DATA = ${data[1]};\n`);

// The same simple Markdown the app's PolicyText reads: headings, paragraphs, lists, bold.
const escapeHtml = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const inline = (s) => escapeHtml(s).replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
const policy = read('PRIVACY.md').replace(/\r\n/g, '\n').trim().split(/\n{2,}/).map((block) => {
  const heading = /^(#{1,3}) (.*)$/.exec(block);
  if (heading) return `<h${heading[1].length}>${inline(heading[2])}</h${heading[1].length}>`;
  if (block.startsWith('- ')) {
    return `<ul>\n${block.split('\n').map((l) => `<li>${inline(l.replace(/^- /, ''))}</li>`).join('\n')}\n</ul>`;
  }
  return `<p>${inline(block.replace(/\n/g, ' '))}</p>`;
}).join('\n');

fs.writeFileSync(path.join(out, 'privacy.html'), `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Anoiko privacy policy</title>
<link rel="icon" href="icon.svg" type="image/svg+xml">
<link rel="stylesheet" href="style.css">
</head>
<body>
<header class="top wrap"><a class="brand" href="./"><img src="icon.svg" alt="" width="32" height="32">Anoiko</a></header>
<main class="wrap policy">
${policy}
</main>
</body>
</html>
`);
console.log('built', path.relative(root, out));
