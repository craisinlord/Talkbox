import {kindOf, kinds, tabOf} from './kinds.js';
import {docsButton} from './docs.js';
import {fillParams, plain, wordCount} from './markup.js';
import * as M from './model.js';
import {S, broken, count, current, derived, dirty, dirtyFiles, fileOf, gameHint, gameReady, isDialogue, isSaving, packOf, parsed, value} from './store.js';
import {$, $$, debounce, h, icon, isObject, plural, put, putNew} from './util.js';

const VIEW_LABELS = {graph: 'Graph', script: 'Script', json: 'JSON', form: 'Form'};

export function renderTop() {
  const f = S.view === 'home' ? null : current();
  const changed = dirtyFiles();
  const n = changed.length;
  const disk = changed.some(x => x.disk);
  const dialogue = isDialogue(f) && f.category === 'dialogue';
  const ready = gameReady();
  const top = $('#top');
  const a = document.activeElement;
  const focus = a && top.contains(a) ? a.dataset.a : null;
  const pack = f ? packOf(f.source) : null;
  const gone = S.status !== 'ok';
  const hint = gameHint();
  putNew(top, h`<button class="brand" data-a="home" title="Packs and new files">Talkbox editor</button><span class="sep"></span>
<div class="crumb grow">${f ? h`<span class="ell hide-s">${pack ? pack.name : f.source}</span><span class="hide-s flex">${icon('chev')}</span><b class="ell mono">${f.id}</b>${isDialogue(f) && S.node && S.node !== '@start' && S.tab !== 'json' ? h`<span class="hide-s flex">${icon('chev')}</span><span class="mono ell hide-s">${S.node}</span>` : ''}` : h`<span class="ell">${S.title}</span>`}</div>
<span class="save-state ${n ? 'dirty' : ''}" role="status">${isSaving() ? 'Saving' : n ? h`<span class="dot"></span>${n === 1 ? '1 file changed' : n + ' files changed'}` : h`${icon('check')}All saved`}</span>${disk ? h`<button class="btn sm warnbtn" data-a="conflict">Changed on disk</button>` : ''}
<button class="btn ic ghost" data-a="undo" title="Undo (Ctrl+Z)" aria-label="Undo" ${f && f.undo.length ? '' : h`disabled`}>${icon('undo')}</button><button class="btn ic ghost" data-a="redo" title="Redo (Ctrl+Y)" aria-label="Redo" ${f && f.redo.length ? '' : h`disabled`}>${icon('redo')}</button>
<button class="btn" data-a="check" ${gone ? h`disabled` : ''}>Check</button><button class="btn ${n ? 'pri' : ''}" data-a="review" ${n && !gone ? '' : h`disabled`} title="Shows what changes in the files first. Ctrl+S saves at once">Save${n ? '…' : ''}</button><span class="sep"></span>
${S.mode === 'game' ? h`<span class="live ${ready ? '' : 'off'}" role="status"><span class="dot"></span><span class="t ell" title="${S.live && S.live.player ? S.live.player : ''}">${ready ? 'Live in game' : 'Not in the world'}</span></span>` : h`<span class="live off" title="Saved files are read by the game the next time it loads them, or at once in dev mode"><span class="dot"></span><span class="t">Files only</span></span>`}
${dialogue ? h`<button class="btn" data-a="play" ${ready && !gone && S.node && S.node !== '@start' ? '' : h`disabled`} title="${hint || 'Starts this node for you'}">${icon('play')}<span class="full">Play this node in game</span><span class="brief">Play node</span></button>` : ''}
${f ? docsButton(f.category) : ''}<button class="btn" data-a="media" title="Add and manage PNG pictures and Ogg sounds">${icon('image')}Pictures and sounds</button><button class="btn" data-a="stats">Stats</button><button class="btn ic ghost" data-a="theme" title="Light or dark" aria-label="Switch theme">${icon('sun')}</button>`);
  if (focus && !top.contains(document.activeElement)) {
    const b = $('[data-a="' + focus + '"]', top);
    if (b) b.focus();
  }
  document.title = (n ? '• ' : '') + (f ? f.id : S.title || 'Packs') + ' - Talkbox editor';
}

