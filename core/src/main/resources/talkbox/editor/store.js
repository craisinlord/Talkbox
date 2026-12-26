import {api, ApiError} from './api.js';
import * as J from './json.js';
import {debounce, storage, toast} from './util.js';

const DRAFTS = 'talkbox.drafts';
const HISTORY = 400;

export const S = {
  mode: 'files', id: '', reason: '', partial: false, title: '', revision: '', live: null, history: null, packs: [], speakers: [],
  sent: '', catalog: {conditions: [], actions: [], gestures: [], emotes: [], poses: [], categories: [], functions: []},
  files: new Map(), problems: [], loaded: false, status: 'ok', checking: false, version: 0,
  key: null, node: null, line: 0, choice: 0, tab: 'graph', npcTab: 'form', tradeTab: 'form', view: 'home', pack: '', drawer: false, notes: false, query: '',
  variant: -1, met: true, locked: true, where: 'template', instance: null, open: new Set(['npc', 'dialogue', 'template', 'quest'])
};

const listeners = [];
export const listen = f => listeners.push(f);
export function emit(what, data) {
  for (const f of listeners) f(what, data);
}

export const keyOf = (source, category, id) => category + '|' + id + '|' + source;
export const file = key => S.files.get(key) || null;
export const current = () => S.key === null ? null : file(S.key);
export const isDialogue = f => !!f && (f.category === 'dialogue' || f.category === 'template');
export const dirty = f => f.text !== f.saved || f.isNew;
export const dirtyFiles = () => [...S.files.values()].filter(dirty);
export const gameReady = () => S.mode === 'game' && !!S.live && S.live.connected !== false;
export const gameHint = () => S.mode !== 'game' ? 'Open the editor from the game to use this' : gameReady() ? '' : 'Join the world first';
export const packOf = source => S.packs.find(p => p.source === source) || null;
const namespace = id => id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft';
export const fullId = (id, ns) => String(id).includes(':') ? String(id) : ns + ':' + id;

export function derived(build, inputs = () => [S.version]) {
  let known = null;
  let made;
  return () => {
    const now = inputs();
    if (!known || now.some((x, i) => x !== known[i])) {
      made = build();
      known = now;
    }
    return made;
  };
}

const winners = derived(() => {
  const byId = new Map();
  const byCategory = new Map();
  for (const f of S.files.values()) {
    if (!f.winner) continue;
    byId.set(f.category + '|' + f.id, f);
    if (!byCategory.has(f.category)) byCategory.set(f.category, []);
    byCategory.get(f.category).push(f);
  }
  return {byId, byCategory};
});

const NO_FILES = Object.freeze([]);
export const winner = (category, id) => winners().byId.get(category + '|' + id) || null;
export const list = category => winners().byCategory.get(category) || NO_FILES;

export function parsed(f) {
  if (f.cacheText === f.text) return f.cache;
  f.cacheText = f.text;
  try {
    const root = J.parse(f.text);
    f.cache = {root, value: J.toValue(f.text, root), error: null};
    f.good = f.cache;
  } catch (e) {
    f.cache = {root: null, value: f.good ? f.good.value : null, error: e};
  }
  return f.cache;
}

export const value = f => parsed(f).value;
export const broken = f => parsed(f).error;

function make(raw) {
  const id = String(raw.id);
  return {
    key: keyOf(raw.source, raw.category, id), category: String(raw.category), id, ns: namespace(id), short: id.slice(id.indexOf(':') + 1), source: String(raw.source), path: String(raw.path || ''),
    text: String(raw.text), saved: String(raw.text), revision: raw.revision, winner: !!raw.winner, save: raw.save || null, note: String(raw.note || ''),
    base: raw.save ? raw.save.base : raw.revision, origin: raw.revision, undo: [], redo: [], isNew: false, disk: null, sentRevision: raw.revision, sentText: String(raw.text), cacheText: null, cache: null, good: null
  };
}

function changed(f, info) {
  S.version++;
  emit('change', {file: f, ...info});
  check();
  draft();
}

function record(f, patches, tag) {
  const last = f.undo[f.undo.length - 1];
  const now = Date.now();
  if (tag && last && last.tag === tag && now - last.at < 1200 && !f.redo.length) {
    last.patches.push(...patches);
    last.at = now;
  } else {
    f.undo.push({patches, tag, at: now, node: S.node, line: S.line, choice: S.choice});
    if (f.undo.length > HISTORY) f.undo.shift();
  }
  f.redo = [];
}

