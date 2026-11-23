import * as J from './json.js';
import {assignKeys, isNamed} from './keys.js';
import {isAddon, links, shaped} from './nodes.js';
import {S, derived, fullId, list, parsed, value, winner} from './store.js';
import {asList, has, isObject} from './util.js';

export {GIFT, MODES, TYPES, summary, typeInfo} from './nodes.js';
export {target, targetIcon} from './targets.js';

export const LINE_FIELDS = ['id', 'text', 'translate', 'fallback', 'values', 'speaker', 'if', 'weight', 'actions', 'mood', 'voice'];
export const CHOICE_FIELDS = ['id', 'text', 'translate', 'fallback', 'values', 'goto', 'if', 'show_locked', 'locked_hint', 'actions', 'dim_when_taken', 'once'];
export const ENTRY_FIELDS = ['id', 'when', 'priority', 'weight', 'goto'];
export const unknown = (o, known) => isObject(o) ? Object.keys(o).filter(k => !known.includes(k)) : [];

const normalized = new WeakMap();

export function norm(raw) {
  if (typeof raw === 'string') return {type: 'lines', raw, lines: [raw], listPath: [], lone: true, short: true, ok: true};
  if (Array.isArray(raw)) return {type: 'lines', raw, lines: raw, listPath: [], lone: false, short: true, ok: true};
  if (!isObject(raw)) return {type: null, raw, ok: false};
  const known = normalized.get(raw);
  if (known) return known;
  const n = shaped(raw);
  normalized.set(raw, n);
  return n;
}

const linkCache = new WeakMap();

export function linksOf(n) {
  if (!isObject(n.raw)) return [];
  const known = linkCache.get(n.raw);
  if (known) return known;
  const made = links(n);
  linkCache.set(n.raw, made);
  return made;
}

export function callTarget(n, f) {
  if (n.type !== 'call' || typeof n.raw.dialogue !== 'string' || n.raw.dialogue.includes('{param.')) return null;
  const [id, hash] = n.raw.dialogue.split('#');
  const node = hash !== undefined ? hash : typeof n.raw.node === 'string' ? n.raw.node : null;
  return {dialogue: fullId(id, f.ns), node, own: fullId(id, f.ns) === f.id};
}

const views = new Map();

export function view(f) {
  const known = views.get(f.key);
  if (known && known.version === S.version && known.instance === S.instance) return known.view;
  const v = buildView(f);
  if (views.size > 60) views.clear();
  views.set(f.key, {version: S.version, instance: S.instance, view: v});
  return v;
}

export function templateChain(f) {
  const chain = [];
  const seen = new Set([f.key]);
  let at = f;
  while (chain.length < 16) {
    const v = value(at);
    if (!isObject(v) || typeof v.extends !== 'string') break;
    const next = winner('template', fullId(v.extends, at.ns));
    if (!next || seen.has(next.key)) break;
    seen.add(next.key);
    chain.push(next);
    at = next;
  }
  return chain;
}

function buildView(f) {
  const nodes = new Map();
  const params = new Map();
  const out = {file: f, nodes, entries: [], entriesFile: f, speaker: undefined, speakerFile: f, params, chain: templateChain(f)};
  for (const owner of [...out.chain].reverse().concat(f)) {
    const v = value(owner);
    if (!isObject(v)) continue;
    if (isObject(v.nodes)) {
      for (const k of Object.keys(v.nodes)) {
        if (v.nodes[k] === null) nodes.delete(k);
        else nodes.set(k, {raw: v.nodes[k], file: owner});
      }
    }
    if (Array.isArray(v.entries)) {
      out.entries = v.entries;
      out.entriesFile = owner;
    }
    if (typeof v.speaker === 'string') {
      out.speaker = v.speaker;
      out.speakerFile = owner;
    }
    if (isObject(v.params)) {
      for (const k of Object.keys(v.params)) {
        const p = v.params[k];
        if (owner.category === 'template') {
          if (isObject(p) && p.default !== undefined) params.set(k, p.default);
        } else params.set(k, p);
      }
    }
  }
  if (f.category === 'template') {
    const inst = instances(f);
    const pick = inst.find(x => x.key === S.instance) || inst[0];
    if (pick) pick.params.forEach((v, k) => params.set(k, v));
    out.instance = pick || null;
  }
  return out;
}

