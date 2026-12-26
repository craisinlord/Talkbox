import {isObject} from './util.js';

const PREFIX = {dialogue: '@dialogue:', trade: '@trade:', sequence: '@sequence:'};
const KEYS = new Map(Object.entries({
  npc: ['npc', 'giver', 'turn_in', 'affinity_npc', 'target_npc', 'bound_npc', 'cast', 'waypoint'],
  dialogue: ['dialogue', 'proximity_dialogue'],
  quest: ['quest', 'requires'],
  trade: ['trade'],
  bark: ['barks'],
  sequence: ['sequence'],
  relationship: ['profile'],
  faction: ['faction', 'factions'],
  template: ['template', 'extends'],
  battle: ['battle'],
  'asset:speakers': ['speaker'],
  'asset:themes': ['theme', 'box_style'],
  'asset:cameras': ['shot', 'camera'],
  'asset:gestures': ['gesture'],
  'asset:emotes': ['emote'],
  'asset:models': ['model']
}).flatMap(([category, keys]) => keys.map(key => [key, category])));
const TAGS = {affinity: 'npc', affinity_tier: 'npc', reputation: 'faction', reputation_tier: 'faction', camera: 'asset:cameras', gesture: 'asset:gestures', emote: 'asset:emotes', voice: 'asset:speakers'};
const FUNCTIONS = {affinity: 'npc', affinity_tier: 'npc', gifted_today: 'npc', reputation: 'faction', reputation_tier: 'faction', quest: 'quest', stage: 'quest', quest_completions: 'quest', quest_time_left: 'quest'};
const BUILT_IN = new Set(['asset:cameras', 'asset:gestures', 'asset:emotes']);
const ID = /^(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+$/;
const OTHER_QUESTS = /^(?:talkbox:)?(?:ftb_|embers_|external_quest)/;
const TAG = /\\[\s\S]|\[\s*([a-z_]+)((?:[^\[\]\n"]|"(?:\\.|[^"\\\n])*")*)\]/gi;
const ATTRIBUTE = /\s([a-z_]+)="?([^\s"]+?)"?(?=\s|\/?$)/gi;
const CALL = new RegExp('\\b(' + Object.keys(FUNCTIONS).join('|') + ')\\(\\s*([\'"])([^\'"]*)\\2\\s*\\)', 'g');
const NODE_CALL = /\b(?:seen|visits)\(\s*(['"])([^'"]*)\1\s*,/g;
const CHOICE_CALL = /\bchose\(\s*(['"])([^'"#]*)#/g;

const typeOf = o => typeof o.type === 'string' ? o.type.replace(/^talkbox:/, '') : '';

function keyOf(f, path, o, k) {
  if (f.category === 'sequence') {
    if (path.length === 1 && path[0] === 'participants' || path.length === 2 && path[0] === 'actors' && k === 'template') return 'npc';
    if (path.length === 3 && path[0] === 'tracks' && (k === 'npc' || k === 'speaker' && typeOf(o) === 'dialogue')) return null;
  }
  if (f.category === 'battle' && path[0] === 'allies' && k === 'template') return 'npc';
  if (f.category === 'asset:themes' && !path.length && k === 'parent') return 'theme';
  if (f.category === 'asset:cameras' && !path.length && k === 'base') return 'camera';
  if (k === 'quest' && OTHER_QUESTS.test(o.type)) return null;
  return k;
}

function mapOf(f, path) {
  if (path.length !== 1) return null;
  if (f.category === 'faction' && path[0] === 'relations') return 'faction';
  return f.category === 'asset:models' && path[0] === 'gestures' ? 'asset:gestures' : null;
}

const full = (category, id, ns) => id.includes(':') ? id : (BUILT_IN.has(category) ? 'talkbox' : ns) + ':' + id;

function inText(text, add) {
  if (text.includes('[')) {
    for (const m of text.matchAll(TAG)) {
      if (!m[1]) continue;
      const name = m[1].toLowerCase();
      const from = m.index + m[0].length - 1 - m[2].length;
      const first = /^="?([^\s"]+?)"?(?=\s|\/?$)/.exec(m[2]);
      if (TAGS[name] && first) add(TAGS[name], first[1], from + first[0].indexOf(first[1], 1));
      if (name !== 'action' || first && OTHER_QUESTS.test(first[1])) continue;
      for (const a of m[2].matchAll(ATTRIBUTE)) {
        const category = KEYS.get(a[1].toLowerCase());
        if (category) add(category, a[2], from + a.index + a[0].indexOf(a[2], a[1].length + 2));
      }
    }
  }
  if (!text.includes('(')) return;
  for (const m of text.matchAll(CALL)) add(FUNCTIONS[m[1]], m[3], m.index + m[0].indexOf(m[2]) + 1);
  for (const m of text.matchAll(NODE_CALL)) add('dialogue', m[2], m.index + m[0].indexOf(m[1]) + 1);
  for (const m of text.matchAll(CHOICE_CALL)) add('dialogue', m[2], m.index + m[0].indexOf(m[1]) + 1);
}

const beforeNode = s => s.split('#')[0];

function scan(f, root) {
  const out = [];
  const walk = (v, path, key, owner) => {
    if (typeof v === 'string') {
      const add = (category, id, from) => {
        const at = from + id.length - id.trimStart().length;
        const name = id.trim();
        if (ID.test(name)) out.push({category, id: full(category, name, f.ns), path, from: at, to: at + name.length});
      };
      const lead = v.length - v.trimStart().length;
      const category = KEYS.get(key);
      if (category) add(category, category === 'dialogue' ? beforeNode(v) : v, 0);
      for (const [target, prefix] of Object.entries(PREFIX)) if (v.startsWith(prefix, lead)) add(target, beforeNode(v.slice(lead + prefix.length)), lead + prefix.length);
      if (key === 'choice' && typeOf(owner) === 'choice_taken' && v.includes('#')) add('dialogue', beforeNode(v), 0);
      inText(v, add);
    } else if (Array.isArray(v)) v.forEach((x, i) => walk(x, [...path, i], key, v));
    else if (isObject(v)) {
      const map = mapOf(f, path);
      for (const k of Object.keys(v)) {
        if (map && ID.test(k)) out.push({category: map, id: full(map, k, f.ns), path: [...path, k], key: true, from: 0, to: k.length});
        walk(v[k], [...path, k], keyOf(f, path, v, k), v);
      }
    }
  };
  walk(root, [], null, {});
  return out;
}

const known = new WeakMap();
const NONE = Object.freeze([]);

export function refsOf(f, root, category, id) {
  if (!root || typeof root !== 'object') return NONE;
  let byTarget = known.get(root);
  if (!byTarget) {
    byTarget = new Map();
    for (const r of scan(f, root)) {
      const target = r.category + '|' + r.id;
      if (!byTarget.has(target)) byTarget.set(target, []);
      byTarget.get(target).push(r);
    }
    known.set(root, byTarget);
  }
  return byTarget.get(category + '|' + id) || NONE;
}

function written(old, category, id, f) {
  return old.includes(':') || full(category, id.slice(id.indexOf(':') + 1), f.ns) !== id ? id : id.slice(id.indexOf(':') + 1);
}

export function renameEdits(f, root, category, oldId, newId) {
  const texts = new Map();
  const keys = [];
  for (const r of refsOf(f, root, category, oldId)) {
    const last = r.path[r.path.length - 1];
    if (r.key) keys.unshift({op: 'rename', path: r.path, key: written(last, category, newId, f)});
    else {
      const at = JSON.stringify(r.path);
      if (!texts.has(at)) texts.set(at, {path: r.path, spans: []});
      texts.get(at).spans.push(r);
    }
  }
  const edits = [...texts.values()].map(({path, spans}) => {
    let text = path.reduce((o, k) => o[k], root);
    for (const r of spans.sort((a, b) => b.from - a.from)) text = text.slice(0, r.from) + written(text.slice(r.from, r.to), category, newId, f) + text.slice(r.to);
    return {op: 'text', path, text};
  });
  return [...edits, ...keys];
}
