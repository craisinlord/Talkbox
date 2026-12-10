import {api} from './api.js';
import {ask, doSave, menu} from './dialogs.js';
import * as J from './json.js';
import {kindOf, kinds} from './kinds.js';
import {openFile, render} from './panes.js';
import {S, add, canEdit, current, derived, dirty, discard, file, fullId, keyOf, list, offline, packOf, refresh, value, winner} from './store.js';
import {shopStarter, writeFile} from './start.js';
import {h, isObject, on, pretty, toast} from './util.js';

const STARTERS = {
  npc: name => ({format: 1, name: pretty(name)}),
  dialogue: () => ({format: 1, entries: [{goto: 'hello'}], nodes: {hello: {lines: [{id: 'hello', text: 'Hello.'}]}}}),
  template: () => ({format: 1, description: 'A dialogue other dialogues are built from.', params: {}, entries: [{goto: 'hello'}], nodes: {hello: {lines: [{id: 'hello', text: 'Hello.'}]}}}),
  quest: name => ({format: 1, title: pretty(name), stages: [{key: 'start', journal: 'What to do first.', objectives: []}]}),
  trade: name => shopStarter(pretty(name)),
  bark: () => ({format: 1, barks: [{id: 'hello', trigger: 'proximity', lines: ['Hello there.']}]}),
  trigger: () => ({format: 1, triggers: [{id: 'welcome', event: 'first_join', once: true, actions: [{type: 'talkbox:set_flag', flag: 'player.joined'}]}]}),
  relationship: () => ({format: 1, min: -100, max: 100, start: 0, tiers: [{id: 'stranger', name: 'Stranger', from: -100}, {id: 'friend', name: 'Friend', from: 30}]}),
  faction: name => ({format: 1, name: pretty(name)}),
  battle: () => ({format: 1, end_when: 'manual'}),
  sequence: () => ({format: 1, tracks: {main: [{type: 'fade', to: 1, seconds: 1}, {type: 'wait', seconds: 1}, {type: 'fade', to: 0, seconds: 1}]}}),
  'asset:speakers': () => ({format: 1}),
  'asset:themes': () => ({format: 1}),
  'asset:cameras': () => ({format: 1, presets: {}}),
  'asset:gestures': () => ({format: 1}),
  'asset:emotes': () => ({format: 1}),
  'asset:models': () => ({format: 1}),
  'asset:styles': () => ({format: 1}),
  'asset:lang': () => ({})
};

const ID = /^[a-z0-9_.-]+:[a-z0-9_./-]+$/;
const NAME = /^[a-z0-9_./-]+$/;
const filePath = (p, category, id) => {
  if (!category.startsWith('asset:')) return p.folder + '/data/' + id.replace(':', '/talkbox/' + category + '/') + '.json';
  const folder = category.slice(6);
  if (folder === 'lang') return p.folder + '/assets/' + id.replace(':', '/lang/') + '.json';
  return p.folder + '/assets/' + id.replace(':', '/talkbox/' + folder + '/') + '.json';
};

const KEYS = {
  npc: ['npc', 'giver', 'turn_in', 'affinity_npc'],
  dialogue: ['dialogue', 'proximity_dialogue'],
  quest: ['quest', 'requires'],
  sequence: ['sequence'],
  bark: ['barks'],
  relationship: ['profile'],
  faction: ['faction', 'factions'],
  template: ['template', 'extends'],
  battle: ['battle']
};
const PREFIX = {dialogue: '@dialogue:', trade: '@trade:', sequence: '@sequence:'};
const REF_CATEGORIES = {
  npc: new Set(['npc', 'giver', 'turn_in', 'affinity_npc', 'target_npc', 'bound_npc']),
  dialogue: new Set(['dialogue', 'proximity_dialogue']),
  quest: new Set(['quest', 'requires']),
  trade: new Set(['trade']),
  bark: new Set(['barks']),
  sequence: new Set(['sequence']),
  relationship: new Set(['profile']),
  faction: new Set(['faction', 'factions']),
  template: new Set(['template', 'extends']),
  battle: new Set(['battle']),
  'asset:speakers': new Set(['speaker']),
  'asset:themes': new Set(['theme']),
  'asset:cameras': new Set(['shot', 'camera']),
  'asset:gestures': new Set(['gesture']),
  'asset:emotes': new Set(['emote']),
  'asset:models': new Set(['model'])
};
const referenceIndex = derived(() => {
  const index = new Map();
  const all = [...S.files.values()].filter(f => f.winner);
  const targets = new Map(all.map(f => [f.category + '|' + f.id, f]));
  const add = (category, id, source, path) => {
    const target = targets.get(category + '|' + fullId(id, source.ns));
    if (!target || target === source) return;
    const key = category + '|' + target.id;
    if (!index.has(key)) index.set(key, []);
    const users = index.get(key);
    if (!users.some(use => use.file === source && JSON.stringify(use.path) === JSON.stringify(path))) users.push({file: source, path});
  };
  for (const source of S.files.values()) {
    if (!source.winner) continue;
    const walk = (v, key, path) => {
      if (typeof v === 'string') {
        for (const [category, keys] of Object.entries(REF_CATEGORIES)) if (keys.has(key)) add(category, v, source, path);
        for (const [category, prefix] of Object.entries(PREFIX)) if (v.startsWith(prefix)) add(category, v.slice(prefix.length).split('#')[0], source, path);
      } else if (Array.isArray(v)) v.forEach((x, i) => walk(x, key, [...path, i]));
      else if (isObject(v)) for (const k of Object.keys(v)) walk(v[k], k, [...path, k]);
    };
    walk(value(source), '', []);
  }
  return index;
});

