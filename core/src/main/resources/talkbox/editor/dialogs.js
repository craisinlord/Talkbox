import * as J from './json.js';
import {S, batches, broken, canEdit, dirty, dirtyFiles, discard, gameReady, keepMine, packOf, save, takeTheirs} from './store.js';
import {$, $$, h, icon, lineDiff, make, on, plural, put, toast} from './util.js';

let popOwner = null;

export function closePops(focus) {
  const pops = $$('.pop');
  if (!pops.length) return;
  pops.forEach(p => p.remove());
  if (focus && popOwner && popOwner.isConnected) popOwner.focus();
  popOwner = null;
}

export function place(pop, owner, width, maxHeight, side) {
  closePops();
  popOwner = owner;
  const r = owner.getBoundingClientRect();
  (owner.closest('dialog[open]') || document.body).append(pop);
  const bottom = innerHeight - 8;
  pop.style.width = width + 'px';
  pop.style.maxHeight = Math.min(maxHeight, bottom - 12) + 'px';
  let x = side === 'left' ? r.left - width - 10 : Math.min(innerWidth - width - 10, Math.max(8, r.right - width));
  let y = side === 'left' ? r.top - 60 : r.bottom + 6;
  if (x < 8) {
    x = Math.max(8, r.right - width);
    y = r.bottom + 4;
  }
  y = Math.max(8, Math.min(y, bottom - pop.offsetHeight));
  pop.style.left = x + 'px';
  pop.style.top = y + 'px';
}

export function menu(owner, items) {
  const pop = make(h`<div class="pop menu" role="menu">${items.map(([label, ic], i) => h`<button role="menuitem" data-i="${i}">${icon(ic)}<span>${label}</span></button>`)}</div>`);
  pop.addEventListener('click', e => {
    const b = e.target.closest('[data-i]');
    if (!b) return;
    closePops(true);
    items[Number(b.dataset.i)][2]();
  });
  pop.addEventListener('keydown', arrows);
  place(pop, owner, 190, 420);
  $('button', pop).focus();
}

export function arrows(e) {
  if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') return;
  const all = $$('button', e.currentTarget).filter(b => b.offsetParent);
  const i = all.indexOf(document.activeElement);
  const next = all[(i + (e.key === 'ArrowDown' ? 1 : -1) + all.length) % all.length];
  if (next) {
    e.preventDefault();
    next.focus();
  }
}

let done = null;

export function closeBox(result) {
  const d = $('#box');
  const f = done;
  done = null;
  if (d.open) d.close();
  if (f) f(result === undefined ? null : result);
}

export function show(html, cls) {
  const d = $('#box');
  if (done) closeBox(null);
  closePops();
  d.className = cls || '';
  put(d, html);
  const owner = document.activeElement;
  if (!d.open) d.showModal();
  return new Promise(resolve => {
    done = result => {
      if (owner && owner.isConnected) owner.focus();
      resolve(result);
    };
  });
}

export function ask(o) {
  const promise = show(h`<form class="askf"><div class="dt"><h2>${o.title}</h2></div><div class="askb">${o.input ? h`<label class="fl">${o.input.label}<input class="in" id="askin" value="${o.input.value || ''}" autocomplete="off" spellcheck="false"></label><div class="ferr" id="askerr" hidden></div>` : ''}${o.body || ''}</div><div class="pf"><button type="button" class="btn" data-a="boxCancel">Cancel</button><button type="submit" class="btn pri">${o.ok || 'OK'}</button></div></form>`, 'small');
  const input = $('#askin');
  const form = $('.askf');
  form.addEventListener('submit', e => {
    e.preventDefault();
    if (!input) return closeBox(true);
    const problem = o.check ? o.check(input.value.trim()) : '';
    if (!problem) return closeBox(input.value.trim());
    $('#askerr').textContent = problem;
    $('#askerr').hidden = false;
    input.focus();
  });
  if (input) {
    input.focus();
    input.select();
  }
  return promise;
}

export function editJson(title, text, where) {
  const promise = show(h`<form class="askf tall"><div class="dt"><h2>${title}</h2><span class="dim mono ell grow">${where || ''}</span></div><div class="askb fill"><textarea class="jsed" id="askjson" spellcheck="false" aria-label="JSON">
${J.shownText(text)}</textarea><div class="fnote" id="askerr" role="status">Valid JSON</div></div><div class="pf"><button type="button" class="btn" data-a="boxCancel">Cancel</button><button type="submit" class="btn pri">Apply</button></div></form>`, '');
  const area = $('#askjson');
  const check = () => {
    try {
      J.parse(area.value.trim());
      $('#askerr').textContent = 'Valid JSON';
      $('#askerr').className = 'fnote';
      return true;
    } catch (e) {
      $('#askerr').textContent = e.message;
      $('#askerr').className = 'ferr';
      return false;
    }
  };
  area.addEventListener('input', check);
  $('.askf').addEventListener('submit', e => {
    e.preventDefault();
    if (!check()) return;
    const p = J.normalizedPatch(text, area.value);
    closeBox(p ? J.applyPatch(text, p).trim() : text);
  });
  area.focus();
  area.setSelectionRange(0, 0);
  area.scrollTop = 0;
  return promise;
}

