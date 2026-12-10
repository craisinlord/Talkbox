import {isObject} from './util.js';

const NAMES = ['common', 'bark', 'battle', 'camera', 'dialogue', 'emote', 'faction', 'gesture', 'model', 'npc', 'quest', 'relationship', 'sequence', 'speaker', 'style', 'template', 'theme', 'trade', 'trigger'];
const ROOTS = new Map();
let state = 'idle';
let waiting = [];

function localize(node, file) {
  if (Array.isArray(node)) return node.map(x => localize(x, file));
  if (!isObject(node)) return node;
  const out = {};
  for (const [k, v] of Object.entries(node)) {
    if (k === '$ref' && typeof v === 'string') out[k] = v.startsWith('#') ? file + v : v.replace('.schema.json', '');
    else out[k] = localize(v, file);
  }
  return out;
}

export function loadSchemas(done) {
  if (state === 'ready') return done && done();
  if (done) waiting.push(done);
  if (state === 'loading') return;
  state = 'loading';
  Promise.all(NAMES.map(n => fetch('/' + n + '.schema.json').then(r => r.ok ? r.json() : null).catch(() => null))).then(all => {
    all.forEach((s, i) => {
      if (!isObject(s)) return;
      const s2 = localize(s, NAMES[i]);
      ROOTS.set(NAMES[i], s2);
    });
    state = 'ready';
    const w = waiting;
    waiting = [];
    w.forEach(fn => fn());
  });
}

export const schemasReady = () => state === 'ready';
export const rootOf = category => ROOTS.get(category) || null;

function lookup(ref) {
  const [file, pointer] = ref.split('#');
  let node = ROOTS.get(file);
  for (const part of (pointer || '').split('/').filter(Boolean)) node = isObject(node) ? node[part.replace(/~1/g, '/').replace(/~0/g, '~')] : undefined;
  return node;
}

export function deref(s) {
  let ref = null;
  let out = s;
  for (let n = 0; isObject(out) && typeof out.$ref === 'string' && n < 20; n++) {
    ref = out.$ref;
    const target = lookup(ref);
    if (!target) break;
    const {$ref, ...rest} = out;
    out = {...target, ...rest};
  }
  return {s: isObject(out) ? out : {}, ref};
}

export const refName = ref => ref ? ref.split('/').pop() : null;

export function branches(s) {
  const list = Array.isArray(s.anyOf) ? s.anyOf : null;
  if (!list) return [s];
  const {anyOf, description, default: d, ...rest} = s;
  const out = [];
  for (const b of list) {
    const r = deref(b).s;
    for (const x of branches(r)) out.push({...rest, ...x});
  }
  return out;
}

export function kindOf(s) {
  if (s.const !== undefined) return typeof s.const;
  if (Array.isArray(s.enum)) return s.enum.every(x => typeof x === 'string') ? 'enum' : 'mixed';
  const t = Array.isArray(s.type) ? s.type[0] : s.type;
  if (t === 'integer') return 'number';
  if (t) return t;
  if (isObject(s.properties) || isObject(s.additionalProperties)) return 'object';
  if (s.items) return 'array';
  return 'any';
}

const jsonKind = v => Array.isArray(v) ? 'array' : v === null ? 'null' : typeof v;

function tagOf(s) {
  const t = isObject(s.properties) && s.properties.type ? deref(s.properties.type).s : null;
  if (!t) return null;
  if (t.const !== undefined) return [t.const];
  if (Array.isArray(t.enum)) return t.enum;
  return null;
}

const patternOk = (s, v) => {
  if (typeof s.pattern !== 'string') return true;
  try {
    return new RegExp(s.pattern).test(v);
  } catch (e) {
    return true;
  }
};

