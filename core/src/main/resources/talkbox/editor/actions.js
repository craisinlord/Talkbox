import {api} from './api.js';
import {ask, closePops, doSave, editJson} from './dialogs.js';
import * as F from './fields.js';
import * as G from './graph.js';
import * as J from './json.js';
import {tabOf} from './kinds.js';
import * as M from './model.js';
import {openFile, render, select, showTab} from './panes.js';
import {route} from './route.js';
import {renderDrawer, renderPacks, renderStat, renderTree} from './shell.js';
import {S, broken, checkNow, current, dirty, fileOf, isDialogue, offline, step, value, winner} from './store.js';
import {$, h, isObject, on, storage, toast} from './util.js';
import * as V from './views.js';
import {openStats} from './stats.js';

export const prefs = () => 'talkbox.' + (S.packs.length === 1 ? S.packs[0].source : S.title) + '.';

function goProblem(p) {
  const f = fileOf(p);
  if (!f) return;
  if (p.owner) {
    openFile(f.key, {tab: isDialogue(f) ? undefined : 'form'});
    return;
  }
  const path = M.locate(f, p.location);
  if (broken(f) || !isDialogue(f)) {
    openFile(f.key, {tab: broken(f) ? 'json' : 'form'});
    if (tabOf(f) === 'json') {
      if (broken(f)) V.goTo(J.shownText(f.text.slice(0, broken(f).position)).length);
      else V.goToLocation(p.location);
    }
    return;
  }
  const o = {tab: S.tab === 'script' ? 'script' : 'graph'};
  if (path[0] === 'nodes' && typeof path[1] === 'string') {
    o.node = path[1];
    if (path[2] === 'choices' && typeof path[3] === 'number') o.choice = path[3];
    if (path[2] === 'lines' && typeof path[3] === 'number') o.line = path[3];
    if (typeof path[2] === 'number') o.line = path[2];
  } else if (path.length) o.node = '@start';
  if (o.node === '@start' && path[0] !== 'entries' && path[0] !== 'nodes') o.tab = 'json';
  openFile(f.key, o);
  if (o.tab === 'json') V.goToLocation(p.location);
}

async function game(call, done) {
  try {
    const r = await call();
    toast(r && r.message ? String(r.message) : done);
  } catch (e) {
    offline(e);
  }
}

async function savedFirst(files, what) {
  const open = files.filter(f => f && dirty(f));
  if (!open.length) return true;
  const yes = await ask({title: 'Save first?', ok: 'Save and ' + what, body: h`<p>${open.length === 1 ? open[0].id + ' has' : open.length + ' files have'} changes the game does not know yet.</p>`});
  if (yes === null) return false;
  return doSave(open);
}

