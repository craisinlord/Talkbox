import {api} from './api.js';
import {ask} from './dialogs.js';
import * as F from './fields.js';
import {askNew, canStart} from './fileops.js';
import * as J from './json.js';
import {readableId} from './keys.js';
import {actText} from './logic.js';
import * as M from './model.js';
import {render} from './panes.js';
import * as SC from './schema.js';
import {S, current, edit, fullId, gameReady, list, offline, value, winner} from './store.js';
import {asList, h, icon, isObject, on, toast} from './util.js';

const ID_KEYS = {
  npc: 'npc', giver: 'npc', turn_in: 'npc', affinity_npc: 'npc', dialogue: 'dialogue', proximity_dialogue: 'dialogue', quest: 'quest', requires: 'quest',
  trade: 'trade', barks: 'bark', profile: 'relationship', faction: 'faction', battle: 'battle', sequence: 'sequence', template: 'template', extends: 'template', speaker: 'speaker'
};
const LISTED = ['npc', 'dialogue', 'quest', 'trade', 'bark', 'relationship', 'faction', 'battle', 'sequence', 'template'];
const HIDDEN = ['$schema', 'format'];
const MEDIA = {skin: ['png', 'entity'], texture: ['png', 'gui'], portrait: ['png', 'portraits'], sound: ['ogg', 'talkbox/sfx'], end_sound: ['ogg', 'talkbox/voices'], voice: ['ogg', 'talkbox/voices'], track: ['ogg', 'talkbox/music'], music: ['ogg', 'talkbox/music']};
const MEDIA_IN = {portraits: ['png', 'portraits'], textures: ['png', 'gui'], sounds: ['ogg', 'talkbox/voices']};
const mediaOf = path => {
  const k = path[path.length - 1];
  const parent = path[path.length - 2];
  const found = typeof k === 'string' && MEDIA[k] ? MEDIA[k] : typeof parent === 'string' && MEDIA_IN[parent] ? MEDIA_IN[parent] : null;
  if (!found) return {};
  const cat = current() ? current().category : '';
  const hint = found[0] === 'png' && cat === 'asset:models' ? 'entity' : found[0] === 'ogg' && path.includes('voice') ? 'talkbox/voices' : found[1];
  return {media: found[0], hint};
};
const SCALAR = new Set(['string', 'number', 'boolean', 'enum', 'mixed', 'any']);
const DEPTH = 8;

export const nice = k => typeof k === 'number' ? '#' + (k + 1) : (k.charAt(0).toUpperCase() + k.slice(1)).replace(/_/g, ' ');
const common = ref => ref && ref.startsWith('common#/$defs/') ? ref.slice(14) : null;
const isVecSchema = r => SC.kindOf(r) === 'array' && r.minItems === 3 && r.maxItems === 3 && isObject(r.items) && ['number', 'integer'].includes(SC.deref(r.items).s.type);
const isVec = v => Array.isArray(v) && v.length === 3 && v.every(x => typeof x === 'number');
const generic = new Map();
const own = r => {
  if (typeof r.description !== 'string' || !r.description) return '';
  if (!generic.size && SC.schemasReady()) for (const c of ['actions', 'action', 'condition', 'text', 'id', 'itemId', 'key', 'position', 'target', 'area', 'nbt', 'mount', 'values', 'format']) generic.set(SC.deref({$ref: 'common#/$defs/' + c}).s.description, true);
  return generic.has(r.description) ? '' : r.description;
};
const help = r => own(r) ? h`<span class="help">${own(r)}</span>` : '';
const defText = r => r.default === undefined ? '' : typeof r.default === 'object' ? '' : 'default ' + String(r.default);

export const formRoot = () => current() ? SC.rootOf(current().category) : null;

export function schemaAt(root, path, v) {
  let s = root;
  let cur = v;
  for (const k of path) {
    let r = SC.deref(s).s;
    const bs = SC.branches(r);
    if (bs.length > 1) r = SC.match(bs, cur) || bs.find(b => SC.kindOf(b) === (typeof k === 'number' ? 'array' : 'object')) || r;
    if (typeof k === 'number') s = isObject(r.items) ? r.items : {};
    else s = isObject(r.properties) && r.properties[k] ? r.properties[k] : isObject(r.additionalProperties) ? r.additionalProperties : {};
    cur = cur === undefined || cur === null ? undefined : cur[k];
  }
  return s;
}

