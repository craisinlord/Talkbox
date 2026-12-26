import * as F from './fields.js';
import {ask, doSave} from './dialogs.js';
import {api} from './api.js';
import {usedByPanel} from './fileops.js';
import * as M from './model.js';
import * as SC from './schema.js';
import {objectBody, withSchemas} from './sform.js';
import {S, canEdit, current, dirty, edit, value} from './store.js';
import {layout} from './timeline.js';
import {$, asList, h, icon, isObject, on, put, toast} from './util.js';

const COLORS = {camera: '#9575cd', screen: '#64b5f6', dialogue: '#ffb74d', world: '#81c784', control: '#90a4ae'};
const props = () => SC.rootOf('sequence').properties;
const keys = o => isObject(o) ? Object.keys(o) : [];
const tracksOf = j => isObject(j.tracks) ? j.tracks : {};
const stepAt = (j, track, index) => asList(tracksOf(j)[track])[index];
const stepSchema = () => SC.deref(props().tracks).s.additionalProperties.items;
const typeNames = () => {
  const root = SC.deref(stepSchema()).s;
  const listed = asList(root.properties && root.properties.type && root.properties.type.anyOf).flatMap(x => asList(x.enum));
  const all = [...new Set([...listed, ...asList(root.allOf).map(part => part.if?.properties?.type?.const)])].filter(x => typeof x === 'string');
  const currentStep = stepAt(value(current()), S.seqTrack, S.seqStep);
  const currentType = currentStep && currentStep.type;
  if (typeof currentType === 'string' && !all.includes(currentType.replace(/^talkbox:/, ''))) all.push(currentType.replace(/^talkbox:/, ''));
  return all;
};
const hasType = (schema, type) => SC.branches(SC.deref(schema).s).some(x => x.const === type || Array.isArray(x.enum) && x.enum.includes(type));
const stepBranches = () => {
  const root = SC.deref(stepSchema()).s;
  return typeNames().map(type => {
    const part = asList(root.allOf).find(x => isObject(x.if) && isObject(x.if.properties) && x.if.properties.type && x.if.properties.type.const === type);
    const extra = Object.entries(part && part.then && part.then.properties || {}).filter(([, v]) => v !== true);
    return {...root, required: [...asList(root.required), ...asList(part && part.then && part.then.required)], properties: {...root.properties, ...Object.fromEntries(extra), type: {const: type}}};
  });
};
const branch = step => {
  const type = String(step && step.type || '').replace(/^talkbox:/, '');
  return stepBranches().find(x => x.properties.type.const === type) || SC.match(stepBranches(), step) || stepBranches()[0];
};
const group = step => {
  const type = String(step && step.type || '').replace(/^talkbox:/, '');
  if (/camera/.test(type)) return 'camera';
  if (['fade', 'flash', 'shake', 'title', 'letterbox'].includes(type)) return 'screen';
  if (['line', 'dialogue'].includes(type)) return 'dialogue';
  if (['wait', 'wait_for_tracks'].includes(type)) return 'control';
  return 'world';
};
const label = step => {
  const type = String(step && step.type || 'step').replace(/^talkbox:/, '').replace(/_/g, ' ');
  const value = step && (step.shot || step.text || step.gesture || step.emote || step.title || step.sound || step.npc);
  const text = typeof value === 'string' ? value : isObject(value) ? value.fallback || value.translate : '';
  return type + (text ? ' · ' + String(text).replace(/\s+/g, ' ').slice(0, 48) : '');
};

const PX = 72;
const widthOf = timing => timing.length > 0 || timing.open ? Math.max(28, timing.length * PX) : 12;

function card(f, j, track, index, step, timing) {
  const chosen = S.seqTrack === track && S.seqStep === index;
  const from = Math.round((timing.shown - timing.base) * 10) / 10;
  const when = timing.relative ? from + ' s after the wait ends' : timing.shown.toFixed(1).replace(/\.0$/, '') + ' s';
  return h`<button class="seqblock ${chosen ? 'selected' : ''} ${timing.relative ? 'relative' : ''} ${timing.open ? 'open' : ''} ${widthOf(timing) === 12 ? 'pin' : ''}" draggable="true" style="--seq-left:${timing.shown * PX}px;--seq-width:${widthOf(timing)}px;--seq-color:${COLORS[group(step)]}" data-a="seqSelect" data-track="${track}" data-i="${index}" data-start="${from}" title="${label(step)} · ${when}${timing.open ? ' · waits, length unknown' : ''}. Drag to set the start time.">${label(step)}</button>${timing.open && !(step && step.async) ? h`<span class="seqbreak" style="left:${timing.shown * PX + widthOf(timing) + 4}px" title="The steps after this start when it ends">↯</span>` : ''}`;
}

