import {actText, condText} from './logic.js';
import {plain} from './markup.js';
import * as M from './model.js';
import {S, current, problemsOf} from './store.js';
import {$, asList, debounce, emitSelect, h, icon, isObject, make, on, plural, pretty, put} from './util.js';

const W = 272;
const GX = 92;
const GY = 22;
let info = null;
let pos = null;
let layKey = null;
const camera = {x: 40, y: 40, z: 0.84};

export function nodeProblems(f) {
  const out = new Map();
  for (const p of problemsOf(f)) {
    if (p.severity === 'INFO' || !p.location.startsWith('nodes')) continue;
    const path = M.locate(f, p.location);
    if (path[0] === 'nodes' && typeof path[1] === 'string') {
      if (!out.has(path[1])) out.set(path[1], []);
      out.get(path[1]).push({p, path});
    }
  }
  return out;
}

function collect(f) {
  const v = M.view(f);
  const names = [...v.nodes.keys()].filter(id => id !== '@start');
  const col = new Map();
  const par = new Map();
  const loose = new Set();
  const norms = new Map(names.map(id => [id, M.norm(v.nodes.get(id).raw)]));
  const queue = [];
  const enter = (id, row) => {
    if (!norms.has(id) || col.has(id)) return;
    col.set(id, 1);
    par.set(id, ['@start', row]);
    queue.push(id);
  };
  const entries = v.entries.filter(isObject);
  entries.forEach((e, i) => typeof e.goto === 'string' && enter(e.goto.trim(), i));
  const outside = M.enteredFromOutside(f).filter(id => norms.has(id));
  outside.forEach((id, i) => enter(id, 1000 + i));
  const spread = () => {
    for (let q = 0; q < queue.length; q++) {
      const id = queue[q];
      const n = norms.get(id);
      const go = (t, row) => {
        if (!norms.has(t) || col.has(t)) return;
        col.set(t, col.get(id) + 1);
        par.set(t, [id, row]);
        queue.push(t);
      };
      const c = M.callTarget(n, f);
      if (c && c.own && c.node) go(c.node, 'call');
      M.linksOf(n).forEach((l, i) => typeof l.t === 'string' && go(l.t.trim(), i));
    }
  };
  spread();
  const library = !entries.length && !outside.length;
  if (library && names.length) {
    const led = new Set();
    for (const id of names) M.linksOf(norms.get(id)).forEach(l => typeof l.t === 'string' && l.t !== id && led.add(l.t));
    names.filter(id => !led.has(id)).forEach((id, i) => enter(id, 2000 + i));
    spread();
  }
  names.forEach(id => {
    if (!col.has(id)) {
      loose.add(id);
      col.set(id, 0);
    }
  });
  const fwd = new Map();
  names.forEach(id => M.linksOf(norms.get(id)).forEach((l, i) => {
    const t = typeof l.t === 'string' ? l.t.trim() : null;
    if (t && norms.has(t) && !loose.has(id) && col.get(t) > col.get(id)) fwd.set(id + '\n' + i, t);
  }));
  return {f, view: v, names, norms, col, par, loose, fwd, entries, outside, library, problems: nodeProblems(f)};
}

function rowEnd(x, forward, i, names) {
  if (forward) return h`<i class="port" data-port="${i}"></i>`;
  if (x.k === 'node') return names.has(x.id) ? h`<span class="chip">${icon('back')}<span class="ell">${x.id}</span></span>` : h`<span class="chip miss">${icon('err')}<span class="ell">${x.id}</span></span>`;
  if (x.k === 'none') return h`<span class="chip stop">${icon('stop')}ends here</span>`;
  return h`<span class="chip ${x.k === 'bad' ? 'miss' : ''}">${icon(M.targetIcon(x))}<span class="ell">${x.label.split('/').pop()}</span></span>`;
}

