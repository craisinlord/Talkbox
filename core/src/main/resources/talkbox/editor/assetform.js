import * as F from './fields.js';
import {api} from './api.js';
import {ask, doSave} from './dialogs.js';
import {usedByPanel} from './fileops.js';
import * as SC from './schema.js';
import {objectBody, withSchemas} from './sform.js';
import {canEdit, current, dirty, gameHint, gameReady, value} from './store.js';
import {$, h, isObject, on, put, toast} from './util.js';

const images = new Map();

function textures(value, theme) {
  const found = new Set();
  const walk = item => {
    if (typeof item === 'string') {
      const resolved = item.startsWith('#') && isObject(theme.textures) ? theme.textures[item.slice(1)] : item;
      if (typeof resolved === 'string' && resolved.endsWith('.png') && /^[a-z0-9_.-]+:(talkbox|textures)\/[a-z0-9_./-]+\.png$/.test(resolved)) found.add(resolved);
    } else if (Array.isArray(item)) item.forEach(walk);
    else if (isObject(item)) Object.values(item).forEach(walk);
  };
  walk(value);
  return [...found].slice(0, 6);
}

const SCALE = 3;
const pathOf = id => id.replace(':', '/');

function insets(v) {
  const n = x => Number.isFinite(x) ? Math.max(0, x) : 0;
  if (Number.isFinite(v)) return [v, v, v, v].map(n);
  if (Array.isArray(v) && v.length === 2) return [v[1], v[0], v[1], v[0]].map(n);
  if (Array.isArray(v) && v.length === 4) return [v[1], v[2], v[3], v[0]].map(n);
  if (isObject(v)) return [v.top, v.right, v.bottom, v.left].map(n);
  return [0, 0, 0, 0];
}

function sizeOf(v, image) {
  if (Number.isFinite(v)) return [v, v];
  if (Array.isArray(v) && v.length === 2 && v.every(Number.isFinite)) return v;
  return [image.w, image.h];
}

function resolve(id, theme) {
  if (typeof id !== 'string') return null;
  const found = id.startsWith('#') && isObject(theme.textures) ? theme.textures[id.slice(1)] : id;
  return typeof found === 'string' && found.endsWith('.png') ? found : null;
}

function nineSlices(json) {
  return [['box', 'Box'], ['name_plate', 'Name plate']].map(([key, name]) => {
    const part = json[key];
    const texture = resolve(typeof part === 'string' ? part : isObject(part) ? part.texture : null, json);
    return texture ? {key, name, texture, part: isObject(part) ? part : {}} : null;
  }).filter(Boolean);
}

function nineSlice(f, item) {
  const image = images.get(f.source + '|' + pathOf(item.texture));
  if (!image) return h`<button class="btn sm" data-a="previewLoad" data-pack="${f.source}" data-path="${pathOf(item.texture)}">Preview ${item.name.toLowerCase()}</button>`;
  const [tw, th] = sizeOf(item.part.texture_size, image);
  const [t, r, b, l] = insets(item.part.slice);
  const sx = image.w / (tw || 1);
  const sy = image.h / (th || 1);
  const style = `border-style:solid;border-width:${t * SCALE}px ${r * SCALE}px ${b * SCALE}px ${l * SCALE}px;border-image-source:url(${image.url});border-image-slice:${Math.round(t * sy)} ${Math.round(r * sx)} ${Math.round(b * sy)} ${Math.round(l * sx)} fill;border-image-repeat:repeat`;
  return h`<figure class="ninefig"><div class="nineslice ${item.key}" style="${style}"></div><figcaption>${item.name} · ${item.texture}</figcaption></figure>`;
}

function previews(f, json) {
  const slices = f.category === 'asset:themes' ? nineSlices(json) : [];
  const sliced = new Set(slices.map(x => x.texture));
  const paths = textures(json, json).filter(id => !sliced.has(id));
  if (!paths.length && !slices.length) return '';
  return h`<section><h2>Preview</h2>${slices.length ? h`<div class="assetpreviews">${slices.map(item => nineSlice(f, item))}</div>` : ''}${paths.length ? h`<div class="assetpreviews">${paths.map(id => {
    const image = images.get(f.source + '|' + pathOf(id));
    return image ? h`<figure><img src="${image.url}" alt="${id}"><figcaption>${id}</figcaption></figure>`
      : h`<button class="btn sm" data-a="previewLoad" data-pack="${f.source}" data-path="${pathOf(id)}">Preview ${id}</button>`;
  })}</div>` : ''}${slices.length ? h`<p class="dim small">Drawn ${SCALE} times larger. Only textures in this pack can be shown; a theme that only takes its box from a parent shows nothing here.</p>` : ''}</section>`;
}