const used = f => usedByPanel(f, 'Nothing in these packs points to this cutscene yet.');

function panel(f, j) {
  const names = keys(tracksOf(j));
  if (!names.length) return h`<aside class="npcr seqside">${used(f)}</aside>`;
  if (!names.includes(S.seqTrack)) S.seqTrack = names[0];
  const steps = asList(tracksOf(j)[S.seqTrack]);
  if (!Number.isInteger(S.seqStep) || S.seqStep < 0 || S.seqStep >= steps.length) S.seqStep = Math.max(0, steps.length - 1);
  const step = steps[S.seqStep];
  const schema = step ? branch(step) : null;
  return h`<aside class="npcr seqside"><div class="says"><b>Step</b><div class="row wrap"><button class="btn sm" data-a="seqAdd">${icon('plus')}After</button><button class="btn sm" data-a="seqDelete">Delete</button><button class="btn sm ic" data-a="seqMove" data-d="-1" ${S.seqStep ? '' : h`disabled`}>↑</button><button class="btn sm ic" data-a="seqMove" data-d="1" ${S.seqStep < steps.length - 1 ? '' : h`disabled`}>↓</button></div><div class="row wrap topgap"><button class="btn sm" data-a="seqPlay">Play in game</button><button class="btn sm" data-a="seqPlayFrom" ${step ? '' : h`disabled`}>Play from here</button></div></div>${step && schema ? h`<label class="fl">Type<select class="sel" data-a="seqType" data-track="${S.seqTrack}" data-i="${S.seqStep}">${typeNames().map(t => h`<option value="${t}" ${String(step.type).replace(/^talkbox:/, '') === t ? h`selected` : ''}>${t.replace(/_/g, ' ')}</option>`)}</select></label><section class="sform">${objectBody(['tracks', S.seqTrack, S.seqStep], schema, step, 1, {skip: ['type']})}</section>` : h`<p class="dim">Add a step to this track.</p>`}${used(f)}</aside>`;
}

export function renderSequence() {
  const f = current();
  const j = value(f);
  if (!withSchemas(f) || !isObject(j)) return put($('#npcv'), h`<div class="npcf"><p class="mut">Loading the form…</p></div>`);
  const trackNames = keys(tracksOf(j));
  const times = layout(tracksOf(j));
  const all = Object.values(times).flat();
  const total = all.reduce((n, s) => Math.max(n, s.shown + s.length), 0);
  const open = all.some(s => s.open);
  const width = Math.max(600, (total + 1) * PX + 80);
  const ruler = Array.from({length: Math.ceil(total) + 2}, (_, i) => h`<span class="seqmark" style="left:${i * PX}px">${i}s</span>`);
  const old = $('#npcv .seqform');
  const at = old ? [old.scrollTop, $('.seqscroll', old).scrollLeft] : [0, 0];
  put($('#npcv'), h`<div class="npcf seqform"><div class="in1"><div class="row wrap"><h1 class="nt">${j.title || f.short}</h1><span class="mono dim grow ell">${f.id}</span></div>${canEdit(f) ? '' : h`<div class="warnb">${f.note || 'This file cannot be changed.'}</div>`}<section><h2>Participants and actors</h2><div class="g2 sform">${objectBody(['participants'], props().participants || {}, j.participants || {}, 1)}${objectBody(['actors'], props().actors || {}, j.actors || {}, 1)}</div></section><section><h2>Cutscene</h2><div class="g2">${F.checkField('Can skip', ['skippable'], j.skippable, true)}${F.checkField('Lock the player', ['lock_player'], j.lock_player, false)}${F.checkField('Protect the player', ['protect_player'], j.protect_player, j.lock_player !== false)}${F.checkField('Hide the HUD', ['hide_hud'], j.hide_hud, false)}${F.checkField('Letterbox', ['letterbox'], j.letterbox, false)}</div></section><section><h2>Timeline <span class="dim small">${trackNames.length} tracks${open ? ' · after ↯ the times count from when that step ends' : ' · ' + total.toFixed(1) + ' s'}</span></h2><div class="seqscroll"><div class="seqruler" style="width:${width}px">${ruler}</div>${trackNames.map(name => h`<div class="seqrow"><div class="seqname">${name}<button class="btn sm" data-a="seqAppend" data-track="${name}" title="Add a step at the end of ${name}">+</button></div><div class="seqlane" style="width:${width}px">${asList(tracksOf(j)[name]).map((step, i) => card(f, j, name, i, step, times[name][i]))}</div></div>`)}</div><button class="btn sm topgap" data-a="seqAddTrack">${icon('plus')}Add track</button></section></div></div>${panel(f, j)}`);
  $('#npcv .seqform').scrollTop = at[0];
  $('#npcv .seqscroll').scrollLeft = at[1];
}

