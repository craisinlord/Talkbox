import * as J from './json.js';
import {S, derived, list, value} from './store.js';
import {asList, isObject, pretty} from './util.js';
import {textOf} from './model.js';

const COMPARE = [['equals', 'is'], ['not_equals', 'is not'], ['min', 'at least'], ['max', 'at most'], ['greater_than', 'more than'], ['less_than', 'less than']];
const bare = id => String(id).replace(/^talkbox:/, '');
const local = id => String(id).replace(/^[a-z0-9_.-]+:/, '');
const show = v => v === undefined ? '' : typeof v === 'object' && v !== null ? '…' : String(v);
const compare = o => COMPARE.filter(([k]) => o[k] !== undefined).map(([k, w]) => w + ' ' + show(o[k])).join(' and ') || 'anything';

const NUMBERS = [['min', 'num', 'At least'], ['max', 'num', 'At most'], ['equals', 'any', 'Exactly']];
const NPC = ['npc', 'npc', 'NPC'];
const spec = (say, ...fields) => ({say, fields});
const said = text => ({say: typeof text === 'string' ? () => text : text});

const COND = [
  ['Memory', {
    flag: spec(c => c.equals !== undefined ? show(c.flag) + ' is ' + show(c.equals) : show(c.flag) + ' is set', ['flag', 'flag', 'Flag'], ['equals', 'any', 'Has the value (empty: is set)']),
    variable: spec(c => show(c.variable ?? c.counter) + ' ' + compare(c), ['variable', 'text', 'Variable'], ...NUMBERS),
    first_meeting: spec(() => 'first meeting', NPC),
    has_met: spec(c => 'has met ' + (c.npc ? pretty(show(c.npc)) : 'this NPC'), NPC),
    times_talked: spec(c => 'times talked ' + compare(c), NPC, ...NUMBERS),
    seen_node: spec(c => 'has been at ' + show(c.node), ['node', 'node', 'Node'], ['dialogue', 'dialogue', 'Dialogue']),
    node_visits: spec(c => 'visits to ' + show(c.node) + ' ' + compare(c), ['node', 'node', 'Node'], ['dialogue', 'dialogue', 'Dialogue'], ...NUMBERS),
    choice_taken: spec(c => 'has picked ' + show(c.choice), ['choice', 'text', 'Choice', 'node:id, or dialogue#node:id for another dialogue'])
  }],
  ['Items and quests', {
    has_item: spec(c => 'has ' + show(c.count ?? 1) + ' × ' + pretty(show(c.item)), ['item', 'text', 'Item or #tag', 'An id such as minecraft:diamond. A tag starts with #.'], ['count', 'num', 'At least this many']),
    quest_available: spec(c => 'quest ' + local(show(c.quest)) + ' is available', ['quest', 'quest', 'Quest']),
    quest: spec(c => 'quest ' + local(show(c.quest)) + ' is ' + show(c.state ?? 'active'), ['quest', 'quest', 'Quest'], ['state', ['active', 'completed', 'turned_in', 'failed', 'not_started'], 'State']),
    advancement: spec(null, ['advancement', 'text', 'Advancement']),
    xp_level: spec(c => 'level ' + compare(c), ...NUMBERS)
  }],
  ['Relationship', {
    affinity: spec(c => 'affinity ' + compare(c), NPC, ...NUMBERS),
    affinity_tier: spec(c => 'affinity tier ' + show(c.tier), NPC, ['tier', 'text', 'Tier']),
    gifted_today: spec(null, NPC)
  }],
  ['World', {
    time: spec(c => 'time: ' + (c.period !== undefined ? show(c.period) : show(c.from) + ' to ' + show(c.to)), ['period', ['day', 'night', 'dawn', 'dusk'], 'Time of day'], ['from', 'num', 'or from (ticks, 0 to 24000)'], ['to', 'num', 'to']),
    weather: spec(c => 'weather: ' + show(c.weather), ['weather', ['clear', 'rain', 'thunder'], 'Weather']),
    dimension: spec(null, ['dimension', 'text', 'Dimension']),
    biome: spec(null, ['biome', 'text', 'Biome or #tag']),
    random: spec(c => 'chance ' + show(c.chance), ['chance', 'num', 'Chance, 0 to 1'], ['per', ['check', 'day', 'session'], 'Rolled again every'], ['key', 'text', 'Shared under the name'])
  }],
  ['Other', {
    expression: spec(c => show(c.expression), ['expression', 'text', 'Expression', 'For example player.coins >= 5 && !met()']),
    mod_loaded: spec(null, ['mod', 'text', 'Mod id'])
  }]
];