const TITLES = {'asset:speakers': 'Speaker', 'asset:themes': 'Theme', 'asset:cameras': 'Camera preset', 'asset:gestures': 'Gesture', 'asset:emotes': 'Emote', 'asset:models': 'Model', 'asset:styles': 'Style'};
const schemaName = category => ({'asset:speakers': 'speaker', 'asset:themes': 'theme', 'asset:cameras': 'camera', 'asset:gestures': 'gesture', 'asset:emotes': 'emote', 'asset:models': 'model', 'asset:styles': 'style'})[category];

export function renderAsset() {
  const f = current();
  const root = SC.rootOf(schemaName(f.category));
  const j = value(f);
  if (!withSchemas(f) || !root || !isObject(j)) return put($('#npcv'), h`<div class="npcf"><p class="mut">Loading the form…</p></div>`);
  const old = $('#npcv .npcf');
  const y = old ? old.scrollTop : 0;
  put($('#npcv'), h`<div class="npcf"><div class="in1"><div class="row wrap"><h1 class="nt">${f.short}</h1><span class="mono dim grow ell">${f.id}</span></div>${canEdit(f) ? '' : h`<div class="warnb">${f.note || 'This file cannot be changed.'}</div>`}${F.problemLines({read: f}, [])}<section class="sform"><h2>${TITLES[f.category] || 'File'}</h2>${objectBody([], root, j, 0)}</section>${previews(f, j)}</div></div><aside class="npcr">${tryPanel(f)}${usedByPanel(f, 'Nothing here points to this asset yet.')}</aside>`);
  $('#npcv .npcf').scrollTop = y;
  for (const b of document.querySelectorAll('#npcv [data-a="previewLoad"]')) if (!tried.has(b.dataset.pack + '|' + b.dataset.path)) load(b.dataset.pack, b.dataset.path, true);
}

const tried = new Set();

async function load(pack, path, quiet) {
  const key = pack + '|' + path;
  tried.add(key);
  try {
    const url = await api.asset(pack, path);
    const img = new Image();
    await new Promise((ok, fail) => { img.onload = ok; img.onerror = () => fail(new Error('not a picture the browser can show')); img.src = url; });
    images.set(key, {url, w: img.naturalWidth, h: img.naturalHeight});
    if (current() && current().category.startsWith('asset:') && current().category !== 'asset:lang') renderAsset();
  } catch (e) {
    if (!quiet) toast('Preview could not be loaded: ' + (e.message || 'server error'));
  }
}

const ANIMATED = {'asset:gestures': 'gesture', 'asset:emotes': 'emote'};

function tryPanel(f) {
  const kind = ANIMATED[f.category];
  if (!kind) return '';
  return h`<div class="says"><b>Try it</b><button class="btn sm" data-a="assetTry" ${gameReady() ? '' : h`disabled title="${gameHint()}"`}>Try in game</button><p class="dim small">Plays the ${kind} on the nearest NPC beside the player. Summon one from its NPC file first.</p></div>`;
}

async function tryInGame() {
  const f = current();
  if (!f || !ANIMATED[f.category]) return;
  if (dirty(f)) {
    const save = await ask({title: 'Save first?', ok: 'Save and try', body: h`<p>${f.id} has changes the game does not know yet.</p>`});
    if (!save || !await doSave([f])) return;
  }
  try {
    const result = await api.animate(ANIMATED[f.category], f.id);
    toast(result.message || 'Shown in the game.');
  } catch (e) {
    toast('Could not show it: ' + (e.message || 'game not connected'));
  }
}

on({previewLoad: button => load(button.dataset.pack, button.dataset.path, false), assetTry: () => tryInGame()});
