import * as F from './fields.js';
import {usedByPanel} from './fileops.js';
import {actText, condText} from './logic.js';
import {plain} from './markup.js';
import * as M from './model.js';
import * as SC from './schema.js';
import {datalists, objectBody, withSchemas} from './sform.js';
import {canEdit, current, value} from './store.js';
import {$, asList, h, icon, isObject, pretty, put} from './util.js';

const local = id => String(id).replace(/^[a-z0-9_.-]+:/, '');
const words = v => typeof v === 'string' ? v.replace(/^talkbox:/, '').replace(/_/g, ' ') : isObject(v) && typeof v.type === 'string' ? words(v.type) : 'something';
const lineText = x => plain(typeof x === 'string' ? x : isObject(x) ? M.textOf(x.text !== undefined ? x.text : x) : '');
const startText = v => typeof v !== 'string' ? '' : v.startsWith('@dialogue:') ? 'starts the dialogue ' + local(v.slice(10)) : v.startsWith('@sequence:') ? 'plays the cutscene ' + local(v.slice(10)) : 'starts ' + v;

function eventText(e) {
  if (typeof e === 'string') return words(e);
  if (!isObject(e)) return 'something';
  const t = words(e.type);
  if (t === 'region') return (e.on === 'leave' ? 'leaving' : 'entering') + ' an area' + (e.dimension ? ' in ' + local(e.dimension) : '');
  const what = ['npc', 'quest', 'advancement', 'item', 'entity', 'dimension', 'tier'].filter(k => typeof e[k] === 'string').map(k => local(e[k]));
  return t + (what.length ? ' (' + what.join(', ') + ')' : '');
}

const card = (title, rows) => h`<div class="says"><b>${title}</b>${rows.filter(Boolean).map(x => h`<div>${x}</div>`)}</div>`;

const SIDES = {
  bark: j => h`${asList(j.barks).filter(isObject).map((b, i) => card(b.id || 'Bark ' + (i + 1), [
    'When: ' + asList(b.trigger === undefined ? 'proximity' : b.trigger).map(words).join(' or '),
    b.if !== undefined ? 'Only if ' + condText(b.if) : '',
    ...asList(b.lines).slice(0, 4).map(x => h`<span class="bubble">${lineText(x)}</span>`),
    b.cooldown ? 'Waits ' + b.cooldown + ' s before playing again' : '',
    b.once ? 'Plays once per player' : ''
  ]))}`,
  trigger: j => h`${asList(j.triggers).filter(isObject).map((t, i) => card(t.id || 'Trigger ' + (i + 1), [
    'When ' + eventText(t.event),
    t.if !== undefined ? 'and ' + condText(t.if) : '',
    t.start ? startText(t.start) : '',
    ...asList(t.actions).slice(0, 4).map(actText),
    t.once ? 'Once per ' + (t.scope === 'world' ? 'world' : 'player') : t.cooldown ? 'At most every ' + t.cooldown + ' s' : ''
  ]))}`,
  relationship: j => {
    const min = typeof j.min === 'number' ? j.min : -100;
    const max = typeof j.max === 'number' ? j.max : 100;
    const tiers = asList(j.tiers).filter(x => isObject(x) && typeof x.from === 'number').sort((a, b) => b.from - a.from);
    const pos = v => Math.max(0, Math.min(100, (max - v) / ((max - min) || 1) * 100));
    return h`<div class="says"><b>Tiers</b><div class="ladder">${tiers.map(t => h`<div class="rung" style="top:${pos(t.from)}%"><span class="mono">${t.from}</span> ${M.textOf(t.name) || t.id}</div>`)}${typeof j.start === 'number' ? h`<div class="rung start" style="top:${pos(j.start)}%">start ${j.start}</div>` : ''}</div><div class="dim small">From ${min} to ${max}</div></div>${isObject(j.gifts) ? card('Gifts', [(j.gifts.per_day ?? 1) ? 'Up to ' + (j.gifts.per_day ?? 1) + ' a day' : 'No daily limit', isObject(j.gifts.values) ? Object.entries(j.gifts.values).map(([k, v]) => k + ' ' + (v > 0 ? '+' : '') + v).join(', ') : '']) : ''}`;
  },
  faction: j => card(M.textOf(j.name) || 'Faction', [
    M.textOf(j.description) ? plain(M.textOf(j.description)) : '',
    'Tiers from ' + local(j.profile || 'talkbox:default'),
    'Members pass on ' + Math.round((typeof j.spill === 'number' ? j.spill : 0.25) * 100) + '% of their affinity changes',
    ...isObject(j.relations) ? Object.entries(j.relations).map(([k, v]) => (v >= 0 ? 'Friends with ' : 'Against ') + local(k) + ' (' + v + ')') : []
  ]),
  battle: j => card('Battle', [
    j.start !== undefined ? 'Starts on ' + eventText(j.start) : 'Starts with the start battle action',
    j.if !== undefined ? 'Only if ' + condText(j.if) : '',
    isObject(j.boss) ? 'Boss: ' + pretty(String(j.boss.npc || j.boss.entity || 'set')) : '',
    asList(j.enemies_spawn).length ? asList(j.enemies_spawn).filter(isObject).map(e => (e.count || 1) + ' × ' + pretty(String(e.npc || e.entity || '?'))).join(', ') : '',
    'Ends when ' + words(j.end_when || (j.boss ? 'boss_dead' : 'enemies_dead')),
    j.time_limit ? 'Time limit: ' + j.time_limit : ''
  ]),
  sequence: j => h`${isObject(j.tracks) ? Object.entries(j.tracks).map(([k, steps]) => card('Track ' + k, asList(steps).slice(0, 12).map(s => isObject(s) ? words(s.type) + (s.seconds !== undefined ? ' · ' + s.seconds + ' s' : '') : String(s)))) : ''}`
};

