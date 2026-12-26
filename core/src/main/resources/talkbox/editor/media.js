import {api} from './api.js';
import {ask, closeBox, closePops, place, show} from './dialogs.js';
import * as F from './fields.js';
import {current, offline} from './store.js';
import {$, $$, h, icon, make, on, plural, put, toast} from './util.js';

const KINDS = {
  png: {one: 'picture', many: 'pictures', max: 2 * 1024 * 1024, ext: '.png', folders: ['portraits', 'entity', 'gui', 'gui/theme', 'item', 'font']},
  ogg: {one: 'sound', many: 'sounds', max: 6 * 1024 * 1024, ext: '.ogg', folders: ['talkbox/voices', 'talkbox/music', 'talkbox/sfx']}
};
const SHOWN = 240;

let lib = null;
const thumbs = new Map();
const view = {kind: 'all', q: '', pack: ''};
let playing = null;

export async function mediaList(force) {
  if (!lib || force) lib = await api.media();
  return lib;
}

export const valueOf = x => x.kind === 'png' ? x.id.replace(':', ':textures/') + '.png' : x.id;

function idFromValue(kind, v) {
  if (typeof v !== 'string' || !v) return '';
  if (kind === 'png') {
    const m = /^([a-z0-9_.-]+):textures\/(.+)\.png$/.exec(v);
    return m ? m[1] + ':' + m[2] : '';
  }
  return v.includes(':') ? v : 'minecraft:' + v;
}