function card(id) {
  const {f, view: v, norms, loose, fwd} = info;
  const n = norms.get(id);
  const t = M.typeInfo(n);
  const owner = v.nodes.get(id).file;
  const selected = id === S.node;
  const problems = owner === f ? info.problems.get(id) || [] : [];
  const bad = problems.some(x => x.p.severity === 'ERROR');
  const rows = [];
  const unreachable = problems.some(x => x.path.length === 2 && x.p.message.includes('unreachable'));
  if (loose.has(id)) rows.push(h`<div class="flagmk">${icon('warn')}Nothing leads here</div>`);
  const first = problems.find(x => !(loose.has(id) && x.path.length === 2 && unreachable));
  if (first) rows.push(h`<div class="flagmk ${first.p.severity === 'ERROR' ? 'e' : ''}" title="${first.p.message}">${icon(first.p.severity === 'ERROR' ? 'err' : 'warn')}<span class="ell">${first.p.message}</span></div>`);
  const main = M.lineSpeaker(v, owner, {raw: null}, null);
  if (n.lines) {
    n.lines.slice(0, 2).forEach(l => {
      const s = M.lineSpeaker(v, owner, n, l);
      rows.push(h`<div class="ln">${s !== main && s ? h`<em>${M.speakerInfo(s).label}</em>` : ''}<span>${plain(M.lineText(l), v.params)}</span></div>`);
    });
    const mode = typeof n.raw === 'object' && typeof n.raw.mode === 'string' ? n.raw.mode : '';
    if (n.lines.length > 2) rows.push(h`<div class="more">${plural(n.lines.length - 2, 'more line')}${mode ? ', ' + mode : ''}</div>`);
    else if (mode) rows.push(h`<div class="more">${mode}</div>`);
  }
  const raw = isObject(n.raw) ? n.raw : {};
  if (raw.prompt !== undefined) rows.push(h`<div class="ln"><span>${plain(M.textOf(raw.prompt), v.params)}</span></div>`);
  if (n.type === 'hand_in' && Array.isArray(raw.items)) raw.items.forEach(e => rows.push(h`<div class="more">${isObject(e) && typeof e.count === 'number' ? e.count : 1} × ${typeof e === 'string' ? pretty(e) : isObject(e) && typeof e.item === 'string' ? pretty(e.item) : 'item'}</div>`));
  else if (n.type === 'hand_in') rows.push(h`<div class="more">${typeof raw.count === 'number' ? raw.count : 1} × ${typeof raw.item === 'string' ? pretty(raw.item) : 'item'}</div>`);
  if (n.type === 'input') rows.push(h`<div class="more">Stores ${typeof raw.variable === 'string' ? raw.variable : ''}</div>`);
  if (!n.ok) rows.push(h`<div class="more">${n.type === null || M.TYPES.has(n.type) ? 'Not the usual shape, see JSON' : 'Node of another mod'}</div>`);
  const c = M.callTarget(n, f);
  if (n.type === 'call') {
    const port = c && c.own && c.node && norms.has(c.node);
    rows.push(h`<div class="r"><span class="k">plays</span><span class="ell">${c ? c.dialogue.replace(/^[^:]*:/, '') + (c.node ? ' · ' + c.node : '') : typeof raw.dialogue === 'string' ? raw.dialogue : ''}</span>${port ? h`<i class="port" data-port="call"></i>` : ''}</div>`);
  }
  const actions = asList(raw.actions);
  actions.slice(0, 4).forEach(a => rows.push(h`<div class="r">${icon('action')}<span class="ell">${actText(a)}</span></div>`));
  if (actions.length > 4) rows.push(h`<div class="more">${plural(actions.length - 4, 'more action')}</div>`);
  M.linksOf(n).forEach((l, i) => {
    const forward = fwd.has(id + '\n' + i);
    const x = l.t === null ? {k: 'bad', label: 'JSON'} : M.target(l.t);
    let lead;
    if (l.choice !== undefined) lead = h`<span class="tx ell">${plain(M.lineText(l.c), v.params)}</span>${l.c.if !== undefined ? icon(l.c.show_locked ? 'lock' : 'cond') : ''}`;
    else if (l.branch !== undefined) lead = h`${icon('cond')}<span class="ell">${condText(l.b.if)}</span>`;
    else lead = h`<span class="k">${l.label}</span>${forward ? h`<span class="ell">${x.label}</span>` : ''}`;
    rows.push(h`<div class="r ${selected && l.choice !== undefined && l.choice === S.choice ? 'cur' : ''}" ${l.choice !== undefined ? h`data-choice="${l.choice}"` : ''}>${lead}${rowEnd(x, forward, i, norms)}</div>`);
  });
  return h`<div class="card ${selected ? 'on' : ''} ${loose.has(id) ? 'unr' : ''} ${bad ? 'bad' : ''}" tabindex="${selected ? 0 : -1}" role="button" aria-pressed="${selected ? 'true' : 'false'}" aria-label="${id}, ${t.label}" data-n="${id}"><div class="hd"><span class="${t.cls} flex">${icon(t.icon)}</span><b class="ell">${id}</b><span class="ty">${owner !== f ? 'from template' : t.label}</span></div>${rows}</div>`;
}

