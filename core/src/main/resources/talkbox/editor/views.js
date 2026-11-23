import * as F from './fields.js';
import {condText} from './logic.js';
import {plain} from './markup.js';
import * as J from './json.js';
import * as M from './model.js';
import {S, broken, canEdit, current, editText, parsed, problemsOf} from './store.js';
import {$, h, icon, isObject, put} from './util.js';

function whoCell(label, small) {
  return h`<div class="who">${label}${small ? h`<small>${small}</small>` : ''}</div>`;
}

function scriptNode(f, v, id) {
  const owner = v.nodes.get(id).file;
  const n = M.norm(v.nodes.get(id).raw);
  const t = M.typeInfo(n);
  const own = owner === f && canEdit(f);
  const raw = isObject(n.raw) ? n.raw : {};
  const rows = [];
  const cell = (kind, i, slot, label) => own ? F.textarea(kind, i, slot, {label, node: id}) : h`<div class="ro">${plain(slot.text, v.params)}</div>`;
  (n.lines || []).forEach((l, i) => {
    const s = M.speakerInfo(M.lineSpeaker(v, owner, n, l));
    const slot = M.textSlot(l, [], 'entry');
    const small = [isObject(l) && typeof l.mood === 'string' ? l.mood : '', isObject(l) && l.if !== undefined ? condText(l.if) : ''].filter(Boolean).join(', ');
    rows.push(h`<div class="sl">${whoCell(s.label, small)}${slot ? cell('line', i, slot, id + ' line ' + (i + 1)) : h`<div class="ro mono">${J.inline(l).slice(0, 200)}</div>`}</div>`);
  });
  if (raw.prompt !== undefined) {
    const slot = M.textSlot(raw.prompt, [], 'field');
    const who = M.speakerInfo(M.lineSpeaker(v, owner, typeof raw.speaker === 'string' ? n : {raw: null}, null));
    if (slot) rows.push(h`<div class="sl">${whoCell(who.label, 'prompt')}${cell('prompt', 0, slot, id + ' prompt')}</div>`);
  }
  (n.choices || []).forEach((c, i) => {
    const slot = M.textSlot(c, [], 'entry');
    if (!slot) return;
    const to = isObject(c) && (c.goto === undefined || typeof c.goto === 'string') ? M.target(c.goto).label : 'JSON';
    rows.push(h`<div class="sl choicel"><div class="who">${icon('chev')}</div><div class="cl">${cell('choice', i, slot, id + ' choice ' + (i + 1))}<span class="to" title="${c.if !== undefined ? condText(c.if) : ''}">${c.if !== undefined ? h`<span class="ell">${condText(c.if)}</span>` : ''}<span class="ell">→ ${to}</span></span></div></div>`);
  });
  if (!rows.length) {
    rows.push(h`<div class="sc mut">${M.summary(n)}</div>`);
  }
  const then = typeof raw.then === 'string' ? 'then ' + M.target(raw.then).label : '';
  return h`<section class="sn ${id === S.node ? 'on' : ''}" data-n="${id}"><button class="sh" data-a="scriptNode" data-n="${id}"><span class="${t.cls} flex">${icon(t.icon)}</span><b>${id}</b><span class="dim">${typeof raw.mode === 'string' ? raw.mode : ''}${owner !== f ? ' from template' : ''}</span><span class="grow"></span><span class="dim">${then}</span></button>${rows}</section>`;
}

export function renderScript() {
  const f = current();
  const v = M.view(f);
  const old = $('#script');
  const y = old ? old.scrollTop : 0;
  put($('#view'), h`<div id="script"><div class="page">${M.flow(f).map(id => scriptNode(f, v, id))}</div></div>`);
  $('#script').scrollTop = y;
}

export function scrollScript() {
  const n = $('.sn.on');
  if (n) $('#script').scrollTop = n.offsetTop - 20;
}

export function markScript() {
  for (const x of document.querySelectorAll('.sn')) x.classList.toggle('on', x.dataset.n === S.node);
}

let jsonFile = null;

