import {api} from './api.js';
import {arrows, closePops, place} from './dialogs.js';
import * as J from './json.js';
import {actText, blank, condText, flagHelp, flags, form, groups, termType, typeLabel} from './logic.js';
import {plain} from './markup.js';
import * as M from './model.js';
import {S, current, gameReady, isDialogue, list, offline, parsed} from './store.js';
import {chooseMedia} from './media.js';
import {targetFiles} from './targets.js';
import {$, $$, asList, debounce, h, icon, isObject, make, put, toast} from './util.js';

let P = null;
const stack = [];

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
  P = {...o, src, span: span || null, cur: o.i || 0, tab: 'form', mode: 'all', shape: 'none', depth: stack.length, items: [], listPath: o.path, query: '', owner: document.activeElement, nodes: isDialogue(current()) ? [...M.view(current()).nodes.keys()] : []};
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
  put($('#dlg'), h`<div class="dlg"><div class="dt">${P.depth ? h`<button class="btn sm ghost" data-pa="close" title="Back without changing">${icon('back')}Back</button>` : ''}<h2>${P.title || (P.kind === 'cond' ? 'Condition' : 'Actions')}</h2><span class="dim mono ell grow">${P.depth ? 'inside ' + stack.map(x => x.title || (x.kind === 'cond' ? 'condition' : 'actions')).join(' › ') : h`${P.read.id} &nbsp; ${J.pathText(P.path).slice(1)}`}</span><button class="btn sm ic ghost" data-pa="${P.depth ? 'closeAll' : 'close'}" aria-label="Close">${icon('x')}</button></div>
<div class="terms">${P.kind === 'cond' ? P.terms.length > 1 && !P.group ? h`<span class="seg"><button data-pa="mode" data-v="all" aria-pressed="${P.mode === 'all' ? 'true' : 'false'}">All of</button><button data-pa="mode" data-v="any" aria-pressed="${P.mode === 'any' ? 'true' : 'false'}">Any of</button></span>` : h`<span class="mut">Passes when</span>` : h`<span class="mut">In this order</span>`}${P.terms.map((x, i) => h`<span class="term" aria-current="${i === P.cur ? 'true' : 'false'}"><button data-pa="term" data-i="${i}"><span class="ell">${say(x)}</span></button>${P.kind === 'act' && i > 0 ? h`<button class="x" data-pa="up" data-i="${i}" aria-label="Move earlier" title="Earlier">${icon('back')}</button>` : ''}<button class="x" data-pa="del" data-i="${i}" aria-label="Remove">${icon('x')}</button></span>`)}<button class="btn sm ghost" data-pa="add">${icon('plus')}Add</button></div>
<div class="dbody"><div class="types"><div class="search">${icon('search')}<input class="in" id="pq" placeholder="Find a type" aria-label="Find a type" value="${P.query}" autocomplete="off" spellcheck="false"></div><div class="tl">${types(type)}</div></div>
<div class="form"><div class="tabs" role="tablist"><button class="tab" role="tab" data-pa="tab" data-v="form" aria-selected="${P.tab === 'form' ? 'true' : 'false'}">Form</button><button class="tab" role="tab" data-pa="tab" data-v="json" aria-selected="${P.tab === 'json' ? 'true' : 'false'}">JSON</button><span class="grow"></span><span class="dim mono ell">${type || ''}</span></div>${!t ? h`<div class="fbody mut">${P.kind === 'cond' ? 'Nothing here. Without a condition it is always on.' : 'No actions.'}</div>` : P.tab === 'json' ? h`<div class="fbody"><textarea class="jsed" id="pj" spellcheck="false" aria-label="JSON">
${J.shownText(t.text)}</textarea><div id="pjm" class="fnote" role="status">${read(t.text).error || 'Valid JSON'}</div></div>` : fields(t, v)}</div></div>
<div class="pf"><button class="btn ghost" data-pa="clear">Remove all</button><span class="grow"></span><button class="btn" data-pa="close">${P.depth ? 'Back' : 'Cancel'}</button><button class="btn pri" data-pa="ok" ${P.readOnly ? h`disabled` : ''}>${P.depth ? 'Keep these' : 'Apply'}</button></div></div>`);
  const next = $('#dlg .tl');
  if (next) next.scrollTop = scroll;
  if ($('#xstat')) checkSoon();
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
  faction: () => [list('faction').map(x => x.id), 'choose'],
  battle: help => [list('battle').map(x => x.id), /empty/.test(help || '') ? 'not set' : 'choose'],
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
    if (how === 'acts' || how === 'conds') return nested(k, how, cur, label, help);
    const shown = cur === undefined || cur === null ? '' : typeof cur === 'number' ? rawOf(t, k) : Array.isArray(cur) ? cur.join(' ') : String(cur);
    const attrs = h`data-pf="${k}" data-kind="${Array.isArray(how) ? 'text' : how}"`;
    const options = (values, empty) => h`<select class="sel" ${attrs}><option value="">${empty}</option>${values.map(x => h`<option ${x === cur ? h`selected` : ''}>${x}</option>`)}${cur !== undefined && cur !== null && cur !== '' && !values.includes(cur) ? h`<option selected>${String(cur)}</option>` : ''}</select>`;
    let input;
    const choice = Array.isArray(how) ? [how, 'not set'] : CHOICES.has(how) ? CHOICES.get(how)(help) : null;
    if (how === 'expr') return exprField(k, shown, label);
    if (choice) input = options(...choice);
    else input = h`<input class="in" ${attrs} value="${shown}" ${how === 'num' ? h`inputmode="decimal"` : ''} ${how === 'flag' ? h`list="flags"` : ''} autocomplete="off" spellcheck="false">`;
    if (how === 'sound' && !P.readOnly) input = h`<span class="act">${input}<button type="button" class="btn sm" data-pa="media" data-f="${k}" data-m="ogg" title="Choose or add a sound">Choose</button></span>`;
    if (how === 'pos' && gameReady()) input = h`<span class="act">${input}<button type="button" class="btn sm" data-pa="here" data-f="${k}" title="Where you stand in the game">Here</button></span>`;
    const hint = how === 'flag' ? h`<datalist id="flags">${[...new Set([...flags().set.keys(), ...flags().read.keys()])].slice(0, 500).map(x => h`<option value="${x}">`)}</datalist><span class="help" id="fhelp">${flagHelp(shown)}</span>` : typeof help === 'string' ? h`<span class="help">${help}</span>` : '';
    return h`<label class="fl">${label}${input}${hint}</label>`;
  };
  return h`<div class="fbody">${P.kind === 'cond' ? h`<span class="seg start"><button data-pa="not" data-v="0" aria-pressed="${t.not ? 'false' : 'true'}">Must be true</button><button data-pa="not" data-v="1" aria-pressed="${t.not ? 'true' : 'false'}">Must not be true</button></span>` : ''}${spec.fields.map(one)}${spec.fields.length ? '' : h`<p class="mut nomargin">This type has no fields.</p>`}${spec.extra.length ? h`<div class="fnote">Also set: ${spec.extra.map(k => h`<span class="mono">${k}</span> `)}. Change it in the JSON tab.</div>` : ''}${says}</div>`;
}