export const usedByRefs = f => referenceIndex().get(f.category + '|' + f.id) || [];
export const usedBy = f => [...new Set(usedByRefs(f).map(use => use.file))];

export function usedByPanel(f, empty) {
  const seen = new Set();
  const users = usedByRefs(f).filter(use => {
    if (seen.has(use.file.key)) return false;
    seen.add(use.file.key);
    return true;
  });
  return h`<div class="says"><b>Used by</b>${users.length ? users.slice(0, 12).map(use => h`<button class="ti flat" data-a="openRef" data-k="${use.file.key}" data-p="${JSON.stringify(use.path)}"><span class="ell">${use.file.short}</span><small>${use.file.category}</small></button>`) : h`<div class="dim">${empty || 'Nothing in these packs points to this yet.'}</div>`}</div>`;
}

export const canStart = category => !!STARTERS[category];

const fits = (p, category) => !!p && p.create && (String(category).startsWith('asset:') ? p.kind !== 'global' && p.kind !== 'dev' : p.kind !== 'resources');

function packFor(f, category) {
  const own = f ? packOf(f.source) : null;
  if (fits(own, category)) return own;
  if (S.pack) {
    const chosen = packOf(S.pack);
    if (fits(chosen, category)) return chosen;
  }
  return S.packs.find(p => fits(p, category)) || null;
}

const noPack = category => String(category).startsWith('asset:') ? 'No resource pack folder can get this file. Make a folder in resourcepacks first (Options, Resource Packs, Open Pack Folder), then reopen the editor.' : 'No pack here can get new files. Make a folder pack first.';

function nsFor(p, f) {
  if (f && f.source === p.source) return f.ns;
  const seen = new Map();
  for (const x of S.files.values()) if (x.source === p.source) seen.set(x.ns, (seen.get(x.ns) || 0) + 1);
  const best = [...seen].sort((a, b) => b[1] - a[1])[0];
  return best ? best[0] : 'mypack';
}

function freeName(category, ns, base) {
  let name = base;
  for (let n = 2; winner(category, ns + ':' + name); n++) name = base + '_' + n;
  return name;
}

export function addFile(category, name, near, text) {
  const p = packFor(near, category);
  if (!p) return noPack(category);
  const ns = nsFor(p, near);
  const id = name.includes(':') ? name : ns + ':' + name;
  if (winner(category, id)) return 'There is already a ' + kindOf(category).title.toLowerCase().replace(/s$/, '') + ' ' + id + '.';
  return add(p.source, category, id, text || (category === 'asset:lang' ? '{\n}\n' : writeFile(STARTERS[category](id.slice(id.indexOf(':') + 1).split('/').pop()))), filePath(p, category, id));
}