export function canEdit(f) {
  return !!f.save;
}

export function edit(f, edits, options = {}) {
  if (!canEdit(f)) {
    toast(f.note || 'This file cannot be changed.');
    return false;
  }
  const p = parsed(f);
  if (p.error) {
    toast('This file is not valid JSON. Fix it in the JSON tab first.');
    return false;
  }
  let result;
  try {
    result = J.apply(f.text, edits, p.root);
  } catch (e) {
    toast(e.message + (e.message.includes('twice') ? '. Change it in the JSON tab.' : ''));
    return false;
  }
  if (!result.patches.length) return true;
  record(f, result.patches, options.tag);
  f.text = result.text;
  f.cacheText = f.text;
  f.cache = {root: result.root, value: J.toValue(f.text, result.root), error: null};
  f.good = f.cache;
  changed(f, options);
  return true;
}

export function editText(f, shown, options = {}) {
  if (!canEdit(f)) {
    toast(f.note || 'This file cannot be changed.');
    return false;
  }
  const patch = J.normalizedPatch(f.text, shown);
  if (!patch) return true;
  record(f, [patch], options.tag);
  f.text = J.applyPatch(f.text, patch);
  changed(f, options);
  return true;
}

export function setText(f, text) {
  if (text === f.text) return;
  record(f, [{offset: 0, before: f.text, after: text}], null);
  f.text = text;
  changed(f, {});
}

export function step(f, back) {
  const from = back ? f.undo : f.redo;
  const to = back ? f.redo : f.undo;
  const entry = from.pop();
  if (!entry) return;
  const patches = back ? entry.patches.slice().reverse().map(J.inverse) : entry.patches;
  for (const p of patches) f.text = J.applyPatch(f.text, p);
  to.push({...entry, tag: null, node: entry.node, line: entry.line, choice: entry.choice});
  if (f.key === S.key && entry.node) {
    S.node = entry.node;
    S.line = entry.line;
    S.choice = entry.choice;
  }
  changed(f, {});
}

export function discard(f) {
  if (f.isNew) {
    S.files.delete(f.key);
    if (S.key === f.key) S.key = null;
  } else if (f.disk) {
    takeTheirs(f);
    return;
  } else {
    setText(f, f.saved);
    emit('files');
    return;
  }
  changed(f, {});
  emit('files');
}

const changeOf = f => ({source: f.save.source, category: f.category, id: f.id, base: f.base, text: f.text});

const MAX_CHANGES = 200;
const MAX_SIZE = 7000000;
const encoder = new TextEncoder();
const sizeOf = f => f.text === null ? 0 : encoder.encode(JSON.stringify(f.text)).length;

export function batches(files) {
  const out = [];
  let size = 0;
  for (const f of files) {
    const own = sizeOf(f);
    if (!out.length || out[out.length - 1].length >= MAX_CHANGES || size + own > MAX_SIZE) {
      out.push([]);
      size = 0;
    }
    out[out.length - 1].push(f);
    size += own;
  }
  return out;
}

let savedProblems = [];
let checkRun = 0;
let checkBusy = false;
let checkAgain = false;
async function runCheck() {
  if (checkBusy) {
    checkAgain = true;
    return;
  }
  const run = ++checkRun;
  const version = S.version;
  const parts = batches(dirtyFiles().filter(canEdit));
  S.partial = parts.length > 1;
  const changes = (parts[0] || []).map(f => ({source: f.save.source, category: f.category, id: f.id, text: f.text}));
  if (!changes.length) {
    setProblems(savedProblems);
    return;
  }
  checkBusy = true;
  S.checking = true;
  try {
    const answer = await api.check(changes);
    if (run === checkRun && version === S.version) setProblems(answer.problems);
    online();
  } catch (e) {
    offline(e);
  } finally {
    checkBusy = false;
    S.checking = false;
    if (checkAgain) {
      checkAgain = false;
      check();
    }
  }
}
export const check = debounce(() => { if (S.loaded) runCheck(); }, 400);
export async function checkNow() {
  check.cancel();
  if (dirtyFiles().length) await runCheck();
  else await refresh();
}

function setProblems(problems) {
  S.problems = Array.isArray(problems) ? problems.map(p => ({
    severity: p.severity === 'ERROR' || p.severity === 'WARNING' ? p.severity : 'INFO',
    category: p.category || null, id: p.id || null, owner: p.owner && typeof p.owner === 'object' ? {category: String(p.owner.category), id: String(p.owner.id)} : null, location: String(p.location || ''), message: String(p.message || '')
  })) : [];
  emit('problems');
}

