import * as F from './fields.js';
import {assignKeys} from './keys.js';
import {actText, condText} from './logic.js';
import {plain} from './markup.js';
import * as M from './model.js';
import {S, canEdit, current, list, value} from './store.js';
import {asList, h, icon, isObject, plural} from './util.js';

const PARAM = /^\{param\.([^{}]*)\}$/;

export function paramSlot(v, text) {
  const m = PARAM.exec(text);
  if (!m || S.where !== 'param') return null;
  const f = current();
  const inst = f.category === 'template' ? v.instance : {file: f, path: ['params']};
  if (!inst) return null;
  const path = [...inst.path, m[1]];
  const cur = M.at(value(inst.file), path);
  if (cur === undefined) {
    const def = v.params.get(m[1]);
    return {file: inst.file, path, name: m[1], slot: {text: typeof def === 'string' ? def : '', shape: 'absent'}};
  }
  const slot = M.textSlot(cur, path, 'field');
  return slot ? {file: inst.file, path, name: m[1], slot} : null;
}

export function slotOf(ctx, n, kind, i) {
  if (kind === 'line' || kind === 'choice') {
    const items = kind === 'line' ? n.lines : n.choices;
    if (!items || i >= items.length) return null;
    const listPath = [...ctx.base, ...(kind === 'line' ? n.listPath : ['choices'])];
    return M.textSlot(items[i], kind === 'line' && n.lone ? listPath : [...listPath, i], 'entry');
  }
  if (kind === 'hint') return M.textSlot(n.choices[i].locked_hint, [...ctx.base, 'choices', i, 'locked_hint'], 'field');
  return M.textSlot(n.raw.prompt, [...ctx.base, 'prompt'], 'field');
}

function field(ctx, n, kind, i, o) {
  const v = M.view(current());
  const slot = slotOf(ctx, n, kind, i) || (o.create ? {text: '', shape: 'text'} : null);
  if (!slot) return null;
  const p = paramSlot(v, slot.text);
  const shown = p ? p.slot : slot;
  const box = F.textarea(kind, i, {text: shown.text.replace(/\r\n?/g, '\n')}, {...o, node: S.node, param: p ? p.name : '', disabled: p ? !canEdit(p.file) : F.readOnly(ctx)});
  const note = p ? h`<div class="fnote">Parameter <span class="mono">${p.name}</span> of ${p.file.id}</div>`
    : shown.shape === 'fallback' ? h`<div class="fnote">Fallback of <span class="mono">${shown.key}</span>. A language file can show another text.</div>` : '';
  return {box, note, slot: shown};
}

export const rowHandle = (i, what) => h`<button class="hand" draggable="true" data-a="hand" data-i="${i}" aria-label="Move ${what} ${i + 1}. Alt and up or down moves it" title="Drag, or Alt + arrow keys">${icon('grip')}</button>`;
export const rowTools = (dup, del, i, what) => h`<span class="r"><button class="tool" data-a="${dup}" data-i="${i}" aria-label="Duplicate ${what}" title="Duplicate">${icon('copy')}</button><button class="tool" data-a="${del}" data-i="${i}" aria-label="Delete ${what}" title="Delete">${icon('trash')}</button></span>`;