function shape(s, v) {
  const {s: r, ref} = SC.deref(s);
  const c = common(ref);
  if (['condition', 'text', 'id', 'itemId', 'key', 'target', 'nbt', 'format'].includes(c)) return 'simple';
  if (c === 'actions' || c === 'action') return 'actions';
  if (c === 'position') return v === undefined || typeof v === 'string' || isVec(v) ? 'simple' : 'block';
  if (isVecSchema(r)) return 'simple';
  const bs = SC.branches(r);
  if (bs.every(b => SCALAR.has(SC.kindOf(b)) || isVecSchema(b))) return 'simple';
  return 'block';
}

function idList(cat) {
  if (cat === 'speaker') return S.speakers.map(x => x.id);
  return list(cat).map(x => x.id);
}

export function datalists() {
  return h`${[...LISTED, 'speaker'].map(c => h`<datalist id="sdl-${c}">${idList(c).slice(0, 2000).map(x => h`<option value="${x}">`)}</datalist>`)}`;
}

function idField(path, v, cat, label, r) {
  if (v !== undefined && v !== null && typeof v !== 'string') return h`<div class="fl">${label}${F.jsonButton(path, '', v)}</div>`;
  const f = current();
  const target = v && cat !== 'speaker' ? winner(cat, fullId(v, f.ns)) : null;
  const more = target ? h`<button class="btn sm" data-a="open" data-k="${target.key}">Open</button>` : !v && canStart(cat) ? h`<button class="btn sm ghost" data-a="snew" data-c="${cat}" data-p="${F.P(path)}" title="Make a new file and use it here">${icon('plus')}New</button>` : '';
  const missing = v && cat !== 'speaker' && !target && !v.includes('{');
  return h`<label class="fl">${label}<span class="act"><input class="in" data-a="set" data-kind="text" data-p="${F.P(path)}" value="${v || ''}" list="sdl-${cat}" placeholder="${defText(r) || 'none'}" autocomplete="off" spellcheck="false" ${missing ? h`aria-invalid="true" title="No such ${cat} in these packs"` : ''}>${more}</span>${help(r)}</label>`;
}

function region(path) {
  if (path.length < 3) return null;
  const owner = path.slice(0, -2).reduce((o, k) => isObject(o) || Array.isArray(o) ? o[k] : undefined, value(current()));
  return isObject(owner) && String(owner.type).replace(/^talkbox:/, '') === 'region' ? owner : null;
}

function vecField(path, v, label, r, o) {
  if (v !== undefined && v !== null && typeof v !== 'string' && !isVec(v)) return h`<div class="fl">${label}${F.jsonButton(path, '', v)}</div>`;
  const shown = Array.isArray(v) ? v.join(' ') : v || '';
  const here = gameReady() && region(path)?.structure === undefined ? h`<button class="btn sm" data-a="shere" data-p="${F.P(path)}" data-int="${o.ints ? '1' : '0'}" title="${o.ints ? 'The block you look at in the game' : 'Where you stand in the game'}">Here</button>` : '';
  return h`<label class="fl">${label}<span class="act"><input class="in" data-a="svec" data-str="${o.str ? '1' : '0'}" data-int="${o.ints ? '1' : '0'}" data-p="${F.P(path)}" value="${shown}" placeholder="${o.str ? 'x y z, or a name' : 'x y z'}" autocomplete="off" spellcheck="false" ${o.list ? h`list="${o.list}"` : ''}>${here}</span>${help(r)}</label>`;
}

function select(path, v, label, values, r, empty) {
  const known = values.includes(v);
  return h`<label class="fl">${label}<select class="sel" data-a="set" data-p="${F.P(path)}"><option value="">${empty}</option>${values.map(x => h`<option value="${x}" ${x === v ? h`selected` : ''}>${x}</option>`)}${v !== undefined && !known ? h`<option value="${String(v)}" selected>${String(v)}</option>` : ''}</select>${help(r)}</label>`;
}

