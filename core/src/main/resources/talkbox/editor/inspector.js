import * as F from './fields.js';
import * as J from './json.js';
import {assignKeys, readableId, validKey} from './keys.js';
import {plain} from './markup.js';
import * as M from './model.js';
import {nodeForm, paramSlot, rowHandle, slotOf} from './nodeforms.js';
import {S, broken, canEdit, current, edit, emit, isDialogue, list, value} from './store.js';
import {$, emitSelect, h, icon, isObject, on, plural, put, toast} from './util.js';
import {ask, closePops, menu} from './dialogs.js';
import {openPicker, openTarget} from './picker.js';
import {renderPreview} from './preview.js';
import {addShop} from './start.js';

function same(old, shown) {
  if (!old.includes('\r')) return shown;
  const p = J.normalizedPatch(old, shown);
  return p ? J.applyPatch(old, p) : old;
}

export function writeText(id, kind, i, shown, viaParam) {
  const v = M.view(current());
  const ctx = F.context(id);
  const n = M.norm(v.nodes.get(id).raw);
  const tag = ['text', id, kind, i].join('\n');
  const slot = slotOf(ctx, n, kind, i);
  if (ctx.locked && !viaParam) return F.commit(ctx, []);
  if (viaParam && slot) {
    const p = paramSlot(v, slot.text);
    if (!p) return false;
    const next = same(p.slot.text, shown);
    return edit(p.file, p.slot.shape === 'absent' ? M.setField(p.file, p.path, next) : M.textEdits(p.slot, next), {tag, typing: true, node: id});
  }
  const o = {tag, typing: true, node: id};
  if (!slot) {
    if (kind === 'prompt' && n.raw.prompt === undefined) return F.setAt(ctx, [...ctx.base, 'prompt'], shown, o);
    if (kind === 'hint' && n.choices[i].locked_hint === undefined) return F.setAt(ctx, [...ctx.base, 'choices', i, 'locked_hint'], shown, o);
    return false;
  }
  const next = same(slot.text, shown);
  if (kind === 'line' || kind === 'choice') {
    const items = kind === 'line' ? n.lines : n.choices;
    const listPath = [...ctx.base, ...(kind === 'line' ? n.listPath : ['choices'])];
    return F.commit(ctx, M.entryTextEdits(items, i, listPath, kind === 'line' && n.lone, ctx.base, n.short, next), o);
  }
  return F.commit(ctx, M.textEdits(slot, next), o);
}

export function renderInspector() {
  const f = current();
  const head = $('#ihead');
  const body = $('#ibody');
  if (!isDialogue(f)) return;
  if (broken(f)) {
    put(head, h`<b>${f.short}</b>`);
    put(body, h`<div class="warnb e">${icon('err')}<span>${broken(f).message}</span></div><p class="mut">The other views come back when the JSON is valid again.</p>`);
    put($('#prev'), h``);
    return;
  }
  const v = M.view(f);
  if (S.node === '@start') return renderStart(f, v, head, body);
  if (!v.nodes.has(S.node)) {
    put(head, h``);
    put(body, h`<p class="mut">Select a node.</p>`);
    put($('#prev'), h``);
    return;
  }
  const ctx = F.context();
  const n = M.norm(v.nodes.get(S.node).raw);
  const t = M.typeInfo(n);
  const keep = body.scrollTop;
  const raw = isObject(n.raw) ? n.raw : {};
  put(head, h`<span class="${t.cls} flex">${icon(t.icon)}</span><b class="ell">${S.node}</b><span class="dim nowrap">${t.label}</span><span class="grow"></span>${n.type === 'lines' && n.ok && !n.short ? h`<label class="row dim">Plays<select class="sel mode" data-a="set" data-def="all" data-p="${F.P([...ctx.base, 'mode'])}" aria-label="Plays">${M.MODES.filter(m => m !== 'once_then_last' || raw.mode === m).map(m => h`<option ${m === (raw.mode ?? 'all') ? h`selected` : ''}>${m}</option>`)}${raw.mode !== undefined && !M.MODES.includes(raw.mode) ? h`<option selected>${String(raw.mode)}</option>` : ''}</select></label>` : ''}<button class="btn sm ic ghost" data-a="nodeMenu" aria-label="More about this node" title="Rename, duplicate, delete">${icon('dots')}</button>`);
  const parts = [templateBanner(f, v, ctx)];
  if (!canEdit(ctx.write)) parts.push(h`<div class="warnb">${icon('lock')}<span>${ctx.write.note || 'This file cannot be changed.'}</span></div>`);
  if (ctx.read === f) parts.push(F.problemLines(ctx, ctx.base, true));
  if (!n.ok) {
    parts.push(h`<p class="mut">${n.type !== null && !M.TYPES.has(n.type) ? 'A node of another mod. Its fields are edited as JSON.' : 'This node does not have the usual shape. Edit it as JSON.'}</p>`, F.jsonButton(ctx.base, 'Edit the node as JSON', n.raw));
    M.linksOf(n).forEach(l => parts.push(h`<div class="sec"><h3>${l.label}</h3>${F.targetButton([...ctx.base, ...l.path], l.t)}</div>`));
  } else parts.push(...nodeForm(ctx, v, n, raw));
  if (n.ok && n.extra && n.extra.length) parts.push(F.extras(ctx, ctx.base, raw, n.extra));
  put(body, h`${parts}`);
  body.scrollTop = keep;
  renderPreview(true);
}

