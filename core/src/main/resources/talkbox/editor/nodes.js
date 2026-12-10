import {actText, condText} from './logic.js';
import {target} from './targets.js';
import {asList, has, isObject} from './util.js';

export const GIFT = ['loved', 'liked', 'neutral', 'disliked', 'hated', 'refused', 'empty', 'limit'];
export const MODES = ['all', 'cycle', 'shuffle', 'random', 'once', 'once_then_last'];
const FLAG = {type: 'talkbox:flag', flag: 'player.flag'};

export const TYPES = new Map(Object.entries({
  lines: {
    label: 'Lines', cls: 't-lines', icon: 'lines', fields: ['lines', 'speaker', 'mode', 'actions', 'then'],
    shape: (n, raw) => {
      n.listPath = ['lines'];
      if (Array.isArray(raw.lines)) n.lines = raw.lines;
      else if (typeof raw.lines === 'string' || isObject(raw.lines)) {
        n.lines = [raw.lines];
        n.lone = true;
      }
      return !!n.lines;
    },
    links: (n, raw, add) => add(['then'], 'then', raw.then),
    blank: () => ({lines: [{id: 'line', text: ''}], then: '@end'})
  },
  choice: {
    label: 'Choice', cls: 't-choice', icon: 'choice', fields: ['prompt', 'speaker', 'choices', 'timeout', 'on_timeout', 'actions'],
    shape: (n, raw) => {
      if (Array.isArray(raw.choices)) n.choices = raw.choices;
      return !!n.choices;
    },
    links: (n, raw, add) => {
      (n.choices || []).forEach((c, i) => { if (isObject(c)) add(['choices', i, 'goto'], '', c.goto, {choice: i, c}); });
      if (raw.timeout !== undefined || raw.on_timeout !== undefined) add(['on_timeout'], 'time is up', raw.on_timeout);
    },
    blank: () => ({type: 'choice', prompt: '', choices: [{id: 'bye', text: 'Bye.', goto: '@end'}]})
  },
  branch: {
    label: 'Branch', cls: 't-logic', icon: 'branch', fields: ['branches', 'else'],
    shape: (n, raw) => {
      if (Array.isArray(raw.branches) && raw.branches.every(isObject)) n.branches = raw.branches;
      return !!n.branches;
    },
    links: (n, raw, add) => {
      (n.branches || []).forEach((b, i) => add(['branches', i, 'goto'], '', b.goto, {branch: i, b}));
      add(['else'], 'else', raw.else);
    },
    blank: () => ({type: 'branch', branches: [{if: FLAG, goto: '@end'}], else: '@end'}),
    summary: (raw, n) => n.branches ? n.branches.map(x => 'if ' + condText(x.if) + ' → ' + String(x.goto)).join('; ') + '; otherwise → ' + String(raw.else ?? 'end') : ''
  },
  action: {
    label: 'Actions', cls: 't-logic', icon: 'action', fields: ['actions', 'then'],
    links: (n, raw, add) => add(['then'], 'then', raw.then),
    blank: () => ({type: 'action', actions: [{type: 'talkbox:set_flag', flag: 'player.flag'}], then: '@end'}),
    summary: raw => asList(raw.actions).map(actText).join(', ')
  },
  call: {
    label: 'Call', cls: 't-call', icon: 'call', fields: ['dialogue', 'node', 'then'],
    links: (n, raw, add) => add(['then'], 'then', raw.then),
    blank: f => ({type: 'call', dialogue: f.id, then: '@end'}),
    summary: raw => 'plays ' + String(raw.dialogue) + (raw.node ? ' · ' + String(raw.node) : '')
  },
  jump: {
    label: 'Jump', cls: 't-call', icon: 'jump', fields: ['goto'],
    links: (n, raw, add) => add(['goto'], 'go to', raw.goto),
    blank: () => ({type: 'jump', goto: '@end'}),
    summary: raw => 'goes to ' + target(typeof raw.goto === 'string' ? raw.goto : undefined).label
  },
  end: {label: 'End', cls: 't-call', icon: 'end', fields: []},
  hand_in: {
    label: 'Hand in', cls: 't-item', icon: 'hand', fields: ['prompt', 'item', 'items', 'count', 'consume', 'on_success', 'on_cancel'],
    links: (n, raw, add) => {
      add(['on_success'], 'handed over', raw.on_success);
      add(['on_cancel'], 'backs out', raw.on_cancel);
    },
    blank: () => ({type: 'hand_in', prompt: '', item: 'minecraft:diamond', count: 1, on_success: '@end'})
  },
  input: {
    label: 'Input', cls: 't-item', icon: 'input', fields: ['prompt', 'variable', 'max_length', 'validate', 'then', 'on_invalid'],
    links: (n, raw, add) => {
      add(['then'], 'valid answer', raw.then);
      if (has(raw, 'on_invalid')) add(['on_invalid'], 'invalid', raw.on_invalid);
    },
    blank: () => ({type: 'input', prompt: '', variable: 'player.name', then: '@end'})
  },
  gift: {
    label: 'Gift', cls: 't-item', icon: 'gift', fields: ['npc', 'count', 'then', ...GIFT.map(g => 'on_' + g)],
    links: (n, raw, add) => {
      GIFT.forEach(g => { if (has(raw, 'on_' + g)) add(['on_' + g], g, raw['on_' + g]); });
      add(['then'], 'anything else', raw.then);
    },
    blank: () => ({type: 'gift', then: '@end'}),
    summary: () => 'takes the item in hand as a gift'
  }
}));

const ADDON = {
  cls: 't-call', icon: 'addon', fields: ['if_missing'],
  links: (n, raw, add) => Object.keys(raw).forEach(k => {
    if (typeof raw[k] === 'string' && (k === 'then' || k === 'goto' || k === 'if_missing' || k.startsWith('on_'))) add([k], k, raw[k]);
  })
};

export function typeInfo(n) {
  return TYPES.get(n.type) || {...ADDON, label: n.type === null ? 'JSON' : n.type};
}

export const isAddon = n => isObject(n.raw) && typeof n.type === 'string' && !TYPES.has(n.type);

export function shaped(raw) {
  const type = raw.type === undefined || raw.type === null ? 'lines' : raw.type;
  if (typeof type !== 'string') return {type: null, raw, ok: false};
  const info = TYPES.get(type);
  const fields = ['type', ...(info || ADDON).fields];
  const n = {type, raw, ok: !!info, extra: Object.keys(raw).filter(k => !fields.includes(k))};
  if (info && info.shape && !info.shape(n, raw)) n.ok = false;
  return n;
}

export function links(n) {
  const out = [];
  const info = TYPES.get(n.type) || ADDON;
  if (info.links) info.links(n, n.raw, (path, label, v, extra) => out.push({path, label, t: v === undefined || v === null ? undefined : typeof v === 'string' ? v : null, ...extra}));
  return out;
}

export function summary(n) {
  const info = typeInfo(n);
  return info.summary && isObject(n.raw) && info.summary(n.raw, n) || info.label;
}