const HEAD = {bark: j => 'Barks', trigger: j => 'Triggers', relationship: j => 'Relationship profile', faction: j => M.textOf(j.name), battle: j => 'Battle', sequence: j => 'Cutscene'};
const MAP_LABEL = {faction: 'Relation', sequence: 'Track'};

export const hasKindForm = category => !!SIDES[category];

export function renderKindForm() {
  const f = current();
  const j = value(f);
  const el = $('#npcv');
  if (!withSchemas(f)) {
    put(el, h`<div class="npcf"><p class="mut">Loading the form…</p></div>`);
    return;
  }
  const root = SC.rootOf(f.category);
  if (!isObject(j) || !root) {
    put(el, h`<div class="npcf"><p class="mut">${isObject(j) ? 'There is no form for this kind of file.' : 'This file is not an object.'} Edit it as JSON.</p></div>`);
    return;
  }
  const old = $('.npcf', el);
  const y = old ? old.scrollTop : 0;
  put(el, h`<div class="npcf"><div class="in1"><div class="row wrap"><h1 class="nt">${(HEAD[f.category] && HEAD[f.category](j)) || f.short}</h1><span class="mono dim grow ell">${f.id}</span></div>
${canEdit(f) ? '' : h`<div class="warnb">${icon('lock')}<span>${f.note || 'This file cannot be changed.'}</span></div>`}
${F.problemLines({read: f}, [])}
${root.description ? h`<p class="mut nomargin">${root.description}</p>` : ''}
<section class="sform">${objectBody([], root, j, 0, {mapLabel: MAP_LABEL[f.category]})}</section>
${datalists()}
</div></div><aside class="npcr" id="sside">${SIDES[f.category](j, f)}${usedByPanel(f)}</aside>`);
  $('.npcf', el).scrollTop = y;
}

export function kindTyped() {
  const f = current();
  const j = value(f);
  const side = $('#sside');
  if (!isObject(j) || !side || !SIDES[f.category]) return;
  put(side, h`${SIDES[f.category](j, f)}${usedByPanel(f)}`);
}