function startCard() {
  const own = info.view.entriesFile === info.f;
  return h`<div class="card start ${S.node === '@start' ? 'on' : ''}" tabindex="${S.node === '@start' ? 0 : -1}" role="button" aria-pressed="${S.node === '@start' ? 'true' : 'false'}" aria-label="Start" data-n="@start"><div class="hd"><span class="mut flex">${icon('play')}</span><b>Start</b><span class="ty">${own ? 'highest priority wins' : 'from template'}</span></div>${info.entries.map((e, i) => h`<div class="r"><span class="ell">${e.when !== undefined && e.when !== null ? condText(e.when) : 'otherwise'}</span>${typeof e.priority === 'number' && e.priority ? h`<span class="dim nowrap">priority ${e.priority}</span>` : ''}${typeof e.goto === 'string' && info.norms.has(e.goto.trim()) ? h`<i class="port" data-port="${i}"></i>` : rowEnd(M.target(typeof e.goto === 'string' ? e.goto : '@'), false, i, info.norms)}</div>`)}${info.outside.map((id, i) => h`<div class="r"><span class="ell mut">from another file</span><i class="port" data-port="${1000 + i}"></i></div>`)}${info.library ? h`<div class="r"><span class="mut">No entries. Other files enter at a node.</span></div>` : ''}</div>`;
}

const cardEls = () => $('#cards').children;
const order = () => ['@start', ...info.names];
const idOf = c => order()[[...cardEls()].indexOf(c)];

export function renderGraph() {
  const f = current();
  let g = $('#graph');
  if (!g) {
    put($('#view'), h`<div id="graph" role="group" aria-label="Node graph"><div id="layer"><svg id="edges" width="1" height="1" aria-hidden="true"></svg><div id="cards"></div></div></div><div class="zoom"><button class="btn sm ic ghost" data-a="zoomOut" aria-label="Zoom out">${icon('minus')}</button><span id="zl"></span><button class="btn sm ic ghost" data-a="zoomIn" aria-label="Zoom in">${icon('plus')}</button><button class="btn sm ic ghost" data-a="fit" title="Show everything" aria-label="Show everything">${icon('fit')}</button></div><svg id="mini" viewBox="0 0 176 112" width="176" height="112" aria-hidden="true"><g id="minin"></g><rect id="minir" fill="none" stroke="var(--fg)" stroke-opacity=".6"/></svg>`);
    g = $('#graph');
    bind(g);
  }
  const hadFocus = document.activeElement && document.activeElement.classList.contains('card');
  info = collect(f);
  put($('#cards'), h`${startCard()}${info.names.map(card)}`);
  layout();
  if (hadFocus) focusCard(S.node);
}

function layout() {
  const el = new Map();
  const ids = order();
  pos = new Map();
  [...cardEls()].forEach((c, index) => {
    const name = ids[index];
    el.set(name, c);
    const ports = new Map();
    for (const p of c.querySelectorAll('[data-port]')) ports.set(p.dataset.port, p.parentElement.offsetTop + p.parentElement.offsetHeight / 2);
    pos.set(name, {x: 0, y: 0, h: c.offsetHeight, ports, rank: 0});
  });
  const portY = (id, p) => pos.get(id).y + (pos.get(id).ports.get(String(p)) ?? 17);
  const columns = new Map();
  info.names.forEach(id => {
    if (info.loose.has(id)) return;
    const c = info.col.get(id);
    if (!columns.has(c)) columns.set(c, []);
    columns.get(c).push(id);
  });
  [...columns.keys()].sort((a, b) => a - b).forEach(c => {
    const rank = id => {
      const [p, i] = info.par.get(id);
      return pos.get(p).rank * 10000 + (i === 'call' ? -1 : Number(i));
    };
    const ids = columns.get(c).map(id => [rank(id), id]).sort((a, b) => a[0] - b[0]).map(x => x[1]);
    const blocks = [];
    let off = 0;
    ids.forEach((id, i) => {
      const p = pos.get(id);
      p.rank = i;
      p.x = c * (W + GX);
      blocks.push({sum: portY(...info.par.get(id)) - 17 - off, n: 1, items: [[id, off]]});
      off += p.h + GY;
      while (blocks.length > 1) {
        const b = blocks[blocks.length - 1];
        const a = blocks[blocks.length - 2];
        if (a.sum / a.n <= b.sum / b.n) break;
        a.sum += b.sum;
        a.n += b.n;
        for (const item of b.items) a.items.push(item);
        blocks.pop();
      }
    });
    blocks.forEach(b => b.items.forEach(([id, o]) => { pos.get(id).y = Math.round(b.sum / b.n + o); }));
    const top = pos.get(ids[0]).y;
    const end = pos.get(ids[ids.length - 1]);
    const drift = (top + end.y + end.h) / 2 - pos.get('@start').h / 2;
    const back = Math.sign(drift) * Math.max(0, Math.abs(drift) - 1200);
    if (back) ids.forEach(id => { pos.get(id).y -= Math.round(back); });
  });
  let y = pos.get('@start').h + 46;
  info.loose.forEach(id => {
    pos.get(id).y = y;
    y += pos.get(id).h + GY;
  });
  pos.forEach((p, id) => {
    const s = el.get(id).style;
    s.left = p.x + 'px';
    s.top = p.y + 'px';
  });
  layKey = info.f.key;
  drawEdges();
  drawMini();
  applyCamera();
}