export function renderBanner() {
  const el = $('#banner');
  el.hidden = S.status !== 'gone';
  if (S.status === 'gone') {
    const n = dirtyFiles().length;
    put(el, h`${icon('warn')}<span class="grow">${S.reason || 'The editor server is not answering.'} ${n ? 'Your changes stay in this page.' : 'Start it again, or open the editor again from the game.'}</span>${n ? h`<button class="btn sm" data-a="copyDrafts">Copy my changes</button>` : ''}<button class="btn sm" data-a="retry">Try again</button>`);
  }
  const d = $('#denied');
  d.hidden = S.status !== 'denied';
  if (S.status === 'denied') {
    const n = dirtyFiles().length;
    put(d, h`<div class="deniedb"><h1>Not connected</h1><p>This page is no longer connected. Open the editor again from the game or the command line.</p>${n ? h`<p>${plural(n, 'file')} with unsaved changes ${n === 1 ? 'is' : 'are'} still in this page.</p><button class="btn pri" data-a="copyDrafts">Copy my changes</button>` : ''}</div>`);
  }
  $('#work').hidden = S.status === 'denied' || !S.loaded || S.view === 'home';
  $('#startv').hidden = S.status === 'denied' || !S.loaded || S.view !== 'home';
}

function badge(f) {
  const e = count('ERROR', f);
  const w = count('WARNING', f);
  return h`${e ? h`<span class="bdg e" title="${plural(e, 'error')}">${e}</span>` : ''}${w ? h`<span class="bdg w" title="${plural(w, 'warning')}">${w}</span>` : ''}`;
}

const label = f => {
  const k = kindOf(f.category);
  return k.label && k.label(f) || h`${f.short.split('/').pop()}`;
};

function search(q) {
  const needle = q.toLowerCase();
  const files = [];
  const hits = [];
  for (const f of S.files.values()) {
    if (!inPack(f)) continue;
    const v = value(f);
    if (f.id.toLowerCase().includes(needle) || kindOf(f.category).search(f).toLowerCase().includes(needle)) files.push(f);
    if (!isDialogue(f) || !isObject(v) || !isObject(v.nodes) || hits.length > 200) continue;
    if (!textIndex(f).includes(needle)) continue;
    for (const id of Object.keys(v.nodes)) {
      const n = M.norm(v.nodes[id]);
      const look = (t, kind, i) => {
        const s = plain(t);
        if (s.toLowerCase().includes(needle)) hits.push({f, id, kind, i, s});
      };
      (n.lines || []).forEach((l, i) => look(M.lineText(l), 'line', i));
      if (isObject(n.raw) && n.raw.prompt !== undefined) look(M.textOf(n.raw.prompt), 'prompt', 0);
      (n.choices || []).forEach((c, i) => look(M.lineText(c), 'choice', i));
    }
  }
  return {files, hits};
}

const texts = new WeakMap();
function textIndex(f) {
  const p = parsed(f);
  if (!p.value || typeof p.value !== 'object') return '';
  let t = texts.get(p.value);
  if (t === undefined) {
    const parts = [];
    const nodes = isObject(p.value.nodes) ? p.value.nodes : {};
    for (const id of Object.keys(nodes)) {
      const n = M.norm(nodes[id]);
      (n.lines || []).forEach(l => parts.push(plain(M.lineText(l))));
      (n.choices || []).forEach(c => parts.push(plain(M.lineText(c))));
      if (isObject(n.raw) && n.raw.prompt !== undefined) parts.push(plain(M.textOf(n.raw.prompt)));
    }
    t = parts.join('\n').toLowerCase();
    texts.set(p.value, t);
  }
  return t;
}

const inPack = f => S.pack ? f.source === S.pack : f.winner;