function templateBanner(f, v, ctx) {
  if (f.category === 'template') {
    const inst = M.instances(f);
    const p = v.instance;
    return h`<div class="banner">${inst.length ? h`<div class="row"><span class="grow">Used by ${inst.slice(0, 3).map(x => x.label).join(', ')}${inst.length > 3 ? ' and ' + (inst.length - 3) + ' more' : ''}</span></div><label class="row"><span class="mut nowrap">Show values of</span><select class="sel" data-a="instance" aria-label="Show values of">${inst.map(x => h`<option value="${x.key}" ${p && p.key === x.key ? h`selected` : ''}>${x.label}</option>`)}</select></label>` : h`<span>No dialogue uses this template yet.</span>`}${inst.length ? where([['template', 'In the template (' + plural(inst.length, 'dialogue') + ')'], ['param', 'Parameters of ' + p.label]]) : ''}</div>`;
  }
  if (ctx.read === f && !ctx.inherited) return '';
  const owner = S.node === '@start' ? v.entriesFile : v.nodes.get(S.node).file;
  if (owner === f) return '';
  const n = M.instances(owner).length;
  return h`<div class="banner"><div class="row"><span class="grow">From the template <span class="mono">${owner.id}</span></span><button class="btn sm" data-a="open" data-k="${owner.key}">Open template</button></div>${where([['template', 'In the template (' + plural(n, 'dialogue') + ')'], ['here', 'Only here'], ['param', 'Parameters of this dialogue']])}</div>`;
}

const where = options => h`<label class="row"><span class="mut nowrap">Change</span><select class="sel" data-a="where" aria-label="Where to save">${options.map(([k, l]) => h`<option value="${k}" ${k === S.where ? h`selected` : ''}>${l}</option>`)}</select></label>`;

const DIALOGUE_FORM = ['$schema', 'format', 'nodes', 'entries', 'speaker', 'theme', 'camera', 'resumable', 'end_on_damage', 'extends', 'params', 'description'];