export function renderJson(force) {
  const f = current();
  if (jsonFile === f && $('#jsonta') && !force) {
    const ta = $('#jsonta');
    const shown = J.shownText(f.text);
    if (ta.value !== shown) {
      const {selectionStart: a, selectionEnd: b, scrollTop: y} = ta;
      ta.value = shown;
      ta.setSelectionRange(a, b);
      ta.scrollTop = y;
    }
    gutter();
    jsonStatus();
    return;
  }
  jsonFile = f;
  put($('#view'), h`<div id="jsonv"><div id="jstat" role="status"></div><div class="jw"><pre id="jgut" aria-hidden="true"></pre><textarea id="jsonta" spellcheck="false" wrap="off" autocomplete="off" aria-label="${f.id} as JSON" ${canEdit(f) ? '' : h`readonly`}></textarea></div></div>`);
  const ta = $('#jsonta');
  ta.value = J.shownText(f.text);
  const gut = $('#jgut');
  ta.addEventListener('scroll', () => { gut.scrollTop = ta.scrollTop; });
  ta.addEventListener('input', () => {
    editText(f, ta.value, {tag: 'json', typing: true, json: true});
    gutter();
    jsonStatus();
  });
  ta.addEventListener('keydown', e => {
    if (e.key !== 'Tab' || e.ctrlKey || e.altKey || e.metaKey || ta.readOnly || !ta.dataset.typed) return;
    e.preventDefault();
    const style = f.good && f.good.root ? J.detectStyle(broken(f) ? '{}' : f.text, broken(f) ? J.parse('{}') : f.good.root).indent : '  ';
    ta.setRangeText(e.shiftKey ? '' : style, ta.selectionStart, ta.selectionEnd, 'end');
    ta.dispatchEvent(new Event('input'));
  });
  ta.addEventListener('keydown', e => {
    if (e.key === 'Escape') delete ta.dataset.typed;
    else if (e.key.length === 1) ta.dataset.typed = '1';
  });
  gutterLines = 0;
  gutter();
  jsonStatus();
}

let gutterLines = 0;

function gutter() {
  const ta = $('#jsonta');
  let n = 1;
  for (let i = ta.value.indexOf('\n'); i >= 0; i = ta.value.indexOf('\n', i + 1)) n++;
  if (n !== gutterLines || !$('#jgut').textContent) {
    gutterLines = n;
    $('#jgut').textContent = Array.from({length: n}, (_, i) => i + 1).join('\n') + '\n\n';
  }
  $('#jgut').scrollTop = ta.scrollTop;
}

export function jsonStatus() {
  const el = $('#jstat');
  const f = current();
  if (!el || jsonFile !== f) return;
  const e = broken(f);
  const list = problemsOf(f).filter(p => p.severity !== 'INFO');
  if (e) put(el, h`<button class="jp ce" data-a="jsonGo" data-i="${shownOffset(f.text, e.position)}">${icon('err')}<span>${e.message}</span></button>`);
  else if (list.length) put(el, h`${list.slice(0, 3).map(p => h`<button class="jp ${p.severity === 'ERROR' ? 'ce' : 'cw'}" data-a="jsonGo" data-i="${offsetOf(f, p.location)}">${icon(p.severity === 'ERROR' ? 'err' : 'warn')}<span>${p.message}</span></button>`)}${list.length > 3 ? h`<span class="mut">and ${list.length - 3} more</span>` : ''}`);
  else put(el, h`<span class="mut">${canEdit(f) ? 'Valid JSON' : f.note || 'This file cannot be changed.'}</span>`);
  el.classList.toggle('bad', !!e);
}

function shownOffset(text, position) {
  return J.shownText(text.slice(0, position)).length;
}

function offsetOf(f, location) {
  const p = parsed(f);
  if (!p.root) return 0;
  const path = M.locate(f, location);
  for (let i = path.length; i >= 0; i--) {
    const span = J.find(p.root, path.slice(0, i));
    if (span) return shownOffset(f.text, span.start);
  }
  return 0;
}

export function goTo(offset) {
  const ta = $('#jsonta');
  if (!ta) return;
  ta.focus();
  ta.setSelectionRange(offset, offset);
  const line = ta.value.slice(0, offset).split('\n').length - 1;
  ta.scrollTop = Math.max(0, line * 20 - ta.clientHeight / 3);
  $('#jgut').scrollTop = ta.scrollTop;
}

export function goToPath(path) {
  const f = current();
  const p = parsed(f);
  const span = p.root && J.find(p.root, path);
  if (span) goTo(shownOffset(f.text, span.start));
}

export function goToLocation(location) {
  goTo(offsetOf(current(), location));
}

export const jsonShown = () => !!$('#jsonta') && jsonFile === current();
export const leaveJson = () => { jsonFile = null; };
