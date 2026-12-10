import * as F from './fields.js';
import {usedBy as indexedUsedBy} from './fileops.js';
import {readableId} from './keys.js';
import {actText, condText} from './logic.js';
import {plain} from './markup.js';
import * as M from './model.js';
import * as SC from './schema.js';
import {datalists, field, simple, withSchemas} from './sform.js';
import {S, canEdit, current, edit, gameReady, list, value} from './store.js';
import {$, asList, h, icon, isObject, on, pretty, put} from './util.js';

const QUEST = ['$schema', 'format', 'title', 'description', 'category', 'icon', 'giver', 'turn_in', 'requires', 'prerequisites', 'stages', 'rewards', 'choose_one', 'repeatable', 'fail_if', 'fail_when', 'time_limit', 'on_fail', 'retry', 'abandonable', 'on_abandon', 'hidden_until_started', 'auto_complete', 'track_on_start'];
const STAGE = ['key', 'journal', 'objectives', 'groups', 'order', 'sequential', 'on_complete', 'next', 'final', 'fail_if', 'fail_when', 'time_limit', 'on_fail'];
const BASE = ['key', 'type', 'label', 'count', 'required', 'optional', 'bonus', 'group', 'waypoint'];
const OBJ = {
  collect: [['item', 'item', 'Item or #tag'], ['consume', 'bool', 'Take them at the turn-in', false]],
  hand_in: [['item', 'item', 'Item or #tag'], ['npc', 'npc', 'To NPC']],
  kill: [['entity', 'item', 'Entity or #tag']],
  talk_to: [['npc', 'npc', 'NPC']],
  reach_node: [['dialogue', 'dialogue', 'Dialogue'], ['node', 'item', 'Node']],
  visit: [['dimension', 'item', 'Dimension'], ['structure', 'item', 'Structure'], ['biome', 'item', 'Biome'], ['position', 'json', 'Position']],
  advancement: [['advancement', 'item', 'Advancement']],
  craft: [['item', 'item', 'Item']],
  interact_block: [['block', 'item', 'Block'], ['npc', 'npc', 'NPC']],
  condition: [['condition', 'cond', 'Condition'], ['sticky', 'bool', 'Stays done once true', true]],
  custom: [['event', 'item', 'Event id']]
};
const SAY = {
  collect: o => 'Collect ' + (o.count || 1) + ' ' + pretty(String(o.item || 'items')),
  hand_in: o => 'Hand in ' + (o.count || 1) + ' ' + pretty(String(o.item || 'items')),
  kill: o => 'Defeat ' + (o.count || 1) + ' ' + pretty(String(o.entity || 'enemies')),
  talk_to: o => 'Talk to ' + pretty(String(o.npc || 'someone')),
  reach_node: () => 'Reach a point in a conversation',
  visit: o => 'Visit ' + pretty(String(o.structure || o.biome || o.dimension || 'a place')),
  advancement: o => 'Earn ' + pretty(String(o.advancement || 'an advancement')),
  craft: o => 'Craft ' + (o.count || 1) + ' ' + pretty(String(o.item || 'items')),
  interact_block: o => 'Use ' + pretty(String(o.block || 'a block')),
  condition: () => 'Meet a condition',
  custom: o => String(o.event || 'Do something')
};

const bare = t => String(t || '').replace(/^talkbox:/, '');
const stageSchema = () => SC.deref({$ref: 'quest#/$defs/stage'}).s.properties;
const props = () => SC.rootOf('quest').properties;

function objectiveLabel(o) {
  if (!isObject(o)) return 'JSON';
  const own = M.textOf(o.label);
  if (own) return plain(own).replace('{progress}', '0').replace('{required}', String(o.count || o.required || 1));
  const say = SAY[bare(o.type)];
  return say ? say(o) : bare(o.type).replace(/_/g, ' ') || 'Objective';
}

function typed(path, kind, k, label, v, def) {
  const p = [...path, k];
  if (kind === 'bool') return h`<div class="fl bottom">${F.checkField(label, p, v, def)}</div>`;
  if (kind === 'cond') return h`<div class="fl">${label}${F.condButton(p, v)}</div>`;
  if (kind === 'json') return h`<div class="fl">${label}${F.jsonButton(p, '', v)}</div>`;
  if (kind === 'npc' || kind === 'dialogue') return simple(p, {type: 'string'}, v, kind, label);
  return F.inputField(label, p, v, {placeholder: ''});
}