export function instances(template) {
  const out = [];
  for (const d of list('dialogue')) {
    if (templateChain(d).includes(template)) {
      const v = value(d);
      out.push({key: d.key, file: d, label: d.id, path: ['params'], params: new Map(isObject(v.params) ? Object.entries(v.params) : [])});
    }
  }
  for (const n of list('npc')) {
    const v = value(n);
    if (!isObject(v)) continue;
    const take = (dialogue, path, label) => {
      if (!isObject(dialogue) || typeof dialogue.template !== 'string') return;
      const t = winner('template', fullId(dialogue.template, n.ns));
      if (!t || t !== template && !templateChain(t).includes(template)) return;
      out.push({key: n.key + path.join('.'), file: n, label, path: [...path, 'params'], params: new Map(isObject(dialogue.params) ? Object.entries(dialogue.params) : [])});
    };
    const name = textOf(v.name) || n.id;
    take(v.dialogue, ['dialogue'], name);
    asList(v.variants).forEach((x, i) => isObject(x) && take(x.dialogue, ['variants', i, 'dialogue'], name + ', ' + (typeof x.id === 'string' ? x.id : i)));
  }
  return out;
}

export const fullIdOf = (id, f) => fullId(id, f.ns);

export const textOf = v => typeof v === 'string' ? v : isObject(v) ? typeof v.fallback === 'string' ? v.fallback : typeof v.translate === 'string' ? '{' + v.translate + '}' : '' : '';

export function lineText(l) {
  if (typeof l === 'string') return l;
  if (!isObject(l)) return '';
  if (l.translate !== undefined) return textOf(l);
  return textOf(l.text);
}

export function textSlot(v, path, kind) {
  if (kind !== 'field' && isObject(v) && v.translate === undefined) {
    if (typeof v.text === 'string') return {path: [...path, 'text'], text: v.text, shape: 'text'};
    if (isObject(v.text)) return translated(v.text, [...path, 'text']);
    return null;
  }
  if (typeof v === 'string') return {path, text: v, shape: kind === 'field' ? 'text' : 'short'};
  if (isObject(v)) return translated(v, path);
  return null;
}

function translated(v, path) {
  if (typeof v.translate !== 'string') return null;
  if (v.fallback !== undefined && typeof v.fallback !== 'string') return null;
  return {path: [...path, 'fallback'], holder: path, text: v.fallback || '', shape: 'fallback', key: v.translate, missing: v.fallback === undefined, keys: Object.keys(v)};
}

export function textEdits(slot, next) {
  if (slot.shape === 'fallback' && slot.missing) return [{op: 'insert', path: slot.holder, index: slot.keys.indexOf('translate') + 1, key: 'fallback', value: next}];
  return [{op: 'text', path: slot.path, text: next}];
}

export function entryTextEdits(listValue, index, listPath, lone, nodePath, short, next) {
  const item = listValue[index];
  const path = lone ? listPath : [...listPath, index];
  const slot = textSlot(item, path, 'entry');
  if (!slot) return null;
  const id = isNamed(item) ? null : assignKeys(listValue)[index];
  if (slot.shape === 'short') {
    if (id === null) return [{op: 'text', path, text: next}];
    const named = {id, text: next};
    return [{op: 'set', path, value: lone && short ? [named] : named}];
  }
  const edits = textEdits(slot, next);
  if (id !== null) edits.push(...nameEdits(item, path, id));
  return edits;
}

function nameEdits(item, path, id) {
  if (typeof item === 'string') return [{op: 'set', path, value: {id, text: item}}];
  if (!isObject(item)) return [];
  const edits = has(item, 'id') ? [{op: 'remove', path: [...path, 'id']}] : [];
  edits.push({op: 'insert', path, index: 0, key: 'id', value: id});
  return edits;
}

export function nameAll(listValue, listPath) {
  const keys = assignKeys(listValue);
  const edits = [];
  listValue.forEach((item, i) => {
    if (!isNamed(item)) edits.push(...nameEdits(item, [...listPath, i], keys[i]));
  });
  return edits;
}

export function setField(f, path, next) {
  const root = parsed(f).root;
  const at = J.find(root, path);
  if (next === undefined) return at ? [{op: 'remove', path}] : [];
  if (at) return typeof next === 'string' && at.kind === 'string' ? [{op: 'text', path, text: next}] : [{op: 'set', path, value: next}];
  for (let i = 1; i < path.length; i++) {
    const parent = J.find(root, path.slice(0, i));
    if (parent && J.isContainer(parent)) continue;
    let v = next;
    for (let k = path.length - 1; k >= i; k--) v = {[path[k]]: v};
    if (parent) {
      if (f.text.slice(parent.start, parent.end) !== 'null') throw new J.JsonError('There is already something else at ' + J.pathText(path.slice(0, i)) + '. Change it as JSON.');
      return [{op: 'set', path: path.slice(0, i), value: v}];
    }
    return [{op: 'insert', path: path.slice(0, i - 1), key: path[i - 1], value: v}];
  }
  return [{op: 'insert', path: path.slice(0, -1), key: path[path.length - 1], value: next}];
}

