import {api} from './api.js';
import {doSave} from './dialogs.js';
import * as J from './json.js';
import {S, add, dirtyFiles, emit, keyOf, list, offline, packOf, refresh, value, winner} from './store.js';
import {$, h, icon, isObject, keepFocus, on, plural, pretty, put, toast} from './util.js';

const form = {template: 'menu', pack: '', ns: '', name: '', what: 'both', speaker: '', params: new Map(), newPack: '', touched: false};

const STARTERS = [
  ['menu', 'Greeting and menu', 'A first meeting, a greeting that changes, a menu and goodbye', ['hello', 'greeting', 'menu', 'about']],
  ['favor', 'A favor with a reward', 'Asks for items, takes them, gives something back once', ['hello', 'greeting', 'menu', 'ask', 'wheat', 'reward', 'thanks']],
  ['shop', 'A shopkeeper', 'A greeting and a menu that opens a shop to fill in', ['hello', 'greeting', 'menu', 'wares', 'about']],
  ['lines', 'A few lines', 'One node, said every time', ['hello']]
];

const slug = s => s.normalize('NFKD').toLowerCase().replace(/[^a-z0-9_./-]+/g, '_').replace(/^[_./-]+|[_./-]+$/g, '');

export const shopStarter = title => ({format: 1, title, offers: [
  {key: 'bread', costs: [{item: 'minecraft:emerald', count: 1}], results: ['minecraft:bread']},
  {key: 'sell_wheat', kind: 'sell', costs: [{item: 'minecraft:wheat', count: 20}], results: ['minecraft:emerald']}
]});

function starter(kind, flag, shop) {
  const text = (id, t) => ({id, text: t});
  if (kind === 'lines') return {entries: [{id: 'start', goto: 'hello'}], nodes: {hello: {lines: [text('hello', 'Oh! A new face.'), text('welcome', 'Welcome.')], then: '@end'}}};
  const entries = [{id: 'first', when: 'talkbox:first_meeting', priority: 10, goto: 'hello'}, {id: 'greeting', goto: 'greeting'}];
  const hello = {lines: [text('hello', 'Oh! A new face.'), text('welcome', 'Welcome.')], then: 'menu'};
  const greeting = {mode: 'cycle', lines: [text('back', 'Back again?'), text('good', 'Good to see you, [player/].')], then: 'menu'};
  if (kind === 'menu' || kind === 'shop') {
    const wares = kind === 'shop' ? [{id: 'wares', text: 'Show me your wares.', goto: '@trade:' + shop}] : [];
    return {entries, nodes: {hello, greeting, menu: {type: 'choice', prompt: 'What can I do for you?', choices: [...wares, {id: 'about', text: 'Who are you?', goto: 'about'}, {id: 'bye', text: 'Bye.', goto: '@end'}]}, about: {lines: [text('about', 'Nobody special.')], then: 'menu'}}};
  }
  return {entries, nodes: {hello, greeting,
    menu: {type: 'choice', choices: [{id: 'help', text: 'Need any help?', if: {not: {type: 'talkbox:flag', flag}}, goto: 'ask'}, {id: 'business', text: 'How is business?', if: {type: 'talkbox:flag', flag}, goto: 'thanks'}, {id: 'bye', text: 'Bye.', goto: '@end'}]},
    ask: {lines: [text('ask', 'I am out of wheat. Could you bring me three?')], then: 'wheat'},
    wheat: {type: 'hand_in', prompt: 'Three wheat, please.', item: 'minecraft:wheat', count: 3, on_success: 'reward', on_cancel: 'menu'},
    reward: {lines: [text('reward', 'Wonderful! Here, fresh from the oven.')], actions: [{type: 'talkbox:give_item', item: 'minecraft:bread', count: 2}, {type: 'talkbox:set_flag', flag}], then: 'menu'},
    thanks: {lines: [text('thanks', 'Busy, thanks to you.')], then: 'menu'}}};
}

const STYLE = {indent: '  ', newline: '\n', minified: false};