function marks(a, b) {
  const [s, e] = J.commonEnds(a, b);
  return t => h`${t.slice(0, s)}${t.length - e > s ? h`<mark>${t.slice(s, t.length - e)}</mark>` : ''}${t.slice(Math.max(s, t.length - e))}`;
}

const lf = t => t.replace(/^\ufeff/, '').replace(/\r\n?/g, '\n');

export function diffBlock(title, before, after, note) {
  let L = lineDiff(lf(before), lf(after));
  if (before === after) L = [];
  const changed = [];
  L.forEach((x, i) => { if (x.k !== ' ') changed.push(i); });
  const del = L.filter(x => x.k === 'd');
  const add = L.filter(x => x.k === 'a');
  const lines = Math.max(del.length, add.length);
  const wanted = new Set();
  for (const i of changed.slice(0, 400)) for (let k = i - 1; k <= i + 1; k++) if (k >= 0 && k < L.length) wanted.add(k);
  const show1 = [...wanted].sort((a, b) => a - b);
  let cut = Infinity;
  show1.forEach(i => { if (L[i].t.trim()) cut = Math.min(cut, /^[ \t]*/.exec(L[i].t)[0].length); });
  if (cut === Infinity) cut = 0;
  const mark = del.length === 1 && add.length === 1 ? marks(del[0].t.slice(cut), add[0].t.slice(cut)) : t => h`${t}`;
  const rows = [];
  show1.forEach((i, n) => {
    if (n && show1[n - 1] !== i - 1) rows.push(h`<div class="l gapl"><i></i><u></u><span>…</span></div>`);
    const x = L[i];
    const t = x.t.slice(cut);
    rows.push(h`<div class="l ${x.k === ' ' ? '' : x.k}"><i>${x.n || x.o}</i><u>${x.k === 'a' ? '+' : x.k === 'd' ? '−' : ''}</u><span>${x.k === ' ' ? t : mark(t)}</span></div>`);
  });
  if (changed.length > 400) rows.push(h`<div class="l gapl"><i></i><u></u><span>and ${changed.length - 400} more</span></div>`);
  if (!changed.length) rows.push(h`<div class="l gapl"><i></i><u></u><span>${before === after ? 'No difference' : 'Only line ends differ'}</span></div>`);
  return {lines, html: h`<div class="diff" tabindex="0" role="region" aria-label="Changes"><div class="fn">${title}${note || ''}</div>${rows}</div>`};
}

const place1 = f => f.save && f.save.path ? f.save.path : f.path || f.id;

export function openReview(added) {
  const files = dirtyFiles();
  if (!files.length) return;
  let total = 0;
  const blocks = files.map(f => {
    const copy = f.save && f.save.source !== f.source;
    const bad = broken(f);
    const d = diffBlock(h`<b>${place1(f)}</b>`, f.saved, f.text, h`<span class="fntools">${f.disk ? h`<span class="cw">changed on disk</span>` : ''}${f.isNew ? h`<span class="mut">new file</span>` : ''}<button class="tool text" data-a="discardOne" data-k="${f.key}">Discard</button></span>`);
    total += d.lines;
    return h`${d.html}${bad ? h`<div class="warnb e">${icon('err')}<span>${bad.message}. A file that is not valid JSON cannot be saved.</span></div>` : ''}${!canEdit(f) ? h`<div class="warnb e">${icon('lock')}<span>${f.note || 'This file cannot be saved.'}</span></div>` : copy && f.save.copy ? h`<div class="warnb">${icon('info')}<span>The original is read-only. Saving makes a copy in ${(packOf(f.save.source) || {name: f.save.source}).name}, which is used from then on.</span></div>` : copy ? h`<div class="warnb">${icon('info')}<span>Saves to ${(packOf(f.save.source) || {name: f.save.source}).name}.</span></div>` : ''}`;
  });
  const blocked = files.some(f => broken(f) || !canEdit(f));
  const html = h`<div class="rev"><div class="dt"><h2 class="grow">${total === 1 ? '1 line will change' : total + ' lines will change'}${files.length > 1 ? ' in ' + files.length + ' files' : ''}</h2><button class="btn sm ic ghost" data-a="boxCancel" aria-label="Close">${icon('x')}</button></div><div class="revb">${added ? h`<div class="warnb e block">${icon('err')}<div><b>${added.length === 1 ? 'This would not load:' : 'These would not load:'}</b><ul>${added.slice(0, 12).map(p => h`<li>${p.message} <span class="mono">${p.id || ''} ${p.location || ''}</span></li>`)}</ul>The game skips a file with errors.</div></div>` : ''}${blocks}<p class="mut nomargin">Everything else in the files stays as it is, spaces and order included.${S.history ? h` Old versions are kept in <span class="mono">${S.history}</span>.` : ''}</p></div><div class="pf"><button class="btn ghost" data-a="discardAll">Discard changes</button><span class="grow"></span><button class="btn" data-a="boxCancel">Cancel</button><button class="btn pri" data-a="${added ? 'saveAnyway' : 'saveNow'}" id="revsave" ${blocked ? h`disabled` : ''}>${added ? 'Save anyway' : gameReady() ? 'Save and reload in game' : 'Save'}</button></div></div>`;
  show(html, 'wide');
  const b = $('#revsave');
  if (b && !b.disabled) b.focus();
}