export function renderTree() {
  const tree = $('#tree');
  const y = tree.scrollTop;
  const a = document.activeElement;
  const focus = a && tree.contains(a) ? (a.dataset.a || '') + (a.dataset.k || '') : null;
  const q = S.query.trim();
  if (q) {
    const {files, hits} = search(q);
    const needle = q.toLowerCase();
    putNew(tree, files.length || hits.length ? h`${files.length ? h`<div class="tf top">Files</div>` : ''}${files.slice(0, 20).map(f => h`<button class="ti flat" data-a="open" data-k="${f.key}">${icon(kindOf(f.category).icon || 'file')}<span class="ell">${f.short}</span><small>${f.category}</small></button>`)}${hits.length ? h`<div class="tf top">Text (${hits.length > 200 ? 'more than 200' : hits.length})</div>` : ''}${hits.slice(0, 60).map(x => {
      const p = x.s.toLowerCase().indexOf(needle);
      const s = Math.max(0, p - 18);
      return h`<button class="hit" data-a="jump" data-k="${x.f.key}" data-n="${x.id}" data-kind="${x.kind}" data-i="${x.i}"><span>${s ? '…' : ''}${x.s.slice(s, p)}<mark>${x.s.slice(p, p + needle.length)}</mark>${x.s.slice(p + needle.length, p + 60)}</span><small>${x.f.short} · ${x.id}</small></button>`;
    })}` : h`<div class="tf top">Nothing found. Search looks at file names and everything the characters say.</div>`);
    rove(tree);
    return;
  }
  const groups = new Map(kinds().map(k => [k.category, []]));
  for (const f of S.files.values()) {
    if (!inPack(f)) continue;
    if (!groups.has(f.category)) groups.set(f.category, []);
    groups.get(f.category).push(f);
  }
  const parts = [];
  for (const [cat, files] of groups) {
    if (!files.length) continue;
    const kind = kindOf(cat);
    const open = S.open.has(cat);
    parts.push(h`<button class="tg" data-a="group" data-k="${cat}" aria-expanded="${open ? 'true' : 'false'}">${icon('chev')}${kind.title}<span class="n">${files.length}</span></button>`);
    if (!open) continue;
    const many = new Set(files.map(f => f.ns)).size > 1;
    const order = f => (many && !kind.flat ? f.ns + ':' : '') + f.short;
    files.sort((x, z) => order(x) < order(z) ? -1 : order(x) > order(z) ? 1 : 0);
    let folder = '';
    for (const f of files) {
      const p = f.short.split('/');
      const own = kind.flat ? '' : [many ? f.ns : '', p.slice(0, -1).join('/')].filter(Boolean).join(':');
      if (own !== folder && own) parts.push(h`<div class="tf">${own}</div>`);
      folder = own;
      const others = f.winner ? '' : 'Not used: another pack has the same file';
      parts.push(h`<button class="ti ${own ? 'in2' : ''} ${f.winner ? '' : 'lost'}" data-a="open" data-k="${f.key}" aria-current="${f.key === S.key && S.view !== 'home' ? 'true' : 'false'}" title="${others || f.id}"><span class="ell">${label(f)}</span>${broken(f) ? h`<span class="ce flex" title="Not valid JSON">${icon('err')}</span>` : ''}${dirty(f) ? h`<span class="dot" title="Not saved"></span>` : ''}${f.disk ? h`<span class="cw flex" title="Changed on disk">${icon('warn')}</span>` : ''}${f.winner ? badge(f) : h`<small>not used</small>`}</button>`);
    }
  }
  parts.push(h`${(packOf(S.pack) || {}).kind === 'resources' ? '' : h`<button class="ti flat new" data-a="home">${icon('plus')}New dialogue or NPC</button>`}<button class="ti flat new" data-a="newFile">${icon('plus')}New file of another kind</button>`);
  if (!putNew(tree, h`${parts}`)) return;
  tree.scrollTop = y;
  rove(tree);
  if (focus) {
    const b = $$('button', tree).find(x => (x.dataset.a || '') + (x.dataset.k || '') === focus);
    if (b) b.focus({preventScroll: true});
  }
}
export const treeSoon = debounce(() => { if (S.loaded && S.view !== 'home') renderTree(); }, 250);

function rove(tree) {
  const all = $$('button', tree);
  const cur = all.find(b => b.getAttribute('aria-current') === 'true') || all[0];
  all.forEach(b => { b.tabIndex = b === cur ? 0 : -1; });
}

export function revealInTree() {
  const b = $('#tree [aria-current=true]');
  if (b) b.scrollIntoView({block: 'nearest'});
}

export function renderPacks() {
  putNew($('#packs'), h`<div class="packbtn"><label class="fl"><span class="sr">Pack</span><select class="sel" data-a="pack" aria-label="Pack"><option value="">${S.packs.length === 1 ? S.packs[0].name : 'All packs'}</option>${S.packs.length > 1 ? S.packs.map(p => h`<option value="${p.source}" ${p.source === S.pack ? h`selected` : ''}>${p.name}${p.writable ? '' : ' (read-only)'}</option>`) : ''}</select></label><small class="ell">${S.pack ? (packOf(S.pack) || {folder: ''}).folder : S.packs.length === 1 ? S.packs[0].folder : S.title}</small></div>`);
}

export function renderTabs() {
  const f = current();
  const kind = kindOf(f.category);
  const cur = tabOf(f);
  const own = isDialogue(f) ? cur === 'json' ? '' : h`<button class="btn sm ghost" data-a="addNode">${icon('plus')}Node</button>` : kind.views.length === 1 ? h`<span class="dim ell">No form for this kind of file yet. The JSON is checked like everything else.</span>` : '';
  putNew($('#tabs'), h`${kind.views.map(k => h`<button class="tab" role="tab" aria-selected="${cur === k ? 'true' : 'false'}" tabindex="${cur === k ? 0 : -1}" data-a="tab" data-k="${k}">${kind.labels[k] || VIEW_LABELS[k]}</button>`)}<span class="grow"></span>${own}<button class="btn sm ghost" data-a="fileMenu" aria-label="File: duplicate, rename, delete" title="Duplicate, rename or delete this file">${icon('dots')}</button>`);
}

