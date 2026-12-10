import {ask} from './dialogs.js';
import * as F from './fields.js';
import {usedByPanel} from './fileops.js';
import {readableId} from './keys.js';
import * as M from './model.js';
import * as SC from './schema.js';
import {datalists, objectBody, placeList, withSchemas} from './sform.js';
import {S, canEdit, current, edit, gameHint, gameReady, list, value, winner} from './store.js';
import {$, asList, h, icon, isObject, on, pretty, put} from './util.js';

const NPC = ['$schema', 'format', 'name', 'title', 'unknown_name', 'name_known', 'speaker', 'dialogue', 'barks', 'behavior', 'appearance', 'variants', 'visible_to', 'auto_bind', 'relationship', 'combat', 'mount', 'pet', 'backpack', 'curios'];
const MORE = ['relationship', 'combat', 'mount', 'pet', 'backpack', 'curios', 'auto_bind'];
const LOOK = ['model', 'entity_type', 'skin', 'slim_arms', 'pose', 'equipment', 'scale', 'nameplate_visible', 'show_marker', 'show_armor'];
const BEHAVIOR = ['idle', 'interaction_range', 'invulnerable', 'freeze_ai_while_talking', 'look_at_player', 'wander_radius'];
const VARIANT = ['id', 'when', 'priority', 'name', 'title', 'dialogue', 'appearance'];
const SLOTS = [['mainhand', 'Main hand'], ['offhand', 'Off hand'], ['head', 'Head'], ['chest', 'Chest'], ['legs', 'Legs'], ['feet', 'Feet']];
const IDLE = ['stand', 'wander', 'patrol', 'sit', 'sleep', 'vanilla'];

const inherited = v => v === undefined || v === null || v === '' ? 'none' : (typeof v === 'object' ? 'set' : String(v)) + ' (from the NPC)';

function slot(base, name, label, eq, own) {
  const v = isObject(eq) ? eq[name] : undefined;
  const path = [...base, 'appearance', 'equipment', name];
  if (v === null) return h`<div class="slot"><span>${label}</span>${F.jsonButton(path, 'removed', v)}</div>`;
  if (isObject(v) && typeof v.item !== 'string' || Array.isArray(v) || typeof v === 'number' || typeof v === 'boolean') return h`<div class="slot"><span>${label}</span>${F.jsonButton(path, '', v)}</div>`;
  const obj = isObject(v);
  return h`<label class="slot"><span>${label}</span><span class="act"><input class="in" data-a="set" data-kind="text" data-p="${F.P(obj ? [...path, 'item'] : path)}" ${obj ? h`data-keep="1"` : ''} value="${obj ? v.item : v || ''}" placeholder="${own ? 'from the NPC' : 'empty'}" autocomplete="off" spellcheck="false">${obj ? h`<button class="btn ic sm" data-a="json" data-p="${F.P(path)}" aria-label="${label} as JSON" title="Count and components, as JSON">${icon('file')}</button>` : ''}</span></label>`;
}

function dialogueField(base, v, from) {
  const path = [...base, 'dialogue'];
  if (isObject(v) && typeof v.template === 'string') {
    const t = winner('template', M.fullIdOf(v.template, current()));
    const params = isObject(v.params) ? v.params : {};
    const decl = t && isObject(value(t)) && isObject(value(t).params) ? value(t).params : {};
    const missing = Object.keys(decl).filter(k => !Object.keys(params).includes(k));
    return h`<div class="full banner"><div class="row"><span class="grow">Built from the template <span class="mono">${v.template}</span></span>${t ? h`<button class="btn sm" data-a="open" data-k="${t.key}" data-inst="${current().key + path.join('.')}">Open template</button>` : ''}<button class="btn sm ic ghost" data-a="json" data-p="${F.P(path)}" aria-label="Dialogue as JSON" title="As JSON">${icon('file')}</button></div><div class="g2">${Object.keys(params).map(k => {
      const p = [...path, 'params', k];
      return typeof params[k] === 'string' ? F.inputField(k, p, params[k], {live: true, text: true, help: helpOf(decl[k])}) : typeof params[k] === 'number' ? F.inputField(k, p, params[k], {kind: 'num', help: helpOf(decl[k])}) : typeof params[k] === 'boolean' ? h`<div class="fl bottom">${F.checkField(k, p, params[k], false)}</div>` : h`<div class="fl">${k}${F.jsonButton(p, '', params[k])}</div>`;
    })}</div>${missing.length ? h`<div class="fnote">Not set: ${missing.join(', ')}</div>` : ''}</div>`;
  }
  if (v !== undefined && v !== null && typeof v !== 'string') return h`<div class="fl">Dialogue${F.jsonButton(path, '', v)}</div>`;
  const ids = list('dialogue').map(x => x.id);
  const ns = current().ns + ':';
  const shown = typeof v === 'string' && !v.includes(':') ? [[v, v], ...ids.filter(x => x !== ns + v).map(x => [x, x])] : ids.map(x => [x, x]);
  const at = v || (typeof from === 'string' ? from : '');
  const target = at ? winner('dialogue', M.fullIdOf(at, current())) : null;
  return h`<div class="fl"><span>Dialogue</span><span class="act"><select class="sel" data-a="set" data-p="${F.P(path)}" aria-label="Dialogue"><option value="">${from !== undefined ? inherited(from) : 'none'}</option>${shown.map(([k, l]) => h`<option value="${k}" ${k === v ? h`selected` : ''}>${l}</option>`)}${v && !shown.some(x => x[0] === v) ? h`<option value="${v}" selected>${v}</option>` : ''}</select>${target ? h`<button class="btn" data-a="open" data-k="${target.key}">Open</button>` : ''}</span></div>`;
}