function nested(k, how, cur, label, help) {
  const items = how === 'acts' ? asList(cur) : Array.isArray(cur) ? cur : [];
  const say = x => how === 'acts' ? actText(x) : condText(x);
  return h`<div class="fl">${label}<div class="nest">${items.length ? h`<ol>${items.map(x => h`<li>${say(x)}</li>`)}</ol>` : h`<span class="dim">${how === 'acts' ? 'No actions yet' : 'No conditions yet'}</span>`}<button type="button" class="btn sm" data-pa="nest" data-f="${k}" data-kind="${how === 'acts' ? 'act' : 'cond'}">${items.length ? 'Change these' : 'Add some'}</button></div>${typeof help === 'string' ? h`<span class="help">${help}</span>` : ''}</div>`;
}

const FN_HELP = {
  flag: ["flag('player.met_smith')", 'true when the flag is set'], var: ["var('player.coins')", "a variable's value"], items: ["items('minecraft:wheat')", 'how many the player carries'],
  has_item: ["has_item('minecraft:wheat', 3)", 'carries at least that many'], met: ['met()', 'has talked to this NPC before'], times_talked: ['times_talked()', 'conversations with this NPC'],
  seen: ["seen('node')", 'has been at the node'], visits: ["visits('node')", 'times at the node'], chose: ["chose('node:choice')", 'picked that choice'],
  advancement: ["advancement('minecraft:story/mine_stone')", 'has the advancement'], kills: ["kills('minecraft:zombie')", 'how many killed'], score: ["score('objective')", 'scoreboard score'],
  xp_level: ['xp_level()', "the player's level"], day: ['day()', 'the day number'], time: ['time()', 'time of day, 0 to 24000'], dimension: ['dimension()', 'the dimension id'], biome: ['biome()', 'the biome id'],
  raining: ['raining()', 'it rains'], thundering: ['thundering()', 'it thunders'], distance: ['distance()', 'blocks to the NPC'], npc_activity: ['npc_activity()', 'what the NPC does'],
  schedule_block: ['schedule_block()', "the NPC's schedule block"], affinity: ['affinity()', 'affinity with this NPC, or affinity(npc)'], affinity_tier: ['affinity_tier()', 'affinity tier'],
  gifted_today: ['gifted_today()', 'got a gift today'], reputation: ["reputation('faction')", 'standing with a faction'], reputation_tier: ["reputation_tier('faction')", 'reputation tier'],
  quest: ["quest('quest')", "the quest's state, such as 'active'"], stage: ["stage('quest')", 'the current stage'], quest_completions: ["quest_completions('quest')", 'times completed'],
  quest_time_left: ["quest_time_left('quest')", 'seconds left, -1 without a timer'], mod: ["mod('modid')", 'the mod is installed'], random: ['random()', 'a random number, 0 to 1'],
  min: ['min(a, b)', 'the smaller number'], max: ['max(a, b)', 'the larger number'], abs: ['abs(a)', 'without the sign'], floor: ['floor(a)', 'rounded down']
};