function drawEdges() {
  const portY = (id, p) => pos.get(id).y + (pos.get(id).ports.get(String(p)) ?? 17);
  const paths = [];
  const edge = (a, p, b, cls) => {
    const x1 = pos.get(a).x + W;
    const y1 = portY(a, p);
    const x2 = pos.get(b).x - 1;
    const y2 = pos.get(b).y + 17;
    const d = Math.max(40, Math.abs(x2 - x1) / 2);
    paths.push([cls, 'M' + x1 + ' ' + y1 + 'C' + (x1 + d) + ' ' + y1 + ' ' + (x2 - d) + ' ' + y2 + ' ' + x2 + ' ' + y2]);
  };
  info.entries.forEach((e, i) => {
    const t = typeof e.goto === 'string' ? e.goto.trim() : '';
    if (t !== '@start' && pos.has(t)) edge('@start', i, t, t === S.node || S.node === '@start' ? 'on' : '');
  });
  info.outside.forEach((id, i) => edge('@start', 1000 + i, id, 'call'));
  info.names.forEach(id => {
    const n = info.norms.get(id);
    const c = M.callTarget(n, info.f);
    if (c && c.own && c.node && info.norms.has(c.node)) edge(id, 'call', c.node, 'call');
    M.linksOf(n).forEach((l, i) => {
      const t = typeof l.t === 'string' ? l.t.trim() : '';
      if (info.fwd.has(id + '\n' + i)) edge(id, i, t, id === S.node || t === S.node ? 'on' : '');
      else if (id === S.node && info.norms.has(t) && t !== id && (l.choice === undefined || l.choice === S.choice)) {
        const a = pos.get(id);
        const b = pos.get(t);
        const y1 = a.y + a.h;
        const y2 = b.y + b.h;
        const low = Math.max(y1, y2) + 60;
        paths.push(['back', 'M' + (a.x + W / 2) + ' ' + y1 + 'C' + (a.x + W / 2) + ' ' + low + ' ' + (b.x + W / 2) + ' ' + low + ' ' + (b.x + W / 2) + ' ' + y2]);
      }
    });
  });
  paths.sort((a, b) => (a[0] ? 1 : 0) - (b[0] ? 1 : 0));
  put($('#edges'), h`${paths.map(p => h`<path class="${p[0]}" d="${p[1]}"/>`)}`);
}

let box = null;
let mini = null;
function drawMini() {
  let x1 = Infinity;
  let y1 = Infinity;
  let x2 = -Infinity;
  let y2 = -Infinity;
  pos.forEach(p => {
    x1 = Math.min(x1, p.x);
    y1 = Math.min(y1, p.y);
    x2 = Math.max(x2, p.x + W);
    y2 = Math.max(y2, p.y + p.h);
  });
  box = {x: x1, y: y1, w: x2 - x1, h: y2 - y1};
  const k = Math.min(168 / box.w, 104 / box.h);
  mini = {k, x: (176 - box.w * k) / 2 - box.x * k, y: (112 - box.h * k) / 2 - box.y * k};
  put($('#minin'), h`${[...pos].map(([id, p]) => h`<rect x="${(p.x * k + mini.x).toFixed(1)}" y="${(p.y * k + mini.y).toFixed(1)}" width="${(W * k).toFixed(1)}" height="${Math.max(1, p.h * k).toFixed(1)}" fill="var(--${id === S.node ? 'acc' : info.problems.has(id) || info.loose.has(id) ? 'warn' : 'line2'})"/>`)}`);
}

