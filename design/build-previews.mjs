// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Joshua Varghese Thomji
//
// Renders the design canvas sources (canvas-source/*.dc.html) into plain,
// standalone HTML pages (mockups/*.html) that open in any browser.
// Usage: node build-previews.mjs   (run from the design/ folder)
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const srcDir = path.join(here, 'canvas-source');
const outDir = path.join(here, 'mockups');
fs.mkdirSync(outDir, { recursive: true });

const canvas = JSON.parse(fs.readFileSync(path.join(srcDir, 'canvas.json'), 'utf8'));

const decode = (s) => s.replace(/&#39;/g, "'").replace(/&quot;/g, '"').replace(/&amp;/g, '&');
const escapeHtml = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

function resolve(expr, scope) {
  const p = expr.trim();
  if (p === 'true') return true;
  if (p === 'false') return false;
  if (/^-?\d+(\.\d+)?$/.test(p)) return Number(p);
  return p.split('.').reduce((v, k) => (v == null ? undefined : v[k]), scope);
}

function fillHoles(text, scope) {
  return text.replace(/\{\{([^}]+)\}\}/g, (_, expr) => {
    const v = resolve(expr, scope);
    return v == null ? '' : escapeHtml(v);
  });
}

// Expands <sc-for list="{{x}}" as="y"> ... </sc-for>, innermost scopes resolved per item.
function render(text, scope) {
  let out = '';
  let i = 0;
  const open = /<sc-for\b([^>]*)>/g;
  while (true) {
    open.lastIndex = i;
    const m = open.exec(text);
    if (!m) { out += fillHoles(text.slice(i), scope); break; }
    out += fillHoles(text.slice(i, m.index), scope);
    // find the matching </sc-for>
    let depth = 1, j = open.lastIndex;
    const tag = /<sc-for\b[^>]*>|<\/sc-for>/g;
    tag.lastIndex = j;
    let t;
    while (depth > 0 && (t = tag.exec(text))) {
      depth += t[0].startsWith('</') ? -1 : 1;
    }
    const inner = text.slice(open.lastIndex, t.index);
    const listExpr = /list="\{\{([^}]+)\}\}"/.exec(m[1])[1];
    const as = /as="([^"]+)"/.exec(m[1])[1];
    const list = resolve(listExpr, scope) || [];
    list.forEach((item, idx) => { out += render(inner, { ...scope, [as]: item, $index: idx }); });
    i = tag.lastIndex;
  }
  return out;
}

function renderBoard(file) {
  const html = fs.readFileSync(path.join(srcDir, file), 'utf8');
  const title = (/<title>([\s\S]*?)<\/title>/.exec(html) || [, file])[1];
  const lang = (/<html lang="([^"]+)"/.exec(html) || [, 'en'])[1];

  // logic: run the board's Component class with its default props
  const sm = /<script type="text\/x-dc" data-dc-script data-props='([^']*)'>([\s\S]*?)<\/script>/.exec(html);
  const propsDecl = sm ? JSON.parse(decode(sm[1])) : {};
  const props = {};
  for (const [k, v] of Object.entries(propsDecl)) if (!k.startsWith('$') && v && 'default' in v) props[k] = v.default;
  let vals = {};
  if (sm) {
    const sandbox = { Math, JSON };
    vm.createContext(sandbox);
    vm.runInContext(
      'class DCLogic { constructor(props){ this.props = props || {}; this.state = {}; } setState(){} forceUpdate(){} }\n' +
      sm[2] + '\n;globalThis.__Component = Component;',
      sandbox
    );
    vals = new sandbox.__Component(props).renderVals();
  }

  const xdc = /<x-dc>([\s\S]*?)<\/x-dc>/.exec(html)[1];
  const helmet = (/<helmet>([\s\S]*?)<\/helmet>/.exec(xdc) || [, ''])[1];
  const body = xdc.replace(/<helmet>[\s\S]*?<\/helmet>/, '');

  return `<!doctype html>
<html lang="${lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${title}</title>
${helmet.trim()}
<style>html,body{background:#0B0E14}</style>
</head>
<body>
${render(body, vals).trim()}
</body>
</html>
`;
}

const boards = canvas.order.filter((f) => f.endsWith('.dc.html'));
const links = [];
for (const file of boards) {
  const outName = file.replace(/\.dc\.html$/, '.html');
  fs.writeFileSync(path.join(outDir, outName), renderBoard(file));
  const b = canvas.boards[file] || {};
  links.push({ outName, title: b.title || file, w: b.w, h: b.h });
  console.log('rendered', outName);
}

const index = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Anoiko design mockups</title>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600&amp;family=Literata:opsz,wght@7..72,400&amp;display=swap">
<style>
:root{--bg:#10141C;--surface:#19202B;--line:#2C3443;--text:#ECE7DC;--muted:#8A93A2;--gold:#D2A85A}
body{margin:0;background:var(--bg);color:var(--text);font:400 16px/24px Inter,system-ui,sans-serif}
main{max-width:880px;margin:0 auto;padding:64px 16px}
h1{font:400 48px/56px Literata,serif;margin:0 0 8px}
p{color:var(--muted);margin:0 0 32px}
ol{list-style:none;margin:0;padding:0;display:flex;flex-direction:column;gap:12px}
a{display:flex;justify-content:space-between;gap:16px;padding:18px 20px;border-radius:16px;background:var(--surface);color:var(--text);text-decoration:none;box-shadow:inset 0 0 0 1px var(--line)}
a:hover{box-shadow:inset 0 0 0 1.5px var(--gold)}
span{color:var(--muted);font-size:14px;white-space:nowrap}
</style>
</head>
<body>
<main>
<h1>Anoiko</h1>
<p>Design mockups, rendered from the design canvas. Each board opens at full size; scroll sideways for wide boards.</p>
<ol>
${links.map((l) => `<li><a href="${l.outName}">${escapeHtml(l.title)}<span>${l.w} × ${l.h}</span></a></li>`).join('\n')}
</ol>
</main>
</body>
</html>
`;
fs.writeFileSync(path.join(outDir, 'index.html'), index);
console.log('wrote index.html');