export async function askNew(category, near, suggested) {
  const p = packFor(near, category);
  if (!p) {
    toast(noPack(category));
    return null;
  }
  const ns = nsFor(p, near);
  const what = kindOf(category).title.toLowerCase().replace(/s$/, '');
  const base = (suggested || (near ? near.short.split('/')[0] : what)).replace(/[^a-z0-9_./-]/g, '_') || what;
  const lang = category === 'asset:lang';
  const name = await ask(lang ? {title: 'New translation', ok: 'Make', input: {label: 'Language code', value: winner(category, ns + ':en_us') ? '' : 'en_us'}, body: h`<p>Makes <span class="mono">assets/${ns}/lang/</span><b>code</b><span class="mono">.json</span> in ${p.name || p.source}, like en_us or de_de. Save to keep it.</p>`, check: x => !/^[a-z]{2,3}_[a-z]{2,4}$/.test(x) ? 'Use a language code like en_us' : winner(category, ns + ':' + x) ? 'That language is already there' : ''} : {title: 'New ' + what, ok: 'Make', input: {label: 'Name', value: freeName(category, ns, category === 'trade' && !suggested ? base + '_shop' : base)}, body: h`<p>Makes <span class="mono">${ns}:</span><b>name</b> in ${p.name || p.source} with a small start to change. Save to keep it.</p>`, check: x => !NAME.test(x) ? 'Use a to z, 0 to 9, _ - . and /' : winner(category, ns + ':' + x) ? 'That name is taken' : ''});
  if (name === null) return null;
  const made = addFile(category, name, near);
  if (typeof made === 'string') {
    toast(made);
    return null;
  }
  return made;
}

export function refsTo(f, category, oldId) {
  const out = [];
  const oldShort = oldId.slice(oldId.indexOf(':') + 1);
  const ns = oldId.slice(0, oldId.indexOf(':'));
  const keys = KEYS[category] || [];
  const prefix = PREFIX[category];
  const same = s => s === oldId || f.ns === ns && s === oldShort;
  const walk = (v, path, key) => {
    if (typeof v === 'string') {
      if (keys.includes(key) && same(v)) out.push({path, kind: 'id', text: v});
      else if (prefix && v.startsWith(prefix)) {
        const rest = v.slice(prefix.length);
        const cut = rest.indexOf('#');
        const target = cut < 0 ? rest : rest.slice(0, cut);
        if (same(target)) out.push({path, kind: 'prefix', text: v, tail: cut < 0 ? '' : rest.slice(cut)});
      }
      return;
    }
    if (Array.isArray(v)) v.forEach((x, i) => walk(x, path.concat(i), key));
    else if (isObject(v)) for (const k of Object.keys(v)) walk(v[k], path.concat(k), k);
  };
  walk(value(f), [], null);
  return out;
}

function written(old, newId, f) {
  const ns = newId.slice(0, newId.indexOf(':'));
  return old.includes(':') || ns !== f.ns ? newId : newId.slice(newId.indexOf(':') + 1);
}

function rewrite(f, category, oldId, newId) {
  const hits = refsTo(f, category, oldId);
  if (!hits.length) return null;
  const edits = hits.map(x => {
    if (x.kind === 'id') return {op: 'text', path: x.path, text: written(x.text, newId, f)};
    const target = x.text.slice(PREFIX[category].length).split('#')[0];
    return {op: 'text', path: x.path, text: PREFIX[category] + written(target, newId, f) + x.tail};
  });
  return J.apply(f.text, edits).text;
}

async function send(changes, done, force) {
  try {
    const answer = await api.save(changes, !!force);
    if (answer.status !== 'saved') {
      toast(answer.message || 'The server did not take the change (' + answer.status + ').');
      await refresh();
      return false;
    }
    await refresh();
    toast(done);
    return true;
  } catch (e) {
    offline(e);
    return false;
  }
}

async function readyToChange(f, others) {
  const open = [f, ...others].filter(x => dirty(x));
  if (!open.length) return true;
  const yes = await ask({title: 'Save first?', ok: 'Save', body: h`<p>${open.length === 1 ? open[0].id + ' has' : open.length + ' files have'} changes that are not saved. Save them first.</p>`});
  if (yes === null) return false;
  return doSave(open);
}

const usersOf = (f, category, id) => [...S.files.values()].filter(x => x !== f && x.winner && x.source === f.source && canEdit(x) && refsTo(x, category, id).length);
const outsiders = (f, category, id) => [...S.files.values()].filter(x => x !== f && x.winner && (x.source !== f.source || !canEdit(x)) && refsTo(x, category, id).length);