function exprField(k, shown, label) {
  const fns = (S.catalog.functions || []).map(f => f.name);
  const names = [...new Set([...flags().set.keys(), ...flags().read.keys()])].sort().slice(0, 400);
  const ops = [['&&', 'and'], ['||', 'or'], ['!', 'not'], ['==', 'is'], ['!=', 'is not'], ['>=', 'at least'], ['<=', 'at most'], ['>', 'more than'], ['<', 'less than'], ['( )', 'group']];
  return h`<label class="fl">${label}<textarea class="in mono xexpr" rows="3" data-pf="${k}" data-kind="expr" spellcheck="false" aria-describedby="xstat">${shown}</textarea></label>
<div class="xstat fnote" id="xstat" role="status">Checking…</div>
<div class="xpal"><div class="row wrap">${ops.map(([op, word]) => h`<button type="button" class="btn sm mono" data-pa="xins" data-v="${op === '( )' ? '()' : ' ' + op + ' '}" title="${word}">${op}</button>`)}</div>
<div class="f2"><label class="fl">Add a function<select class="sel" data-xins="fn"><option value="">choose</option>${fns.map(n => h`<option value="${n}">${FN_HELP[n] ? FN_HELP[n][0] + ' · ' + FN_HELP[n][1] : n + '()'}</option>`)}</select></label><label class="fl">Add a flag or variable<select class="sel" data-xins="var"><option value="">choose</option>${names.map(n => h`<option value="${n}">${n}</option>`)}</select></label></div>
<span class="help">Variables start with player., npc., team., village., global. or session. Text goes in 'single quotes'. Example: player.coins >= 5 && quest('example:lost_hammer') == 'active'</span></div>`;
}

let checking = 0;
const checkSoon = debounce(checkExpression, 250);

async function checkExpression() {
  const box = $('#dlg .xexpr');
  const out = $('#xstat');
  if (!box || !out) return;
  const text = box.value;
  const mine = ++checking;
  if (!text.trim()) {
    out.className = 'xstat ferr';
    out.textContent = 'Write an expression.';
    return;
  }
  if (text.includes('{param.')) {
    out.className = 'xstat fnote';
    out.textContent = 'It uses template parameters, so it is checked when the template is used.';
    return;
  }
  try {
    const r = await api.expression(text);
    if (mine !== checking || !out.isConnected) return;
    box.setAttribute('aria-invalid', r.ok ? 'false' : 'true');
    out.className = 'xstat ' + (r.ok ? 'fnote' : 'ferr');
    if (r.ok) put(out, h`<b>Valid.</b> ${r.reads.length ? h`Reads ${r.reads.map(x => h`<span class="mono">${x}</span> `)}` : ''}${r.calls.length ? h`Uses ${r.calls.map(x => h`<span class="mono">${x}()</span> `)}` : ''}${r.constant ? 'It is always the same value.' : ''}`);
    else {
      const at = Math.max(0, Math.min(text.length, r.column - 1));
      put(out, h`<b>${r.error}</b> at character ${r.column}: <span class="mono xat">${text.slice(Math.max(0, at - 24), at)}<mark>${text.slice(at, at + 1) || ' '}</mark>${text.slice(at + 1, at + 24)}</span>`);
    }
  } catch (e) {
    if (mine === checking && out.isConnected) out.textContent = 'Could not check it now.';
  }
}

function insertExpr(piece) {
  const box = $('#dlg .xexpr');
  if (!box) return;
  const from = box.selectionStart ?? box.value.length;
  const to = box.selectionEnd ?? from;
  const quote = piece.indexOf("''");
  box.value = box.value.slice(0, from) + piece + box.value.slice(to);
  const caret = from + (piece === '()' ? 1 : quote >= 0 ? quote + 1 : piece.endsWith('()') ? piece.length : piece.length);
  box.focus();
  box.setSelectionRange(caret, caret);
  box.dispatchEvent(new Event('input', {bubbles: true}));
}