export function rawAt(f, path) {
  const p = parsed(f);
  const span = p.root && J.find(p.root, path);
  return span ? f.text.slice(span.start, span.end) : undefined;
}

export const at = (v, path) => path.reduce((o, k) => o === null || o === undefined ? undefined : typeof k === 'number' ? Array.isArray(o) ? o[k] : undefined : has(o, k) ? o[k] : undefined, v);

export function listAdd(f, path, v) {
  const span = J.find(parsed(f).root, path);
  if (span && span.kind === 'array') return [{op: 'insert', path, value: v}];
  if (span) return [{op: 'set', path, value: [new J.Raw(f.text.slice(span.start, span.end)), v]}];
  return setField(f, path, [v]);
}

const refCache = new WeakMap();

function refsIn(f) {
  const v = value(f);
  if (!isObject(v)) return [];
  const known = refCache.get(v);
  if (known) return known;
  const out = [];
  const add = (dialogue, node, path) => {
    if (dialogue.includes('{param.')) return;
    out.push({dialogue: fullId(dialogue, f.ns), node, path});
  };
  const walk = (x, path) => {
    if (typeof x === 'string') {
      const m = /^@dialogue:([^#]+)(?:#(.+))?$/.exec(x.trim());
      if (m) add(m[1], m[2] || null, path);
      return;
    }
    if (Array.isArray(x)) {
      x.forEach((y, i) => walk(y, [...path, i]));
      return;
    }
    if (!isObject(x)) return;
    if (typeof x.dialogue === 'string') {
      const [id, hash] = x.dialogue.split('#');
      const node = hash !== undefined ? hash : typeof x.node === 'string' ? x.node : null;
      add(id, node, [...path, 'dialogue']);
    }
    for (const k of Object.keys(x)) walk(x[k], [...path, k]);
  };
  walk(v, []);
  refCache.set(v, out);
  return out;
}

const refIndex = derived(() => {
  const index = new Map();
  for (const f of S.files.values()) {
    if (!f.winner) continue;
    for (const r of refsIn(f)) {
      if (!index.has(r.dialogue)) index.set(r.dialogue, []);
      index.get(r.dialogue).push({...r, file: f});
    }
  }
  return index;
});

export const refsTo = id => refIndex().get(id) || [];

export function enteredFromOutside(f) {
  const out = new Set();
  for (const r of refsTo(f.id)) {
    if (r.file !== f && r.node) out.add(r.node);
  }
  const v = value(f);
  if (isObject(v) && isObject(v.resume) && typeof v.resume.bridge_node === 'string') out.add(v.resume.bridge_node);
  return [...out];
}

export function flow(f) {
  const v = view(f);
  const seen = new Set();
  const out = [];
  const visit = start => {
    const stack = [start];
    while (stack.length) {
      const id = stack.pop();
      if (!v.nodes.has(id) || seen.has(id)) continue;
      seen.add(id);
      out.push(id);
      const n = norm(v.nodes.get(id).raw);
      const next = linksOf(n).map(l => l.t).filter(Boolean);
      const c = callTarget(n, f);
      if (c && c.own && c.node) next.unshift(c.node);
      for (let i = next.length - 1; i >= 0; i--) stack.push(next[i]);
    }
  };
  v.entries.forEach(e => isObject(e) && typeof e.goto === 'string' && visit(e.goto));
  enteredFromOutside(f).forEach(visit);
  for (const id of v.nodes.keys()) visit(id);
  return out;
}

export function locate(f, location) {
  const path = [];
  let v = value(f);
  let rest = location;
  while (rest) {
    if (rest[0] === '.') rest = rest.slice(1);
    const m = /^\[(\d+)\]/.exec(rest);
    if (m) {
      const i = Number(m[1]);
      if (Array.isArray(v) && i < v.length) {
        path.push(i);
        v = v[i];
      } else if (i !== 0) break;
      rest = rest.slice(m[0].length);
      continue;
    }
    if (isObject(v)) {
      let best = null;
      for (const k of Object.keys(v)) {
        if (rest.startsWith(k) && (rest.length === k.length || rest[k.length] === '.' || rest[k.length] === '[') && (best === null || k.length > best.length)) best = k;
      }
      if (best !== null) {
        path.push(best);
        v = v[best];
        rest = rest.slice(best.length);
        continue;
      }
    }
    if (/^lines(?=\[|\.|$)/.test(rest) && (Array.isArray(v) || typeof v === 'string')) {
      rest = rest.slice(5);
      continue;
    }
    break;
  }
  return path;
}

export const startsWith = (path, prefix) => prefix.every((k, i) => path[i] === k);

const CONDITIONS = new Set(['if', 'when', 'validate', 'fail_if', 'visible_to', 'name_known']);

export function foreignUses(f, node) {
  const v = value(f);
  const out = [];
  if (!isObject(v) || !isObject(v.nodes)) return out;
  const named = x => typeof x === 'string' ? x.trim() === node : Array.isArray(x) ? x.some(named) : isObject(x) && Object.keys(x).some(k => k !== 'if_missing' && named(x[k]));
  for (const id of Object.keys(v.nodes)) if (isAddon(norm(v.nodes[id])) && named(v.nodes[id])) out.push(id);
  return out;
}

const quote = s => s.replace(/[.*+?^${}()|[\]\\/-]/g, '\\$&');

export function nodeUses(f, node) {
  const uses = [];
  const v = value(f);
  if (!isObject(v)) return uses;
  const own = new Set([f.id, f.short]);
  const ownId = s => own.has(s) || fullId(s, f.ns) === f.id;
  const use = (path, next) => uses.push({path, next});
  asList(v.entries).forEach((e, i) => { if (isObject(e) && typeof e.goto === 'string' && e.goto.trim() === node) use(['entries', i, 'goto'], r => r); });
  if (isObject(v.resume)) {
    if (v.resume.bridge_node === node) use(['resume', 'bridge_node'], r => r);
    if (Array.isArray(v.resume.checkpoints)) v.resume.checkpoints.forEach((c, i) => { if (c === node) use(['resume', 'checkpoints', i], r => r); });
    else if (v.resume.checkpoints === node) use(['resume', 'checkpoints'], r => r);
  }
  if (isObject(v.nodes)) {
    for (const id of Object.keys(v.nodes)) {
      const n = norm(v.nodes[id]);
      if (!isObject(n.raw)) continue;
      if (isAddon(n)) {
        if (typeof n.raw.if_missing === 'string' && n.raw.if_missing.trim() === node) use(['nodes', id, 'if_missing'], r => r);
        continue;
      }
      linksOf(n).forEach(l => { if (typeof l.t === 'string' && l.t.trim() === node) use(['nodes', id, ...l.path], r => r); });
    }
  }
  const expression = new RegExp('(\\b(?:seen|visits)\\(\\s*([\'"]))' + quote(node) + '(?=\\2\\s*\\))|(\\b(?:seen|visits)\\(\\s*([\'"])(?:' + [...own].map(quote).join('|') + ')\\4\\s*,\\s*([\'"]))' + quote(node) + '(?=\\5\\s*\\))|(\\bchose\\(\\s*([\'"])(?:(?:' + [...own].map(quote).join('|') + ')#)?)' + quote(node) + '(?=:)', 'g');
  const inside = (x, path) => {
    if (typeof x === 'string') {
      if (!/\b(?:seen|visits|chose)\(/.test(x)) return;
      const changed = r => x.replace(expression, (whole, a, q1, b, q2, q3, c) => (a || b || c) + r);
      if (changed('\u0000') !== x) use(path, changed);
    } else if (Array.isArray(x)) x.forEach((y, i) => inside(y, [...path, i]));
    else if (isObject(x)) {
      for (const k of ['not', 'all', 'any', 'condition', 'conditions']) if (has(x, k)) inside(x[k], [...path, k]);
      if (typeof x.expression === 'string') inside(x.expression, [...path, 'expression']);
    }
  };
  const walk = (x, path, parent) => {
    if (path.length === 2 && path[0] === 'nodes' && isAddon(norm(x))) return;
    if (typeof x === 'string') {
      const t = x.trim();
      const m = /^@dialogue:([^#]+)#(.+)$/.exec(t);
      if (m && m[2] === node && ownId(m[1])) use(path, r => '@dialogue:' + m[1] + '#' + r);
      const last = path[path.length - 1];
      if (last === 'dialogue' && x.includes('#')) {
        const [id, hash] = x.split('#');
        if (hash === node && ownId(id)) use(path, r => id + '#' + r);
      }
      if (last === 'node' && x === node && isObject(parent)) {
        const type = String(parent.type || '');
        const seen = /^(?:talkbox:)?(?:seen_node|node_visits)$/.test(type);
        const named = typeof parent.dialogue === 'string' && !parent.dialogue.includes('#');
        if (seen && parent.dialogue === undefined || named && ownId(parent.dialogue) || type === 'call' && named && ownId(parent.dialogue)) use(path, r => r);
      }
      if (last === 'choice' && isObject(parent) && /^(?:talkbox:)?choice_taken$/.test(String(parent.type || ''))) {
        const hash = x.indexOf('#');
        const head = hash < 0 ? '' : x.slice(0, hash + 1);
        const tail = x.slice(head.length);
        if (tail.slice(0, tail.lastIndexOf(':')) === node && (hash < 0 || ownId(x.slice(0, hash)))) use(path, r => head + r + tail.slice(tail.lastIndexOf(':')));
      }
      return;
    }
    if (Array.isArray(x)) x.forEach((y, i) => walk(y, [...path, i], x));
    else if (isObject(x)) {
      for (const k of Object.keys(x)) {
        if (CONDITIONS.has(k) && path[0] !== undefined && !(path.length === 1 && path[0] === 'nodes')) inside(x[k], [...path, k]);
        walk(x[k], [...path, k], x);
      }
    }
  };
  walk(v, [], null);
  const seen = new Set();
  return uses.filter(u => {
    const k = J.pathText(u.path);
    if (seen.has(k)) return false;
    seen.add(k);
    return true;
  });
}

export function outsideUses(f, node) {
  const out = [];
  const own = [f.id, f.short].map(quote).join('|');
  const loose = new RegExp('(?:' + own + ')#' + quote(node) + '(?![A-Za-z0-9_./-])|(?:seen|visits)\\([\'"](?:' + own + ')[\'"],\\s*[\'"]' + quote(node) + '[\'"]');
  for (const g of S.files.values()) {
    if (!g.winner || g === f) continue;
    if (refsIn(g).some(r => r.dialogue === f.id && r.node === node) || loose.test(g.text)) out.push(g);
  }
  if (f.category === 'template') instances(f).forEach(i => { if (!out.includes(i.file) && i.file.text.includes('"' + node + '"')) out.push(i.file); });
  return out;
}

export function speakerInfo(id) {
  if (id === 'talkbox:player') return {id, name: S.live && S.live.player ? String(S.live.player) : 'Player', label: 'Player', color: '#d6e2e0', speed: 45, moods: []};
  if (id === 'talkbox:narrator') return {id, name: '', label: 'Narrator', color: '#b9c1c0', speed: 45, moods: []};
  if (!id) return {id: '', name: '', label: 'Nobody', color: '#b9c1c0', speed: 40, moods: []};
  const s = S.speakers.find(x => x.id === id);
  if (s) return {...s, name: s.name || nice(id), label: s.name || nice(id)};
  return {id, name: nice(id), label: nice(id), color: '#f0f1ee', speed: 40, moods: []};
}

const nice = id => id.includes('{param.') ? id : id.replace(/^[^:]*:/, '').split('/').pop().replace(/_/g, ' ').replace(/^./, c => c.toUpperCase());

const spokenBy = derived(() => {
  const speakers = new Map();
  const names = new Map();
  for (const f of list('npc')) {
    const v = value(f);
    if (!isObject(v)) continue;
    const speaker = typeof v.speaker === 'string' ? fullId(v.speaker, f.ns) : f.id;
    for (const d of [v.dialogue, ...asList(v.variants).map(x => isObject(x) ? x.dialogue : null)]) {
      if (typeof d === 'string' && !speakers.has(fullId(d, f.ns))) speakers.set(fullId(d, f.ns), speaker);
    }
    if (typeof v.dialogue === 'string' && !names.has(fullId(v.dialogue, f.ns))) names.set(fullId(v.dialogue, f.ns), textOf(v.name));
  }
  return {speakers, names};
});

const npcSpeaker = dialogue => spokenBy().speakers.get(dialogue) || null;
export const npcName = dialogue => spokenBy().names.get(dialogue) || 'NPC';

export function lineSpeaker(v, owner, n, l) {
  const pick = isObject(l) && typeof l.speaker === 'string' ? [l.speaker, owner] : isObject(n.raw) && typeof n.raw.speaker === 'string' ? [n.raw.speaker, owner] : [v.speaker, v.speakerFile];
  if (typeof pick[0] !== 'string') return npcSpeaker(v.file.id);
  let id = pick[0];
  const m = /^\{param\.([^{}]*)\}$/.exec(id);
  if (m && v.params.has(m[1])) {
    const p = v.params.get(m[1]);
    if (typeof p !== 'string') return null;
    id = p;
    return fullId(id, v.instance ? v.instance.file.ns : v.file.ns);
  }
  return fullId(id, pick[1].ns);
}
