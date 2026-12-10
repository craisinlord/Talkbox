import * as J from './json.js';
import {actText, condText} from './logic.js';
import {assignKeys} from './keys.js';
import {highlight} from './markup.js';
import * as M from './model.js';
import {S, broken, canEdit, current, edit, isDialogue, problemsOf, value} from './store.js';
import {asList, emitSelect, h, icon, toast} from './util.js';

export const P = path => JSON.stringify(path);

export function context(id = S.node) {
  const f = current();
  const own = {read: f, write: f, base: [], prelude: () => [], inherited: false, locked: false};
  if (!isDialogue(f)) return own;
  const v = M.view(f);
  const start = id === '@start';
  const owner = start ? v.entriesFile : v.nodes.has(id) ? v.nodes.get(id).file : f;
  const base = start ? ['entries'] : ['nodes', id];
  if (owner === f) return {...own, base, locked: f.category === 'template' && S.where === 'param' && !!v.instance};
  const inherited = {read: owner, write: owner, base, prelude: () => [], inherited: true, locked: S.where === 'param'};
  if (S.where !== 'here') return inherited;
  return {...inherited, write: f, prelude: () => M.rawAt(f, base) === undefined ? M.setField(f, base, new J.Raw(M.rawAt(owner, base))) : []};
}

export function contextFor(path) {
  const ctx = context();
  if (S.node !== '@start' || !isDialogue(current()) || path[0] === 'entries') return ctx;
  const f = current();
  return {read: f, write: f, base: [], prelude: () => [], inherited: false, locked: f.category === 'template' && ctx.locked};
}

export function commit(ctx, edits, options) {
  if (ctx.locked) {
    toast('Only the parameters change now. Choose another place under Change first.');
    emitSelect(S.node);
    return false;
  }
  if (!edits || !edits.length) return true;
  return edit(ctx.write, [...ctx.prelude(), ...edits], options);
}

const nest = (keys, v) => {
  for (let i = keys.length - 1; i >= 0; i--) v = {[keys[i]]: v};
  return v;
};

function promotion(ctx, path, next) {
  const root = value(ctx.read);
  const depth = ctx.base.length;
  if (ctx.base[0] !== 'nodes') return null;
  const node = M.at(root, ctx.base);
  const rest = path.slice(depth);
  if (!rest.length) return null;
  const line = (list, index, at, keys, wrap) => {
    if (next === undefined || !keys.length) return [];
    const named = {id: assignKeys(list)[index], text: list[index], ...nest(keys, next)};
    return [{op: 'set', path: at, value: wrap ? [named] : named}];
  };
  if (typeof node === 'string' && rest[0] === 0) return line([node], 0, ctx.base, rest.slice(1), true);
  if ((typeof node === 'string' || Array.isArray(node)) && typeof rest[0] === 'string') {
    return next === undefined ? [] : [{op: 'set', path: ctx.base, value: {lines: new J.Raw(M.rawAt(ctx.read, ctx.base)), ...nest(rest, next)}}];
  }
  if (Array.isArray(node) && typeof node[rest[0]] === 'string' && rest.length > 1) return line(node, rest[0], [...ctx.base, rest[0]], rest.slice(1), false);
  if (rest[0] !== 'lines' || node === null || typeof node !== 'object') return null;
  if (typeof node.lines === 'string' && rest.length > 1) return line([node.lines], 0, [...ctx.base, 'lines'], rest.slice(1), false);
  if (Array.isArray(node.lines) && typeof node.lines[rest[1]] === 'string' && rest.length > 2) return line(node.lines, rest[1], [...ctx.base, 'lines', rest[1]], rest.slice(2), false);
  return null;
}

export function setAt(ctx, path, next, options) {
  if (ctx.locked) return commit(ctx, [], options);
  try {
    return commit(ctx, promotion(ctx, path, next) || M.setField(ctx.read, path, next), options);
  } catch (e) {
    if (!(e instanceof J.JsonError)) throw e;
    toast(e.message);
    emitSelect(S.node);
    return false;
  }
}

export const readOnly = ctx => ctx.locked || !canEdit(ctx.write) || !!broken(ctx.write) || !!broken(ctx.read);

export function jsonButton(path, label, v) {
  return h`<button class="pick" data-a="json" data-p="${P(path)}" title="Edit as JSON">${icon('file')}<span class="ell">${label}${v === undefined ? '' : h` <span class="mono dim">${J.inline(v).slice(0, 80)}</span>`}</span></button>`;
}