on({
  stats: () => openStats(),
  home: () => {
    S.view = 'home';
    closePops();
    render();
    route();
    $('#startv').scrollTop = 0;
    const first = $('#startv button');
    if (first) first.focus();
  },
  undo: () => current() && step(current(), true),
  redo: () => current() && step(current(), false),
  check: async () => {
    S.drawer = true;
    await checkNow();
    render();
  },
  drawer: () => {
    S.drawer = !S.drawer;
    renderDrawer();
    renderStat();
    const b = $('#stat button');
    if (!S.drawer && b) b.focus();
    G.resized();
  },
  notes: b => {
    S.notes = b.checked;
    renderDrawer();
  },
  problem: b => goProblem(S.problems[Number(b.dataset.i)]),
  theme: () => {
    const t = document.documentElement.dataset.theme === 'light' ? 'dark' : 'light';
    document.documentElement.dataset.theme = t;
    storage('localStorage', 'talkbox.theme', t);
  },
  group: b => {
    if (S.open.has(b.dataset.k)) S.open.delete(b.dataset.k);
    else S.open.add(b.dataset.k);
    renderTree();
  },
  pack: s => {
    S.pack = s.value;
    renderPacks();
    renderTree();
    const again = $('#packs select');
    if (again) again.focus();
  },
  open: b => openFile(b.dataset.k, {instance: b.dataset.inst}),
  openRef: b => {
    const f = S.files.get(b.dataset.k);
    if (!f) return;
    openFile(f.key, {tab: 'json'});
    try { V.goToPath(JSON.parse(b.dataset.p)); } catch (e) { return; }
  },
  openPack: b => {
    S.pack = S.packs.length > 1 ? b.dataset.k : '';
    const inPack = [...S.files.values()].filter(f => f.source === b.dataset.k);
    const cur = current();
    const f = cur && cur.source === b.dataset.k ? cur : inPack.find(x => x.category === 'dialogue' && x.winner) || inPack.find(x => x.category === 'npc') || inPack[0];
    if (!f) {
      toast('This pack is empty. Make a dialogue or NPC for it.');
      return;
    }
    openFile(f.key);
  },
  jump: b => {
    const i = Number(b.dataset.i);
    openFile(b.dataset.k, {node: b.dataset.n, line: b.dataset.kind === 'line' ? i : 0, choice: b.dataset.kind === 'choice' ? i : 0, tab: S.tab === 'script' ? 'script' : 'graph'});
  },
  tab: b => {
    showTab(b.dataset.k);
    storage('localStorage', prefs() + 'tab', S.tab);
    const t = $('#tabs [aria-selected=true]');
    if (t && !$('#jsonta')) t.focus();
  },
  jsonGo: b => V.goTo(Number(b.dataset.i)),
  scriptNode: b => select(b.dataset.n),
  json: async b => {
    const f0 = current();
    const path = F.pathOf(b);
    const ctx = F.contextFor(path);
    const old = M.rawAt(ctx.read, path);
    const next = await editJson(String(path[path.length - 1] ?? ctx.read.id), old === undefined ? 'null' : old, ctx.read.id + ' ' + J.pathText(path).slice(1));
    if (next === null || next === old || current() !== f0) return;
    if (M.rawAt(ctx.read, path) !== old) {
      toast('The file was changed while this was open. Nothing was applied.');
      return;
    }
    F.setAt(ctx, path, new J.Raw(next));
  },
  set: el => {
    const path = F.pathOf(el);
    const ctx = F.contextFor(path);
    const raw = el.value;
    const live = el.dataset.live ? {tag: 'set' + el.dataset.p, typing: true, live: true} : {};
    el.setAttribute('aria-invalid', 'false');
    if (raw === '' || raw === el.dataset.def) {
      F.setAt(ctx, el.dataset.keep ? path.slice(0, -1) : path, undefined, live);
      return;
    }
    if (el.dataset.kind === 'num') {
      const t = raw.trim();
      if (!J.isJsonNumber(t) && !t.includes('{param.')) {
        el.setAttribute('aria-invalid', 'true');
        toast('"' + raw + '" is not a number.');
        return;
      }
      F.setAt(ctx, path, t.includes('{param.') ? t : new J.Raw(t), live);
      return;
    }
    F.setAt(ctx, path, raw, live);
  },
  fallback: el => {
    const path = F.pathOf(el);
    const ctx = F.contextFor(path);
    const slot = M.textSlot(M.at(value(ctx.read), path), path, 'field');
    if (slot) F.commit(ctx, M.textEdits(slot, el.value), {tag: 'set' + el.dataset.p, typing: true, live: true});
  },
  toggle: el => {
    const path = F.pathOf(el);
    const ctx = F.contextFor(path);
    const def = el.dataset.def === '1';
    F.setAt(ctx, path, el.checked === def && !(path[0] === 'variants') ? undefined : el.checked);
  },
  tag: b => insertTag(b.closest('.tags').nextElementSibling.querySelector('textarea'), b.dataset.t),
  tagsel: s => {
    const t = s.value;
    s.value = '';
    if (t) insertTag(s.closest('.tags').nextElementSibling.querySelector('textarea'), t);
  },
  play: async () => {
    const f = current();
    if (!f || !await savedFirst([f, ...M.templateChain(f)], 'play')) return;
    await game(() => api.play(f.id, S.node), 'Started in the game.');
  },
  summon: async () => {
    const f = current();
    if (!await savedFirst([f], 'summon')) return;
    await game(() => api.summon(f.id), 'Summoned.');
  },
  talk: async () => {
    const f = current();
    const v = value(f);
    const d = isObject(v) && typeof v.dialogue === 'string' ? winner('dialogue', M.fullIdOf(v.dialogue, f)) : null;
    if (!await savedFirst([f, d], 'talk')) return;
    await game(() => api.talk(f.id), 'Started.');
  }
});

function insertTag(ta, tag) {
  if (!ta || ta.readOnly) return;
  const s = ta.selectionStart;
  const e = ta.selectionEnd;
  const point = tag.endsWith('/');
  const open = '[' + tag + ']';
  const close = point ? '' : '[/' + tag.split('=')[0] + ']';
  const v = ta.value;
  ta.value = v.slice(0, s) + open + (point ? '' : v.slice(s, e)) + close + v.slice(point ? s : e);
  const p = point ? s + open.length : e + open.length;
  ta.focus();
  ta.setSelectionRange(point ? p : s + open.length, p);
  ta.dispatchEvent(new Event('input', {bubbles: true}));
}