function nest(k, kind) {
  const t = P.terms[P.cur];
  if (!t) return;
  let text = t.text;
  const v = read(text).v;
  if (typeof v === 'string') text = J.inline({type: v});
  if (!J.find(J.parse(text), [k])) text = J.apply(text, [{op: 'insert', path: [], key: k, value: new J.Raw('[]')}]).text;
  const outer = P;
  const label = kind === 'act' ? 'Actions in the sequence' : read(text).v && read(text).v.any !== undefined || /any$/.test(termType('cond', read(text).v) || '') ? 'One of these passes' : 'All of these pass';
  stack.push(outer);
  openPicker({kind, read: {id: outer.read.id, text}, path: [k], readOnly: outer.readOnly, title: label, group: kind === 'cond', commit: (edits, next) => {
    let out = text;
    if (edits) out = J.apply(text, edits).text;
    else {
      let value = next === undefined ? new J.Raw('[]') : next;
      if (value instanceof J.Raw && !value.text.trim().startsWith('[')) value = new J.Raw('[' + value.text + ']');
      out = J.apply(text, [{op: 'set', path: [k], value}]).text;
    }
    setTerm(t, out);
  }});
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
  else if (kind === 'pos') {
    const n = raw.trim().split(/[\s,]+/);
    next = n.length === 3 && n.every(x => J.isJsonNumber(x)) ? new J.Raw('[' + n.join(', ') + ']') : raw.trim();
  }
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
  if (P.read.text !== P.src) {
    toast('The file was changed while this was open. Close this and open it again.');
    return;
  }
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
  const inner = P.depth > 0;
  close();
  if (result.edits) {
    if (result.edits.length) commit(result.edits);
  } else commit(null, result.next);
  if (inner && P) {
    P.tab = 'form';
    draw();
  }
}

function close() {
  if (stack.length) {
    P = stack.pop();
    draw();
    const back = $('#dlg [data-pa=nest]');
    if (back) back.focus();
    return;
  }
  const d = $('#dlg');
  if (d.open) d.close();
}

export function pickerCancel(e) {
  if (!stack.length) return;
  e.preventDefault();
  if ($('#dlg .pop')) return;
  close();
}

export function pickerClosed() {
  if (stack.length) P = stack[0];
  stack.length = 0;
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
  if (a === 'closeAll') {
    stack.length = 0;
    const d = $('#dlg');
    if (d.open) d.close();
    return;
  }
  if (a === 'ok') return apply();
  if (a === 'here') return here(b.dataset.f);
  if (a === 'nest') return nest(b.dataset.f, b.dataset.kind);
  if (a === 'xins') return insertExpr(v);
  if (a === 'media') {
    const t = P.terms[P.cur];
    const k = b.dataset.f;
    const field = $('#dlg [data-pf="' + k + '"]');
    return chooseMedia(b, {kind: b.dataset.m, hint: 'talkbox/sfx', value: field ? field.value : '', choose: value => {
      if (!P || P.terms[P.cur] !== t) return;
      setField(t, k, 'text', value);
      draw();
    }});
  }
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

async function here(k) {
  const t = P && P.terms[P.cur];
  if (!t) return;
  try {
    const at = await api.here();
    if (!P || P.terms[P.cur] !== t) return;
    setField(t, k, 'pos', at.pos.join(' '));
    draw();
  } catch (e) {
    if (e && e.status === 409) toast('Join the world first.');
    else offline(e);
  }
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
  if (x.dataset.xins) {
    const name = x.value;
    x.value = '';
    if (!name) return;
    if (x.dataset.xins === 'var') return insertExpr(/^(player|npc|team|village|global|session)\./.test(name) ? name : 'player.' + name);
    const f = (S.catalog.functions || []).find(y => y.name === name);
    const sample = FN_HELP[name] ? FN_HELP[name][0] : name + '()';
    return insertExpr(f && f.min === 0 ? name + '()' : sample.includes("'") ? name + "('')" : sample);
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
    if (x.dataset.kind === 'expr') checkSoon();
    put($('#says'), saysHtml(t));
  } else return;
  const label = $$('#dlg .term > button:first-child .ell')[P.cur];
  if (label) label.textContent = say(t);
}

export function openTarget(owner, o) {
  const f = o.file;
  const v = M.view(f);
  const cur = typeof o.value === 'string' ? o.value : '';
  const pop = make(h`<div class="pop" role="dialog" aria-label="Choose a target"><div class="search">${icon('search')}<input class="in" placeholder="Find a node or file" aria-label="Find a target" autocomplete="off" spellcheck="false"></div><div class="tlist"></div><div class="pf left"><button class="btn sm ghost" data-new="1">${icon('plus')}<span>New node</span></button>${o.shop ? h`<button class="btn sm ghost" data-shop="1">${icon('trade')}<span>New shop</span></button>` : ''}${o.clear && cur ? h`<button class="btn sm ghost" data-v="">Remove the target</button>` : ''}</div></div>`);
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
    } else if (e.target.closest('[data-shop]')) {
      closePops();
      o.shop();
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