const helpOf = d => isObject(d) && typeof d.description === 'string' ? d.description : '';

function plateName(j, variant) {
  const name = S.met || j.unknown_name === undefined ? variant && variant.name !== undefined ? variant.name : j.name : j.unknown_name;
  return M.textOf(name);
}
const plateTitle = (j, variant) => M.textOf(variant && variant.title !== undefined ? variant.title : j.title);

export function renderNpc() {
  const f = current();
  const j = value(f);
  const el = $('#npcv');
  if (!isObject(j)) {
    put(el, h`<div class="npcf"><p class="mut">This file is not an object. Edit it as JSON.</p></div>`);
    return;
  }
  const old = $('.npcf', el);
  const y = old ? old.scrollTop : 0;
  const variants = Array.isArray(j.variants) ? j.variants : [];
  if (S.variant >= variants.length || S.variant >= 0 && !isObject(variants[S.variant])) S.variant = -1;
  const v = S.variant >= 0 ? variants[S.variant] : null;
  const base = v ? ['variants', S.variant] : [];
  const from = v || j;
  const ap = isObject(j.appearance) ? j.appearance : {};
  const look = v ? isObject(v.appearance) ? v.appearance : {} : ap;
  const b = isObject(j.behavior) ? j.behavior : {};
  const oddLook = from.appearance !== undefined && !isObject(from.appearance);
  const speakers = S.speakers.map(s => [s.id, s.name ? s.name + ' (' + s.id + ')' : s.id]);
  const P = (...k) => [...base, ...k];
  const live = gameReady();
  const hint = gameHint();
  const name = plateName(j, v);
  const title = plateTitle(j, v);
  const ready = withSchemas(f);
  const names = variants.map((x, i) => isObject(x) ? typeof x.id === 'string' ? x.id : 'variant ' + (i + 1) : 'JSON');
  put(el, h`<div class="npcf"><div class="in1"><div class="row wrap"><h1 class="nt">${M.textOf(j.name) || f.short}</h1><span class="mono dim grow ell">${f.id}</span><span class="seg wrapseg"><button data-a="variant" data-i="-1" aria-pressed="${v ? 'false' : 'true'}">Always</button>${names.map((n, i) => h`<button data-a="variant" data-i="${i}" aria-pressed="${S.variant === i ? 'true' : 'false'}" ${isObject(variants[i]) ? '' : h`disabled`}>${n}</button>`)}</span><button class="btn sm ghost" data-a="addVariant">${icon('plus')}Variant</button></div>
${canEdit(f) ? '' : h`<div class="warnb">${icon('lock')}<span>${f.note || 'This file cannot be changed.'}</span></div>`}
${F.problemLines({read: f}, [])}
${v ? h`<div class="banner"><div class="row"><span class="mut nowrap">Used when</span>${F.condButton(P('when'), v.when)}</div><div class="g2">${F.inputField('Priority', P('priority'), v.priority, {kind: 'num', placeholder: '0'})}<div class="fl bottom"><button class="btn sm right" data-a="delVariant">Delete this variant</button></div></div><span class="mut">Only what you fill in changes. Empty fields come from the NPC.</span></div>` : ''}
<section><h2>Who it is</h2><div class="g2">${F.inputField('Name', P('name'), from.name, {live: true, text: true, placeholder: v ? inherited(M.textOf(j.name)) : ''})}${F.inputField('Title under the name', P('title'), from.title, {live: true, text: true, placeholder: v ? inherited(M.textOf(j.title)) : 'none'})}${v ? '' : [F.inputField('Name before it is known', P('unknown_name'), j.unknown_name, {live: true, text: true, placeholder: 'none'}), h`<div class="fl">Name is known when${F.condButton(['name_known'], j.name_known)}</div>`]}</div></section>
<section><h2>What it says</h2><div class="g2">${dialogueField(base, from.dialogue, v ? j.dialogue : undefined)}${v ? '' : [F.selectField('Speaker', ['speaker'], j.speaker, speakers, {empty: 'none'}), F.selectField('Barks', ['barks'], j.barks, list('bark').map(x => [x.id, x.id]), {empty: 'none'}), h`<div class="fl">Visible to players when${F.condButton(['visible_to'], j.visible_to)}</div>`]}</div></section>
<section><h2>How it looks</h2>${oddLook ? F.jsonButton(P('appearance'), 'appearance', from.appearance) : h`<div class="g2">${F.inputField('Skin texture or player name', P('appearance', 'skin'), look.skin, {media: 'png', hint: 'entity', placeholder: v ? inherited(ap.skin) : 'default player skin'})}${F.inputField('Blockbench model', P('appearance', 'model'), look.model, {placeholder: v ? inherited(ap.model) : 'none'})}${F.inputField('Disguise as entity', P('appearance', 'entity_type'), look.entity_type, {placeholder: v ? inherited(ap.entity_type) : 'none'})}${F.selectField('Pose', P('appearance', 'pose'), look.pose, S.catalog.poses.map(p => [p, p]), {empty: v ? inherited(ap.pose || 'stand') : 'stand (default)'})}${F.inputField('Scale', P('appearance', 'scale'), look.scale, {kind: 'num', placeholder: v ? inherited(ap.scale ?? '1.0') : '1.0'})}<div class="fl bottom">${F.checkField('Slim arms', P('appearance', 'slim_arms'), look.slim_arms, v ? ap.slim_arms === true : false)}${F.checkField('Show the name above the head', P('appearance', 'nameplate_visible'), look.nameplate_visible, v ? ap.nameplate_visible !== false : true)}</div></div>${M.unknown(look, LOOK).map(k => F.jsonButton(P('appearance', k), k, look[k]))}`}</section>
${oddLook ? '' : h`<section><h2>Equipment</h2>${look.equipment !== undefined && !isObject(look.equipment) ? F.jsonButton(P('appearance', 'equipment'), 'equipment', look.equipment) : h`<div class="g2">${SLOTS.map(([k, l]) => slot(base, k, l, look.equipment, v && isObject(ap.equipment) && ap.equipment[k] !== undefined))}</div>`}</section>`}
${v ? '' : h`<section><h2>Behavior<span class="grow"></span>${j.behavior !== undefined ? h`<button class="btn sm ghost" data-a="json" data-p="${F.P(['behavior'])}">As JSON</button>` : ''}</h2>${j.behavior !== undefined && !isObject(j.behavior) ? F.jsonButton(['behavior'], 'behavior', j.behavior) : h`<div class="g3">${F.selectField('Idle', ['behavior', 'idle'], b.idle, IDLE.map(x => [x, x]), {empty: 'stand (default)'})}${F.inputField('Talk distance in blocks', ['behavior', 'interaction_range'], b.interaction_range, {kind: 'num', placeholder: '4.0'})}${F.inputField('Wander radius', ['behavior', 'wander_radius'], b.wander_radius, {kind: 'num', placeholder: '0'})}</div><div class="row wrap topgap">${F.checkField("Can't be hurt", ['behavior', 'invulnerable'], b.invulnerable, true)}${F.checkField('Stands still while talking', ['behavior', 'freeze_ai_while_talking'], b.freeze_ai_while_talking, true)}${F.checkField('Looks at the player', ['behavior', 'look_at_player'], b.look_at_player, true)}</div>${ready ? h`<div class="sform topgap">${objectBody(['behavior'], SC.deref({$ref: 'npc#/$defs/behavior'}).s, b, 1, {skip: BEHAVIOR, mapLabel: 'Place'})}</div>` : h`<p class="mut">Loading more fields…</p>`}`}</section>`}
${v || !ready ? '' : h`<section><h2>Friends, fights and gear</h2><div class="sform">${objectBody([], SC.rootOf('npc'), j, 0, {only: MORE})}</div></section>`}
${(v ? M.unknown(v, VARIANT) : M.unknown(j, NPC)).length || !v && !ready && MORE.some(k => j[k] !== undefined) ? h`<section><h2>Other fields</h2><div class="sec topgap">${!v && !ready ? MORE.filter(k => j[k] !== undefined).map(k => F.jsonButton([k], k, j[k])) : ''}${(v ? M.unknown(v, VARIANT) : M.unknown(j, NPC)).map(k => F.jsonButton(P(k), k, from[k]))}</div></section>` : ''}
${ready ? h`${datalists()}${placeList(j)}` : ''}
</div></div><aside class="npcr"><div class="row"><b class="grow">Name plate</b>${j.unknown_name !== undefined ? h`<span class="seg"><button data-a="met" data-v="0" aria-pressed="${S.met ? 'false' : 'true'}">Before meeting</button><button data-a="met" data-v="1" aria-pressed="${S.met ? 'true' : 'false'}">After</button></span>` : ''}</div><div class="platebox"><div class="plate"><span id="platen">${name}</span><small id="platet">${title}</small></div></div><div class="act"><button class="btn grow center" data-a="summon" ${live ? '' : h`disabled title="${hint}"`}>${icon('play')}Summon in game</button><button class="btn" data-a="talk" ${live ? '' : h`disabled title="${hint}"`}>Talk to it</button></div>${live ? '' : h`<p class="mut nomargin">${hint}.</p>`}${isObject(j.auto_bind) && typeof j.auto_bind.entity_type === 'string' ? h`<div class="says">Every <b>${pretty(j.auto_bind.entity_type)}</b>${typeof j.auto_bind.tag === 'string' ? h` with the tag <span class="mono in">${j.auto_bind.tag}</span>` : ''}${typeof j.auto_bind.name === 'string' ? h` named <b>${j.auto_bind.name}</b>` : ''} becomes this NPC.</div>` : ''}${usedByPanel(f)}</aside>`);
  $('.npcf', el).scrollTop = y;
}