const ACT = [
  ['Memory', {
    set_flag: spec(a => 'Set flag ' + show(a.flag) + (a.value !== undefined && a.value !== true ? ' to ' + show(a.value) : ''), ['flag', 'flag', 'Flag'], ['value', 'any', 'Value (empty: true)']),
    set_variable: spec(a => 'Set ' + show(a.variable) + ' to ' + show(a.value), ['variable', 'text', 'Variable'], ['value', 'any', 'Value']),
    add: spec(a => 'Add ' + show(a.amount ?? 1) + ' to ' + show(a.variable ?? a.counter), ['variable', 'text', 'Variable'], ['amount', 'num', 'Amount']),
    remove_variable: spec(a => 'Forget ' + show(a.variable ?? a.flag), ['variable', 'text', 'Variable'])
  }],
  ['Items and quests', {
    give_item: spec(a => 'Give ' + show(a.count ?? 1) + ' × ' + pretty(show(a.item)), ['item', 'text', 'Item'], ['count', 'num', 'Count'], ['toast', 'bool', 'Show a toast', true]),
    take_item: spec(a => 'Take ' + show(a.count ?? 1) + ' × ' + pretty(show(a.item)), ['item', 'text', 'Item or #tag'], ['count', 'num', 'Count']),
    give_xp: spec(a => 'Give ' + (a.levels !== undefined ? show(a.levels) + ' levels' : show(a.amount ?? 0) + ' XP'), ['amount', 'num', 'Points'], ['levels', 'num', 'or levels']),
    start_quest: spec(a => 'Start quest ' + local(show(a.quest)), ['quest', 'quest', 'Quest']),
    grant_advancement: spec(null, ['advancement', 'text', 'Advancement'])
  }],
  ['Show and hear', {
    gesture: spec(a => 'Gesture ' + show(a.gesture), ['gesture', 'gesture', 'Gesture'], ['duration', 'num', 'Seconds (empty: its own time)']),
    emote: spec(a => 'Emote ' + show(a.emote), ['emote', 'emote', 'Emote']),
    play_sound: spec(a => 'Play sound ' + local(show(a.sound)), ['sound', 'text', 'Sound'], ['volume', 'num', 'Volume'], ['pitch', 'num', 'Pitch']),
    toast: spec(a => 'Toast "' + textOf(a.title) + '"', ['title', 'text', 'Title'], ['subtitle', 'text', 'Subtitle'], ['icon', 'text', 'Icon item'])
  }],
  ['Flow', {
    wait: spec(a => 'Wait ' + (a.ticks !== undefined ? show(a.ticks) + ' ticks' : show(a.seconds ?? 0) + ' s'), ['seconds', 'num', 'Seconds'], ['ticks', 'num', 'or ticks']),
    end: spec(() => 'End the conversation')
  }],
  ['Other', {
    add_affinity: spec(a => 'Add ' + show(a.amount) + ' affinity', NPC, ['amount', 'num', 'Amount']),
    run_command: spec(a => 'Run ' + show(a.command), ['command', 'text', 'Command', '{player}, {uuid}, {npc} and {dialogue} are filled in'], ['as', ['server', 'player'], 'Run as'])
  }]
];

const COND_SAY = {
  counter: said(c => show(c.variable ?? c.counter) + ' ' + compare(c)),
  all: said(c => asList(c.conditions).map(condText).join(' and ')),
  any: said(c => asList(c.conditions).map(condText).join(' or ')),
  not: said(c => 'not ' + condText(c.condition))
};
const ACT_SAY = {
  add_counter: said(a => 'Add ' + show(a.amount ?? 1) + ' to ' + show(a.variable ?? a.counter)),
  lead: said('Lead the player')
};

const index = (groupList, more) => {
  const m = new Map(Object.entries(more).map(([k, o]) => ['talkbox:' + k, o]));
  for (const [, types] of groupList) for (const k of Object.keys(types)) m.set('talkbox:' + k, types[k]);
  return m;
};
const KINDS = {cond: {groups: COND, types: index(COND, COND_SAY)}, act: {groups: ACT, types: index(ACT, ACT_SAY)}};

function sayType(kind, o) {
  const name = bare(o.type === undefined ? '' : o.type);
  const known = KINDS[kind].types.get('talkbox:' + name);
  if (known && known.say) return known.say(o);
  const rest = Object.keys(o).filter(k => k !== 'type').map(k => k + ' ' + show(o[k])).join(', ');
  return (name ? name.replace(/_/g, ' ') : 'JSON') + (rest ? ': ' + rest : '');
}

export function condText(c) {
  if (c === undefined || c === null) return 'always';
  if (Array.isArray(c)) return c.length ? c.map(condText).join(' and ') : 'always';
  if (typeof c === 'boolean') return c ? 'always' : 'never';
  if (typeof c === 'string') return /^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(c) ? bare(c).replace(/_/g, ' ') : c;
  if (typeof c !== 'object') return String(c);
  if (c.not !== undefined && c.type === undefined) {
    const n = c.not;
    return isObject(n) && bare(n.type) === 'flag' && n.equals === undefined ? show(n.flag) + ' is not set' : 'not ' + condText(n);
  }
  if (Array.isArray(c.all)) return c.all.map(condText).join(' and ');
  if (Array.isArray(c.any)) return c.any.map(condText).join(' or ');
  return sayType('cond', c);
}