function waypoint(path, v) {
  const p = [...path, 'waypoint'];
  if (isObject(v)) return h`<div class="fl">Waypoint${F.jsonButton(p, '', v)}</div>`;
  const shown = Array.isArray(v) ? v.join(' ') : v || '';
  return h`<label class="fl">Waypoint<span class="act"><input class="in" data-a="svec" data-str="1" data-p="${F.P(p)}" value="${shown}" placeholder="an NPC id, or x y z" list="sdl-npc" autocomplete="off" spellcheck="false">${gameReady() ? h`<button class="btn sm" data-a="shere" data-p="${F.P(p)}" title="Where you stand in the game">Here</button>` : ''}</span><span class="help">Shown as a marker while this is open</span></label>`;
}

function objective(path, o, i, n, groups) {
  if (!isObject(o)) return h`<div class="scard">${F.jsonButton(path, 'Objective as JSON', o)}</div>`;
  const t = bare(o.type);
  const extra = OBJ[t] || [];
  const known = [...BASE, ...extra.map(x => x[0])];
  const parent = path.slice(0, -1);
  const types = Object.keys(OBJ);
  return h`<div class="scard qobj"><div class="sh"><b class="ell">${objectiveLabel(o)}</b><span class="grow"></span><button class="btn sm ic ghost" data-a="smove" data-p="${F.P(parent)}" data-i="${i}" data-d="-1" aria-label="Move up" title="Move up" ${i ? '' : h`disabled`}>&uarr;</button><button class="btn sm ic ghost" data-a="smove" data-p="${F.P(parent)}" data-i="${i}" data-d="1" aria-label="Move down" title="Move down" ${i < n - 1 ? '' : h`disabled`}>&darr;</button><button class="btn sm ic ghost" data-a="sdel" data-p="${F.P(path)}" aria-label="Remove" title="Remove">${icon('x')}</button></div>
<div class="g3"><label class="fl">Type<select class="sel" data-a="qType" data-p="${F.P(path)}">${types.map(x => h`<option value="${x}" ${x === t ? h`selected` : ''}>${x.replace(/_/g, ' ')}</option>`)}${types.includes(t) ? '' : h`<option selected>${String(o.type)}</option>`}</select></label>${F.inputField('Key', [...path, 'key'], o.key, {})}${F.inputField('How many', [...path, o.required !== undefined && o.count === undefined ? 'required' : 'count'], o.count ?? o.required, {kind: 'num', placeholder: '1'})}</div>
<div class="g2">${extra.map(([k, kind, label, def]) => typed(path, kind, k, label, o[k], def))}${F.inputField('Journal text', [...path, 'label'], o.label, {live: true, text: true, placeholder: objectiveLabel({...o, label: undefined}), help: '{progress} and {required} are filled in'})}${waypoint(path, o.waypoint)}${groups.length ? F.selectField('In group', [...path, 'group'], o.group, groups.map(g => [g, g]), {empty: 'none'}) : ''}<div class="fl bottom">${F.checkField('Optional', [...path, 'optional'], o.optional, o.bonus !== undefined)}</div></div>
${o.bonus !== undefined || o.optional === true ? field([...path, 'bonus'], SC.deref({$ref: 'quest#/$defs/objective'}).s.properties.bonus, o.bonus, 'bonus', 3).html : ''}
${M.unknown(o, known).length ? h`<div class="row wrap tight">${M.unknown(o, known).map(k => F.jsonButton([...path, k], k, o[k]))}</div>` : ''}</div>`;
}