const size = n => n >= 1048576 ? (n / 1048576).toFixed(1) + ' MB' : Math.max(1, Math.round(n / 1024)) + ' KB';
const packName = source => (lib.packs.find(p => p.source === source) || {}).name || source.replace(/^[a-z]+\//, '');
const facts = x => [x.kind === 'png' ? x.width ? x.width + '×' + x.height : '' : x.seconds !== undefined ? x.seconds + ' s' + (x.channels > 1 ? ', stereo' : '') : '', size(x.size || 0), packName(x.source)].filter(Boolean).join(' · ');

function thumb(x) {
  const key = x.source + '|' + x.path + '|' + (x.revision || '');
  if (!thumbs.has(key)) thumbs.set(key, api.asset(x.source, x.path).catch(() => {
    thumbs.delete(key);
    return '';
  }));
  return thumbs.get(key);
}

function fillThumbs(root) {
  for (const img of $$('img[data-thumb]', root)) {
    const x = lib.files[Number(img.dataset.thumb)];
    if (x) thumb(x).then(src => { if (src && img.isConnected) img.src = src; });
  }
}

async function play(x, button, src) {
  const same = playing && playing.key === x.source + '|' + x.path;
  if (playing) {
    playing.audio.pause();
    if (playing.button && playing.button.isConnected) playing.button.setAttribute('aria-pressed', 'false');
    playing = null;
  }
  if (same) return;
  try {
    const audio = new Audio(src || await thumb(x));
    playing = {key: x.source + '|' + x.path, audio, button};
    if (button) button.setAttribute('aria-pressed', 'true');
    audio.addEventListener('ended', () => {
      if (button && button.isConnected) button.setAttribute('aria-pressed', 'false');
      if (playing && playing.audio === audio) playing = null;
    });
    await audio.play();
  } catch (e) {
    toast('The sound could not be played here.');
  }
}

function matches(x) {
  if (view.kind !== 'all' && x.kind !== view.kind) return false;
  if (view.pack && x.source !== view.pack) return false;
  const q = view.q.trim().toLowerCase();
  return !q || x.id.includes(q) || valueOf(x).includes(q);
}

function card(x, i) {
  const look = x.kind === 'png' ? h`<div class="mthumb"><img data-thumb="${i}" alt=""></div>` : h`<button class="mthumb msound" data-m="play" data-i="${i}" aria-pressed="false" title="Play">${icon('play')}</button>`;
  const writable = x.writable && x.revision;
  return h`<div class="mcard">${look}<div class="minfo"><b class="mono ell" title="${valueOf(x)}">${x.id}</b><span class="dim small">${facts(x)}</span>${x.problem ? h`<span class="ferr small">${x.problem}</span>` : ''}${x.kind === 'ogg' && x.event === false ? h`<span class="dim small" title="Voice clips, sound steps and music play it anyway. The play_sound action needs a sound event.">No sound event</span>` : ''}<div class="row wrap"><button class="btn sm" data-m="copy" data-i="${i}">${icon('copy')}Copy id</button>${writable ? h`<button class="btn sm" data-m="replace" data-i="${i}">Replace</button>${x.kind === 'ogg' && x.event === false ? h`<button class="btn sm" data-m="event" data-i="${i}">Add sound event</button>` : ''}<button class="btn sm ic ghost" data-m="delete" data-i="${i}" aria-label="Delete" title="Delete">${icon('trash')}</button>` : ''}</div></div></div>`;
}

function drawLibrary() {
  const root = $('#box .mediaview');
  if (!root || !lib) return;
  const all = lib.files.map((x, i) => [x, i]).filter(([x]) => matches(x));
  const seg = (v, label) => h`<button data-m="kind" data-v="${v}" aria-pressed="${view.kind === v ? 'true' : 'false'}">${label}</button>`;
  const sources = [...new Set(lib.files.map(x => x.source))];
  put(root, h`<div class="dt"><h2>Pictures and sounds</h2><span class="dim small">${plural(lib.files.filter(x => x.kind === 'png').length, 'picture')}, ${plural(lib.files.filter(x => x.kind === 'ogg').length, 'sound')}</span><span class="grow"></span>${lib.packs.length ? h`<label class="btn sm pri">${icon('upload')}Add files<input type="file" hidden multiple accept=".png,.ogg,image/png,audio/ogg" data-m="files"></label>` : ''}<button class="btn sm" data-a="boxCancel">Close</button></div>
<div class="mbar"><span class="seg">${seg('all', 'All')}${seg('png', 'Pictures')}${seg('ogg', 'Sounds')}</span><span class="search grow">${icon('search')}<input class="in" data-m="q" value="${view.q}" placeholder="Find by name" aria-label="Find by name" autocomplete="off" spellcheck="false"></span>${sources.length > 1 ? h`<select class="sel" data-m="pack" aria-label="Pack"><option value="">All packs</option>${sources.map(s => h`<option value="${s}" ${s === view.pack ? h`selected` : ''}>${packName(s)}</option>`)}</select>` : ''}</div>
<div class="mbody">${lib.packs.length ? h`<div class="mdrop">${icon('upload')}<span>Drop PNG pictures or Ogg Vorbis sounds here. They go into a resource pack under <span class="mono">assets</span>.</span></div>` : h`<div class="warnb">${icon('info')}<span>No resource pack here can take files. Make a folder in <span class="mono">resourcepacks</span> with a <span class="mono">pack.mcmeta</span>, or start the editor for one.</span></div>`}
${all.length ? h`<div class="mgrid">${all.slice(0, SHOWN).map(([x, i]) => card(x, i))}</div>${all.length > SHOWN ? h`<p class="dim">${all.length - SHOWN} more. Type to narrow the list.</p>` : ''}` : h`<p class="mut">${lib.files.length ? 'Nothing matches.' : 'No pictures or sounds in these packs yet.'}</p>`}${lib.cut ? h`<p class="dim">Only the first 4000 files are listed.</p>` : ''}</div>`);
  fillThumbs(root);
}

export async function openMedia(kind) {
  try {
    await mediaList(true);
  } catch (e) {
    offline(e);
    return;
  }
  if (kind) view.kind = kind;
  show(h`<div class="mediaview"></div>`, 'stats media');
  const root = $('#box .mediaview');
  wire(root);
  drawLibrary();
  const q = $('[data-m=q]', root);
  if (q) q.focus();
}

function wire(root) {
  root.addEventListener('click', e => {
    const b = e.target.closest('[data-m]');
    if (!b || b.tagName === 'INPUT' || b.tagName === 'SELECT') return;
    const x = lib.files[Number(b.dataset.i)];
    const m = b.dataset.m;
    if (m === 'kind') {
      view.kind = b.dataset.v;
      drawLibrary();
    } else if (m === 'play') play(x, b);
    else if (m === 'copy') copy(valueOf(x));
    else if (m === 'replace') pickFiles(x.kind, false, files => uploadForm(files, {replace: x}));
    else if (m === 'delete') remove(x);
    else if (m === 'event') addEvent(x);
  });
  root.addEventListener('input', e => {
    if (e.target.dataset.m !== 'q') return;
    view.q = e.target.value;
    const at = e.target.selectionStart;
    drawLibrary();
    const q = $('[data-m=q]', root);
    q.focus();
    q.setSelectionRange(at, at);
  });
  root.addEventListener('change', e => {
    const t = e.target;
    if (t.dataset.m === 'pack') {
      view.pack = t.value;
      drawLibrary();
    } else if (t.dataset.m === 'files' && t.files.length) uploadForm([...t.files], {});
  });
  root.addEventListener('dragover', e => {
    if (!lib.packs.length || !e.dataTransfer || ![...e.dataTransfer.types].includes('Files')) return;
    e.preventDefault();
    root.classList.add('dropping');
  });
  root.addEventListener('dragleave', e => { if (e.target === root || !root.contains(e.relatedTarget)) root.classList.remove('dropping'); });
  root.addEventListener('drop', e => {
    root.classList.remove('dropping');
    if (!lib.packs.length || !e.dataTransfer || !e.dataTransfer.files.length) return;
    e.preventDefault();
    uploadForm([...e.dataTransfer.files], {});
  });
}

async function copy(text) {
  try {
    await navigator.clipboard.writeText(text);
    toast('Copied ' + text);
  } catch (e) {
    toast(text);
  }
}

function pickFiles(kind, many, then) {
  const input = make(h`<input type="file" hidden ${many ? h`multiple` : ''} accept="${kind === 'png' ? '.png,image/png' : kind === 'ogg' ? '.ogg,audio/ogg' : '.png,.ogg,image/png,audio/ogg'}">`);
  input.addEventListener('change', () => {
    input.remove();
    if (input.files.length) then([...input.files]);
  });
  document.body.append(input);
  input.click();
}

const kindOfFile = file => /\.png$/i.test(file.name) ? 'png' : /\.ogg$/i.test(file.name) ? 'ogg' : null;
const plainName = name => name.replace(/\.[^.]*$/, '').toLowerCase().replace(/[^a-z0-9_.-]+/g, '_').replace(/^[_.]+|[_.]+$/g, '') || 'file';

function readData(file) {
  return new Promise((ok, fail) => {
    const reader = new FileReader();
    reader.onload = () => ok(String(reader.result));
    reader.onerror = () => fail(new Error('The file could not be read.'));
    reader.readAsDataURL(file);
  });
}

function skinShaped(data) {
  try {
    const at = data.indexOf(',') + 1;
    const head = atob(data.slice(at, at + 32));
    const n = i => ((head.charCodeAt(i) << 24) | (head.charCodeAt(i + 1) << 16) | (head.charCodeAt(i + 2) << 8) | head.charCodeAt(i + 3)) >>> 0;
    const w = n(16), h = n(20);
    return w >= 64 && w % 64 === 0 && (h === w || h * 2 === w);
  } catch (e) {
    return false;
  }
}

function defaultNamespace(pack) {
  const f = current();
  const spaces = pack ? pack.namespaces : [];
  if (f && f.ns && f.ns !== 'minecraft') return f.ns;
  return spaces.find(n => n !== 'talkbox') || spaces[0] || 'mypack';
}

async function uploadForm(files, o) {
  const rows = [];
  for (const file of files.slice(0, 40)) {
    const kind = o.replace ? o.replace.kind : kindOfFile(file);
    const row = {file, kind, name: plainName(file.name), folder: o.hint && kind === o.kind ? o.hint : kind ? KINDS[kind].folders[0] : '', problem: '', data: ''};
    if (!kind) row.problem = 'Only PNG pictures and Ogg Vorbis sounds can be added.';
    else if (o.replace && kindOfFile(file) !== o.replace.kind) row.problem = 'Pick a ' + KINDS[o.replace.kind].ext + ' file to replace a ' + KINDS[o.replace.kind].one + '.';
    else if (file.size > KINDS[kind].max) row.problem = 'Larger than ' + KINDS[kind].max / 1048576 + ' MB.';
    else {
      try {
        row.data = await readData(file);
        if (kind === 'png' && !(o.hint && o.kind === 'png') && !o.replace && skinShaped(row.data)) row.folder = 'entity';
      } catch (e) {
        row.problem = e.message;
      }
    }
    rows.push(row);
  }
  const packs = lib.packs;
  const state = {source: o.replace ? o.replace.source : packs[0] ? packs[0].source : '', ns: '', event: o.replace ? o.replace.event !== false : true, busy: false};
  state.ns = o.replace ? o.replace.id.split(':')[0] : defaultNamespace(packs.find(p => p.source === state.source));
  const idOf = row => state.ns + ':' + (row.folder ? row.folder.replace(/^\/+|\/+$/g, '') + '/' : '') + row.name;
  const draw = () => {
    const box = $('#box .mupload');
    if (!box) return;
    const pack = packs.find(p => p.source === state.source);
    put(box, h`<div class="dt"><h2>${o.replace ? 'Replace ' + o.replace.id : 'Add ' + plural(rows.length, 'file')}</h2><span class="grow"></span></div>
<div class="mbody">${o.replace ? '' : h`<div class="f2"><label class="fl">Resource pack<select class="sel" data-u="source">${packs.map(p => h`<option value="${p.source}" ${p.source === state.source ? h`selected` : ''}>${p.name}</option>`)}</select></label><label class="fl">Namespace<input class="in" data-u="ns" value="${state.ns}" list="mns" autocomplete="off" spellcheck="false"><datalist id="mns">${(pack ? pack.namespaces : []).map(n => h`<option value="${n}">`)}</datalist><span class="help">The first part of the id, usually your pack's name.</span></label></div>`}
${rows.map((row, i) => h`<div class="murow">${row.kind === 'png' && row.data ? h`<div class="mthumb"><img src="${row.data}" alt=""></div>` : row.kind === 'ogg' && row.data ? h`<button class="mthumb msound" data-u="play" data-i="${i}" title="Play">${icon('play')}</button>` : h`<div class="mthumb">${icon('warn')}</div>`}<div class="minfo"><span class="ell"><b>${row.file.name}</b> <span class="dim small">${size(row.file.size)}</span></span>${row.problem ? h`<span class="ferr">${row.problem}</span>` : o.replace ? h`<span class="dim small">Keeps the id <span class="mono">${valueOf(o.replace)}</span>, so every file that uses it shows the new one.</span>` : h`<div class="f2"><label class="fl">Folder<input class="in" data-u="folder" data-i="${i}" value="${row.folder}" list="mf-${row.kind}" autocomplete="off" spellcheck="false"></label><label class="fl">Name<input class="in" data-u="name" data-i="${i}" value="${row.name}" autocomplete="off" spellcheck="false"></label></div><span class="dim small">Written as <span class="mono">${valueOf({kind: row.kind, id: idOf(row)})}</span></span>`}</div></div>`)}
${Object.keys(KINDS).map(k => h`<datalist id="mf-${k}">${KINDS[k].folders.map(x => h`<option value="${x}">`)}</datalist>`)}
${rows.some(r => r.kind === 'ogg' && !r.problem) ? h`<label class="chk"><input type="checkbox" data-u="event" ${state.event ? h`checked` : ''}>Add each sound to <span class="mono">sounds.json</span> as a sound event</label><p class="help nomargin">Voice clips, sound steps and music play the file either way. The play_sound action and other mods need the sound event. Sounds longer than 12 seconds are streamed.</p>` : ''}</div>
<div class="pf"><button type="button" class="btn" data-u="cancel">Cancel</button><button type="button" class="btn pri" data-u="go" ${state.busy || !rows.some(r => !r.problem) ? h`disabled` : ''}>${state.busy ? 'Saving…' : o.replace ? 'Replace' : 'Add'}</button></div>`);
  };
  show(h`<div class="mupload"></div>`, 'media');
  const box = $('#box .mupload');
  draw();
  box.addEventListener('input', e => {
    const t = e.target;
    const row = rows[Number(t.dataset.i)];
    if (t.dataset.u === 'ns') state.ns = t.value.trim().toLowerCase();
    else if (t.dataset.u === 'folder') row.folder = t.value.trim().toLowerCase();
    else if (t.dataset.u === 'name') row.name = t.value.trim().toLowerCase();
    else return;
    const note = t.closest('.minfo') && $('.minfo > .dim.small .mono', t.closest('.minfo'));
    if (note && row) note.textContent = valueOf({kind: row.kind, id: idOf(row)});
  });
  box.addEventListener('change', e => {
    const t = e.target;
    if (t.dataset.u === 'source') {
      state.source = t.value;
      draw();
    } else if (t.dataset.u === 'event') state.event = t.checked;
  });
  box.addEventListener('click', async e => {
    const b = e.target.closest('[data-u]');
    if (!b || b.tagName === 'INPUT' || b.tagName === 'SELECT') return;
    if (b.dataset.u === 'cancel') {
      if (o.after) closeBox(null);
      else openMedia();
    } else if (b.dataset.u === 'play') {
      const row = rows[Number(b.dataset.i)];
      play({source: 'upload', path: row.file.name + row.file.size}, b, row.data);
    } else if (b.dataset.u === 'go' && !state.busy) {
      state.busy = true;
      draw();
      const done = await send(rows, state, o, idOf);
      state.busy = false;
      if (done) return;
      draw();
    }
  });
}

async function send(rows, state, o, idOf) {
  const notes = [];
  let last = null;
  let reload = '';
  for (const row of rows) {
    if (row.problem || row.done) continue;
    const id = o.replace ? o.replace.id : idOf(row);
    if (!/^[a-z0-9_.-]+:[a-z0-9_.-]+(\/[a-z0-9_.-]+)*$/.test(id)) {
      row.problem = 'Use a to z, 0 to 9, _, - and . in the namespace, folder and name.';
      continue;
    }
    try {
      const answer = await api.mediaChange({source: state.source, kind: row.kind, id, base: o.replace ? o.replace.revision : null, data: row.data.slice(row.data.indexOf(',') + 1), event: row.kind === 'ogg' && state.event});
      row.done = true;
      last = {kind: row.kind, id};
      notes.push(...answer.notes.map(n => id + ': ' + n));
      if (answer.reload && answer.reload.message) reload = answer.reload.message;
    } catch (e) {
      if (e.status === 401 || e.kind === 'gone') {
        offline(e);
        return false;
      }
      row.problem = e.message;
    }
  }
  const left = rows.filter(r => !r.done);
  rows.splice(0, rows.length, ...left);
  try {
    await mediaList(true);
  } catch (e) {
    lib = null;
  }
  if (last) toast([o.replace ? 'Replaced.' : 'Added ' + valueOf(last) + '.', ...notes, reload].filter(Boolean).join(' '));
  if (left.length) return false;
  if (o.after && last) {
    closeBox(null);
    o.after(valueOf(last));
  } else openMedia();
  return true;
}

async function remove(x) {
  const yes = await ask({title: 'Delete ' + x.id + '?', body: h`<p>The file <span class="mono">${x.path}</span> is removed from ${packName(x.source)}. Files that still use it show a missing ${x.kind === 'png' ? 'texture' : 'sound'}.${x.kind === 'ogg' && x.event ? ' Its sound event goes too.' : ''}</p>`, ok: 'Delete'});
  if (yes) {
    try {
      const answer = await api.mediaChange({source: x.source, kind: x.kind, id: x.id, base: x.revision, data: null, event: false});
      toast(['Deleted ' + x.id + '.', answer.reload && answer.reload.message].filter(Boolean).join(' '));
    } catch (e) {
      offline(e);
    }
  }
  openMedia();
}

async function addEvent(x) {
  try {
    const data = await api.asset(x.source, x.path);
    await api.mediaChange({source: x.source, kind: x.kind, id: x.id, base: x.revision, data: data.slice(data.indexOf(',') + 1), event: true});
    toast('Added the sound event ' + x.id + '.');
  } catch (e) {
    offline(e);
  }
  await mediaList(true).catch(() => null);
  drawLibrary();
}

export async function chooseMedia(owner, o) {
  try {
    await mediaList();
  } catch (e) {
    offline(e);
    return;
  }
  const kind = KINDS[o.kind];
  const cur = idFromValue(o.kind, o.value);
  const pop = make(h`<div class="pop mpick" role="dialog" aria-label="Choose a ${kind.one}"><div class="search">${icon('search')}<input class="in" placeholder="Find a ${kind.one}" aria-label="Find a ${kind.one}" autocomplete="off" spellcheck="false"></div><div class="tlist"></div><div class="pf left">${lib.packs.length ? h`<button class="btn sm" data-up="1">${icon('upload')}Add a ${kind.one}</button>` : ''}<button class="btn sm ghost" data-lib="1">All pictures and sounds</button></div></div>`);
  const fill = q => {
    const needle = q.toLowerCase();
    const rows = lib.files.map((x, i) => [x, i]).filter(([x]) => x.kind === o.kind && (!needle || x.id.includes(needle)));
    put($('.tlist', pop), rows.length ? h`${rows.slice(0, 200).map(([x, i]) => h`<div class="mrow"><button data-v="${i}" aria-current="${x.id === cur ? 'true' : 'false'}">${o.kind === 'png' ? h`<img class="mmini" data-thumb="${i}" alt="">` : icon('sound')}<span class="mono ell">${x.id}</span><small>${facts(x)}</small></button>${o.kind === 'ogg' ? h`<button class="btn sm ic ghost" data-play="${i}" aria-pressed="false" aria-label="Play" title="Play">${icon('play')}</button>` : ''}</div>`)}` : h`<h4>${lib.files.some(x => x.kind === o.kind) ? 'Nothing found' : 'No ' + kind.many + ' in these packs yet'}</h4>`);
    fillThumbs(pop);
  };
  fill('');
  pop.addEventListener('input', e => fill(e.target.value.trim()));
  pop.addEventListener('click', e => {
    const p = e.target.closest('[data-play]');
    if (p) return play(lib.files[Number(p.dataset.play)], p);
    const b = e.target.closest('[data-v]');
    if (b) {
      closePops(true);
      o.choose(valueOf(lib.files[Number(b.dataset.v)]));
    } else if (e.target.closest('[data-up]')) {
      closePops();
      pickFiles(o.kind, false, files => uploadForm(files, {kind: o.kind, hint: o.hint, after: o.choose}));
    } else if (e.target.closest('[data-lib]')) {
      closePops();
      openMedia(o.kind);
    }
  });
  place(pop, owner, 420, 470);
  $('input', pop).focus({preventScroll: true});
}

on({
  media: () => openMedia(),
  mediaPick: b => {
    const path = F.pathOf(b);
    const input = b.parentElement && $('input', b.parentElement);
    chooseMedia(b, {kind: b.dataset.m, hint: b.dataset.hint, value: input ? input.value : '', choose: v => F.setAt(F.contextFor(path), path, v)});
  }
});
