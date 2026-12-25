// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Joshua Varghese Thomji
//
// Draws the wall from WALL_DATA, which build.mjs takes from design/wall-by-day.html
// (itself generated from the app's own drawing code). The drawing functions follow
// design/wall-by-day.template.html.
(() => {
  const DATA = window.WALL_DATA;
  const SVG = 'http://www.w3.org/2000/svg';
  const TONE_ALPHA = [1, 0.75, 0.42];
  const light = window.matchMedia('(prefers-color-scheme: light)');
  let colors;

  function el(name, attrs, parent) {
    const node = document.createElementNS(SVG, name);
    for (const k in attrs) node.setAttribute(k, attrs[k]);
    parent.appendChild(node);
    return node;
  }

  function roundedTop(x, y, w, h, rt, rb) {
    const tl = Math.min(rt, w / 2, h), bl = Math.min(rb, w / 2, h);
    return `M${x + tl},${y} H${x + w - tl} A${tl},${tl} 0 0 1 ${x + w},${y + tl} V${y + h - bl} A${bl},${bl} 0 0 1 ${x + w - bl},${y + h} H${x + bl} A${bl},${bl} 0 0 1 ${x},${y + h - bl} V${y + tl} A${tl},${tl} 0 0 1 ${x + tl},${y} Z`;
  }

  function entryFor(day) {
    let found = DATA.timeline[0];
    for (const e of DATA.timeline) { if (e[0] <= day) found = e; else break; }
    return found;
  }

  function drawHouse(g, stage, kind, day) {
    const slots = DATA.plans[kind];
    const laid = DATA.counts[Math.min(day, DATA.finished)];
    if (stage === 'HOME' && day >= DATA.finished) {
      const [x, y, w, h] = DATA.glow;
      el('path', { d: roundedTop(x, y, w, h, 30, 0), fill: colors.gold, 'fill-opacity': 0.27 }, g);
    }
    // laid stones, then the outline of the next one
    slots.slice(0, laid + 1).forEach((s, i) => {
      const [x, y, w, h, rot, k] = s;
      const attrs = { x, y, width: w, height: h, rx: w * 0.125 };
      if (rot) attrs.transform = `rotate(${rot} ${x + w / 2} ${y + h / 2})`;
      if (i < laid) {
        if (k === 'K') attrs.fill = colors.text;
        else { attrs.fill = colors.gold; if (k === 'R') attrs['fill-opacity'] = 0.8; }
      } else {
        Object.assign(attrs, { fill: 'none', stroke: colors.gold, 'stroke-width': 1.5, 'vector-effect': 'non-scaling-stroke' });
      }
      el('rect', attrs, g);
    });
  }

  function drawSettlement(g, level) {
    for (const [kind, x, y, w, h, tone, roof, lit] of DATA.settlement[level]) {
      const oval = { cx: x + w / 2, cy: y + h / 2, rx: w / 2, ry: h / 2 };
      const box = { x, y, width: w, height: h, rx: 2 };
      if (kind === 'S') el('rect', { ...box, fill: colors.gold, 'fill-opacity': tone === 0 && roof ? 0.85 : TONE_ALPHA[tone] }, g);
      else if (kind === 'D') el('path', { d: roundedTop(x, y, w, h, w / 2, 1), fill: lit ? colors.lit : colors.bg }, g);
      else if (kind === 'M') el('ellipse', { ...oval, fill: colors.muted, 'fill-opacity': 0.3 }, g);
      else if (kind === 'T') el('ellipse', { ...oval, fill: colors.dusk, 'fill-opacity': 0.55 }, g);
      else if (kind === 'X') el('rect', { ...box, fill: colors.dusk, 'fill-opacity': 0.55 }, g);
      else if (kind === 'P') el('rect', { ...box, rx: 7, fill: colors.raised }, g);
      else if (kind === 'H') el('ellipse', { ...oval, fill: colors.raised }, g);
    }
  }

  function draw(svg, day) {
    svg.replaceChildren();
    const [, stage, param] = entryFor(day);
    el('line', { x1: 0, y1: DATA.scene.ground, x2: DATA.scene.w, y2: DATA.scene.ground, stroke: colors.seam, 'stroke-width': 1, 'vector-effect': 'non-scaling-stroke' }, svg);
    const g = el('g', { class: 'stones' }, svg);
    if (stage === 'SETTLEMENT') drawSettlement(g, param); else drawHouse(g, stage, param, day);
  }

  const scene = document.getElementById('scene');
  const today = document.getElementById('today-wall');
  const slider = document.getElementById('slider');
  const chips = document.getElementById('chips');

  // The slider steps through these days, so early and late stages get equal room.
  const DAYS = [0, 1, 3, 7, 14, 30, 47, 60, 90, 180, 365, 548, 730, 1095, 1460, 1825, 2190, 2920, 3650];
  const SHORTCUTS = [7, 30, 90, 365, 1825, 3650];
  slider.max = DAYS.length - 1;
  let day = 47;

  function show(next) {
    day = next;
    scene.classList.remove('falling');
    draw(scene, day);
    const reached = DATA.milestones.filter((m) => m.days <= day).pop();
    document.getElementById('day-number').textContent = `Day ${day.toLocaleString('en')}`;
    document.getElementById('day-name').textContent = reached ? reached.name : 'The first stone is waiting';
    slider.value = DAYS.indexOf(day);
    slider.setAttribute('aria-valuetext', `Day ${day}`);
    for (const b of chips.children) b.setAttribute('aria-pressed', String(Number(b.dataset.day) === day));
  }

  for (const d of SHORTCUTS) {
    const b = document.createElement('button');
    b.type = 'button';
    b.dataset.day = d;
    b.textContent = DATA.milestones.find((m) => m.days === d).name;
    b.addEventListener('click', () => show(d));
    chips.appendChild(b);
  }
  slider.addEventListener('input', () => show(DAYS[Number(slider.value)]));
  let falling;
  document.getElementById('reset').addEventListener('click', () => {
    clearTimeout(falling);
    scene.classList.add('falling');
    falling = setTimeout(() => show(0), 750);
  });

  function retheme() {
    colors = DATA.colors[light.matches ? 'parchment' : 'night'];
    draw(today, 47);
    show(day);
  }
  light.addEventListener('change', retheme);
  retheme();
})();