function applyCamera() {
  const g = $('#graph');
  if (!g || !mini) return;
  $('#layer').style.transform = 'translate(' + camera.x + 'px,' + camera.y + 'px) scale(' + camera.z + ')';
  g.style.backgroundPosition = camera.x + 'px ' + camera.y + 'px';
  $('#zl').textContent = Math.round(camera.z * 100) + '%';
  const r = $('#minir');
  r.setAttribute('x', -camera.x / camera.z * mini.k + mini.x);
  r.setAttribute('y', -camera.y / camera.z * mini.k + mini.y);
  r.setAttribute('width', Math.max(1, g.clientWidth / camera.z * mini.k));
  r.setAttribute('height', Math.max(1, g.clientHeight / camera.z * mini.k));
}

let frame = 0;
const cameraSoon = () => {
  if (!frame) frame = requestAnimationFrame(() => {
    frame = 0;
    applyCamera();
  });
};

export const resized = () => { if ($('#graph') && pos) applyCamera(); };

export function selectionChanged(before) {
  if (!$('#graph') || !info) return;
  for (const id of new Set([before, S.node])) replaceCard(id);
  drawEdges();
  drawMini();
}

function cardEl(id) {
  return cardEls()[order().indexOf(id)] || null;
}

function replaceCard(id) {
  const old = cardEl(id);
  if (!old || id !== '@start' && !info.norms.has(id)) return false;
  const next = make(id === '@start' ? startCard() : card(id));
  next.style.left = old.style.left;
  next.style.top = old.style.top;
  const focused = document.activeElement === old;
  old.replaceWith(next);
  if (focused) next.focus({preventScroll: true});
  return next.offsetHeight !== pos.get(id).h;
}

const relayout = debounce(() => {
  if ($('#graph') && current() && info && info.f === current()) renderGraph();
}, 160);

export function textChanged(id) {
  if (!$('#graph') || !info || layKey !== current().key) return renderGraph();
  const v = M.view(info.f);
  if (!v.nodes.has(id) || !info.norms.has(id)) return relayout();
  info.view = v;
  for (const name of info.names) if (v.nodes.has(name)) info.norms.set(name, M.norm(v.nodes.get(name).raw));
  if (replaceCard(id)) relayout();
}

export function problemsChanged() {
  if (!$('#graph') || !info || current() !== info.f) return;
  const next = nodeProblems(info.f);
  const text = list => (list || []).map(x => x.p.severity + x.p.message).join('\n');
  const changed = info.names.filter(id => text(info.problems.get(id)) !== text(next.get(id)));
  info.problems = next;
  if (changed.length > 20) return renderGraph();
  let tall = false;
  changed.forEach(id => { tall = replaceCard(id) || tall; });
  if (tall) relayout();
  else if (changed.length) drawMini();
}

export function focusNode(id, zoom) {
  const g = $('#graph');
  const p = pos && pos.get(id);
  if (!p || !g) return;
  if (zoom) camera.z = zoom;
  camera.x = p.x <= W + GX ? 26 : g.clientWidth * 0.34 - (p.x + W / 2) * camera.z;
  camera.y = Math.min(g.clientHeight * 0.24, 190) - p.y * camera.z;
  applyCamera();
}

export const homeZoom = () => innerWidth < 1400 ? 0.76 : 0.84;

export function ensureVisible(id) {
  const p = pos && pos.get(id);
  const g = $('#graph');
  if (!p || !g) return;
  const z = camera.z;
  const x1 = p.x * z + camera.x;
  const x2 = x1 + W * z;
  const y1 = p.y * z + camera.y;
  const y2 = y1 + Math.min(p.h, 200) * z;
  if (x1 < 8) camera.x += 20 - x1;
  else if (x2 > g.clientWidth - 8) camera.x -= x2 - g.clientWidth + 20;
  if (y1 < 8) camera.y += 20 - y1;
  else if (y2 > g.clientHeight - 8) camera.y -= y2 - g.clientHeight + 20;
  applyCamera();
}

function focusCard(id) {
  const c = cardEl(id);
  if (c) c.focus({preventScroll: true});
}