function lines(ctx, v, n) {
  if (S.line >= n.lines.length) S.line = Math.max(0, n.lines.length - 1);
  const owner = ctx.read;
  const rows = n.lines.map((l, i) => {
    const sid = M.lineSpeaker(v, owner, n, l);
    const s = M.speakerInfo(sid);
    const o = isObject(l) ? l : {};
    const name = h`<b>${s.label}</b><span class="mono idtag">${typeof o.id === 'string' ? o.id : 'no id'}</span>`;
    if (i !== S.line) {
      return h`<div class="lrow" data-i="${i}">${rowHandle(i, 'line')}<button class="lcol" data-a="line" data-i="${i}"><span class="tx">${plain(M.lineText(l), v.params)}</span><span class="lmeta">${name}<span class="r">${typeof o.mood === 'string' ? o.mood : ''}${o.if !== undefined ? icon('cond') : ''}${o.actions !== undefined ? icon('action') : ''}${o.voice !== undefined ? icon('play') : ''}</span></span></button></div>`;
    }
    const place = [...ctx.base, ...n.listPath, ...(n.lone ? [] : [i])];
    const base = n.short && n.lone ? [...ctx.base, 0] : place;
    const t = field(ctx, n, 'line', i, {label: 'Line text'});
    const defaultName = M.speakerInfo(M.lineSpeaker(v, owner, n, null)).label;
    const moods = [...new Set([...s.moods, ...typeof o.mood === 'string' ? [o.mood] : []])];
    const gen = t && t.slot.shape !== 'fallback' && !(isObject(l) && l.id !== undefined && l.id !== null) && !ctx.inherited ? h`<div class="fnote">No id in the file. A new text writes the id <span class="mono">${assignKeys(n.lines)[i]}</span>, so players who saw this line keep it as seen.</div>` : '';
    return h`<div class="lrow open" data-i="${i}">${rowHandle(i, 'line')}<div class="lopen"><div class="lmeta">${name}${rowTools('dupLine', 'delLine', i, 'line')}</div>${t ? h`${F.tagBar('line')}${t.box}${F.problemLines(ctx, place)}${t.note}${gen}` : F.jsonButton(place, 'This line as JSON', l)}${t ? h`<div class="f2">${F.speakerField([...base, 'speaker'], o.speaker, 'Default: ' + defaultName, owner.ns)}${F.selectField('Mood', [...base, 'mood'], o.mood, moods.map(m => [m, m]), {empty: 'none'})}</div><div class="f2"><div class="fl">Said when${F.condButton([...base, 'if'], o.if)}</div><div class="fl">Actions at this line${F.pick('lineActions', o.actions === undefined ? 'none' : plural(asList(o.actions).length, 'action'), 'action', o.actions === undefined, [...base, 'actions'])}</div></div>${n.type === 'lines' && isObject(n.raw) && (n.raw.mode === 'random' || n.raw.mode === 'shuffle') || o.weight !== undefined ? h`<div class="f2">${F.inputField('Weight', [...base, 'weight'], o.weight, {kind: 'num', placeholder: '1', ctx})}${F.inputField('Voice clip', [...base, 'voice'], o.voice, {placeholder: 'none', media: 'ogg', hint: 'talkbox/voices', ctx})}</div>` : F.inputField('Voice clip', [...base, 'voice'], o.voice, {placeholder: 'none', media: 'ogg', hint: 'talkbox/voices', ctx})}${M.unknown(o, M.LINE_FIELDS).map(k => F.jsonButton([...base, k], k, o[k]))}` : ''}</div></div>`;
  });
  return h`<div class="sec"><h3>Lines</h3><div class="sec" id="llist" data-list="lines">${rows}</div><div><button class="btn sm ghost" data-a="addLine">${icon('plus')}Line</button></div></div>`;
}