const byFile = derived(() => {
  const files = new Map();
  for (const p of S.problems) {
    const owner = p.owner || p;
    p.file = owner.id && owner.category ? winner(owner.category, owner.id) : null;
    if (!p.file) continue;
    if (!files.has(p.file.key)) files.set(p.file.key, []);
    files.get(p.file.key).push(p);
  }
  return files;
}, () => [S.version, S.problems]);

export const problemsOf = f => byFile().get(f.key) || NO_FILES;
export function fileOf(problem) {
  byFile();
  return problem.file || null;
}
export const count = (severity, f) => (f ? problemsOf(f) : S.problems).filter(p => p.severity === severity).length;

function storedDrafts() {
  try {
    const all = JSON.parse(storage('sessionStorage', DRAFTS) || '[]');
    return Array.isArray(all) ? all.filter(x => Array.isArray(x) && typeof x[0] === 'string' && Array.isArray(x[1])) : [];
  } catch (e) {
    return [];
  }
}

function saveDrafts() {
  if (!S.loaded) return;
  const drafts = dirtyFiles().map(f => ({source: f.source, category: f.category, id: f.id, text: f.text, base: f.base, origin: f.origin, isNew: f.isNew, save: f.save, path: f.path}));
  const all = storedDrafts().filter(x => x[0] !== S.id);
  if (drafts.length) all.push([S.id, drafts]);
  if (!storage('sessionStorage', DRAFTS, all.length ? JSON.stringify(all) : null) && drafts.length) emit('draftsFull');
}
const draft = debounce(saveDrafts, 500);
export const flushDrafts = () => {
  draft.cancel();
  saveDrafts();
};

function restoreDrafts() {
  const mine = storedDrafts().find(x => x[0] === S.id);
  let restored = 0;
  let gone = 0;
  for (const d of mine ? mine[1] : []) {
    if (!d || typeof d.text !== 'string' || typeof d.source !== 'string' || typeof d.category !== 'string' || typeof d.id !== 'string') continue;
    let f = file(keyOf(d.source, d.category, d.id));
    if (!f && d.isNew && d.save) {
      f = add(d.source, d.category, d.id, d.text, d.path);
    } else if (!f) {
      f = make({source: d.source, category: d.category, id: d.id, text: d.text, path: d.path, revision: 'absent', winner: !winner(d.category, d.id), save: d.save, note: d.save ? '' : 'This file is gone.'});
      f.saved = '';
      f.base = d.base;
      f.disk = {text: null, revision: 'absent'};
      S.files.set(f.key, f);
      S.version++;
      gone++;
    } else if (f.text !== d.text) {
      record(f, [{offset: 0, before: f.text, after: d.text}], null);
      f.text = d.text;
      const copy = f.save && f.save.source !== f.source && d.origin !== undefined && d.origin !== f.origin;
      if (f.base !== d.base || copy) {
        f.disk = {text: f.saved, revision: f.base};
        f.base = d.base;
        f.origin = d.origin;
      }
    } else continue;
    restored++;
  }
  if (restored) toast((restored === 1 ? 'Unsaved changes in 1 file were restored.' : 'Unsaved changes in ' + restored + ' files were restored.') + (gone ? ' ' + (gone === 1 ? 'One of them is' : gone + ' of them are') + ' gone on disk.' : ''));
}

export function add(source, category, id, text, path) {
  const f = make({source, category, id, text, path: path || '', revision: 'absent', winner: true, save: {source, base: 'absent', copy: false, path: path || ''}, note: ''});
  f.saved = '';
  f.isNew = true;
  f.base = 'absent';
  const old = winner(category, id);
  if (old) f.winner = old.source <= source;
  if (old && f.winner) old.winner = false;
  S.files.set(f.key, f);
  changed(f, {});
  emit('files');
  return f;
}

function takeDisk(f) {
  f.text = f.disk.text;
  f.saved = f.disk.text;
  f.base = f.disk.revision;
  f.origin = f.revision;
  f.disk = null;
  f.undo = [];
  f.redo = [];
}

function textOf(raw, f) {
  if (typeof raw.text === 'string') return raw.text;
  if (f && f.sentRevision === raw.revision && f.sentText !== null) return f.sentText;
  return null;
}