function zoomAt(factor, x, y, soon) {
  const g = $('#graph');
  const cx = x ?? g.clientWidth / 2;
  const cy = y ?? g.clientHeight / 2;
  const z = Math.min(1.6, Math.max(0.02, camera.z * factor));
  camera.x = cx - (cx - camera.x) * z / camera.z;
  camera.y = cy - (cy - camera.y) * z / camera.z;
  camera.z = z;
  if (soon) cameraSoon();
  else applyCamera();
}

function fit() {
  const g = $('#graph');
  camera.z = Math.min(1, Math.max(0.02, Math.min((g.clientWidth - 50) / box.w, (g.clientHeight - 50) / box.h)));
  camera.x = (g.clientWidth - box.w * camera.z) / 2 - box.x * camera.z;
  camera.y = (g.clientHeight - box.h * camera.z) / 2 - box.y * camera.z;
  applyCamera();
}

on({zoomIn: () => zoomAt(1.2), zoomOut: () => zoomAt(1 / 1.2), fit});

function bind(g) {
  let drag = null;
  g.addEventListener('pointerdown', e => {
    if (e.button > 1) return;
    drag = {x: e.clientX, y: e.clientY, cx: camera.x, cy: camera.y, moved: false, card: e.target.closest('.card')};
    g.setPointerCapture(e.pointerId);
  });
  g.addEventListener('pointermove', e => {
    if (!drag) return;
    const dx = e.clientX - drag.x;
    const dy = e.clientY - drag.y;
    if (!drag.moved && Math.hypot(dx, dy) < 4) return;
    drag.moved = true;
    g.classList.add('drag');
    camera.x = drag.cx + dx;
    camera.y = drag.cy + dy;
    cameraSoon();
  });
  g.addEventListener('pointerup', e => {
    const d = drag;
    drag = null;
    g.classList.remove('drag');
    if (!d || d.moved || !d.card) return;
    const row = document.elementsFromPoint(e.clientX, e.clientY).map(x => x.closest('[data-choice]')).find(Boolean);
    const id = idOf(d.card);
    emitSelect(id, row ? Number(row.dataset.choice) : undefined);
    focusCard(id);
  });
  g.addEventListener('pointercancel', () => {
    drag = null;
    g.classList.remove('drag');
  });
  g.addEventListener('wheel', e => {
    e.preventDefault();
    const r = g.getBoundingClientRect();
    zoomAt(Math.exp(-e.deltaY * 0.0014), e.clientX - r.left, e.clientY - r.top, true);
  }, {passive: false});
  g.addEventListener('scroll', () => {
    g.scrollLeft = 0;
    g.scrollTop = 0;
  });
  g.addEventListener('keydown', e => {
    const c = e.target.closest('.card');
    if (!c || e.ctrlKey || e.altKey || e.metaKey) return;
    const id = idOf(c);
    let to = null;
    if (e.key === 'ArrowRight') {
      to = id === '@start' ? info.entries.map(x => String(x.goto)).find(x => info.norms.has(x)) || info.outside[0] : [...info.fwd].filter(([k]) => k.split('\n')[0] === id).map(x => x[1])[0];
    } else if (e.key === 'ArrowLeft') to = (info.par.get(id) || ['@start'])[0];
    else if (e.key === 'ArrowUp' || e.key === 'ArrowDown') {
      const s = e.key === 'ArrowUp' ? -1 : 1;
      const p = pos.get(id);
      to = [...pos.keys()].filter(x => pos.get(x).x === p.x && (pos.get(x).y - p.y) * s > 0).sort((a, b) => (pos.get(a).y - pos.get(b).y) * s)[0];
    } else if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      const t = $('#ibody textarea, #ibody select, #ibody input, #ibody button');
      if (t) t.focus();
      return;
    } else if (e.key === '+' || e.key === '-') return zoomAt(e.key === '+' ? 1.2 : 1 / 1.2);
    else return;
    e.preventDefault();
    if (!to) return;
    emitSelect(to);
    ensureVisible(to);
    focusCard(to);
  });
  $('#mini').addEventListener('click', e => {
    const r = e.currentTarget.getBoundingClientRect();
    const k = 176 / r.width;
    camera.x = g.clientWidth / 2 - ((e.clientX - r.left) * k - mini.x) / mini.k * camera.z;
    camera.y = g.clientHeight / 2 - ((e.clientY - r.top) * k - mini.y) / mini.k * camera.z;
    applyCamera();
  });
}

export const graphInfo = () => info;