function renderStart(f, v, head, body) {
  const ctx = F.context('@start');
  const raw = value(f);
  const keep = body.scrollTop;
  put(head, h`<span class="mut flex">${icon('play')}</span><b>Start</b><span class="dim">Entries and settings</span>`);
  const entries = v.entries;
  const list = Array.isArray(M.at(value(ctx.read), ['entries'])) ? entries : [];
  const odd = raw.entries !== undefined && !Array.isArray(raw.entries);
  const others = Object.keys(raw).filter(k => !DIALOGUE_FORM.includes(k));
  put(body, h`${templateBanner(f, v, ctx)}${F.problemLines(ctx, ['entries'])}<div class="sec"><h3>Where a conversation starts<button class="btn sm ghost" data-a="addEntry">${icon('plus')}Entry</button></h3>${odd ? F.jsonButton(['entries'], 'entries', raw.entries) : ''}<div class="sec" id="llist" data-list="entries">${list.map((e, i) => {
    const base = ['entries', i];
    if (!isObject(e)) return h`<div class="lrow" data-i="${i}">${rowHandle(i, 'entry')}<div class="lopen">${F.jsonButton(base, 'This entry as JSON', e)}</div></div>`;
    return h`<div class="lrow" data-i="${i}">${rowHandle(i, 'entry')}<div class="lopen"><div class="lmeta"><b>${e.when === undefined || e.when === null ? 'Fallback' : 'Entry ' + (i + 1)}</b><span class="mono idtag">${typeof e.id === 'string' ? e.id : ''}</span><span class="r"><button class="tool" data-a="delEntry" data-i="${i}" aria-label="Delete entry ${i + 1}" title="Delete">${icon('trash')}</button></span></div><div class="fl">When${F.condButton([...base, 'when'], e.when)}</div><div class="fl">Goes to${F.targetButton([...base, 'goto'], e.goto)}</div><div class="f2">${F.inputField('Priority', [...base, 'priority'], e.priority, {kind: 'num', placeholder: '0', ctx})}${F.inputField('Weight', [...base, 'weight'], e.weight, {kind: 'num', placeholder: '1', ctx})}</div>${M.unknown(e, M.ENTRY_FIELDS).map(k => F.jsonButton([...base, k], k, e[k]))}</div></div>`;
  })}</div></div><div class="sec"><h3>Dialogue</h3><div class="f2">${F.speakerField(['speaker'], raw.speaker, v.speaker && v.speakerFile !== f ? 'From the template' : 'Nobody', f.ns)}${F.inputField('Theme', ['theme'], raw.theme, {placeholder: 'of the speaker'})}</div><div class="f2">${F.inputField('Camera', ['camera'], raw.camera, {placeholder: 'talkbox:default'})}<div class="fl bottom">${F.checkField('Can be resumed', ['resumable'], raw.resumable, false)}</div></div>${f.category === 'template' ? F.inputField('Description', ['description'], raw.description, {live: true}) : ''}</div>${raw.extends !== undefined ? h`<div class="sec"><h3>Template</h3>${F.inputField('Extends', ['extends'], raw.extends)}${isObject(raw.params) ? Object.keys(raw.params).map(k => paramField(f, k, raw.params[k])) : ''}</div>` : raw.params !== undefined && f.category === 'template' ? h`<div class="sec"><h3>Parameters</h3>${isObject(raw.params) ? Object.keys(raw.params).map(k => F.jsonButton(['params', k], k, raw.params[k])) : F.jsonButton(['params'], 'params', raw.params)}</div>` : ''}${raw.end_on_damage !== undefined ? F.jsonButton(['end_on_damage'], 'end_on_damage', raw.end_on_damage) : ''}${others.length ? h`<div class="sec"><h3>Other fields</h3>${others.map(k => F.jsonButton([k], k, raw[k]))}</div>` : ''}`);
  body.scrollTop = keep;
  put($('#prev'), h``);
}

function paramField(f, k, v) {
  return typeof v === 'string' ? F.inputField(k, ['params', k], v, {live: true, text: true}) : typeof v === 'number' ? F.inputField(k, ['params', k], v, {kind: 'num'}) : typeof v === 'boolean' ? F.checkField(k, ['params', k], v, false) : F.jsonButton(['params', k], k, v);
}

function listInfo() {
  const el = $('#llist');
  const name = el && el.dataset.list;
  if (!name) return null;
  const ctx = F.context();
  if (name === 'entries') return {name, ctx, path: ['entries'], items: M.view(current()).entries};
  const n = M.norm(M.view(current()).nodes.get(S.node).raw);
  return {name, ctx, n, path: [...ctx.base, ...(name === 'lines' ? n.listPath : [name])], items: name === 'lines' ? n.lines : n[name]};
}

export function moveRow(from, to) {
  const l = listInfo();
  if (!l || l.n && l.n.lone || to < 0 || to >= l.items.length || from === to) return;
  const named = l.name === 'lines' || l.name === 'choices' ? M.nameAll(l.items, l.path) : [];
  if (l.name === 'lines') S.line = to;
  if (l.name === 'choices') S.choice = to;
  F.commit(l.ctx, [...named, {op: 'move', path: l.path, from, to}]);
  const hand = $('#ibody .hand[data-i="' + Number(to) + '"]');
  if (hand) hand.focus();
}