export function writeFile(o) {
  const body = (v, indent, deep) => {
    if (deep <= 0 || v === null || typeof v !== 'object' || !Object.keys(v).length) return J.write(v, STYLE, indent, indent.length + 12);
    const inner = indent + '  ';
    if (Array.isArray(v)) return '[\n' + v.map(x => inner + J.write(x, STYLE, inner, inner.length)).join(',\n') + '\n' + indent + ']';
    return '{\n' + Object.keys(v).map(k => inner + J.string(k) + ': ' + body(v[k], inner, deep - 1)).join(',\n') + '\n' + indent + '}';
  };
  return body(o, '', 3) + '\n';
}

function packNamespace(p) {
  const seen = new Map();
  for (const f of S.files.values()) if (f.source === p.source) seen.set(f.ns, (seen.get(f.ns) || 0) + 1);
  const best = [...seen].sort((a, b) => b[1] - a[1])[0];
  return best ? best[0] : slug(p.name).replace(/\//g, '_');
}

function result() {
  const p = packOf(form.pack);
  const id = slug(form.name).replace(/\//g, '_') || 'npc';
  const ns = form.ns || (p ? packNamespace(p) : 'mypack');
  const tpl = form.template.startsWith('t:') ? winner('template', form.template.slice(2)) : null;
  const files = [];
  if (tpl) {
    const params = {};
    const decl = isObject(value(tpl)) && isObject(value(tpl).params) ? value(tpl).params : {};
    for (const k of Object.keys(decl)) {
      const raw = form.params.get(k);
      if (raw === undefined || raw === '') continue;
      const type = isObject(decl[k]) ? decl[k].type : decl[k];
      params[k] = type === 'number' && J.isJsonNumber(raw) ? new J.Raw(raw) : type === 'boolean' ? raw === 'true' : raw;
    }
    const npc = {format: 1, name: form.name || 'NPC', ...form.speaker ? {speaker: form.speaker} : {}, dialogue: {template: tpl.id, params}};
    if (form.what === 'dialogue') files.push(['dialogue', ns + ':' + id + '/main', {format: 1, extends: tpl.id, params}]);
    else files.push(['npc', ns + ':' + id, npc]);
  } else {
    const shop = form.template === 'shop';
    const d = starter(form.template, 'player.' + id + '_helped', ns + ':' + id);
    if (shop) files.push(['trade', ns + ':' + id, shopStarter(form.what === 'trade' ? form.name || 'Shop' : (form.name || 'NPC') + "'s shop")]);
    if (form.what !== 'npc' && form.what !== 'trade') files.push(['dialogue', ns + ':' + id + '/main', {format: 1, ...form.speaker ? {speaker: form.speaker} : {}, ...d}]);
    if (form.what === 'both' || form.what === 'npc') files.push(['npc', ns + ':' + id, {format: 1, name: form.name || 'NPC', ...form.speaker ? {speaker: form.speaker} : {}, ...form.what === 'both' ? {dialogue: ns + ':' + id + '/main'} : {}}]);
  }
  let problem = '';
  if (!p) problem = 'Make or choose a pack first.';
  else if (!form.name.trim()) problem = 'Give it a name.';
  else if (!/^[a-z0-9_.-]+$/.test(ns)) problem = 'The namespace may use a to z, 0 to 9, _ - and .';
  else if (!/^[a-z0-9_./-]+$/.test(id)) problem = 'The file name may use a to z, 0 to 9, _ - . and /';
  else {
    const taken = files.find(([c, i]) => S.files.has(keyOf(form.pack, c, i)));
    const shadow = files.find(([c, i]) => winner(c, i));
    if (taken) problem = 'This pack already has ' + taken[1] + '.';
    else if (shadow) problem = 'Another pack already has ' + shadow[1] + '. Choose another name or namespace.';
  }
  return {files, problem, pack: p, ns};
}

export function addShop(f, name) {
  const p = packOf(f.source);
  if (!p || !p.create) return 'This pack cannot get new files. Make the shop in a pack of your own.';
  const id = f.ns + ':' + name;
  if (winner('trade', id)) return 'There is already a shop ' + id + '.';
  return add(p.source, 'trade', id, writeFile(shopStarter(pretty(name))), pathOf(p, 'trade', id));
}

export const pathOf = (p, c, id) => p.folder + '/data/' + id.replace(':', '/talkbox/' + c + '/') + '.json';

export function renderHome() {
  const creatable = S.packs.filter(p => p.create && p.kind !== 'resources');
  if (!creatable.some(p => p.source === form.pack)) form.pack = creatable.length ? creatable[0].source : '';
  const el = $('#startv');
  const y = el.scrollTop;
  const templates = list('template');
  if (form.template.startsWith('t:') && !winner('template', form.template.slice(2))) form.template = 'menu';
  const r = result();
  const tpl = form.template.startsWith('t:') ? winner('template', form.template.slice(2)) : null;
  const shop = form.template === 'shop';
  const decl = tpl && isObject(value(tpl)) && isObject(value(tpl).params) ? value(tpl).params : {};
  const counts = p => {
    let n = 0;
    let d = 0;
    let other = 0;
    for (const f of S.files.values()) {
      if (f.source !== p.source) continue;
      if (f.category === 'npc') n++;
      else if (f.category === 'dialogue') d++;
      else other++;
    }
    return [n && plural(n, 'NPC'), d && plural(d, 'dialogue'), other && plural(other, 'other file')].filter(Boolean).join(', ') || 'empty';
  };
  const button = ([id, title, sub]) => h`<button data-a="starter" data-k="${id}" aria-pressed="${form.template === id ? 'true' : 'false'}"><b class="${id.startsWith('t:') ? 'mono' : ''}">${title}</b><small>${sub}</small></button>`;
  put(el, h`<div class="st"><section><h1>${S.title || 'Packs'}</h1><p>The editor changes the JSON files of a pack in place. It runs on this computer only.</p>
${S.packs.length ? S.packs.map(p => h`<button class="rec" data-a="openPack" data-k="${p.source}"><b class="ell">${p.name}</b><span class="q">${p.writable ? '' : 'read-only'}${p.kind === 'dev' ? 'dev' : p.kind === 'datapack' ? 'datapack' : p.kind === 'resources' ? 'resource pack' : ''}</span><small class="ell">${p.folder}</small><span class="q">${counts(p)}</span>${p.note ? h`<small class="full mut">${p.note}</small>` : ''}</button>`) : h`<p>There is no pack yet. Make one below.</p>`}
<form class="row newpack" data-a="packForm"><input class="in" id="npack" aria-label="Name of a new pack" placeholder="Name of a new pack" value="${form.newPack}" autocomplete="off" spellcheck="false" maxlength="40"><button class="btn" type="submit">${icon('plus')}New pack</button></form>
<p class="dim">${S.mode === 'game' ? 'Opened from the game.' : 'Started without the game.'}${S.history ? h` Old versions are kept in <span class="mono">${S.history}</span>.` : ''}</p></section>
<section class="newp"><h2>New dialogue, NPC or shop</h2><div class="tpl" role="group" aria-label="Start from">${STARTERS.map(button)}${templates.slice(0, 12).map(t => button(['t:' + t.id, t.id, isObject(value(t)) && typeof value(t).description === 'string' ? value(t).description : 'Template']))}</div>
<div class="g2"><label class="fl">Name<input class="in" id="nname" data-a="homeField" data-k="name" value="${form.name}" placeholder="Mira" autocomplete="off"></label><label class="fl">Makes<select class="sel" data-a="homeSelect" data-k="what"><option value="both" ${form.what === 'both' ? h`selected` : ''}>${tpl ? 'An NPC with this template' : shop ? 'An NPC, its dialogue and a shop' : 'An NPC and its dialogue'}</option><option value="dialogue" ${form.what === 'dialogue' ? h`selected` : ''}>${shop ? 'A dialogue and a shop' : 'Only a dialogue'}</option>${tpl || shop ? '' : h`<option value="npc" ${form.what === 'npc' ? h`selected` : ''}>Only an NPC</option>`}${shop ? h`<option value="trade" ${form.what === 'trade' ? h`selected` : ''}>Only a shop</option>` : ''}</select></label>
<label class="fl">Pack<select class="sel" data-a="homeSelect" data-k="pack">${creatable.map(p => h`<option value="${p.source}" ${p.source === form.pack ? h`selected` : ''}>${p.name}</option>`)}</select></label><label class="fl">Namespace<input class="in" data-a="homeField" data-k="ns" value="${form.ns}" placeholder="${r.ns}" autocomplete="off" spellcheck="false"></label>
<label class="fl">Speaker<select class="sel" data-a="homeSelect" data-k="speaker"><option value="">none yet</option>${S.speakers.map(s => h`<option value="${s.id}" ${s.id === form.speaker ? h`selected` : ''}>${s.id}</option>`)}</select></label></div>
${tpl ? h`<div class="g2">${Object.keys(decl).map(k => {
    const d = isObject(decl[k]) ? decl[k] : {type: decl[k]};
    return h`<label class="fl">${k}<input class="in" data-a="homeParam" data-k="${k}" value="${form.params.get(k) || ''}" placeholder="${d.default === undefined ? 'needed' : typeof d.default === 'object' ? 'default' : String(d.default)}" title="${typeof d.description === 'string' ? d.description : ''}" autocomplete="off"></label>`;
  })}</div>` : form.what === 'trade' ? h`<div class="fl">Starts with two offers to change<div class="row wrap chips"><span class="chip">bread</span><span class="chip">sell_wheat</span></div></div>` : h`<div class="fl">Starts with the nodes<div class="row wrap chips">${(STARTERS.find(x => x[0] === form.template) || STARTERS[0])[3].map(x => h`<span class="chip">${x}</span>`)}</div></div>`}
${r.pack ? h`<div class="fl">Writes<div class="where">${r.files.map(([c, id]) => h`<div>${pathOf(r.pack, c, id)}</div>`)}</div></div>` : ''}
<div class="row"><span class="grow ${form.touched && r.problem ? 'ce' : 'dim'}" id="homeproblem" role="status">${form.touched && r.problem ? r.problem : tpl ? 'Follows the template when it changes.' : 'Plain files you can change freely.'}</span><button class="btn pri" data-a="create" ${S.packs.some(p => p.create) ? '' : h`disabled`}>Create and open</button></div></section></div>`);
  el.scrollTop = y;
}

const again = () => keepFocus($('#startv'), renderHome);

on({
  starter: b => {
    form.template = b.dataset.k;
    if (form.template.startsWith('t:') && form.what === 'npc' || form.template === 'shop' && form.what === 'npc' || form.template !== 'shop' && form.what === 'trade') form.what = 'both';
    again();
  },
  homeField: el => {
    form[el.dataset.k] = el.value;
    again();
  },
  homeSelect: el => {
    form[el.dataset.k] = el.value;
    if (el.dataset.k === 'pack') form.ns = '';
    again();
  },
  homeParam: el => { form.params.set(el.dataset.k, el.value); },
  newPack: async () => {
    const name = $('#npack').value.trim();
    if (!/^[a-z0-9_-]{1,40}$/.test(name)) {
      toast('A pack name uses a to z, 0 to 9, _ and -, at most 40 characters.');
      $('#npack').focus();
      return;
    }
    try {
      const answer = await api.pack(name);
      form.newPack = '';
      if (answer.pack) form.pack = String(answer.pack.source);
      await refresh();
      if (!S.packs.some(p => p.source === form.pack) && answer.pack) S.packs.push({source: String(answer.pack.source), name: String(answer.pack.name), folder: String(answer.pack.folder || ''), kind: String(answer.pack.kind || ''), writable: true, create: true, note: ''});
      again();
      toast('Made the pack ' + name + '.');
    } catch (e) {
      offline(e);
    }
  },
  create: async () => {
    form.touched = true;
    const r = result();
    if (r.problem) {
      again();
      return;
    }
    const before = new Set(dirtyFiles());
    const made = r.files.map(([c, id, v]) => add(form.pack, c, id, writeFile(v), pathOf(r.pack, c, id)));
    const open = made.find(f => f.category === 'dialogue') || made[0];
    S.pack = '';
    form.name = '';
    form.touched = false;
    form.params.clear();
    emit('openFile', open.key);
    await doSave(made.filter(f => !before.has(f)));
  }
});

export const homeInput = el => { form.newPack = el.value; };