export function liveNames() {
  const j = value(current());
  if (!isObject(j) || !$('#platen')) return;
  const v = S.variant >= 0 && Array.isArray(j.variants) ? j.variants[S.variant] : null;
  $('#platen').textContent = plateName(j, v);
  $('#platet').textContent = plateTitle(j, v);
  $('.nt').textContent = M.textOf(j.name) || current().short;
}

on({
  variant: b => {
    S.variant = Number(b.dataset.i);
    renderNpc();
    const again = $('#npcv [data-a=variant][data-i="' + S.variant + '"]');
    if (again) again.focus();
  },
  met: b => {
    S.met = b.dataset.v === '1';
    renderNpc();
    const again = $('#npcv [data-a=met][data-v="' + (S.met ? 1 : 0) + '"]');
    if (again) again.focus();
  },
  addVariant: async () => {
    const f = current();
    const j = value(f);
    const taken = new Set(asList(j.variants).filter(isObject).map(x => x.id));
    const id = await ask({title: 'New variant', ok: 'Add', input: {label: 'Id', value: readableId('', taken, 'variant')}, body: h`<p>A variant changes the NPC while its condition passes.</p>`, check: x => !/^[A-Za-z0-9_\-./]+$/.test(x) ? 'Use letters, digits, _ - . and /' : taken.has(x) ? 'There is already a variant with this id' : ''});
    if (id === null || current() !== f) return;
    const n = Array.isArray(j.variants) ? j.variants.length : 0;
    if (edit(f, M.listAdd(f, ['variants'], {id, when: {type: 'talkbox:flag', flag: 'global.flag'}}))) {
      S.variant = n;
      renderNpc();
    }
  },
  delVariant: () => {
    const i = S.variant;
    const n = value(current()).variants.length;
    S.variant = -1;
    edit(current(), [{op: 'remove', path: n === 1 ? ['variants'] : ['variants', i]}]);
  }
});