function stage(st, i, n) {
  const path = ['stages', i];
  if (!isObject(st)) return h`<div class="scard">${F.jsonButton(path, 'Stage as JSON', st)}</div>`;
  const sp = stageSchema();
  const objs = Array.isArray(st.objectives) ? st.objectives : [];
  const groups = asList(st.groups).filter(isObject).map(g => g.key).filter(Boolean);
  const blocks = ['groups', 'on_complete', 'next', 'time_limit', 'on_fail'].map(k => field([...path, k], sp[k], st[k], k, 2));
  return h`<div class="scard qstage"><div class="sh"><b>Stage ${i + 1}</b><span class="mono dim ell">${st.key || ''}</span><span class="grow"></span><button class="btn sm ic ghost" data-a="smove" data-p="${F.P(['stages'])}" data-i="${i}" data-d="-1" aria-label="Move up" title="Move up" ${i ? '' : h`disabled`}>&uarr;</button><button class="btn sm ic ghost" data-a="smove" data-p="${F.P(['stages'])}" data-i="${i}" data-d="1" aria-label="Move down" title="Move down" ${i < n - 1 ? '' : h`disabled`}>&darr;</button><button class="btn sm ic ghost" data-a="sdel" data-p="${F.P(path)}" aria-label="Delete stage" title="Delete stage" ${n > 1 ? '' : h`disabled`}>${icon('trash')}</button></div>
<div class="g2">${F.inputField('Key', [...path, 'key'], st.key, {})}${F.selectField('Order', [...path, 'order'], st.order, [['any_order', 'Any order'], ['sequential', 'One after another']], {empty: 'Any order'})}</div>
${F.inputField('Journal while on this stage', [...path, 'journal'], st.journal, {live: true, text: true, placeholder: 'none', cls: 'full'})}
<div class="sbox"><div class="sh"><b>Objectives</b><span class="grow"></span><button class="btn sm ghost" data-a="qObj" data-i="${i}">${icon('plus')}Objective</button></div>${st.objectives !== undefined && !Array.isArray(st.objectives) ? F.jsonButton([...path, 'objectives'], 'objectives', st.objectives) : objs.length ? h`<div class="slist">${objs.map((o, k) => objective([...path, 'objectives', k], o, k, objs.length, groups))}</div>` : h`<p class="dim small nomargin">None. This stage only moves on through actions such as advance quest.</p>`}</div>
<div class="g2"><div class="fl">Quest fails when, during this stage${F.condButton([...path, st.fail_when !== undefined && st.fail_if === undefined ? 'fail_when' : 'fail_if'], st.fail_if ?? st.fail_when)}</div><div class="fl bottom">${F.checkField('Last stage: completes the quest', [...path, 'final'], st.final, false)}</div></div>
${blocks.filter(x => x.kind !== 'chip').map(x => x.html)}${blocks.some(x => x.kind === 'chip') ? h`<div class="chips">${blocks.filter(x => x.kind === 'chip').map(x => x.html)}</div>` : ''}
${M.unknown(st, STAGE).length ? h`<div class="row wrap tight">${M.unknown(st, STAGE).map(k => F.jsonButton([...path, k], k, st[k]))}</div>` : ''}</div>`;
}

const usedBy = f => indexedUsedBy(f);

function aside(j, f) {
  const stages = asList(j.stages).filter(isObject);
  const users = usedBy(f);
  return h`<div class="journal"><div class="jt">${plain(M.textOf(j.title)) || f.short}</div>${M.textOf(j.description) ? h`<p>${plain(M.textOf(j.description))}</p>` : ''}${stages.map((s, i) => h`<div class="js"><b>${i + 1}. ${s.key || ''}</b>${M.textOf(s.journal) ? h`<p>${plain(M.textOf(s.journal))}</p>` : ''}${asList(s.objectives).map(o => h`<div class="jo">${isObject(o) && o.optional ? '(optional) ' : ''}${objectiveLabel(o)}</div>`)}</div>`)}${j.rewards !== undefined ? h`<div class="js"><b>Rewards</b>${asList(j.rewards).map(a => h`<div class="jo">${actText(a)}</div>`)}</div>` : ''}</div>
<div class="says"><b>Who gives it</b><div>${j.giver ? pretty(String(j.giver)) : 'No giver: start it with the start quest action'}${j.turn_in && j.turn_in !== j.giver ? ', turned in to ' + pretty(String(j.turn_in)) : ''}</div>${j.prerequisites !== undefined ? h`<div>Only if ${condText(j.prerequisites)}</div>` : ''}</div>
<div class="says"><b>Used by</b>${users.length ? users.slice(0, 12).map(x => h`<button class="ti flat" data-a="open" data-k="${x.key}"><span class="ell">${x.short}</span><small>${x.category}</small></button>`) : h`<div class="dim">Nothing in these packs starts or checks it yet.</div>`}</div>`;
}