function complete(w) {
  const known = String(w.id ?? '') === S.id;
  return (w.files || []).every(raw => textOf(raw, known ? file(keyOf(raw.source, raw.category, String(raw.id))) : null) !== null);
}

function merge(w) {
  const id = String(w.id === undefined || w.id === null ? '' : w.id);
  if (S.loaded && id !== S.id) {
    flushDrafts();
    S.files = new Map();
    S.key = null;
    S.loaded = false;
  }
  S.id = id;
  S.sent = String(w.sent || '');
  const first = !S.loaded;
  S.mode = w.mode === 'game' ? 'game' : 'files';
  S.title = String(w.title || '');
  S.revision = w.revision;
  S.live = w.live || null;
  S.history = w.history || null;
  S.packs = (w.packs || []).map(p => ({source: String(p.source), name: String(p.name), folder: String(p.folder || ''), kind: String(p.kind || ''), writable: !!p.writable, create: p.create === undefined ? !!p.writable : !!p.create, note: String(p.note || '')}));
  S.speakers = (w.speakers || []).map(s => ({id: String(s.id), name: String(s.name || ''), color: String(s.color || ''), moods: (s.moods || []).map(String), speed: Math.max(1, Number(s.speed) || 40)}));
  const c = w.catalog || {};
  S.catalog = Object.fromEntries(['conditions', 'actions', 'gestures', 'emotes', 'poses', 'categories'].map(k => [k, (c[k] || []).map(String)]));
  S.catalog.functions = (Array.isArray(c.functions) ? c.functions : []).filter(f => f && typeof f.name === 'string').map(f => ({name: f.name, min: Number(f.min) || 0, max: Number(f.max) || 0}));
  const next = new Map();
  for (const raw of w.files || []) {
    const old = S.files.get(keyOf(raw.source, raw.category, String(raw.id)));
    const fresh = make({...raw, text: textOf(raw, old)});
    if (old) {
      old.sentRevision = fresh.revision;
      old.sentText = fresh.text;
    }
    if (!old) {
      next.set(fresh.key, fresh);
      continue;
    }
    const wasDirty = dirty(old);
    old.winner = fresh.winner;
    old.path = fresh.path;
    old.note = fresh.note;
    old.revision = fresh.revision;
    if (!wasDirty) {
      if (old.text !== fresh.text) {
        old.text = fresh.text;
        old.undo = [];
        old.redo = [];
      }
      old.saved = fresh.text;
      old.save = fresh.save;
      old.base = fresh.base;
      old.origin = fresh.origin;
      old.isNew = false;
      old.disk = null;
    } else if (fresh.base !== old.base || fresh.save && fresh.save.source !== fresh.source && fresh.origin !== old.origin) {
      if (fresh.text === old.text) {
        old.saved = fresh.text;
        old.base = fresh.base;
        old.origin = fresh.origin;
        old.save = fresh.save;
        old.isNew = false;
        old.disk = null;
      } else {
        old.disk = {text: fresh.text, revision: fresh.base};
        old.save = fresh.save || old.save;
      }
    } else {
      old.disk = null;
      old.isNew = false;
      old.save = fresh.save;
    }
    next.set(old.key, old);
  }
  for (const [key, old] of S.files) {
    if (next.has(key) || !dirty(old)) continue;
    if (!old.isNew) {
      old.disk = {text: null, revision: 'absent'};
      old.winner = ![...next.values()].some(f => f.category === old.category && f.id === old.id && f.winner);
    }
    next.set(key, old);
  }
  S.files = next;
  S.version++;
  if (first) {
    S.loaded = true;
    restoreDrafts();
  }
  savedProblems = w.problems || [];
  setProblems(savedProblems);
  if (S.key !== null && !S.files.has(S.key)) {
    const [category, id] = S.key.split('|');
    const other = winner(category, id);
    S.key = other ? other.key : null;
  }
  if (S.key !== null) {
    const f = file(S.key);
    const better = !f.winner && !dirty(f) && followCopy === f.category + '|' + f.id ? winner(f.category, f.id) : null;
    if (better) S.key = better.key;
  }
  followCopy = null;
  emit('files');
  if (dirtyFiles().length) check();
}

let followCopy = null;

let epoch = 0;

export async function load() {
  for (;;) {
    const asked = epoch;
    let w = await api.workspace(S.loaded ? S.sent : '');
    if (!complete(w)) w = await api.workspace('');
    if (saving && S.loaded) return;
    if (asked !== epoch) continue;
    merge(w);
    online();
    return;
  }
}