export function pick(action, label, iconName, muted, path, extra) {
  return h`<button class="pick ${muted ? 'none' : ''}" data-a="${action}" ${path ? h`data-p="${P(path)}"` : ''} ${extra || ''}>${icon(iconName)}<span class="ell">${label}</span>${icon('down')}</button>`;
}

export function condButton(path, v) {
  return pick('cond', condText(v), 'cond', v === undefined || v === null, path, h`title="${condText(v)}"`);
}

export function targetButton(path, v, none) {
  if (v !== undefined && v !== null && typeof v !== 'string') return jsonButton(path, 'Target', v);
  const x = M.target(v);
  const f = current();
  const missing = x.k === 'bad' || x.k === 'node' && isDialogue(f) && !M.view(f).nodes.has(x.id);
  return pick('target', x.k === 'none' ? none || 'ends the conversation' : missing && x.k === 'node' ? v + ' (missing)' : v, missing ? 'err' : M.targetIcon(x), x.k === 'none', path, missing ? h`data-missing="1"` : '');
}

export function selectField(label, path, v, options, o = {}) {
  if (v !== undefined && v !== null && typeof v !== 'string') return h`<div class="fl">${label}${jsonButton(path, '', v)}</div>`;
  const known = options.some(x => x[0] === v);
  return h`<label class="fl ${o.cls || ''}">${label}<select class="sel" data-a="set" data-p="${P(path)}" ${o.def !== undefined ? h`data-def="${o.def}"` : ''}>${o.empty !== undefined ? h`<option value="">${o.empty}</option>` : ''}${options.map(([k, l]) => h`<option value="${k}" ${k === (v === undefined || v === null ? o.def : v) ? h`selected` : ''}>${l}</option>`)}${v && !known ? h`<option value="${v}" selected>${v}</option>` : ''}</select></label>`;
}

export function inputField(label, path, v, o = {}) {
  const number = o.kind === 'num';
  const fits = v === undefined || v === null || typeof v === 'string' && (!number || v.includes('{param.')) || number && typeof v === 'number';
  if (!fits) {
    const slot = o.text ? M.textSlot(v, path, 'field') : null;
    if (!slot) return h`<div class="fl ${o.cls || ''}">${label}${jsonButton(path, '', v)}</div>`;
    return h`<label class="fl ${o.cls || ''}">${label}<input class="in" data-a="fallback" data-live="1" data-p="${P(path)}" value="${slot.text}" spellcheck="true"><span class="help">Fallback of <span class="mono">${slot.key}</span></span></label>`;
  }
  const raw = number && typeof v === 'number' ? M.rawAt(o.ctx ? o.ctx.read : current(), path) ?? String(v) : v ?? '';
  const input = h`<input class="in" data-a="set" ${o.live ? h`data-live="1"` : ''} data-kind="${o.kind || 'text'}" data-p="${P(path)}" value="${raw}" placeholder="${o.placeholder || ''}" ${o.list ? h`list="${o.list}"` : ''} ${number ? h`inputmode="decimal"` : ''} autocomplete="off" spellcheck="${o.text ? 'true' : 'false'}">`;
  const media = o.media && canEdit(o.ctx ? o.ctx.write : current()) ? h`<span class="act">${input}<button class="btn sm" data-a="mediaPick" data-m="${o.media}" data-hint="${o.hint || ''}" data-p="${P(path)}" title="Choose or add a ${o.media === 'png' ? 'picture' : 'sound'}">Choose</button></span>` : input;
  return h`<label class="fl ${o.cls || ''}">${label}${media}${o.help ? h`<span class="help">${o.help}</span>` : ''}</label>`;
}

export function checkField(label, path, v, def) {
  if (v !== undefined && v !== null && typeof v !== 'boolean') return h`<div class="fl">${label}${jsonButton(path, '', v)}</div>`;
  const onNow = typeof v === 'boolean' ? v : def;
  return h`<label class="chk"><input type="checkbox" data-a="toggle" data-def="${def ? '1' : '0'}" data-p="${P(path)}" ${onNow ? h`checked` : ''}>${label}</label>`;
}

export function speakerOptions(defaultLabel) {
  const ids = S.speakers.map(s => s.id);
  return [['', defaultLabel], ...ids.map(id => [id, M.speakerInfo(id).label + (ids.filter(x => M.speakerInfo(x).label === M.speakerInfo(id).label).length > 1 ? ' (' + id + ')' : '')]), ['talkbox:player', 'The player'], ['talkbox:narrator', 'Narrator']];
}