function scalarUnion(path, v, label, bs, r) {
  if (v !== undefined && v !== null && typeof v === 'object') return h`<div class="fl">${label}${F.jsonButton(path, '', v)}</div>`;
  const words = [];
  const types = new Set();
  for (const b of bs) {
    const k = SC.kindOf(b);
    if (b.const !== undefined) {
      if (typeof b.const === 'string') words.push(b.const);
      else types.add(typeof b.const);
    } else if (k === 'enum' || k === 'mixed') b.enum.forEach(x => typeof x === 'string' ? words.push(x) : types.add(typeof x));
    else types.add(k);
  }
  const t = [...types].join(',');
  const shown = v === undefined || v === null ? '' : typeof v === 'number' ? M.rawAt(current(), path) ?? String(v) : String(v);
  if (!types.has('string') && !types.has('number')) {
    const all = [...words, ...types.has('boolean') ? ['true', 'false'] : []];
    return h`<label class="fl">${label}<select class="sel" data-a="sset" data-types="${t}" data-words="${words.join('|')}" data-p="${F.P(path)}"><option value="">${defText(r) || 'not set'}</option>${all.map(x => h`<option value="${x}" ${x === shown ? h`selected` : ''}>${x}</option>`)}${shown && !all.includes(shown) ? h`<option selected>${shown}</option>` : ''}</select>${help(r)}</label>`;
  }
  const dl = 'sdw-' + path.join('-').replace(/[^a-z0-9_-]/gi, '_');
  return h`<label class="fl">${label}<input class="in" data-a="sset" data-types="${t}" data-words="${words.join('|')}" data-p="${F.P(path)}" value="${shown}" placeholder="${defText(r) || (words.length ? words.slice(0, 3).join(', ') : '')}" ${words.length ? h`list="${dl}"` : ''} autocomplete="off" spellcheck="false">${words.length ? h`<datalist id="${dl}">${words.map(x => h`<option value="${x}">`)}</datalist>` : ''}${help(r)}</label>`;
}

export function simple(path, s, v, key, label = typeof key === 'string' ? nice(key) : '') {
  const {s: r, ref} = SC.deref(s);
  const c = common(ref);
  if (c === 'condition') return h`<div class="fl">${label}${F.condButton(path, v)}${help(r)}</div>`;
  if (c === 'nbt') return h`<div class="fl">${label}${F.jsonButton(path, '', v)}${help(r)}</div>`;
  if (c === 'text') return F.inputField(label, path, v, {live: true, text: true, placeholder: defText(r) || 'none', help: own(r)});
  if (c === 'position') return vecField(path, v, label, r, {str: true, list: 'sdl-places'});
  if (isVecSchema(r)) return vecField(path, v, label, r, {ints: SC.deref(r.items).s.type === 'integer'});
  if (typeof key === 'string' && ID_KEYS[key] && (c === 'id' || SC.kindOf(r) === 'string')) return idField(path, v, ID_KEYS[key], label, r);
  const bs = SC.branches(r);
  if (bs.length > 1) {
    if (bs.every(b => SCALAR.has(SC.kindOf(b)))) return scalarUnion(path, v, label, bs, r);
    if (bs.some(isVecSchema) && (v === undefined || isVec(v) || typeof v === 'string')) {
      const ids = bs.some(b => SC.kindOf(b) === 'string');
      return vecField(path, v, label, r, {str: ids, list: typeof key === 'string' && ID_KEYS[key] ? 'sdl-' + ID_KEYS[key] : null});
    }
  }
  const b = bs[0] || r;
  const k = SC.kindOf(b);
  if (k === 'enum') return select(path, v, label, b.enum, r, defText(r) || 'not set');
  if (k === 'number') return F.inputField(label, path, v, {kind: 'num', placeholder: defText(r) || '', help: own(r)});
  if (k === 'boolean') return h`<div class="fl bottom" title="${own(r)}">${F.checkField(label, path, v, r.default === true)}</div>`;
  if (k === 'string') return F.inputField(label, path, v, {placeholder: defText(r) || (Array.isArray(b.examples) ? String(b.examples[0]) : ''), help: own(r), ...mediaOf(path)});
  return h`<div class="fl">${label}${F.jsonButton(path, '', v)}${help(r)}</div>`;
}

function actionsBox(path, v, key, r, tools) {
  if (v !== undefined && v !== null && typeof v !== 'string' && !isObject(v) && !Array.isArray(v)) return box(path, key, r, '', F.jsonButton(path, '', v), tools);
  const items = asList(v).map((a, i) => F.pick('action', actText(a), 'action', false, path, h`data-i="${i}" title="${actText(a)}"`));
  return box(path, key, r, h`<button class="btn sm ghost" data-a="addAction" data-p="${F.P(path)}">${icon('plus')}Action</button>`, items.length ? h`<div class="sacts">${items}</div>` : h`<span class="dim small">Nothing</span>`, tools);
}

const removeButton = path => h`<button class="btn sm ic ghost" data-a="sdel" data-p="${F.P(path)}" aria-label="Remove" title="Remove">${icon('x')}</button>`;