function countWords(f) {
  const v = M.view(f);
  let lines = 0;
  let words = 0;
  for (const x of v.nodes.values()) {
    const n = M.norm(x.raw);
    (n.lines || []).forEach(y => {
      lines++;
      words += wordCount(fillParams(M.lineText(y), v.params));
    });
    (n.choices || []).forEach(y => { words += wordCount(M.lineText(y)); });
  }
  return h`<span>${plural(v.nodes.size, 'node')}, ${plural(lines, 'line')}, ${plural(words, 'word')}</span>`;
}

const words = derived(() => countWords(current()), () => [S.key, S.version, S.instance]);

export function renderStat() {
  const e = count('ERROR');
  const w = count('WARNING');
  const f = current();
  const right = isDialogue(f) && isObject(value(f)) && !broken(f) ? words() : '';
  putNew($('#stat'), h`<button data-a="drawer" aria-expanded="${S.drawer ? 'true' : 'false'}">${e ? h`<span class="ce row tight">${icon('err')}${plural(e, 'error')}</span>` : ''}${w ? h`<span class="cw row tight">${icon('warn')}${plural(w, 'warning')}</span>` : ''}${!e && !w ? h`${icon('check')}No problems` : ''}</button><span class="grow"></span>${right}`);
}
export const statSoon = debounce(() => { if (S.loaded && S.view !== 'home') renderStat(); }, 300);

export function renderDrawer() {
  const d = $('#drawer');
  d.hidden = !S.drawer;
  if (!S.drawer) return;
  const old = $('#plist');
  const y = old ? old.scrollTop : 0;
  const infos = count('INFO');
  const rank = {ERROR: 0, WARNING: 1, INFO: 2};
  const shown = S.problems.map((p, i) => [p, i]).filter(([p]) => p.severity !== 'INFO' || S.notes).sort((a, b) => rank[a[0].severity] - rank[b[0].severity] || a[1] - b[1]);
  put(d, h`<div class="dh"><b>Problems</b><span class="mut">${S.partial ? 'with the first 200 changed files' : 'in everything that loads'}</span><span class="grow"></span><label class="chk mut"><input type="checkbox" data-a="notes" ${S.notes ? h`checked` : ''}>Notes (${infos})</label><button class="btn sm ic ghost" data-a="drawer" aria-label="Close problems">${icon('x')}</button></div><div id="plist">${shown.slice(0, 400).map(([p, i]) => h`<button class="pr" data-a="problem" data-i="${i}" ${fileOf(p) ? '' : h`disabled`}><span class="${p.severity === 'ERROR' ? 'ce' : p.severity === 'WARNING' ? 'cw' : 'dim'}">${icon(p.severity === 'ERROR' ? 'err' : p.severity === 'WARNING' ? 'warn' : 'info')}</span><span class="msg">${p.message}</span><span class="loc">${p.category ? p.category + ' ' : ''}${p.id || ''} &nbsp; ${p.location}</span></button>`)}${shown.length > 400 ? h`<div class="tf">and ${shown.length - 400} more</div>` : ''}${shown.length ? '' : h`<div class="tf top">No problems.</div>`}</div>`);
  $('#plist').scrollTop = y;
}

export function renderNotice() {
  const f = current();
  const el = $('#notice');
  const parts = [];
  if (f && f.disk) parts.push(h`<div class="warnb">${icon('warn')}<span class="grow">This file was changed on disk while you were editing it.</span><button class="btn sm" data-a="conflict">Compare</button></div>`);
  if (f && !f.winner) parts.push(h`<div class="warnb">${icon('info')}<span>Not used: another pack has the same file and wins.</span></div>`);
  if (f && f.save && f.save.copy) parts.push(h`<div class="warnb">${icon('info')}<span>Read-only. Saving makes a copy in ${(packOf(f.save.source) || {name: f.save.source}).name}, which is used from then on.</span></div>`);
  if (f && !f.save) parts.push(h`<div class="warnb">${icon('lock')}<span>${f.note || 'This file cannot be changed.'}</span></div>`);
  if (f && broken(f) && tabOf(f) !== 'json') parts.push(h`<div class="warnb e">${icon('err')}<span class="grow">${broken(f).message}</span><button class="btn sm" data-a="tab" data-k="json">Open JSON</button></div>`);
  el.hidden = !parts.length;
  putNew(el, h`${parts}`);
}
