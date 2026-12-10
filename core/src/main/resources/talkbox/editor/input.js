import {boxClosed, closePops, doSave} from './dialogs.js';
import * as G from './graph.js';
import {moveRow, renderInspector, writeText} from './inspector.js';
import * as J from './json.js';
import {highlight} from './markup.js';
import {render} from './panes.js';
import {pickerCancel, pickerClick, pickerClosed, pickerInput} from './picker.js';
import {route} from './route.js';
import {renderTop, renderTree} from './shell.js';
import {homeInput} from './start.js';
import {S, current, dirtyFiles, flushDrafts, step} from './store.js';
import {$, $$, debounce, handler, put, refocusing, storage, toast} from './util.js';
import * as V from './views.js';

function failed(e) {
  if (!(e instanceof J.JsonError)) throw e;
  toast(e.message);
  render();
}

function safely(run) {
  try {
    const r = run();
    if (r && typeof r.catch === 'function') r.catch(failed);
  } catch (e) {
    failed(e);
  }
}

document.addEventListener('mousedown', e => {
  if (e.target.closest('[data-a=tag]')) e.preventDefault();
  if (!e.target.closest('.pop') && !e.target.closest('[data-a=target],[data-a=nodeMenu],[data-a=addNode]')) closePops();
});

document.addEventListener('click', e => {
  if (e.target.closest('#dlg')) {
    pickerClick(e);
    return;
  }
  if (e.target === $('#box')) return;
  const b = e.target.closest('[data-a]');
  if (!b || b.tagName === 'SELECT' || b.tagName === 'TEXTAREA' || b.tagName === 'FORM' || b.tagName === 'INPUT' || b.disabled) return;
  const f = handler(b.dataset.a);
  if (f) safely(() => f(b, e));
});

document.addEventListener('submit', e => {
  e.preventDefault();
  if (e.target.dataset.a === 'packForm') handler('newPack')();
});

const searchSoon = debounce(renderTree, 150);

document.addEventListener('input', e => {
  const t = e.target;
  if (t.closest('#dlg')) {
    pickerInput(e);
    return;
  }
  if (t.id === 'q') {
    S.query = t.value;
    searchSoon();
    return;
  }
  if (t.id === 'npack') {
    homeInput(t);
    return;
  }
  if (t.dataset.a === 'text') {
    put(t.previousElementSibling, highlight(t.value));
    const id = t.dataset.n;
    const i = Number(t.dataset.i);
    if (t.closest('#script') && id !== S.node) {
      S.node = id;
      V.markScript();
    }
    if (!writeText(id, t.dataset.k, i, t.value, !!t.dataset.param)) render();
    return;
  }
  if (t.dataset.a === 'homeField' || t.dataset.a === 'homeParam' || t.dataset.live) {
    const f = handler(t.dataset.a);
    if (f) f(t, e);
  }
});

document.addEventListener('change', e => {
  const t = e.target;
  if (t.closest('#dlg')) {
    pickerInput(e);
    return;
  }
  if (!t.dataset.a || t.dataset.a === 'text' || t.dataset.live || t.dataset.a === 'homeField' || t.dataset.a === 'homeParam') return;
  const f = handler(t.dataset.a);
  if (f) safely(() => f(t, e));
});

document.addEventListener('focusin', e => {
  const t = e.target;
  if (refocusing || !t.closest || !t.closest('#script') || t.dataset.a !== 'text') return;
  const i = Number(t.dataset.i);
  if (t.dataset.n === S.node && (t.dataset.k === 'line' ? i === S.line : t.dataset.k === 'choice' ? i === S.choice : true)) return;
  S.node = t.dataset.n;
  S.line = t.dataset.k === 'line' ? i : 0;
  S.choice = t.dataset.k === 'choice' ? i : 0;
  V.markScript();
  renderTop();
  renderInspector();
  route();
});