function box(path, key, r, head, body, tools) {
  return h`<div class="sbox"><div class="sh"><b>${typeof key === 'string' ? nice(key) : ''}</b>${head}<span class="grow"></span>${tools === undefined ? removeButton(path) : tools}</div>${r && own(r) ? h`<p class="help nomargin">${own(r)}</p>` : ''}${body}</div>`;
}

function switcher(path, bs, cur) {
  if (bs.length < 2) return '';
  return h`<select class="sel ssw" data-a="sbranch" data-p="${F.P(path)}" aria-label="Kind">${bs.map((b, i) => h`<option value="${i}" ${b === cur ? h`selected` : ''}>${SC.branchLabel(b)}</option>`)}${cur ? '' : h`<option selected>other</option>`}</select>`;
}

const tagged = b => isObject(b.properties) && b.properties.type && (b.properties.type.const !== undefined || Array.isArray(b.properties.type.enum));

function inner(path, s, v, key, depth) {
  const r = SC.deref(s).s;
  const bs = SC.branches(r);
  const cur = bs.length > 1 ? SC.match(bs, v) : bs[0];
  const head = switcher(path, bs, cur);
  if (!cur || depth > DEPTH) return {head, body: F.jsonButton(path, 'As JSON', v)};
  const k = SC.kindOf(cur);
  if (k === 'object') return {head, body: objectBody(path, cur, v, depth, {skip: bs.length > 1 && tagged(cur) ? ['type'] : []})};
  if (k === 'array') return {head, body: arrayBody(path, cur, v, key, depth)};
  return {head, body: simple(path, cur, v, key, '')};
}

export function field(path, s, v, key, depth = 1, tools) {
  const sh = shape(s, v);
  const r = SC.deref(s).s;
  if (sh === 'simple') return {kind: 'simple', html: simple(path, s, v, key)};
  if (v === undefined) return {kind: 'chip', html: h`<button class="chip" data-a="${sh === 'actions' ? 'addAction' : 'sadd'}" data-p="${F.P(path)}" title="${own(r)}">${icon('plus')}${typeof key === 'string' ? nice(key) : 'Add'}</button>`};
  if (sh === 'actions') return {kind: 'block', html: actionsBox(path, v, key, r, tools === undefined ? removeButton(path) : tools)};
  const x = inner(path, s, v, key, depth);
  return {kind: 'block', html: box(path, key, r, x.head, x.body, tools)};
}

export function objectBody(path, r, v, depth = 0, o = {}) {
  if (!isObject(v)) return F.jsonButton(path, 'As JSON', v);
  const props = isObject(r.properties) ? r.properties : {};
  const skip = new Set([...HIDDEN, ...o.skip || []]);
  const names = Object.keys(props).filter(k => !skip.has(k) && (!o.only || o.only.includes(k)));
  const simples = [];
  const blocks = [];
  const chips = [];
  for (const k of names) {
    const x = field([...path, k], props[k], v[k], k, depth + 1);
    (x.kind === 'simple' ? simples : x.kind === 'chip' ? chips : blocks).push(x.html);
  }
  const extra = Object.keys(v).filter(k => props[k] === undefined && !skip.has(k) && !o.only);
  const map = isObject(r.additionalProperties) ? r.additionalProperties : null;
  const mapped = map ? extra.map(k => {
    const x = field([...path, k], map, v[k], k, depth + 1, removeButton([...path, k]));
    return x.kind === 'simple' ? h`<div class="srow">${x.html}${removeButton([...path, k])}</div>` : x.html;
  }) : [];
  const odd = map ? [] : extra.map(k => F.jsonButton([...path, k], k, v[k]));
  return h`${simples.length ? h`<div class="g2">${simples}</div>` : ''}${blocks}${map ? h`<div class="smap">${mapped}<button class="btn sm ghost" data-a="smap" data-p="${F.P(path)}">${icon('plus')}${o.mapLabel || 'Entry'}</button></div>` : ''}${chips.length ? h`<div class="chips">${chips}</div>` : ''}${odd.length ? h`<div class="row wrap tight topgap">${odd}</div>` : ''}`;
}

const titleOf = (x, i) => {
  if (isObject(x)) {
    const name = [x.key, x.id, x.type, x.npc, x.entity, x.item].find(y => typeof y === 'string' && y);
    const text = M.textOf(x.name) || M.textOf(x.title) || M.textOf(x.label);
    return (name ? String(name).replace(/^talkbox:/, '') : '#' + (i + 1)) + (text ? ' · ' + text : '');
  }
  return '#' + (i + 1);
};

