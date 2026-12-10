import * as F from './fields.js';
import {usedByPanel} from './fileops.js';
import * as J from './json.js';
import {readableId} from './keys.js';
import {condText} from './logic.js';
import * as M from './model.js';
import {canEdit, current, edit, value} from './store.js';
import {$, asList, h, icon, isObject, on, pretty, put, toast} from './util.js';

const TABLE = ['$schema', 'format', 'title', 'offers', 'affinity_prices', 'affinity_npc', 'reputation_prices'];
const OFFER = ['key', 'kind', 'costs', 'results', 'actions', 'description', 'if', 'show_locked', 'locked_hint', 'stock', 'restock', 'price_modifiers', 'affinity_prices', 'affinity_npc', 'reputation_prices'];
const PRICES = [['price_modifiers', 'Price changes'], ['affinity_prices', 'Prices by affinity'], ['affinity_npc', 'Affinity of NPC'], ['reputation_prices', 'Prices by reputation']];
const MAX = {costs: 3, results: 8};
const RESTOCK = [['never', 'Never'], ['daily', 'Every day'], ['weekly', 'Every week'], ['ticks', 'After some ticks']];

export const blankOffer = taken => ({key: readableId('', taken, 'offer'), costs: [{item: 'minecraft:emerald', count: 1}], results: ['minecraft:bread']});

function stackOf(v, tags) {
  if (typeof v === 'string') return {id: v, count: 1};
  if (!isObject(v)) return null;
  const keys = Object.keys(v);
  if (keys.some(k => !['item', 'tag', 'count'].includes(k))) return null;
  const count = v.count === undefined ? 1 : v.count;
  if (!Number.isInteger(count)) return null;
  if (typeof v.item === 'string' && v.tag === undefined) return {id: v.item, count};
  if (tags && typeof v.tag === 'string' && v.item === undefined) return {id: '#' + v.tag, count};
  return null;
}

function said(v) {
  const s = stackOf(v, true);
  if (s) return (s.count === 1 ? '' : s.count + ' ') + (s.id.startsWith('#') ? 'any ' : '') + pretty(s.id);
  if (isObject(v) && typeof v.item === 'string') return (Number.isInteger(v.count) && v.count !== 1 ? v.count + ' ' : '') + pretty(v.item) + ' (special)';
  if (isObject(v) && typeof v.antcoins === 'number') return v.antcoins + ' Antcoins';
  if (isObject(v) && typeof v.currency === 'string') return v.amount + ' ' + pretty(v.currency);
  return 'something';
}

function stackRow(path, v, i, which) {
  const s = stackOf(v, which === 'costs');
  const del = h`<button class="btn sm ic ghost" data-a="trDelStack" data-p="${F.P(path)}" aria-label="Remove" title="Remove">${icon('x')}</button>`;
  if (!s) return h`<div class="trrow">${F.jsonButton(path, isObject(v) && (v.currency !== undefined || v.antcoins !== undefined) ? 'Currency' : 'Item', v)}${del}</div>`;
  return h`<div class="trrow"><input class="in mono" data-a="trItem" data-w="${which}" data-p="${F.P(path)}" value="${s.id}" placeholder="${which === 'costs' ? 'minecraft:emerald or #tag' : 'minecraft:bread'}" aria-label="Item ${i + 1}" autocomplete="off" spellcheck="false"><input class="in trn" data-a="trCount" data-w="${which}" data-p="${F.P(path)}" value="${s.count}" inputmode="numeric" aria-label="Count ${i + 1}" autocomplete="off">${del}</div>`;
}

function stacks(base, which, v, label) {
  const path = [...base, which];
  if (v !== undefined && !Array.isArray(v) && typeof v !== 'string' && !isObject(v)) return h`<div class="fl">${label}${F.jsonButton(path, '', v)}</div>`;
  const lone = v !== undefined && !Array.isArray(v);
  const list = asList(v);
  return h`<div class="fl"><span class="row">${label}<button class="btn sm ghost right" data-a="trAddStack" data-w="${which}" data-p="${F.P(path)}" ${list.length >= MAX[which] ? h`disabled` : ''}>${icon('plus')}Add</button></span>${list.map((x, i) => stackRow(lone ? path : [...path, i], x, i, which))}${list.length ? '' : h`<span class="help">${which === 'costs' ? 'Nothing yet. An offer needs at least one cost.' : 'Nothing. Fine when the offer runs actions instead.'}</span>`}</div>`;
}

