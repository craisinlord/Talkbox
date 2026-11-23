import {arrows, closePops, place} from './dialogs.js';
import * as J from './json.js';
import {actText, blank, condText, flagHelp, flags, form, groups, termType, typeLabel} from './logic.js';
import {plain} from './markup.js';
import * as M from './model.js';
import {S, current, isDialogue, list, parsed} from './store.js';
import {targetFiles} from './targets.js';
import {$, $$, h, icon, isObject, make, put, toast} from './util.js';

let P = null;

function read(text) {
  try {
    return {v: J.parseValue(text), error: ''};
  } catch (e) {
    return {v: undefined, error: e.message};
  }
}

function wrapNot(t) {
  return t.not ? '{ "not": ' + t.text + ' }' : t.text;
}

function term(text) {
  const root = J.parse(text);
  if (root.kind === 'object' && root.members.length === 1 && root.members[0].key === 'not') {
    const s = root.members[0].value;
    return {not: true, text: text.slice(s.start, s.end), original: text};
  }
  return {not: false, text, original: text};
}

const textNow = t => t.original !== undefined && t.same ? t.original : wrapNot(t);

function setTerm(t, text) {
  t.text = text;
  t.same = false;
}

export function openPicker(o) {
  const root = parsed(o.read).root;
  const span = root && J.find(root, o.path);
  const src = o.read.text;
  const cut = s => src.slice(s.start, s.end);
  P = {...o, span: span || null, cur: o.i || 0, tab: 'form', mode: 'all', shape: 'none', items: [], listPath: o.path, query: '', owner: document.activeElement, nodes: isDialogue(current()) ? [...M.view(current()).nodes.keys()] : []};
  if (span) {
    if (span.kind === 'array') {
      P.shape = 'list';
      P.items = span.items;
    } else if (o.kind === 'cond' && span.kind === 'object' && span.members.length === 1 && ['all', 'any'].includes(span.members[0].key) && span.members[0].value.kind === 'array') {
      P.shape = span.members[0].key;
      P.mode = P.shape;
      P.items = span.members[0].value.items;
      P.listPath = [...o.path, P.shape];
    } else if (cut(span) === 'null') P.shape = 'none';
    else {
      P.shape = 'single';
      P.items = [span];
    }
  }
  P.terms = P.items.map((s, index) => ({...o.kind === 'cond' ? term(cut(s)) : {not: false, text: cut(s), original: cut(s)}, index, same: true}));
  if (o.add || !P.terms.length) {
    P.terms.push({not: false, text: blank(o.kind, o.kind === 'cond' ? 'talkbox:flag' : 'talkbox:set_flag'), index: -1});
    P.cur = P.terms.length - 1;
  }
  P.cur = Math.min(P.cur, P.terms.length - 1);
  const t = P.terms[P.cur];
  if (t && !form(P.kind, read(t.text).v)) P.tab = 'json';
  const d = $('#dlg');
  draw();
  if (!d.open) d.showModal();
  const first = $('#dlg [data-pf]') || $('#dlg [data-pa=ok]');
  if (first) first.focus();
}

const say = t => {
  const r = read(wrapNot(t));
  return r.error ? 'not valid JSON' : P.kind === 'cond' ? condText(r.v) : actText(r.v);
};