export function actText(a) {
  if (typeof a === 'string') return bare(a).replace(/_/g, ' ');
  return isObject(a) ? sayType('act', a) : show(a);
}

export function groups(kind) {
  const known = new Set(S.catalog[kind === 'cond' ? 'conditions' : 'actions']);
  const used = new Set();
  const out = KINDS[kind].groups.map(([title, types]) => [title, Object.keys(types).map(k => 'talkbox:' + k).filter(t => {
    used.add(t);
    return !known.size || known.has(t);
  })]);
  const rest = [...known].filter(t => !used.has(t) && !['talkbox:all', 'talkbox:any', 'talkbox:not'].includes(t)).sort();
  if (rest.length) out.push(['Written as JSON', rest]);
  return out.filter(g => g[1].length);
}

export const typeLabel = t => (t.startsWith('talkbox:') ? t.slice(8) : t).replace(/_/g, ' ');

export function termType(kind, v) {
  if (typeof v === 'string') return kind === 'act' || /^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(v) ? v.includes(':') ? v : 'talkbox:' + v : 'expression text';
  if (isObject(v) && typeof v.type === 'string') return v.type.includes(':') ? v.type : 'talkbox:' + v.type;
  return null;
}

const FITS = {
  num: v => typeof v === 'number', bool: v => typeof v === 'boolean', any: v => typeof v !== 'object' || v === null, text: v => typeof v === 'string'
};

export function form(kind, v) {
  const t = termType(kind, v);
  if (t === 'expression text') return {type: t, fields: [['expression', 'text', 'Expression', 'For example player.coins >= 5 && !met()']], plain: true, extra: []};
  const known = t && KINDS[kind].types.get(t);
  if (!known || !known.fields) return null;
  if (typeof v === 'string') return {type: t, fields: known.fields, short: true, extra: []};
  for (const [name, how] of known.fields) {
    if (v[name] === undefined) continue;
    const fits = FITS[Array.isArray(how) ? 'text' : how] || FITS.text;
    if (!fits(v[name])) return null;
  }
  const names = known.fields.map(x => x[0]);
  return {type: t, fields: known.fields, extra: Object.keys(v).filter(k => k !== 'type' && !names.includes(k))};
}

export function blank(kind, type) {
  const known = KINDS[kind].types.get(type);
  if (!known || !known.fields) return J.inline({type});
  if (!known.fields.length || type === 'talkbox:first_meeting' || type === 'talkbox:has_met' || type === 'talkbox:gifted_today') return J.string(type);
  const v = {type};
  const [name, how] = known.fields[0].length && known.fields[0][1] === 'npc' && known.fields[1] ? known.fields[1] : known.fields[0];
  if (type === 'talkbox:expression') v.expression = 'true';
  else if (Array.isArray(how)) v[name] = how[0];
  else if (how === 'gesture') v[name] = S.catalog.gestures[0] || 'wave';
  else if (how === 'emote') v[name] = S.catalog.emotes[0] || 'heart';
  else if (how === 'quest') v[name] = list('quest').length ? list('quest')[0].id : '';
  else if (how === 'num') v[name] = name === 'chance' ? 0.5 : 1;
  else if (name === 'item') v[name] = 'minecraft:diamond';
  else v[name] = '';
  return J.inline(v);
}

export const flags = derived(() => {
  const set = new Map();
  const read = new Map();
  const put = (m, flag, file, path) => {
    if (!m.has(flag)) m.set(flag, []);
    m.get(flag).push({file, path});
  };
  const walk = (v, file, path) => {
    if (Array.isArray(v)) v.forEach((x, i) => walk(x, file, path.concat(i)));
    else if (isObject(v)) {
      if (typeof v.flag === 'string') {
        const t = bare(v.type);
        if (t === 'set_flag') put(set, v.flag, file, path);
        else if (t === 'flag') put(read, v.flag, file, path);
      }
      for (const k of Object.keys(v)) walk(v[k], file, path.concat(k));
    }
  };
  for (const x of S.files.values()) if (x.winner) walk(value(x), x, []);
  return {set, read};
});

export function flagHelp(flag) {
  if (!flag) return 'Names start with player., npc., global. or session.';
  const {set, read} = flags();
  const where = x => x.file.short + (x.path[0] === 'nodes' ? ' · ' + x.path[1] : '');
  const s = [...new Set((set.get(flag) || []).map(where))];
  const r = new Set((read.get(flag) || []).map(where)).size;
  return (s.length ? 'Set in ' + s.slice(0, 2).join(', ') + (s.length > 2 ? ' and ' + (s.length - 2) + ' more' : '') + '.' : 'Nothing in these packs sets it.') + (r ? ' Read in ' + r + (r === 1 ? ' place.' : ' places.') : '');
}