function removeRow(i, what) {
  const l = listInfo();
  if (!l) return;
  if (l.items.length < 2 && l.name !== 'entries') {
    toast('A node needs at least one ' + what + '. Delete the node instead.');
    return;
  }
  const keepNames = l.name === 'lines' || l.name === 'choices' ? M.nameAll(l.items, l.path).filter(e => e.path[l.path.length] !== i) : [];
  if (l.name === 'lines' && S.line >= i && S.line > 0) S.line--;
  if (l.name === 'choices' && S.choice >= i && S.choice > 0) S.choice--;
  F.commit(l.ctx, [...keepNames, {op: 'remove', path: [...l.path, i]}]);
}

function takenIds(items) {
  return new Set(assignKeys(items));
}

function addRow(l, v, index) {
  if (l.n && l.n.lone) {
    const value1 = [new J.Raw(M.rawAt(l.ctx.read, l.path)), v];
    return F.commit(l.ctx, [{op: 'set', path: l.path, value: value1}]);
  }
  const named = index < l.items.length ? M.nameAll(l.items, l.path) : [];
  return F.commit(l.ctx, [...named, {op: 'insert', path: l.path, index, value: v}]);
}

function duplicate(i, fallback) {
  const l = listInfo();
  const item = l.items[i];
  const text = M.lineText(item);
  const id = readableId(plain(text), takenIds(l.items), fallback);
  if (typeof item === 'string') {
    addRow(l, {id, text: item}, i + 1);
  } else {
    const raw = M.rawAt(l.ctx.read, l.n && l.n.lone ? l.path : [...l.path, i]);
    let copy;
    try {
      const has = item.id !== undefined;
      copy = J.apply(raw, has ? [{op: 'set', path: ['id'], value: id}] : [{op: 'insert', path: [], index: 0, key: 'id', value: id}]).text;
    } catch (e) {
      toast(e.message);
      return;
    }
    addRow(l, new J.Raw(copy), i + 1);
  }
  if (l.name === 'lines') S.line = i + 1;
  else S.choice = i + 1;
  emitSelect(S.node);
}

export function focusText() {
  const t = $('#ibody .lrow.open textarea');
  if (!t) return;
  t.focus({preventScroll: true});
  t.setSelectionRange(t.value.length, t.value.length);
  t.closest('.lrow').scrollIntoView({block: 'nearest'});
}

function freeName(base) {
  const taken = M.view(current()).nodes;
  let k = base;
  for (let n = 2; taken.has(k); n++) k = base + '_' + n;
  return k;
}

export function newNode(name, v) {
  const f = current();
  const key = freeName(name);
  if (!edit(f, M.setField(f, ['nodes', key], v))) return null;
  return key;
}

async function renameNode() {
  const f = current();
  const old = S.node;
  const ctx = F.context();
  if (ctx.inherited) {
    toast('This node belongs to the template. Open the template to rename it.');
    return;
  }
  const uses = M.nodeUses(f, old);
  const outside = M.outsideUses(f, old);
  const overrides = M.templateChain(f).some(t => isObject(value(t)) && isObject(value(t).nodes) && Object.keys(value(t).nodes).includes(old));
  const addon = M.foreignUses(f, old);
  const answer = await ask({
    title: 'Rename node', ok: 'Rename', input: {label: 'New name', value: old},
    body: h`<p>${uses.length ? plural(uses.length, 'link') + ' to it in this file will be changed too.' : 'Nothing in this file links to it.'} Players lose what they have seen at this node.</p>${overrides ? h`<p>This node replaces one of the template. With a new name it no longer does.</p>` : ''}${addon.length ? h`<p>Nodes of other mods are not changed, apart from if_missing. Look at: ${addon.map(x => h`<span class="mono">${x}</span> `)}</p>` : ''}${outside.length ? h`<p>These files name it and are not changed:</p><ul>${outside.slice(0, 12).map(x => h`<li class="mono">${x.path || x.id}</li>`)}</ul>${outside.length > 12 ? h`<p>and ${outside.length - 12} more</p>` : ''}` : ''}`,
    check: name => !validKey(name) ? 'Use letters, digits, _ - . and /' : name !== old && M.view(f).nodes.has(name) ? 'There is already a node with this name' : ''
  });
  if (answer === null || answer === old || current() !== f) return;
  S.node = answer;
  if (!edit(f, [...M.nodeUses(f, old).map(u => ({op: 'text', path: u.path, text: u.next(answer)})), {op: 'rename', path: ['nodes', old], key: answer}])) {
    S.node = old;
    return;
  }
  toast('Renamed to ' + answer + '.');
}