function draw() {
  const t = P.terms[P.cur];
  const v = t ? read(t.text).v : undefined;
  const type = t ? termType(P.kind, v) : null;
  const typeList = $('#dlg .tl');
  const scroll = typeList ? typeList.scrollTop : 0;
  put($('#dlg'), h`<div class="dlg"><div class="dt"><h2>${P.kind === 'cond' ? 'Condition' : 'Actions'}</h2><span class="dim mono ell grow">${P.read.id} &nbsp; ${J.pathText(P.path).slice(1)}</span><button class="btn sm ic ghost" data-pa="close" aria-label="Close">${icon('x')}</button></div>
<div class="terms">${P.kind === 'cond' ? P.terms.length > 1 ? h`<span class="seg"><button data-pa="mode" data-v="all" aria-pressed="${P.mode === 'all' ? 'true' : 'false'}">All of</button><button data-pa="mode" data-v="any" aria-pressed="${P.mode === 'any' ? 'true' : 'false'}">Any of</button></span>` : h`<span class="mut">Passes when</span>` : h`<span class="mut">In this order</span>`}${P.terms.map((x, i) => h`<span class="term" aria-current="${i === P.cur ? 'true' : 'false'}"><button data-pa="term" data-i="${i}"><span class="ell">${say(x)}</span></button>${P.kind === 'act' && i > 0 ? h`<button class="x" data-pa="up" data-i="${i}" aria-label="Move earlier" title="Earlier">${icon('back')}</button>` : ''}<button class="x" data-pa="del" data-i="${i}" aria-label="Remove">${icon('x')}</button></span>`)}<button class="btn sm ghost" data-pa="add">${icon('plus')}Add</button></div>
<div class="dbody"><div class="types"><div class="search">${icon('search')}<input class="in" id="pq" placeholder="Find a type" aria-label="Find a type" value="${P.query}" autocomplete="off" spellcheck="false"></div><div class="tl">${types(type)}</div></div>
<div class="form"><div class="tabs" role="tablist"><button class="tab" role="tab" data-pa="tab" data-v="form" aria-selected="${P.tab === 'form' ? 'true' : 'false'}">Form</button><button class="tab" role="tab" data-pa="tab" data-v="json" aria-selected="${P.tab === 'json' ? 'true' : 'false'}">JSON</button><span class="grow"></span><span class="dim mono ell">${type || ''}</span></div>${!t ? h`<div class="fbody mut">${P.kind === 'cond' ? 'Nothing here. Without a condition it is always on.' : 'No actions.'}</div>` : P.tab === 'json' ? h`<div class="fbody"><textarea class="jsed" id="pj" spellcheck="false" aria-label="JSON">
${J.shownText(t.text)}</textarea><div id="pjm" class="fnote" role="status">${read(t.text).error || 'Valid JSON'}</div></div>` : fields(t, v)}</div></div>
<div class="pf"><button class="btn ghost" data-pa="clear">Remove all</button><span class="grow"></span><button class="btn" data-pa="close">Cancel</button><button class="btn pri" data-pa="ok" ${P.readOnly ? h`disabled` : ''}>Apply</button></div></div>`);
  const next = $('#dlg .tl');
  if (next) next.scrollTop = scroll;
}

function types(type) {
  const q = P.query.toLowerCase();
  const out = groups(P.kind).map(([title, ids]) => {
    const rows = ids.filter(t => typeLabel(t).toLowerCase().includes(q) || t.toLowerCase().includes(q)).map(t => h`<button data-pa="type" data-v="${t}" aria-current="${t === type ? 'true' : 'false'}"><span class="ell">${typeLabel(t)}</span>${title === 'Written as JSON' ? h`<small>JSON</small>` : ''}</button>`);
    return rows.length ? h`<h4>${title}</h4>${rows}` : '';
  });
  return out.some(x => x !== '') ? h`${out}` : h`<h4>No such type</h4>`;
}

const CHOICES = new Map(Object.entries({
  npc: () => [list('npc').map(x => x.id), 'this NPC'],
  quest: () => [list('quest').map(x => x.id), 'choose'],
  dialogue: () => [list('dialogue').map(x => x.id), 'this dialogue'],
  node: () => [P.nodes, 'choose'],
  gesture: () => [S.catalog.gestures, 'choose'],
  emote: () => [S.catalog.emotes, 'choose'],
  bool: help => [['true', 'false'], 'not set (' + help + ')']
}));