export function renderQuest() {
  const f = current();
  const j = value(f);
  const el = $('#npcv');
  if (!withSchemas(f)) {
    put(el, h`<div class="npcf"><p class="mut">Loading the form…</p></div>`);
    return;
  }
  if (!isObject(j)) {
    put(el, h`<div class="npcf"><p class="mut">This file is not an object. Edit it as JSON.</p></div>`);
    return;
  }
  const old = $('.npcf', el);
  const y = old ? old.scrollTop : 0;
  const p = props();
  const stages = Array.isArray(j.stages) ? j.stages : [];
  const cats = [...new Set(list('quest').map(x => value(x)).filter(isObject).map(x => x.category).filter(x => typeof x === 'string'))];
  const more = ['requires', 'repeatable', 'time_limit', 'choose_one', 'on_fail', 'on_abandon'].map(k => field([k], p[k], j[k], k, 1));
  put(el, h`<div class="npcf"><div class="in1"><div class="row wrap"><h1 class="nt">${M.textOf(j.title) || f.short}</h1><span class="mono dim grow ell">${f.id}</span></div>
${canEdit(f) ? '' : h`<div class="warnb">${icon('lock')}<span>${f.note || 'This file cannot be changed.'}</span></div>`}
${F.problemLines({read: f}, [], true)}
<section><h2>Quest</h2><div class="g2">${F.inputField('Title', ['title'], j.title, {live: true, text: true})}${F.inputField('Journal group', ['category'], j.category, {placeholder: 'main', list: 'qcats'})}${F.inputField('Description', ['description'], j.description, {live: true, text: true, placeholder: 'none', cls: 'full'})}${simple(['giver'], p.giver, j.giver, 'giver', 'Given by')}${simple(['turn_in'], p.turn_in, j.turn_in, 'turn_in', 'Turned in to')}${F.inputField('Toast icon item', ['icon'], j.icon, {placeholder: 'none'})}<div class="fl">Can start only if${F.condButton(['prerequisites'], j.prerequisites)}</div><div class="fl">Fails when${F.condButton([j.fail_when !== undefined && j.fail_if === undefined ? 'fail_when' : 'fail_if'], j.fail_if ?? j.fail_when)}</div></div>
<div class="row wrap topgap">${F.checkField('Turns in by itself when done', ['auto_complete'], j.auto_complete, false)}${F.checkField('Pinned to the screen on start', ['track_on_start'], j.track_on_start, true)}${F.checkField('Player can abandon it', ['abandonable'], j.abandonable, true)}${F.checkField('Can try again after failing', ['retry'], j.retry, true)}${F.checkField('Hidden until started', ['hidden_until_started'], j.hidden_until_started, false)}</div><datalist id="qcats">${cats.map(c => h`<option value="${c}">`)}</datalist></section>
<section><h2>Stages<span class="grow"></span><span class="dim small">${stages.length}</span></h2>${j.stages !== undefined && !Array.isArray(j.stages) ? F.jsonButton(['stages'], 'stages', j.stages) : h`<div class="slist">${stages.map((s, i) => stage(s, i, stages.length))}</div><button class="btn topgap" data-a="qStage">${icon('plus')}Stage</button>`}</section>
<section><h2>Rewards</h2>${field(['rewards'], p.rewards, j.rewards, 'rewards', 1, '').html}${more.filter(x => x.kind !== 'chip').map(x => x.html)}${more.some(x => x.kind === 'chip') ? h`<div class="chips">${more.filter(x => x.kind === 'chip').map(x => x.html)}</div>` : ''}</section>
${M.unknown(j, QUEST).length ? h`<section><h2>Other fields</h2><div class="row wrap tight">${M.unknown(j, QUEST).map(k => F.jsonButton([k], k, j[k]))}</div></section>` : ''}
${datalists()}
</div></div><aside class="npcr" id="qside">${aside(j, f)}</aside>`);
  $('.npcf', el).scrollTop = y;
}

export function questTyped() {
  const f = current();
  const j = value(f);
  const side = $('#qside');
  if (!isObject(j) || !side) return;
  put(side, aside(j, f));
  $('.nt').textContent = M.textOf(j.title) || f.short;
}

on({
  qStage: () => {
    const f = current();
    const j = value(f);
    const taken = new Set(asList(j.stages).filter(isObject).map(s => s.key));
    edit(f, M.listAdd(f, ['stages'], {key: readableId('', taken, 'stage'), journal: '', objectives: []}));
  },
  qObj: b => {
    const f = current();
    const i = Number(b.dataset.i);
    const taken = new Set(asList(value(f).stages).filter(isObject).flatMap(s => asList(s.objectives)).filter(isObject).map(o => o.key));
    edit(f, M.listAdd(f, ['stages', i, 'objectives'], {key: readableId('', taken, 'objective'), type: 'talk_to', npc: list('npc').length ? list('npc')[0].id : ''}));
  },
  qType: el => {
    const path = F.pathOf(el);
    const f = current();
    const o = M.at(value(f), path);
    if (!isObject(o)) return;
    const next = el.value;
    const keep = new Set([...BASE, ...(OBJ[next] || []).map(x => x[0])]);
    const drop = Object.keys(o).filter(k => !keep.has(k) && (OBJ[bare(o.type)] || []).some(x => x[0] === k));
    edit(f, [...M.setField(f, [...path, 'type'], next), ...drop.map(k => ({op: 'remove', path: [...path, k]}))]);
  }
});