export function speakerField(path, v, defaultLabel, ns) {
  if (v !== undefined && v !== null && typeof v !== 'string') return h`<div class="fl">Speaker${jsonButton(path, '', v)}</div>`;
  const options = speakerOptions(defaultLabel).slice(1);
  const full = v ? v.includes(':') || v.includes('{') ? v : ns + ':' + v : '';
  const shown = options.map(([k, l]) => [k === full ? v : k, l]);
  return selectField('Speaker', path, v, shown, {empty: defaultLabel});
}

export function extras(ctx, base, o, names) {
  if (!names.length) return '';
  return h`<div class="sec"><h3>Other fields</h3>${names.map(k => jsonButton([...base, k], k, o[k]))}</div>`;
}

export function textarea(kind, i, slot, o = {}) {
  return h`<div class="wf ${o.small ? 's' : ''}"><pre class="hl" aria-hidden="true">${highlight(slot.text)}</pre><textarea rows="1" spellcheck="true" aria-label="${o.label}" data-a="text" data-k="${kind}" data-i="${i}" data-n="${o.node || S.node}" ${o.param ? h`data-param="${o.param}"` : ''} ${o.disabled ? h`readonly` : ''}>
${slot.text}</textarea></div>`;
}

export function problemLines(ctx, path, exact) {
  const f = ctx.read;
  const list = problemsOf(f).filter(p => {
    if (p.severity === 'INFO' || !p.location) return false;
    const at = M.locate(f, p.location);
    return exact ? P(at) === P(path) : M.startsWith(at, path);
  });
  return h`<div class="errs">${list.slice(0, 6).map(p => h`<div class="ferr ${p.severity === 'ERROR' ? '' : 'w'}">${icon(p.severity === 'ERROR' ? 'err' : 'warn')}<span>${p.message}</span></div>`)}</div>`;
}

const tag = (t, label, title) => h`<button class="tg-b" data-a="tag" data-t="${t}" title="${title}">${label}</button>`;
const tags = (label, options) => h`<select class="tg-b" data-a="tagsel" aria-label="${label}"><option value="">${label}</option>${options.map(([v, l]) => h`<option value="${v}">${l}</option>`)}</select>`;

export function tagBar(kind) {
  const line = kind === 'line';
  const typed = kind !== 'choice' && kind !== 'hint';
  if (kind === 'hint') return h`<div class="tags">${tags('Name', [['player/', 'Player name'], ['npc/', 'NPC name'], ['var=player.name default=friend/', 'Variable']])}</div>`;
  return h`<div class="tags" role="toolbar" aria-label="Markup">${tag('b', h`<b>B</b>`, 'Bold')}${tag('i', h`<i>I</i>`, 'Italic')}${tag('wave', 'Wave', 'Letters bob up and down')}${tag('shake', 'Shake', 'Letters tremble')}${tags('Style', [['color=gold', 'Color'], ['gradient=#ff8800,#ffee00', 'Gradient'], ['rainbow', 'Rainbow'], ['small', 'Small'], ['big', 'Big'], ['u', 'Underline'], ['s', 'Strike'], ...typed ? [['speed=0.5', 'Slow typing'], ['noskip', 'Cannot be skipped']] : []])}${typed ? tags('Pause', [['pause=short/', 'Short, 0.25 s'], ['pause=medium/', 'Medium, 0.5 s'], ['pause=long/', 'Long, 1 s']]) : ''}${tags('Name', [['player/', 'Player name'], ['npc/', 'NPC name'], ['affinity_tier/', 'Affinity tier'], ['var=player.name default=friend/', 'Variable']])}${line ? [tags('Gesture', S.catalog.gestures.map(g => ['gesture=' + g + '/', g])), tags('Emote', S.catalog.emotes.map(g => ['emote=' + g + '/', g]))] : ''}</div>`;
}

export function actionsSection(title, path, v) {
  return h`<div class="sec"><h3>${title}<button class="btn sm ghost" data-a="addAction" data-p="${P(path)}">${icon('plus')}Action</button></h3>${asList(v).map((a, i) => pick('action', actText(a), 'action', false, path, h`data-i="${i}" title="${actText(a)}"`))}</div>`;
}

export const pathOf = el => JSON.parse(el.dataset.p);