function fields(t, v) {
  const spec = form(P.kind, v);
  const says = h`<div class="says" id="says">${saysHtml(t)}</div>`;
  if (!spec) return h`<div class="fbody"><p class="mut nomargin">There is no form for this. Write it in the JSON tab.</p>${says}</div>`;
  const get = k => spec.plain ? v : isObject(v) ? v[k] : undefined;
  const one = ([k, how, label, help]) => {
    const cur = get(k);
    const shown = cur === undefined || cur === null ? '' : typeof cur === 'number' ? rawOf(t, k) : String(cur);
    const attrs = h`data-pf="${k}" data-kind="${Array.isArray(how) ? 'text' : how}"`;
    const options = (values, empty) => h`<select class="sel" ${attrs}><option value="">${empty}</option>${values.map(x => h`<option ${x === cur ? h`selected` : ''}>${x}</option>`)}${cur !== undefined && cur !== null && cur !== '' && !values.includes(cur) ? h`<option selected>${String(cur)}</option>` : ''}</select>`;
    let input;
    const choice = Array.isArray(how) ? [how, 'not set'] : CHOICES.has(how) ? CHOICES.get(how)(help) : null;
    if (choice) input = options(...choice);
    else input = h`<input class="in" ${attrs} value="${shown}" ${how === 'num' ? h`inputmode="decimal"` : ''} ${how === 'flag' ? h`list="flags"` : ''} autocomplete="off" spellcheck="false">`;
    const hint = how === 'flag' ? h`<datalist id="flags">${[...new Set([...flags().set.keys(), ...flags().read.keys()])].slice(0, 500).map(x => h`<option value="${x}">`)}</datalist><span class="help" id="fhelp">${flagHelp(shown)}</span>` : typeof help === 'string' ? h`<span class="help">${help}</span>` : '';
    return h`<label class="fl">${label}${input}${hint}</label>`;
  };
  return h`<div class="fbody">${P.kind === 'cond' ? h`<span class="seg start"><button data-pa="not" data-v="0" aria-pressed="${t.not ? 'false' : 'true'}">Must be true</button><button data-pa="not" data-v="1" aria-pressed="${t.not ? 'true' : 'false'}">Must not be true</button></span>` : ''}${spec.fields.map(one)}${spec.fields.length ? '' : h`<p class="mut nomargin">This type has no fields.</p>`}${spec.extra.length ? h`<div class="fnote">Also set: ${spec.extra.map(k => h`<span class="mono">${k}</span> `)}. Change it in the JSON tab.</div>` : ''}${says}</div>`;
}

function rawOf(t, k) {
  const s = J.find(J.parse(t.text), [k]);
  return s ? t.text.slice(s.start, s.end) : '';
}

const saysHtml = t => h`${P.kind === 'cond' ? 'Passes when: ' : 'Does: '}<b>${say(t)}</b><span class="mono">${J.shownText(wrapNot(t)).slice(0, 600)}</span>`;

function setField(t, k, kind, raw) {
  const v = read(t.text).v;
  const type = termType(P.kind, v);
  if (type === 'expression text') return setTerm(t, J.string(raw));
  let text = t.text;
  if (typeof v === 'string') {
    if (raw === '') return undefined;
    text = J.inline({type: v});
  }
  let next;
  if (raw === '') next = undefined;
  else if (kind === 'num') {
    if (!J.isJsonNumber(raw)) return 'Not a number';
    next = new J.Raw(raw);
  } else if (kind === 'bool') next = raw === 'true';
  else if (kind === 'any') next = raw === 'true' || raw === 'false' || J.isJsonNumber(raw) ? new J.Raw(raw) : raw;
  else next = raw;
  const root = J.parse(text);
  const at = J.find(root, [k]);
  const required = k === 'flag' || k === 'item' || k === 'quest' || k === 'variable';
  if (next === undefined && required) next = '';
  let edits = [];
  if (next === undefined) edits = at ? [{op: 'remove', path: [k]}] : [];
  else if (at && at.kind === 'string' && typeof next === 'string') edits = [{op: 'text', path: [k], text: next}];
  else edits = at ? [{op: 'set', path: [k], value: next}] : [{op: 'insert', path: [], key: k, value: next}];
  try {
    setTerm(t, J.apply(text, edits).text);
  } catch (e) {
    return e.message;
  }
  return undefined;
}