function duplicateNode() {
  const f = current();
  const ctx = F.context();
  const raw = M.rawAt(ctx.read, ctx.base);
  const key = freeName(S.node + '_copy');
  const p = J.find(J.parse(f.text), ['nodes']);
  const at = p && p.kind === 'object' ? p.members.findIndex(m => m.key === S.node) : -1;
  const ok = at >= 0 ? edit(f, [{op: 'insert', path: ['nodes'], index: at + 1, key, value: new J.Raw(raw)}]) : edit(f, M.setField(f, ['nodes', key], new J.Raw(raw)));
  if (ok) emitSelect(key);
}

async function deleteNode() {
  const f = current();
  const id = S.node;
  const ctx = F.context();
  if (ctx.inherited) {
    const yes = await ask({title: 'Remove node', ok: 'Remove here', body: h`<p>This node comes from the template. It can be removed from this dialogue only.</p>`});
    if (yes !== null) edit(f, M.setField(f, ['nodes', id], null));
    return;
  }
  const uses = M.nodeUses(f, id).filter(u => !M.startsWith(u.path, ['nodes', id]));
  const outside = M.outsideUses(f, id);
  if (uses.length || outside.length) {
    const yes = await ask({title: 'Delete ' + id + '?', ok: 'Delete', body: h`<p>${uses.length ? plural(uses.length, 'link') + ' in this file will lead nowhere.' : ''}</p>${uses.length ? h`<ul>${uses.slice(0, 8).map(u => h`<li class="mono">${J.pathText(u.path).slice(1)}</li>`)}</ul>` : ''}${outside.length ? h`<p>Other files that name it:</p><ul>${outside.slice(0, 8).map(x => h`<li class="mono">${x.path || x.id}</li>`)}</ul>` : ''}`});
    if (yes === null || current() !== f) return;
  }
  const order = [...M.view(f).nodes.keys()];
  const next = order[order.indexOf(id) + 1] || order[order.indexOf(id) - 1] || '@start';
  S.node = next;
  S.line = 0;
  S.choice = 0;
  if (!edit(f, [{op: 'remove', path: ['nodes', id]}])) S.node = id;
}