document.addEventListener('keydown', e => {
  const t = e.target;
  if (e.key === 'Escape') {
    if ($('.pop')) {
      closePops(true);
      e.preventDefault();
      return;
    }
    if (t.id === 'q' && t.value) {
      t.value = '';
      S.query = '';
      renderTree();
      e.preventDefault();
      return;
    }
  }
  const hand = t.closest && t.closest('.hand');
  if (hand && e.altKey && (e.key === 'ArrowUp' || e.key === 'ArrowDown')) {
    e.preventDefault();
    const i = Number(hand.dataset.i);
    moveRow(i, i + (e.key === 'ArrowUp' ? -1 : 1));
    return;
  }
  const inTree = t.closest && t.closest('#tree');
  if (inTree && (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Home' || e.key === 'End')) {
    const all = $$('button', inTree);
    const i = all.indexOf(t);
    const next = e.key === 'Home' ? all[0] : e.key === 'End' ? all[all.length - 1] : all[i + (e.key === 'ArrowDown' ? 1 : -1)];
    if (next) {
      e.preventDefault();
      t.tabIndex = -1;
      next.tabIndex = 0;
      next.focus();
    }
    return;
  }
  if (inTree && t.dataset.a === 'group' && (e.key === 'ArrowRight' && !S.open.has(t.dataset.k) || e.key === 'ArrowLeft' && S.open.has(t.dataset.k))) {
    e.preventDefault();
    handler('group')(t);
    return;
  }
  if (t.getAttribute && t.getAttribute('role') === 'tab' && t.closest('#tabs') && (e.key === 'ArrowRight' || e.key === 'ArrowLeft')) {
    const all = $$('#tabs [role=tab]');
    const next = all[(all.indexOf(t) + (e.key === 'ArrowRight' ? 1 : -1) + all.length) % all.length];
    e.preventDefault();
    handler('tab')(next);
    const again = $('#tabs [aria-selected=true]');
    if (again) again.focus();
    return;
  }
  const c = e.ctrlKey || e.metaKey;
  if (!c || e.altKey) return;
  const k = e.key.toLowerCase();
  if (k === 's') {
    e.preventDefault();
    if ($('#dlg').open) return;
    if ($('#box').open) {
      const b = $('#revsave');
      if (b && !b.disabled) b.click();
      return;
    }
    if (dirtyFiles().length) doSave();
    return;
  }
  if ($('#dlg').open || $('#box').open) return;
  if (k === 'k') {
    e.preventDefault();
    const q = $('#q');
    if (S.view === 'home' && current()) {
      S.view = 'file';
      render();
    }
    q.focus();
    q.select();
    return;
  }
  const own = t.tagName === 'INPUT' && t.type !== 'checkbox' && !t.dataset.live;
  if (own || !current() || S.view === 'home') return;
  if (k === 'z' && !e.shiftKey) {
    e.preventDefault();
    step(current(), true);
  } else if (k === 'y' || k === 'z' && e.shiftKey) {
    e.preventDefault();
    step(current(), false);
  }
});

let dragged = null;
const clearOver = () => $$('.lrow.over').forEach(x => x.classList.remove('over'));
document.addEventListener('dragstart', e => {
  const g = e.target.closest && e.target.closest('.hand');
  if (!g) return;
  dragged = Number(g.dataset.i);
  e.dataTransfer.setData('text/plain', '');
  e.dataTransfer.effectAllowed = 'move';
});
document.addEventListener('dragover', e => {
  const r = e.target.closest && e.target.closest('#llist .lrow');
  clearOver();
  if (r && dragged !== null) {
    e.preventDefault();
    r.classList.add('over');
  }
});
document.addEventListener('drop', e => {
  const r = e.target.closest && e.target.closest('#llist .lrow');
  if (r && dragged !== null) {
    e.preventDefault();
    const from = dragged;
    dragged = null;
    moveRow(from, Number(r.dataset.i));
  }
  clearOver();
});
document.addEventListener('dragend', () => {
  dragged = null;
  clearOver();
});

$('#dlg').addEventListener('close', pickerClosed);
$('#dlg').addEventListener('cancel', pickerCancel);
$('#box').addEventListener('close', boxClosed);

(() => {
  const g = $('.grip');
  let x0 = null;
  let w0 = 0;
  let width = 0;
  const set = w => {
    width = Math.round(Math.max(330, Math.min(innerWidth * 0.55, w)));
    document.documentElement.style.setProperty('--insp', width + 'px');
    G.resized();
  };
  const keep = () => { if (width) storage('localStorage', 'talkbox.width', String(width)); };
  const known = Number(storage('localStorage', 'talkbox.width'));
  if (known >= 330 && known < 1200) document.documentElement.style.setProperty('--insp', Math.min(known, innerWidth * 0.5) + 'px');
  g.addEventListener('pointerdown', e => {
    x0 = e.clientX;
    w0 = $('#insp').offsetWidth;
    g.setPointerCapture(e.pointerId);
  });
  g.addEventListener('pointermove', e => { if (x0 !== null) set(w0 + x0 - e.clientX); });
  g.addEventListener('lostpointercapture', () => {
    if (x0 !== null) keep();
    x0 = null;
  });
  g.addEventListener('keydown', e => {
    const s = e.key === 'ArrowLeft' ? 24 : e.key === 'ArrowRight' ? -24 : 0;
    if (!s) return;
    e.preventDefault();
    set($('#insp').offsetWidth + s);
    keep();
  });
})();

addEventListener('resize', debounce(() => G.resized(), 60));
addEventListener('beforeunload', e => {
  flushDrafts();
  if (!dirtyFiles().length) return;
  e.preventDefault();
  e.returnValue = '';
});
addEventListener('pagehide', flushDrafts);