function apply() {
  const bad = P.terms.findIndex(t => read(wrapNot(t)).error);
  if (bad >= 0) {
    P.cur = bad;
    P.tab = 'json';
    draw();
    toast('This is not valid JSON.');
    return;
  }
  const texts = P.terms.map(textNow);
  const raws = texts.map(t => new J.Raw(t));
  const kept = P.terms.filter(t => t.index >= 0).map(t => t.index);
  const ordered = kept.every((x, i) => !i || kept[i - 1] < x) && P.terms.slice(kept.length).every(t => t.index < 0);
  const mode = P.shape === 'list' ? 'all' : P.shape;
  let result = null;
  if (!P.terms.length) result = {next: undefined};
  else if ((P.shape === 'list' || P.shape === 'all' || P.shape === 'any') && (P.kind === 'act' || mode === P.mode || P.terms.length < 2) && ordered) {
    const edits = [];
    P.terms.forEach((t, i) => { if (t.index >= 0 && textNow(t) !== t.original) edits.push({op: 'set', path: [...P.listPath, t.index], value: raws[i]}); });
    for (let i = P.items.length - 1; i >= 0; i--) if (!kept.includes(i)) edits.push({op: 'remove', path: [...P.listPath, i]});
    P.terms.forEach((t, i) => { if (t.index < 0) edits.push({op: 'insert', path: P.listPath, value: raws[i]}); });
    result = {edits};
  } else if (P.terms.length === 1 && P.kind === 'cond') {
    if (P.shape === 'single' && textNow(P.terms[0]) === P.terms[0].original) result = {edits: []};
    else result = {next: raws[0]};
  } else if (P.kind === 'act') {
    result = P.shape === 'single' && P.terms.length === 1 ? textNow(P.terms[0]) === P.terms[0].original && P.terms[0].index === 0 ? {edits: []} : {next: raws[0]} : {next: raws};
  } else result = {next: P.mode === 'any' ? {any: raws} : raws};
  const commit = P.commit;
  close();
  if (result.edits) {
    if (result.edits.length) commit(result.edits);
  } else commit(null, result.next);
}

function close() {
  const d = $('#dlg');
  if (d.open) d.close();
}

export function pickerClosed() {
  if (P && P.owner && P.owner.isConnected) P.owner.focus();
  P = null;
}

export function pickerClick(e) {
  if (!P) return;
  const b = e.target.closest('[data-pa]');
  if (!b) {
    if (e.target === $('#dlg')) close();
    return;
  }
  const a = b.dataset.pa;
  const v = b.dataset.v;
  const i = Number(b.dataset.i);
  if (a === 'close') return close();
  if (a === 'ok') return apply();
  if (a === 'mode') P.mode = v;
  else if (a === 'term') {
    P.cur = i;
    P.tab = form(P.kind, read(P.terms[i].text).v) ? 'form' : 'json';
  } else if (a === 'del') {
    P.terms.splice(i, 1);
    P.cur = Math.max(0, Math.min(P.cur, P.terms.length - 1));
  } else if (a === 'up') {
    P.terms.splice(i - 1, 0, P.terms.splice(i, 1)[0]);
    P.cur = i - 1;
  } else if (a === 'add') {
    P.terms.push({not: false, text: blank(P.kind, P.kind === 'cond' ? 'talkbox:flag' : 'talkbox:give_item'), index: -1});
    P.cur = P.terms.length - 1;
    P.tab = 'form';
  } else if (a === 'tab') P.tab = v;
  else if (a === 'not') {
    const t = P.terms[P.cur];
    if (t.not !== (v === '1')) {
      t.not = v === '1';
      t.same = false;
    }
  } else if (a === 'clear') {
    P.terms = [];
    P.cur = 0;
  } else if (a === 'type') {
    if (!P.terms[P.cur]) P.terms[P.cur = 0] = {not: false, index: -1};
    const t = P.terms[P.cur];
    if (t.text === undefined || termType(P.kind, read(t.text).v) !== v) setTerm(t, blank(P.kind, v));
    P.tab = form(P.kind, read(t.text).v) ? 'form' : 'json';
  }
  draw();
  const again = $$('#dlg [data-pa="' + a + '"]').find(x => (x.dataset.v || '') === (v || '') && (x.dataset.i || '') === (b.dataset.i || ''));
  if (a === 'add' || a === 'type') {
    const first = $('#dlg [data-pf], #pj');
    if (first) first.focus();
  } else if (again) again.focus();
  else $('#dlg [data-pa=ok]').focus();
}

export function pickerInput(e) {
  if (!P) return;
  const x = e.target;
  if (x.id === 'pq') {
    P.query = x.value;
    const t = P.terms[P.cur];
    put($('#dlg .tl'), types(t ? termType(P.kind, read(t.text).v) : null));
    return;
  }
  const t = P.terms[P.cur];
  if (!t) return;
  if (x.id === 'pj') {
    const p = J.normalizedPatch(t.text, x.value);
    const text = (p ? J.applyPatch(t.text, p) : t.text);
    const r = read(text);
    setTerm(t, text.trim());
    $('#pjm').textContent = r.error || 'Valid JSON';
    $('#pjm').className = r.error ? 'ferr' : 'fnote';
  } else if (x.dataset.pf) {
    const problem = setField(t, x.dataset.pf, x.dataset.kind, x.value);
    x.setAttribute('aria-invalid', problem ? 'true' : 'false');
    x.title = problem || '';
    if (x.dataset.kind === 'flag') $('#fhelp').textContent = flagHelp(x.value);
    put($('#says'), saysHtml(t));
  } else return;
  const label = $$('#dlg .term > button:first-child .ell')[P.cur];
  if (label) label.textContent = say(t);
}