function moveTools(path, i, n) {
  const parent = path.slice(0, -1);
  return h`<button class="btn sm ic ghost" data-a="smove" data-p="${F.P(parent)}" data-i="${i}" data-d="-1" aria-label="Move up" title="Move up" ${i === 0 ? h`disabled` : ''}>&uarr;</button><button class="btn sm ic ghost" data-a="smove" data-p="${F.P(parent)}" data-i="${i}" data-d="1" aria-label="Move down" title="Move down" ${i === n - 1 ? h`disabled` : ''}>&darr;</button>${removeButton(path)}`;
}

export function arrayBody(path, r, v, key, depth) {
  if (!Array.isArray(v)) return F.jsonButton(path, 'As JSON', v);
  const items = isObject(r.items) ? r.items : {};
  const max = typeof r.maxItems === 'number' ? r.maxItems : Infinity;
  const rows = v.map((x, i) => {
    const p = [...path, i];
    const tools = moveTools(p, i, v.length);
    if (shape(items, x) === 'simple') return h`<div class="srow">${simple(p, items, x, key, '')}<span class="act">${tools}</span></div>`;
    if (shape(items, x) === 'actions') return actionsBox(p, x, titleOf(x, i), null, tools);
    const y = inner(p, items, x, key, depth + 1);
    return h`<div class="scard"><div class="sh"><b class="ell">${titleOf(x, i)}</b>${y.head}<span class="grow"></span>${tools}</div>${y.body}</div>`;
  });
  return h`<div class="slist">${rows}</div><button class="btn sm ghost topgap" data-a="sitem" data-p="${F.P(path)}" ${v.length >= max ? h`disabled` : ''}>${icon('plus')}${typeof key === 'string' ? 'Add to ' + nice(key).toLowerCase() : 'Add'}</button>`;
}

export function placeList(npcValue) {
  const b = isObject(npcValue) && isObject(npcValue.behavior) ? npcValue.behavior : {};
  return h`<datalist id="sdl-places">${['home', 'here', 'player', ...isObject(b.places) ? Object.keys(b.places) : []].map(x => h`<option value="${x}">`)}</datalist>`;
}

function fresh(s, siblings, key) {
  const r = SC.deref(s).s;
  const v = SC.blankOf(r);
  if (isObject(v)) {
    const b = SC.branches(r).find(x => SC.kindOf(x) === 'object') || r;
    const props = isObject(b.properties) ? b.properties : {};
    const name = props.key ? 'key' : props.id && common(SC.deref(props.id).ref) === 'key' ? 'id' : null;
    if (name) {
      const taken = new Set(asList(siblings).filter(isObject).map(x => x[name]));
      const {[name]: gone, ...rest} = v;
      return {[name]: readableId('', taken, typeof key === 'string' ? key.replace(/ies$/, 'y').replace(/s$/, '') : 'item'), ...rest};
    }
  }
  return v;
}

function convert(old, b) {
  const k = SC.kindOf(b);
  if (k === 'array') return old === undefined || Array.isArray(old) ? old || [] : [old];
  if (Array.isArray(old) && old.length && SC.match([b], old[0])) return old[0];
  if (k === 'object') {
    const o = SC.objectBlank(b);
    const props = isObject(b.properties) ? b.properties : {};
    if (isObject(old)) for (const x of Object.keys(old)) if (props[x] && !(x === 'type' && tagged(b))) o[x] = old[x];
    if (typeof old === 'string') {
      if (props.text) o.text = old;
      else if (props.type && !tagged(b)) o.type = old;
    }
    return o;
  }
  if (isObject(old) && typeof old.text === 'string' && k === 'string') return old.text;
  if (isObject(old) && typeof old.type === 'string' && (k === 'enum' && b.enum.includes(old.type) || k === 'string')) return old.type;
  return SC.blankOf(b);
}

const setPath = (path, next) => F.setAt(F.contextFor(path), path, next);

function parseWords(el) {
  const raw = el.value.trim();
  const types = (el.dataset.types || '').split(',').filter(Boolean);
  const words = (el.dataset.words || '').split('|').filter(Boolean);
  if (raw === '') return {v: undefined};
  if (words.includes(raw)) return {v: raw};
  if (types.includes('boolean') && (raw === 'true' || raw === 'false')) return {v: raw === 'true'};
  if (types.includes('number') && J.isJsonNumber(raw)) return {v: new J.Raw(raw)};
  if (types.includes('string')) return {v: el.value};
  return {error: '"' + raw + '" does not fit here. Use ' + [...words, ...types.includes('number') ? ['a number'] : []].join(', ') + '.'};
}