function stock(base, s) {
  const path = [...base, 'stock'];
  const odd = s !== undefined && s !== 'unlimited' && !Number.isInteger(s) && !(isObject(s) && Number.isInteger(s.limit) && Object.keys(s).every(k => k === 'limit' || k === 'scope') && (s.scope === undefined || s.scope === 'per_player' || s.scope === 'global'));
  if (odd) return h`<div class="fl">Stock${F.jsonButton(path, '', s)}</div>`;
  const limit = Number.isInteger(s) ? s : isObject(s) ? s.limit : '';
  const global = isObject(s) && s.scope === 'global';
  return h`<label class="fl">Stock<input class="in" data-a="trStock" data-p="${F.P(base)}" value="${limit}" placeholder="unlimited" inputmode="numeric" autocomplete="off"></label>${limit === '' ? '' : h`<label class="fl">Counted<select class="sel" data-a="trStock" data-p="${F.P(base)}" data-scope="1"><option value="per_player" ${global ? '' : h`selected`}>for each player</option><option value="global" ${global ? h`selected` : ''}>for everyone together</option></select></label>`}`;
}

function restock(base, r) {
  const path = [...base, 'restock'];
  const ticks = Number.isInteger(r);
  if (r !== undefined && !ticks && !['never', 'daily', 'weekly'].includes(r)) return h`<div class="fl">Restock${F.jsonButton(path, '', r)}</div>`;
  const shown = ticks ? 'ticks' : r || 'never';
  return h`<label class="fl">Restock<select class="sel" data-a="trRestock" data-p="${F.P(base)}">${RESTOCK.map(([k, l]) => h`<option value="${k}" ${k === shown ? h`selected` : ''}>${l}</option>`)}</select></label>${ticks ? F.inputField('Ticks after the first purchase', path, r, {kind: 'num'}) : ''}`;
}

function offerCard(o, i, n) {
  const base = ['offers', i];
  if (!isObject(o)) return h`<div class="trcard">${F.jsonButton(base, 'Offer ' + (i + 1), o)}</div>`;
  const sell = o.kind === 'sell';
  const more = M.unknown(o, OFFER);
  return h`<div class="trcard" data-i="${i}"><div class="row wrap"><span class="seg"><button data-a="trKind" data-i="${i}" data-v="buy" aria-pressed="${sell ? 'false' : 'true'}">Buy</button><button data-a="trKind" data-i="${i}" data-v="sell" aria-pressed="${sell ? 'true' : 'false'}">Sell</button></span><span class="grow"></span><button class="btn sm ic ghost" data-a="trMove" data-i="${i}" data-to="${i - 1}" aria-label="Move up" title="Move up" ${i ? '' : h`disabled`}>&uarr;</button><button class="btn sm ic ghost" data-a="trMove" data-i="${i}" data-to="${i + 1}" aria-label="Move down" title="Move down" ${i < n - 1 ? '' : h`disabled`}>&darr;</button><button class="btn sm ic ghost" data-a="trCopy" data-i="${i}" aria-label="Duplicate" title="Duplicate">${icon('copy')}</button><button class="btn sm ic ghost" data-a="trDel" data-i="${i}" aria-label="Delete" title="Delete">${icon('trash')}</button></div>
${F.problemLines({read: current()}, base)}
<div class="g2">${stacks(base, 'costs', o.costs, sell ? 'Player hands over' : 'Player pays')}${stacks(base, 'results', o.results, sell ? 'Player gets for it' : 'Player gets')}</div>
<div class="g3">${stock(base, o.stock)}${restock(base, o.restock)}</div>
<div class="g2">${F.inputField('Key', [...base, 'key'], o.key, {help: 'Bought stock is saved under it. Keep it once players have bought.'})}${F.inputField('Description', [...base, 'description'], o.description, {live: true, text: true, placeholder: 'none'})}</div>
<div class="g2"><div class="fl">Only when${F.condButton([...base, 'if'], o.if)}</div>${o.if === undefined ? '' : h`<div class="fl bottom">${F.checkField('Show it greyed out until then', [...base, 'show_locked'], o.show_locked, false)}</div>`}${o.show_locked === true ? F.inputField('Hint on the greyed out offer', [...base, 'locked_hint'], o.locked_hint, {live: true, text: true, placeholder: 'none', cls: 'full'}) : ''}</div>
${F.actionsSection('Runs for each one bought', [...base, 'actions'], o.actions)}
<div class="row wrap tight">${PRICES.map(([k, l]) => F.jsonButton([...base, k], l, o[k]))}${more.map(k => F.jsonButton([...base, k], k, o[k]))}</div></div>`;
}