function choices(ctx, n) {
  if (S.choice >= n.choices.length) S.choice = Math.max(0, n.choices.length - 1);
  const v = M.view(current());
  const prompt = field(ctx, n, 'prompt', 0, {label: 'Prompt', small: true, create: n.raw.prompt === undefined});
  const rows = n.choices.map((c, i) => {
    const base = [...ctx.base, 'choices', i];
    if (!isObject(c)) return h`<div class="lrow" data-i="${i}">${rowHandle(i, 'choice')}<div class="lopen">${F.jsonButton(base, 'This choice as JSON', c)}</div></div>`;
    const x = typeof c.goto === 'string' || c.goto === undefined ? M.target(c.goto) : {label: 'JSON'};
    if (i !== S.choice) {
      return h`<div class="lrow" data-i="${i}">${rowHandle(i, 'choice')}<button class="lcol" data-a="choice" data-i="${i}"><span class="tx">${plain(M.lineText(c), v.params)}</span><span class="lmeta"><span class="ell">${c.if === undefined ? 'always' : condText(c.if)}</span><span class="r">${c.show_locked ? icon('lock') : ''}${c.once ? 'once' : ''}<span class="ell to">${x.label}</span></span></span></button></div>`;
    }
    const t = field(ctx, n, 'choice', i, {label: 'Choice text', small: true});
    const hint = c.if !== undefined && c.show_locked === true ? field(ctx, n, 'hint', i, {label: 'Hint on the locked choice', small: true, create: c.locked_hint === undefined}) : null;
    const lockable = c.if !== undefined && (c.show_locked === undefined || typeof c.show_locked === 'boolean');
    return h`<div class="lrow open" data-i="${i}">${rowHandle(i, 'choice')}<div class="lopen"><div class="lmeta"><b>Choice ${i + 1}</b><span class="mono idtag">${typeof c.id === 'string' ? c.id : 'no id'}</span>${rowTools('dupChoice', 'delChoice', i, 'choice')}</div>${t ? h`${F.tagBar('choice')}${t.box}${F.problemLines(ctx, base)}${t.note}` : F.jsonButton([...base, 'text'], 'Text as JSON', c.text)}
<div class="fl">Offered when${F.condButton([...base, 'if'], c.if)}</div>
${lockable ? h`<div class="row"><span class="mut small">Otherwise</span><span class="seg"><button data-a="lockMode" data-v="0" aria-pressed="${c.show_locked ? 'false' : 'true'}">Hide it</button><button data-a="lockMode" data-v="1" aria-pressed="${c.show_locked ? 'true' : 'false'}">Show it locked</button></span></div>` : ''}${hint ? h`<div class="fl">Hint on the locked choice${F.tagBar('hint')}${hint.box}${hint.note}</div>` : c.locked_hint !== undefined && !(c.if !== undefined && c.show_locked === true) ? F.jsonButton([...base, 'locked_hint'], 'locked_hint', c.locked_hint) : ''}
<div class="fl">Goes to${F.targetButton([...base, 'goto'], c.goto)}</div>
${asList(c.actions).map((a, k) => F.pick('action', actText(a), 'action', false, [...base, 'actions'], h`data-i="${k}"`))}
<div class="row wrap">${F.checkField('Only once', [...base, 'once'], c.once, false)}${F.checkField('Dim after it was picked', [...base, 'dim_when_taken'], c.dim_when_taken, true)}<button class="btn sm ghost right" data-a="addAction" data-p="${F.P([...base, 'actions'])}">${icon('plus')}Action</button></div>${M.unknown(c, M.CHOICE_FIELDS).map(k => F.jsonButton([...base, k], k, c[k]))}</div></div>`;
  });
  const raw = n.raw;
  return h`<div class="sec"><h3>Prompt</h3>${prompt ? h`${F.tagBar('prompt')}${prompt.box}${F.problemLines(ctx, [...ctx.base, 'prompt'])}${prompt.note}` : F.jsonButton([...ctx.base, 'prompt'], 'Prompt as JSON', raw.prompt)}</div>
<div class="sec"><h3>Choices<button class="btn sm ghost" data-a="addChoice">${icon('plus')}Choice</button></h3><div class="sec" id="llist" data-list="choices">${rows}</div></div>
<div class="f2">${F.speakerField([...ctx.base, 'speaker'], raw.speaker, 'Default speaker', ctx.read.ns)}${F.inputField('Time limit in seconds', [...ctx.base, 'timeout'], raw.timeout, {kind: 'num', placeholder: 'none', ctx})}</div>${raw.timeout !== undefined || raw.on_timeout !== undefined ? h`<div class="fl">When time is up${F.targetButton([...ctx.base, 'on_timeout'], raw.on_timeout)}</div>` : ''}`;
}

function branches(ctx, n) {
  return h`<div class="sec"><h3>First match wins<button class="btn sm ghost" data-a="addBranch">${icon('plus')}Branch</button></h3><div class="sec" id="llist" data-list="branches">${n.branches.map((b, i) => h`<div class="lrow" data-i="${i}">${rowHandle(i, 'branch')}<div class="lopen"><div class="lmeta"><b>Branch ${i + 1}</b>${h`<span class="r"><button class="tool" data-a="delBranch" data-i="${i}" aria-label="Delete branch ${i + 1}" title="Delete">${icon('trash')}</button></span>`}</div>${F.condButton([...ctx.base, 'branches', i, 'if'], b.if)}${F.targetButton([...ctx.base, 'branches', i, 'goto'], b.goto)}${M.unknown(b, ['if', 'goto']).map(k => F.jsonButton([...ctx.base, 'branches', i, k], k, b[k]))}</div></div>`)}</div></div><div class="sec"><h3>Otherwise</h3>${F.targetButton([...ctx.base, 'else'], n.raw.else)}</div>`;
}