export function openConflicts(files) {
  const open = files.filter(f => f && f.disk);
  if (!open.length) return;
  const html = h`<div class="rev"><div class="dt"><h2 class="grow">Changed on disk</h2><button class="btn sm ic ghost" data-a="boxCancel" aria-label="Close">${icon('x')}</button></div><div class="revb"><p class="nomargin">${open.length === 1 ? 'This file was' : 'These files were'} changed outside this page since you started. Nothing was written.</p>${open.map(f => h`${f.disk.text === null ? h`<div class="diff"><div class="fn"><b>${place1(f)}</b></div><div class="l gapl"><i></i><u></u><span>The file was deleted.</span></div></div>` : diffBlock(h`<b>${place1(f)}</b> <span class="mut">from the file on disk to yours</span>`, f.disk.text, f.text).html}<div class="row"><button class="btn" data-a="keepMine" data-k="${f.key}">Keep mine</button><button class="btn" data-a="takeTheirs" data-k="${f.key}">${f.disk.text === null ? 'Drop mine' : 'Take the one on disk'}</button><span class="mut">${f.disk.text === null ? 'Keeping yours writes the file again.' : 'Keeping yours replaces the one on disk when you save.'}</span></div>`)}</div><div class="pf"><button class="btn" data-a="boxCancel">Cancel</button></div></div>`;
  show(html, 'wide');
}

let retry = null;

export async function doSave(files, force) {
  const all = files || dirtyFiles();
  if (!all.length) return true;
  const parts = batches(all);
  if (parts.length === 1) return saveList(all, force);
  for (const part of parts) if (!await saveList(part, force)) return false;
  toast('Saved ' + plural(all.length, 'file') + ' in ' + parts.length + ' parts.');
  return true;
}

async function saveList(list, force) {
  const answer = await save(list, force);
  if (!answer) return false;
  switch (answer.status) {
    case 'saved': {
      retry = null;
      closeBox(null);
      const r = answer.reload;
      const names = list.length === 1 ? list[0].short : plural(list.length, 'file');
      let text = 'Saved ' + names + '.';
      if (r) {
        text += r.ok ? ' Reloaded in the game' + (r.ended ? ', ' + plural(r.ended, 'conversation') + ' ended.' : '.') : ' But the game did not reload it: ' + (r.message || 'no reason given') + '.';
        if (r.ok && r.message) text += ' ' + r.message;
      }
      toast(text);
      return true;
    }
    case 'conflict':
      retry = {files: list, force};
      openConflicts(answer.conflicts.map(c => c.file));
      return false;
    case 'errors':
      openReview(answer.added || []);
      return false;
    case 'failed':
      toast(answer.message || 'Saving failed.');
      return false;
    case 'broken':
      openReview();
      return false;
    case 'blocked':
      toast(answer.message);
      return false;
  }
  return false;
}

function afterConflict() {
  const left = dirtyFiles().filter(f => f.disk);
  if (left.length) return openConflicts(left);
  const r = retry;
  closeBox(null);
  if (r && r.files.some(dirty)) doSave(r.files.filter(dirty), r.force);
  retry = null;
}

on({
  boxCancel: () => {
    retry = null;
    closeBox(null);
  },
  review: () => openReview(),
  saveNow: () => doSave(),
  saveAnyway: () => doSave(null, true),
  discardOne: b => {
    const f = S.files.get(b.dataset.k);
    if (f) discard(f);
    if (dirtyFiles().length) openReview();
    else closeBox(null);
  },
  discardAll: () => {
    dirtyFiles().forEach(discard);
    closeBox(null);
    toast('Changes taken back.');
  },
  keepMine: b => {
    const f = S.files.get(b.dataset.k);
    if (f) keepMine(f);
    afterConflict();
  },
  takeTheirs: b => {
    const f = S.files.get(b.dataset.k);
    if (f) takeTheirs(f);
    afterConflict();
  },
  conflict: () => openConflicts(dirtyFiles().filter(f => f.disk)),
  copyDrafts: async () => {
    const text = dirtyFiles().map(f => '=== ' + (f.path || f.id) + ' ===\n' + f.text).join('\n\n');
    try {
      await navigator.clipboard.writeText(text);
      toast('Copied the text of ' + plural(dirtyFiles().length, 'changed file') + '.');
    } catch (e) {
      show(h`<div class="askf tall"><div class="dt"><h2>Your changes</h2></div><div class="askb fill"><textarea class="jsed" readonly aria-label="Changed files">
${text}</textarea></div><div class="pf"><button class="btn pri" data-a="boxCancel">Close</button></div></div>`, '');
      $('#box textarea').select();
    }
  }
});

export const boxClosed = () => {
  if ($('#box').open) return;
  retry = null;
  if (done) closeBox(null);
};