function aside(j) {
  const offers = Array.isArray(j.offers) ? j.offers.filter(isObject) : [];
  return h`<b>What players see</b><div class="trprev"><div class="trtitle">${M.textOf(j.title) || 'Trade'}</div>${offers.length ? offers.map(o => h`<div class="trline ${o.if === undefined ? '' : 'dim'}"><span>${asList(o.costs).map(said).join(' + ')}</span><span class="mut">&rarr;</span><span>${asList(o.results).length ? asList(o.results).map(said).join(' + ') : 'actions'}</span>${o.if === undefined ? '' : h`<small>only when ${condText(o.if)}</small>`}</div>`) : h`<p class="mut nomargin">No offers yet.</p>`}</div><p class="mut nomargin">Open it from a dialogue: a choice or then with the target <span class="mono">@trade:${current().id}</span>.</p><p class="dim nomargin">Saving a shop needs permission to change powerful content, because it hands out items.</p>${usedByPanel(current())}`;
}

export function renderTrade() {
  const f = current();
  const j = value(f);
  const el = $('#npcv');
  if (!isObject(j)) {
    put(el, h`<div class="npcf"><p class="mut">This file is not an object. Edit it as JSON.</p></div>`);
    return;
  }
  const old = $('.npcf', el);
  const y = old ? old.scrollTop : 0;
  const offers = j.offers;
  const list = Array.isArray(offers) ? offers : [];
  const extra = [...PRICES.filter(([k]) => k !== 'price_modifiers' && j[k] !== undefined).map(([k, l]) => F.jsonButton([k], l, j[k])), ...M.unknown(j, TABLE).map(k => F.jsonButton([k], k, j[k]))];
  put(el, h`<div class="npcf"><div class="in1"><div class="row wrap"><h1 class="nt">${M.textOf(j.title) || f.short}</h1><span class="mono dim grow ell">${f.id}</span></div>
${canEdit(f) ? '' : h`<div class="warnb">${icon('lock')}<span>${f.note || 'This file cannot be changed.'}</span></div>`}
${F.problemLines({read: f}, [], true)}
<section><h2>Shop</h2><div class="g2">${F.inputField('Title at the top', ['title'], j.title, {live: true, text: true, placeholder: 'none'})}</div>${extra.length ? h`<div class="row wrap tight topgap">${extra}</div>` : ''}</section>
<section><h2>Offers<span class="grow"></span><span class="dim small">${list.length} of 64</span></h2>${offers !== undefined && !Array.isArray(offers) ? F.jsonButton(['offers'], 'offers', offers) : h`<div class="trlist">${list.map((o, i) => offerCard(o, i, list.length))}</div><button class="btn topgap" data-a="trAdd" ${list.length >= 64 ? h`disabled` : ''}>${icon('plus')}Offer</button>`}</section>
</div></div><aside class="npcr" id="trside">${aside(j)}</aside>`);
  $('.npcf', el).scrollTop = y;
}

export function tradeTyped() {
  const j = value(current());
  const side = $('#trside');
  if (!isObject(j) || !side) return;
  put(side, aside(j));
  $('.nt').textContent = M.textOf(j.title) || current().short;
}

const takenKeys = j => new Set(asList(j.offers).filter(isObject).map(o => o.key));

function changeStack(el, next) {
  const path = F.pathOf(el);
  return F.setAt(F.contextFor(path), path, next);
}