on({
  line: b => {
    S.line = Number(b.dataset.i);
    renderInspector();
    focusText();
  },
  choice: b => {
    S.choice = Number(b.dataset.i);
    emitSelect(S.node, S.choice);
    focusText();
  },
  addLine: () => {
    const l = listInfo();
    if (!l) return;
    const id = readableId('', takenIds(l.items), 'line');
    if (addRow(l, {id, text: ''}, l.items.length)) {
      S.line = l.items.length;
      emitSelect(S.node);
      focusText();
    }
  },
  addChoice: () => {
    const l = listInfo();
    const text = 'New choice';
    if (addRow(l, {id: readableId(text, takenIds(l.items), 'choice'), text, goto: '@end'}, l.items.length)) {
      S.choice = l.items.length;
      emitSelect(S.node, S.choice);
      focusText();
      const t = $('#ibody .lrow.open textarea');
      if (t) t.select();
    }
  },
  dupLine: b => duplicate(Number(b.dataset.i), 'line'),
  dupChoice: b => duplicate(Number(b.dataset.i), 'choice'),
  delLine: b => removeRow(Number(b.dataset.i), 'line'),
  delChoice: b => removeRow(Number(b.dataset.i), 'choice'),
  delBranch: b => removeRow(Number(b.dataset.i), 'branch'),
  delEntry: b => removeRow(Number(b.dataset.i), 'entry'),
  addBranch: () => {
    const l = listInfo();
    addRow(l, {if: {type: 'talkbox:flag', flag: 'player.flag'}, goto: '@end'}, l.items.length);
  },
  addEntry: () => {
    const ctx = F.context('@start');
    const v = M.view(current());
    const first = v.nodes.keys().next().value || '@end';
    const span = J.find(J.parse(ctx.read.text), ['entries']);
    F.commit(ctx, span && span.kind === 'array' ? [{op: 'insert', path: ['entries'], index: 0, value: {when: 'talkbox:first_meeting', priority: 1, goto: first}}] : M.setField(ctx.read, ['entries'], [{goto: first}]));
  },
  lockMode: b => {
    const ctx = F.context();
    F.setAt(ctx, [...ctx.base, 'choices', S.choice, 'show_locked'], b.dataset.v === '1' ? true : undefined);
  },
  where: s => {
    S.where = s.value;
    renderInspector();
  },
  instance: s => {
    S.instance = s.value;
    emit('view');
  },
  target: b => {
    const path = F.pathOf(b);
    const ctx = F.contextFor(path);
    openTarget(b, {file: current(), value: M.at(value(ctx.read), path), choose: t => F.setAt(ctx, path, t), clear: !['goto'].includes(path[path.length - 1]) && path[path.length - 1] !== 'on_success', create: name => {
      const key = freeName(name || (S.node === '@start' ? 'hello' : S.node + '_next'));
      const menuNode = M.view(current()).nodes.has('menu') && S.node !== 'menu' ? 'menu' : M.view(current()).nodes.has(S.node) && M.norm(M.view(current()).nodes.get(S.node).raw).type === 'choice' ? S.node : '@end';
      const at = F.contextFor(path);
      if (at.locked) return F.commit(at, []);
      if (!edit(at.write, M.setField(at.write, ['nodes', key], {lines: [{id: 'line', text: ''}], then: menuNode}))) return;
      F.setAt(F.contextFor(path), path, key);
      emitSelect(key);
      focusText();
    }, shop: () => newShop(path)});
  },
  cond: b => pickerFor(b, 'cond'),
  action: b => pickerFor(b, 'act', {i: Number(b.dataset.i)}),
  addAction: b => pickerFor(b, 'act', {add: true}),
  lineActions: b => pickerFor(b, 'act'),
  nodeMenu: b => menu(b, [['Rename', 'input', renameNode], ['Duplicate', 'copy', duplicateNode], ['Delete', 'trash', deleteNode], ['Show in JSON', 'file', () => emitSelect(S.node, undefined, 'json')]]),
  addNode: b => menu(b, [...M.TYPES].filter(([, t]) => t.blank).map(([name, t]) => [t.label, t.icon, () => {
    const key = newNode(name, t.blank(current()));
    if (key) {
      emitSelect(key);
      focusText();
    }
  }]))
});

async function newShop(path) {
  const f = current();
  const at = F.contextFor(path);
  if (at.locked) return F.commit(at, []);
  const taken = new Set(list('trade').filter(x => x.ns === f.ns).map(x => x.short));
  const base = f.short.split('/')[0].replace(/[^a-z0-9_.-]/g, '_') + '_shop';
  let name = base;
  for (let n = 2; taken.has(name); n++) name = base + '_' + n;
  const answer = await ask({title: 'New shop', ok: 'Make', input: {label: 'Name', value: name}, body: h`<p>Makes a shop in <span class="mono">${f.ns}</span> with two offers to change, and points this target at it. Open it from the target to fill it in.</p>`, check: x => !/^[a-z0-9_./-]+$/.test(x) ? 'Use a to z, 0 to 9, _ - . and /' : taken.has(x) ? 'There is already a shop with this name' : ''});
  if (answer === null || current() !== f) return;
  const made = addShop(f, answer);
  if (typeof made === 'string') {
    toast(made);
    return;
  }
  F.setAt(F.contextFor(path), path, '@trade:' + made.id);
  toast('Made the shop ' + made.id + '. Save to keep it.');
}

function pickerFor(b, kind, o = {}) {
  const path = F.pathOf(b);
  const ctx = F.contextFor(path);
  closePops();
  openPicker({kind, read: ctx.read, path, i: o.i, add: o.add, readOnly: F.readOnly(ctx), commit: (edits, next) => edits ? F.commit(ctx, edits) : F.setAt(ctx, path, next)});
}