on({
  sset: el => {
    const r = parseWords(el);
    el.setAttribute('aria-invalid', r.error ? 'true' : 'false');
    if (r.error) return toast(r.error);
    setPath(F.pathOf(el), r.v);
  },
  svec: el => {
    const raw = el.value.trim();
    const path = F.pathOf(el);
    el.setAttribute('aria-invalid', 'false');
    if (raw === '') return setPath(path, undefined);
    const n = raw.split(/[\s,]+/);
    if (n.length === 3 && n.every(x => J.isJsonNumber(x))) {
      if (el.dataset.int === '1' && n.some(x => !/^-?\d+$/.test(x))) {
        el.setAttribute('aria-invalid', 'true');
        return toast('Use whole block numbers here.');
      }
      return setPath(path, new J.Raw('[' + n.join(', ') + ']'));
    }
    if (el.dataset.str === '1') return setPath(path, raw);
    el.setAttribute('aria-invalid', 'true');
    toast('Write three numbers: x y z.');
  },
  shere: async b => {
    const path = F.pathOf(b);
    const f = current();
    try {
      const at = await api.here();
      if (current() !== f) return;
      const v = b.dataset.int === '1' ? at.block || at.pos.map(Math.floor) : at.pos;
      setPath(path, new J.Raw('[' + v.join(', ') + ']'));
      const owner = region(path);
      if (owner && at.dimension && !owner.dimension) setPath([...path.slice(0, -2), 'dimension'], at.dimension);
      if (at.dimension) toast('Set to ' + v.join(' ') + ' in ' + at.dimension + '.');
    } catch (e) {
      if (e && e.status === 409) toast('Join the world first.');
      else offline(e);
    }
  },
  sadd: b => {
    const path = F.pathOf(b);
    const s = schemaAt(formRoot(), path, value(current()));
    setPath(path, fresh(s, [], path[path.length - 1]));
  },
  sitem: b => {
    const path = F.pathOf(b);
    const f = current();
    const s = SC.deref(schemaAt(formRoot(), path, value(f))).s;
    const arr = SC.branches(s).find(x => SC.kindOf(x) === 'array') || s;
    const now = M.at(value(f), path);
    const key = [...path].reverse().find(x => typeof x === 'string');
    edit(f, M.listAdd(f, path, fresh(isObject(arr.items) ? arr.items : {}, now, key)));
  },
  sdel: b => {
    const path = F.pathOf(b);
    const ctx = F.contextFor(path);
    F.commit(ctx, [{op: 'remove', path}]);
  },
  smove: b => {
    const path = F.pathOf(b);
    const i = Number(b.dataset.i);
    const to = i + Number(b.dataset.d);
    const n = asList(M.at(value(current()), path)).length;
    if (to < 0 || to >= n) return;
    F.commit(F.contextFor(path), [{op: 'move', path, from: i, to}]);
  },
  sbranch: el => {
    const path = F.pathOf(el);
    const f = current();
    const s = SC.deref(schemaAt(formRoot(), path, value(f))).s;
    const b = SC.branches(s)[Number(el.value)];
    if (!b) return;
    setPath(path, convert(M.at(value(f), path), b));
  },
  smap: async b => {
    const path = F.pathOf(b);
    const f = current();
    const now = M.at(value(f), path);
    const taken = new Set(isObject(now) ? Object.keys(now) : []);
    const name = await ask({title: 'New entry', ok: 'Add', input: {label: 'Name', value: ''}, check: x => !x.trim() ? 'Write a name' : taken.has(x) ? 'There is already one with this name' : ''});
    if (name === null || current() !== f) return;
    const s = SC.deref(schemaAt(formRoot(), path, value(f))).s;
    setPath([...path, name.trim()], fresh(isObject(s.additionalProperties) ? s.additionalProperties : {}, [], name));
  },
  snew: async b => {
    const path = F.pathOf(b);
    const f = current();
    const made = await askNew(b.dataset.c, f);
    if (!made || current() !== f) return;
    setPath(path, made.ns === f.ns ? made.short : made.id);
    toast('Made ' + made.id + '. Save to keep it.');
  }
});

export function withSchemas(f) {
  if (SC.schemasReady()) return true;
  SC.loadSchemas(() => { if (current() === f) render(); });
  return false;
}