const stackValue = (old, id, count) => typeof old === 'string' && count === 1 ? id : {[id.startsWith('#') ? 'tag' : 'item']: id.replace(/^#/, ''), ...count !== 1 || isObject(old) && old.count !== undefined ? {count} : {}};

const removeStack = path => edit(current(), [{op: 'remove', path}]);

on({
  trAdd: () => {
    const f = current();
    const j = value(f);
    const n = asList(j.offers).length;
    if (edit(f, M.listAdd(f, ['offers'], blankOffer(takenKeys(j))))) {
      const card = $('.trcard[data-i="' + n + '"]');
      if (card) card.scrollIntoView({block: 'nearest'});
    }
  },
  trDel: b => {
    const i = Number(b.dataset.i);
    edit(current(), [{op: 'remove', path: ['offers', i]}]);
  },
  trCopy: b => {
    const f = current();
    const i = Number(b.dataset.i);
    const j = value(f);
    const o = j.offers[i];
    const named = isObject(o) && typeof o.key === 'string' ? [{op: 'text', path: ['offers', i + 1, 'key'], text: readableId(o.key, takenKeys(j), 'offer')}] : [];
    edit(f, [{op: 'insert', path: ['offers'], index: i + 1, value: new J.Raw(M.rawAt(f, ['offers', i]))}, ...named]);
  },
  trMove: b => {
    const f = current();
    const from = Number(b.dataset.i);
    const to = Number(b.dataset.to);
    if (to < 0 || to >= value(f).offers.length) return;
    edit(f, [{op: 'move', path: ['offers'], from, to}]);
    const again = $('.trcard[data-i="' + to + '"] [data-a=trMove][data-to="' + (to + (to < from ? -1 : 1)) + '"]');
    if (again && !again.disabled) again.focus();
  },
  trKind: b => {
    const i = Number(b.dataset.i);
    F.setAt(F.contextFor(['offers', i, 'kind']), ['offers', i, 'kind'], b.dataset.v === 'sell' ? 'sell' : undefined);
  },
  trItem: el => {
    const path = F.pathOf(el);
    const id = el.value.trim();
    const old = M.at(value(current()), path);
    if (!id) {
      removeStack(path);
      return;
    }
    if (id.startsWith('#') && el.dataset.w !== 'costs') {
      el.setAttribute('aria-invalid', 'true');
      toast('A shop gives exact items. Tags only work for what the player pays.');
      return;
    }
    if (!/^#?([a-z0-9_.-]+:)?[a-z0-9_./-]+$/.test(id)) {
      el.setAttribute('aria-invalid', 'true');
      toast('"' + id + '" is not an item id. Use a to z, 0 to 9 and _ . - / like minecraft:emerald.');
      return;
    }
    el.setAttribute('aria-invalid', 'false');
    const s = stackOf(old, true) || {count: 1};
    changeStack(el, stackValue(old, id, s.count));
  },
  trCount: el => {
    const path = F.pathOf(el);
    const n = Number(el.value.trim());
    if (!Number.isInteger(n) || n < 1 || n > 4096) {
      el.setAttribute('aria-invalid', 'true');
      toast('A count is a whole number from 1 to 4096.');
      return;
    }
    el.setAttribute('aria-invalid', 'false');
    const old = M.at(value(current()), path);
    const s = stackOf(old, true);
    if (s && s.count !== n) changeStack(el, stackValue(old, s.id, n));
  },
  trAddStack: b => {
    const f = current();
    const path = F.pathOf(b);
    const which = b.dataset.w;
    if (asList(M.at(value(f), path)).length >= MAX[which]) return;
    edit(f, M.listAdd(f, path, which === 'costs' ? {item: 'minecraft:emerald', count: 1} : 'minecraft:bread'));
  },
  trDelStack: b => removeStack(F.pathOf(b)),
  trStock: el => {
    const base = F.pathOf(el);
    const card = el.closest('.trcard');
    const text = $('[data-a=trStock]:not([data-scope])', card).value.trim();
    const scope = $('[data-scope]', card);
    const path = [...base, 'stock'];
    const ctx = F.contextFor(path);
    if (!text) return F.setAt(ctx, path, undefined);
    const n = Number(text);
    if (!Number.isInteger(n) || n < 1 || n > 1000000) {
      el.setAttribute('aria-invalid', 'true');
      toast('Stock is a whole number from 1 to 1000000, or empty for unlimited.');
      return;
    }
    el.setAttribute('aria-invalid', 'false');
    return F.setAt(ctx, path, scope && scope.value === 'global' ? {limit: n, scope: 'global'} : n);
  },
  trRestock: el => {
    const path = [...F.pathOf(el), 'restock'];
    const ctx = F.contextFor(path);
    F.setAt(ctx, path, el.value === 'never' ? undefined : el.value === 'ticks' ? 24000 : el.value);
  }
});