const prompt = (ctx, n, raw) => {
  const path = [...ctx.base, 'prompt'];
  const t = field(ctx, n, 'prompt', 0, {label: 'Prompt', small: true, create: raw.prompt === undefined});
  return h`<div class="sec"><h3>Prompt</h3>${t ? h`${F.tagBar('prompt')}${t.box}${F.problemLines(ctx, path)}${t.note}` : F.jsonButton(path, 'Prompt as JSON', raw.prompt)}</div>`;
};
const go = (ctx, raw, title, key, none) => h`<div class="sec"><h3>${title}</h3>${F.targetButton([...ctx.base, key], raw[key], none)}</div>`;
const actionsOf = (ctx, raw, title) => F.actionsSection(title, [...ctx.base, 'actions'], raw.actions);

const FORMS = new Map(Object.entries({
  lines: (ctx, v, n, raw) => [lines(ctx, v, n), actionsOf(ctx, raw, 'After the lines'), go(ctx, raw, 'Then', 'then')],
  choice: (ctx, v, n, raw) => [choices(ctx, n), actionsOf(ctx, raw, 'When the menu opens')],
  branch: (ctx, v, n) => [branches(ctx, n)],
  action: (ctx, v, n, raw) => [actionsOf(ctx, raw, 'Actions'), go(ctx, raw, 'Then', 'then')],
  call: (ctx, v, n, raw) => {
    const b = k => [...ctx.base, k];
    const ids = list('dialogue').map(x => [x.id, x.id]);
    return [F.selectField('Plays dialogue', b('dialogue'), raw.dialogue, typeof raw.dialogue === 'string' && !raw.dialogue.includes(':') ? [[raw.dialogue, raw.dialogue], ...ids] : ids), F.inputField('Starting at the node', b('node'), raw.node, {placeholder: typeof raw.dialogue === 'string' && raw.dialogue.includes('#') ? raw.dialogue.split('#')[1] : 'its entries'}), go(ctx, raw, 'Then', 'then')];
  },
  jump: (ctx, v, n, raw) => [go(ctx, raw, 'Go to', 'goto')],
  end: () => [h`<p class="mut nomargin">Ends the conversation.</p>`],
  hand_in: (ctx, v, n, raw) => {
    const b = k => [...ctx.base, k];
    return [prompt(ctx, n, raw), raw.items !== undefined ? F.jsonButton(b('items'), 'Items', raw.items) : h`<div class="f2">${F.inputField('Item or #tag', b('item'), raw.item)}${F.inputField('Count', b('count'), raw.count, {kind: 'num', placeholder: '1', ctx})}</div>`, F.checkField('Take the items', b('consume'), raw.consume, true), go(ctx, raw, 'When handed over', 'on_success'), go(ctx, raw, 'When the player backs out', 'on_cancel')];
  },
  input: (ctx, v, n, raw) => {
    const b = k => [...ctx.base, k];
    return [prompt(ctx, n, raw), h`<div class="f2">${F.inputField('Variable', b('variable'), raw.variable)}${F.inputField('Longest answer', b('max_length'), raw.max_length, {kind: 'num', placeholder: '32', ctx})}</div>`, h`<div class="fl">The answer must pass${F.condButton(b('validate'), raw.validate)}</div>`, go(ctx, raw, 'Then', 'then'), raw.validate !== undefined || raw.on_invalid !== undefined ? go(ctx, raw, 'After an answer that does not pass', 'on_invalid', 'asks again') : ''];
  },
  gift: (ctx, v, n, raw) => {
    const b = k => [...ctx.base, k];
    return [h`<p class="mut nomargin">Takes the item in the player's main hand and goes on by how the NPC feels about it.</p>`, h`<div class="sec">${M.GIFT.map(g => h`<div class="slot"><span>${g}</span>${F.targetButton(b('on_' + g), raw['on_' + g], 'same as anything else')}</div>`)}<div class="slot"><span>anything else</span>${F.targetButton(b('then'), raw.then)}</div></div>`, h`<div class="f2">${F.inputField('NPC', b('npc'), raw.npc, {placeholder: 'of the conversation'})}${F.inputField('Count', b('count'), raw.count, {kind: 'num', placeholder: '1', ctx})}</div>`];
  }
}));

export function nodeForm(ctx, v, n, raw) {
  const form = FORMS.get(n.type);
  return form ? form(ctx, v, n, raw) : [];
}