export function match(bs, v) {
  const k = jsonKind(v);
  if (k === 'string') {
    return bs.find(b => b.const === v) || bs.find(b => Array.isArray(b.enum) && b.enum.includes(v)) || bs.find(b => kindOf(b) === 'string' && patternOk(b, v)) || bs.find(b => kindOf(b) === 'string') || null;
  }
  if (k === 'number') return bs.find(b => b.const === v || Array.isArray(b.enum) && b.enum.includes(v)) || bs.find(b => kindOf(b) === 'number') || null;
  if (k === 'boolean') return bs.find(b => kindOf(b) === 'boolean' || b.const === v) || null;
  if (k === 'array') return bs.find(b => kindOf(b) === 'array') || null;
  if (k === 'object') {
    const objs = bs.filter(b => kindOf(b) === 'object');
    if (typeof v.type === 'string') {
      const tagged = objs.find(b => (tagOf(b) || []).includes(v.type));
      if (tagged) return tagged;
      const open = objs.find(b => !tagOf(b) && b.properties && b.properties.type);
      if (open) return open;
    }
    const keys = Object.keys(v);
    let best = null;
    let score = -1;
    for (const b of objs) {
      if (tagOf(b) && v.type !== undefined) continue;
      const props = isObject(b.properties) ? b.properties : {};
      const req = Array.isArray(b.required) ? b.required : [];
      if (req.some(r => v[r] === undefined)) continue;
      const hit = keys.filter(x => props[x] !== undefined).length - (b.additionalProperties === false ? keys.filter(x => props[x] === undefined).length * 2 : 0);
      if (hit > score) {
        score = hit;
        best = b;
      }
    }
    return best || objs.find(b => !tagOf(b)) || objs[0] || null;
  }
  return null;
}

export function blankOf(s, depth = 0) {
  const r = deref(s).s;
  if (r.default !== undefined && typeof r.default !== 'object') return r.default;
  const bs = branches(r);
  const b = bs.find(x => kindOf(x) === 'object') && depth === 0 && bs.length > 1 ? bs.find(x => kindOf(x) !== 'object' && kindOf(x) !== 'array') || bs[0] : bs[0];
  if (!b) return '';
  if (b.const !== undefined) return b.const;
  const k = kindOf(b);
  if (k === 'enum' || k === 'mixed') return b.enum[0];
  if (k === 'string') return b.examples && typeof b.examples[0] === 'string' ? b.examples[0] : '';
  if (k === 'number') return typeof b.minimum === 'number' ? b.minimum : 0;
  if (k === 'boolean') return false;
  if (k === 'array') {
    const n = typeof b.minItems === 'number' ? b.minItems : 0;
    return Array.from({length: Math.min(n, 3)}, () => blankOf(b.items || {}, depth + 1));
  }
  if (k === 'object') return objectBlank(b, depth);
  return '';
}

export function objectBlank(b, depth = 0) {
  const o = {};
  const props = isObject(b.properties) ? b.properties : {};
  const tag = tagOf(b);
  if (tag) o.type = tag[0];
  for (const r of Array.isArray(b.required) ? b.required : []) {
    if (r === 'type' && tag) continue;
    o[r] = depth > 4 ? '' : blankOf(props[r] || {}, depth + 1);
  }
  return o;
}

export function branchLabel(b) {
  const tag = tagOf(b);
  if (tag) return String(tag[0]).replace(/^talkbox:/, '').replace(/_/g, ' ');
  if (b.const !== undefined) return String(b.const);
  const k = kindOf(b);
  if (k === 'enum') return b.enum.length === 1 ? b.enum[0] : 'by name';
  if (k === 'array') return 'list';
  if (k === 'object') {
    if (isObject(b.properties) && b.properties.type) return 'other type';
    const req = Array.isArray(b.required) ? b.required.filter(x => x !== 'type') : [];
    return req.length ? 'with ' + req.join(', ') : 'details';
  }
  if (k === 'string' && b.pattern && b.pattern.includes('?!talkbox:')) return 'from another mod';
  return k === 'string' ? 'text' : k;
}