export function sequenceTyped() {
  const f = current();
  if (f && $('#npcv .seqform')) renderSequence();
}

on({
  seqPlay: () => play(null),
  seqPlayFrom: () => play(S.seqTrack, S.seqStep),
  seqSelect: b => { S.seqTrack = b.dataset.track; S.seqStep = Number(b.dataset.i); renderSequence(); },
  seqAdd: () => {
    const f = current();
    const j = value(f);
    const track = S.seqTrack;
    const items = asList(tracksOf(j)[track]);
    const blank = {type: 'wait', seconds: 1};
    const index = Math.min(items.length, S.seqStep + 1);
    const was = S.seqStep;
    S.seqStep = index;
    if (!edit(f, [{op: 'insert', path: ['tracks', track], index, value: blank}])) S.seqStep = was;
  },
  seqMove: b => {
    const f = current();
    const at = S.seqStep;
    const to = at + Number(b.dataset.d);
    if (to < 0 || to >= asList(tracksOf(value(f))[S.seqTrack]).length) return;
    S.seqStep = to;
    if (!edit(f, [{op: 'move', path: ['tracks', S.seqTrack], from: at, to}])) S.seqStep = at;
  },
  seqDelete: () => {
    const f = current();
    if (!f || !stepAt(value(f), S.seqTrack, S.seqStep)) return toast('Choose a step first.');
    const at = S.seqStep;
    S.seqStep = Math.max(0, at - 1);
    if (!edit(f, [{op: 'remove', path: ['tracks', S.seqTrack, at]}])) S.seqStep = at;
  },
  seqType: el => {
    const f = current();
    const path = ['tracks', el.dataset.track, Number(el.dataset.i)];
    const old = M.at(value(f), path);
    const next = el.value;
    const b = stepBranches().find(x => hasType(x.properties.type, next));
    if (!b || !isObject(old)) return;
    const blank = {...SC.objectBlank(b), type: next};
    const ops = [...M.setField(f, [...path, 'type'], next), ...Object.keys(old).filter(k => k !== 'type' && !Object.prototype.hasOwnProperty.call(b.properties || {}, k)).map(k => ({op: 'remove', path: [...path, k]}))];
    for (const [k, v] of Object.entries(blank)) if (k !== 'type' && old[k] === undefined) ops.push(...M.setField(f, [...path, k], v));
    edit(f, ops);
  },
  seqAppend: b => {
    const f = current();
    const track = b.dataset.track;
    const at = asList(tracksOf(value(f))[track]).length;
    const was = [S.seqTrack, S.seqStep];
    S.seqTrack = track;
    S.seqStep = at;
    if (!edit(f, [{op: 'insert', path: ['tracks', track], index: at, value: {type: 'wait', seconds: 1}}])) [S.seqTrack, S.seqStep] = was;
  },
  seqAddTrack: async () => {
    const f = current();
    const taken = keys(tracksOf(value(f)));
    const name = await ask({title: 'Add track', ok: 'Add', input: {label: 'Track name', value: taken.length ? '' : 'main'}, check: v => !/^[a-z0-9_]+$/.test(v) ? 'Use small letters, digits and _.' : taken.includes(v) ? 'There is already a track with this name.' : ''});
    if (name === null || !/^[a-z0-9_]+$/.test(name) || taken.includes(name)) return;
    const was = [S.seqTrack, S.seqStep];
    S.seqTrack = name;
    S.seqStep = 0;
    if (!edit(f, M.setField(f, ['tracks', name], [{type: 'wait', seconds: 1}]))) [S.seqTrack, S.seqStep] = was;
  }
});

let dragStart = null;
document.addEventListener('dragstart', event => {
  const block = event.target.closest && event.target.closest('.seqblock');
  if (!block) return;
  dragStart = {track: block.dataset.track, index: Number(block.dataset.i), x: event.clientX, at: Number(block.dataset.start)};
});
document.addEventListener('dragend', event => {
  if (!dragStart) return;
  const change = dragStart;
  dragStart = null;
  if (Math.abs(event.clientX - change.x) < 6) return;
  const f = current();
  const at = Math.max(0, Math.round((change.at + (event.clientX - change.x) / PX) * 10) / 10);
  edit(f, M.setField(f, ['tracks', change.track, change.index, 'at'], at));
});

async function play(track, step = 0) {
  const f = current();
  if (!f) return;
  if (dirty(f)) {
    const save = await ask({title: 'Save first?', ok: 'Save and play', body: h`<p>${f.id} has changes the game does not know yet.</p>`});
    if (!save || !await doSave([f])) return;
  }
  try {
    const result = await api.sequence(f.id, track, step);
    toast(result.message || 'Started in the game.');
  } catch (e) {
    toast('Could not start the cutscene: ' + (e.message || 'game not connected'));
  }
}