export function openTarget(owner, o) {
  const f = o.file;
  const v = M.view(f);
  const cur = typeof o.value === 'string' ? o.value : '';
  const pop = make(h`<div class="pop" role="dialog" aria-label="Choose a target"><div class="search">${icon('search')}<input class="in" placeholder="Find a node or file" aria-label="Find a target" autocomplete="off" spellcheck="false"></div><div class="tlist"></div><div class="pf left"><button class="btn sm ghost" data-new="1">${icon('plus')}<span>New node</span></button>${o.clear && cur ? h`<button class="btn sm ghost" data-v="">Remove the target</button>` : ''}</div></div>`);
  const name = id => f.ns === id.slice(0, id.indexOf(':')) ? id.slice(id.indexOf(':') + 1) : id;
  const rows = [];
  for (const [id, x] of v.nodes) {
    const n = M.norm(x.raw);
    rows.push(['In this dialogue', id, M.typeInfo(n).icon, id, n.lines ? plain(M.lineText(n.lines[0]), v.params) : isObject(n.raw) && n.raw.prompt !== undefined ? plain(M.textOf(n.raw.prompt), v.params) : M.typeInfo(n).label, true]);
  }
  rows.push(['Conversation', '@end', 'stop', '@end', 'Ends the conversation', true], ['Conversation', '@return', 'back', '@return', 'Back to the dialogue that called this one', true]);
  for (const [category, to] of targetFiles()) {
    for (const x of list(category)) if (x !== f) rows.push([to.title, '@' + category + ':' + x.id, to.icon, name(x.id), to.sub, false]);
  }
  const fill = q => {
    const needle = q.toLowerCase();
    const groupsOut = new Map();
    let n = 0;
    for (const r of rows) {
      if (needle && !(r[3] + ' ' + r[4]).toLowerCase().includes(needle)) continue;
      if (++n > 260) break;
      if (!groupsOut.has(r[0])) groupsOut.set(r[0], []);
      groupsOut.get(r[0]).push(h`<button data-v="${r[1]}" aria-current="${r[1] === cur ? 'true' : 'false'}">${icon(r[2])}<span class="${r[5] ? 'mono' : ''} ell">${r[3]}</span><small>${r[4]}</small></button>`);
    }
    put($('.tlist', pop), groupsOut.size ? h`${[...groupsOut].map(([t, b]) => h`<h4>${t}</h4>${b}`)}${n > 260 ? h`<h4>More: type to search</h4>` : ''}` : h`<h4>Nothing found</h4>`);
    $('[data-new] span', pop).textContent = q && /^[A-Za-z0-9_\-./]+$/.test(q) && !v.nodes.has(q) ? 'New node ' + q : 'New node';
  };
  fill('');
  pop.addEventListener('input', e => fill(e.target.value.trim()));
  pop.addEventListener('keydown', e => {
    if (e.key === 'Enter' && e.target.tagName === 'INPUT') {
      const b = $('.tlist [data-v]', pop);
      if (b) {
        e.preventDefault();
        b.click();
      }
    } else arrows(e);
  });
  pop.addEventListener('click', e => {
    const b = e.target.closest('[data-v]');
    if (b) {
      closePops(true);
      o.choose(b.dataset.v === '' ? undefined : b.dataset.v);
    } else if (e.target.closest('[data-new]')) {
      const q = $('input', pop).value.trim();
      closePops();
      o.create(/^[A-Za-z0-9_\-./]+$/.test(q) && !v.nodes.has(q) ? q : '');
    }
  });
  place(pop, owner, innerWidth < 1400 ? 340 : 372, 470, 'left');
  const c = $('[aria-current=true]', pop);
  if (c) {
    const l = $('.tlist', pop);
    l.scrollTop = c.offsetTop - l.offsetTop - 120;
  }
  $('input', pop).focus({preventScroll: true});
}