let loading = null;
export async function refresh() {
  if (!loading) {
    loading = load().catch(unreachable).finally(() => { loading = null; });
  }
  return loading;
}

function online() {
  if (S.status !== 'gone') return;
  S.status = 'ok';
  S.reason = '';
  emit('status');
}

export function offline(e) {
  if (!(e instanceof ApiError)) throw e;
  if (e.kind === 'error') {
    toast(e.message);
    return;
  }
  setStatus(e.kind === 'denied' ? 'denied' : 'gone', '');
}

function setStatus(status, reason) {
  if (S.status === status && S.reason === reason) return;
  S.status = status;
  S.reason = reason;
  emit('status');
}

export function unreachable(e) {
  if (!(e instanceof ApiError)) throw e;
  setStatus(e.kind === 'denied' ? 'denied' : 'gone', e.kind === 'error' ? e.message : '');
}

async function poll() {
  if (document.visibilityState !== 'visible' || S.status === 'denied' || saving) return;
  try {
    const answer = await api.state();
    const before = JSON.stringify(S.live);
    S.live = answer.live || null;
    if (JSON.stringify(S.live) !== before) emit('live');
    if (answer.revision !== S.revision && !saving) await refresh();
    else online();
  } catch (e) {
    unreachable(e);
  }
}

let polling = false;

export function startPolling() {
  if (polling) return;
  polling = true;
  let busy = false;
  const go = async () => {
    if (busy) return;
    busy = true;
    try {
      await poll();
    } finally {
      busy = false;
    }
  };
  setInterval(go, 1500);
  document.addEventListener('visibilitychange', go);
}
export const pollNow = poll;

let saving = false;
export const isSaving = () => saving;

export async function save(files, force) {
  if (saving || !files.length) return null;
  const blocked = files.find(f => !canEdit(f));
  if (blocked) return {status: 'blocked', message: blocked.id + ': ' + (blocked.note || 'This file cannot be saved.')};
  const bad = files.filter(broken);
  if (bad.length) return {status: 'broken', files: bad};
  const stale = files.filter(f => f.disk && f.save.source !== f.source && f.disk.revision === f.base);
  if (stale.length) return {status: 'conflict', conflicts: stale.map(f => ({file: f}))};
  saving = true;
  emit('saving');
  const sent = files.map(f => ({f, text: f.text, change: changeOf(f)}));
  try {
    const answer = await api.save(sent.map(s => s.change), force);
    online();
    if (answer.saved) {
      for (const done of answer.saved) {
        const s = sent.find(x => x.change.source === done.source && x.change.category === done.category && x.change.id === done.id);
        if (!s) continue;
        s.f.base = done.revision;
        s.f.isNew = false;
        s.f.disk = null;
        if (s.change.source !== s.f.source) {
          if (s.f.text === s.text) {
            s.f.text = s.f.saved;
            s.f.undo = [];
            s.f.redo = [];
          }
          if (S.key === s.f.key) followCopy = s.f.category + '|' + s.f.id;
        } else {
          s.f.saved = s.text;
        }
      }
    }
    if (answer.status === 'saved') {
      S.version++;
      if (answer.revision) S.revision = answer.revision;
      savedProblems = answer.problems || [];
      setProblems(savedProblems);
    }
    saving = false;
    epoch++;
    if (answer.status === 'saved' || answer.status === 'failed') {
      flushDrafts();
      await refresh();
    }
    if (answer.status === 'conflict') {
      for (const c of answer.conflicts) {
        const s = sent.find(x => x.change.source === c.source && x.change.category === c.category && x.change.id === c.id);
        if (s) s.f.disk = {text: c.text, revision: c.revision};
        c.file = s ? s.f : null;
      }
    }
    return answer;
  } catch (e) {
    offline(e);
    return {status: 'offline'};
  } finally {
    if (saving) epoch++;
    saving = false;
    emit('saving');
  }
}

export function keepMine(f) {
  if (!f.disk) return;
  f.base = f.disk.revision;
  f.origin = f.revision;
  f.saved = f.disk.text === null ? '' : f.disk.text;
  f.isNew = f.disk.text === null;
  f.disk = null;
  changed(f, {});
  emit('files');
}

export function takeTheirs(f) {
  if (!f.disk) return;
  if (f.disk.text === null) {
    S.files.delete(f.key);
    if (S.key === f.key) S.key = null;
  } else {
    takeDisk(f);
  }
  changed(f, {});
  emit('files');
}