export async function renameFile(f) {
  if (f.isNew) {
    toast('Save the file once before you rename it.');
    return;
  }
  if (!canEdit(f) || f.save.source !== f.source) {
    toast('Only files in your own folder packs can be renamed.');
    return;
  }
  const users = usersOf(f, f.category, f.id);
  const far = outsiders(f, f.category, f.id);
  const name = await ask({title: 'Rename ' + f.id, ok: 'Rename', input: {label: 'New name', value: f.short}, body: h`<p>Moves the file and changes ${users.length === 1 ? 'the one file' : users.length + ' files'} in this pack that use${users.length === 1 ? 's' : ''} it.</p>${far.length ? h`<p class="warn">Not changed, because they are in other packs or mods: ${far.slice(0, 6).map(x => h`<span class="mono">${x.id}</span> `)}</p>` : ''}`, check: x => !NAME.test(x) ? 'Use a to z, 0 to 9, _ - . and /' : x === f.short ? 'That is the same name' : winner(f.category, f.ns + ':' + x) ? 'That name is taken' : ''});
  if (name === null) return;
  if (!await readyToChange(f, users)) return;
  const newId = f.ns + ':' + name;
  const changes = [
    {source: f.source, category: f.category, id: newId, base: 'absent', text: f.text},
    {source: f.source, category: f.category, id: f.id, base: f.base, text: null}
  ];
  for (const u of users) {
    const text = rewrite(u, f.category, f.id, newId);
    if (text !== null) changes.push({source: u.source, category: u.category, id: u.id, base: u.base, text});
  }
  if (await send(changes, 'Renamed to ' + newId + (users.length ? ' and changed ' + users.length + (users.length === 1 ? ' file.' : ' files.') : '.'))) {
    const now = file(keyOf(f.source, f.category, newId));
    if (now) openFile(now.key);
  }
}

export async function deleteFile(f) {
  if (f.isNew) {
    const yes = await ask({title: 'Throw away ' + f.id + '?', ok: 'Throw away', body: h`<p>It was never saved.</p>`});
    if (yes !== null) discard(f);
    return;
  }
  if (!canEdit(f) || f.save.source !== f.source) {
    toast('Only files in your own folder packs can be deleted.');
    return;
  }
  const users = [...S.files.values()].filter(x => x !== f && x.winner && refsTo(x, f.category, f.id).length);
  const yes = await ask({title: 'Delete ' + f.id + '?', ok: 'Delete', body: h`<p>Removes <span class="mono">${f.path || f.id}</span> from the pack folder. Undo cannot bring it back.</p>${users.length ? h`<p class="warn">Still used by ${users.slice(0, 6).map(x => h`<span class="mono">${x.id}</span> `)}${users.length > 6 ? 'and ' + (users.length - 6) + ' more' : ''}</p>` : ''}`});
  if (yes === null) return;
  const key = f.key;
  if (await send([{source: f.source, category: f.category, id: f.id, base: f.base, text: null}], 'Deleted ' + f.id + '.', true)) {
    if (S.key === key) {
      S.key = null;
      S.view = 'home';
      render();
    }
  }
}

async function duplicateText(f) {
  const p = packFor(f, f.category);
  if (!p) return toast(noPack(f.category));
  const ns = nsFor(p, f);
  const name = await ask({title: 'Duplicate ' + f.id, ok: 'Duplicate', input: {label: 'Name', value: freeName(f.category, ns, f.short + '_copy')}, check: x => !NAME.test(x) ? 'Use a to z, 0 to 9, _ - . and /' : winner(f.category, ns + ':' + x) ? 'That name is taken' : ''});
  if (name === null) return;
  const made = addFile(f.category, name, f, f.text);
  if (typeof made === 'string') return toast(made);
  openFile(made.key);
  toast('Made ' + made.id + '. Save to keep it.');
}

export async function newOfKind(category, near) {
  const made = await askNew(category, near);
  if (made) {
    openFile(made.key);
    toast('Made ' + made.id + '. Save to keep it.');
  }
  return made;
}

export const fileMenuItems = f => [['Duplicate', 'copy', () => duplicateText(f)], ['Rename', 'input', () => renameFile(f)], ['Delete', 'trash', () => deleteFile(f)]];

on({
  fileMenu: b => {
    const f = current();
    if (f) menu(b, fileMenuItems(f));
  },
  newFile: b => menu(b, kinds().filter(k => STARTERS[k.category] && ((packOf(S.pack) || {}).kind !== 'resources' || k.category.startsWith('asset:'))).map(k => [k.title.replace(/s$/, ''), 'plus', () => newOfKind(k.category, current())])),
  newOf: b => newOfKind(b.dataset.c, current())
});

export const idFull = (v, f) => typeof v === 'string' && v ? fullId(v, f.ns) : '';
export const filesOf = category => list(category).map(x => x.id).filter(x => ID.test(x));
