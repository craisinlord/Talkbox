import {closePops} from './dialogs.js';
import * as F from './fields.js';
import * as G from './graph.js';
import {renderInspector} from './inspector.js';
import {isForm, setTab, tabOf} from './kinds.js';
import {highlight} from './markup.js';
import * as M from './model.js';
import {liveNames, renderNpc} from './npc.js';
import {renderTrade, tradeTyped} from './trade.js';
import {kindTyped, renderKindForm} from './kindforms.js';
import {questTyped, renderQuest} from './quest.js';
import {renderPreview} from './preview.js';
import {renderSequence, sequenceTyped} from './seqform.js';
import {renderAsset} from './assetform.js';
import {renderLang} from './langform.js';
import {route} from './route.js';
import {renderBanner, renderDrawer, renderNotice, renderPacks, renderStat, renderTabs, renderTop, renderTree, revealInTree, statSoon, treeSoon} from './shell.js';
import {renderHome} from './start.js';
import {S, broken, current, file, isDialogue, listen} from './store.js';
import {$, $$, debounce, h, isObject, keepFocus, make, onSelect, put, toast} from './util.js';
import * as V from './views.js';

const FORMS = new Map([['npc', {render: renderNpc, typed: liveNames}], ['trade', {render: renderTrade, typed: tradeTyped}], ['quest', {render: renderQuest, typed: questTyped}], ...['bark', 'trigger', 'relationship', 'faction', 'battle'].map(c => [c, {render: renderKindForm, typed: kindTyped}]), ['sequence', {render: renderSequence, typed: sequenceTyped}], ...['asset:speakers', 'asset:themes', 'asset:cameras', 'asset:gestures', 'asset:emotes', 'asset:models', 'asset:styles'].map(c => [c, {render: renderAsset, typed: renderAsset}]), ['asset:lang', {render: renderLang, typed: renderLang}]]);
const formOf = f => FORMS.get(f.category);
const pathOf = o => o.node === '@start' ? ['entries'] : ['nodes', o.node];

const VIEWS = {
  timeline: {layout: 'form', valid: true, render: renderSequence, problems: renderSequence, live: renderSequence},
  graph: {
    layout: 'split', valid: true,
    render: () => {
      if (!$('#graph')) put($('#view'), h``);
      G.renderGraph();
    },
    opened: (o, changed) => G.focusNode(S.node, changed || o.node ? G.homeZoom() : 0),
    shown: () => G.focusNode(S.node),
    typed: id => G.textChanged(id),
    selected: (node, before) => {
      const known = G.graphInfo();
      if (!$('#graph') || !known || known.f !== current() || node !== '@start' && !known.norms.has(node)) G.renderGraph();
      else G.selectionChanged(before);
      if (node !== before) G.ensureVisible(node);
    },
    problems: () => {
      G.problemsChanged();
      refreshErrors();
    }
  },
  script: {
    layout: 'split', valid: true,
    render: () => keepFocus($('#view'), V.renderScript),
    opened: () => V.scrollScript(),
    shown: () => V.scrollScript(),
    typed: () => scriptSoon(),
    selected: () => V.markScript(),
    problems: () => refreshErrors()
  },
  form: {
    layout: 'form', valid: true,
    render: f => keepFocus($('#npcv'), () => formOf(f).render()),
    problems: f => VIEWS.form.render(f),
    live: f => VIEWS.form.render(f)
  },
  json: {
    layout: 'wide',
    render: () => {
      if (!V.jsonShown()) put($('#view'), h``);
      V.renderJson(false);
    },
    opened: o => { if (o.node) V.goToPath(pathOf(o)); },
    shown: () => { if (S.node !== '@start') V.goToPath(['nodes', S.node]); }
  }
};

const viewOf = f => VIEWS[tabOf(f)];
const usable = f => !broken(f) || !viewOf(f).valid;
const open = () => S.view !== 'home' && S.loaded ? current() : null;

function firstNode(f) {
  const v = M.view(f);
  const first = v.entries.find(e => isObject(e) && v.nodes.has(e.goto));
  return first ? first.goto : v.nodes.size ? v.nodes.keys().next().value : '@start';
}

export function render() {
  renderBanner();
  renderTop();
  if (!S.loaded || S.status === 'denied') return;
  if (S.view !== 'home' && !current()) S.view = 'home';
  renderBanner();
  if (S.view === 'home') {
    keepFocus($('#startv'), renderHome);
    renderTop();
    return;
  }
  const f = current();
  const dialogue = isDialogue(f);
  const shown = broken(f) && !dialogue ? VIEWS.json : viewOf(f);
  if (dialogue && !broken(f) && S.node !== '@start' && !M.view(f).nodes.has(S.node)) {
    S.node = firstNode(f);
    S.line = 0;
    S.choice = 0;
  }
  const split = shown.layout === 'split';
  const form = shown.layout === 'form';
  $('#work').classList.toggle('wide', !split);
  $('#insp').hidden = !split;
  $('#npcwrap').hidden = !form;
  $('#view').hidden = form;
  renderPacks();
  renderTree();
  renderTabs();
  renderNotice();
  renderStat();
  renderDrawer();
  if (shown !== VIEWS.json) V.leaveJson();
  if (broken(f) && shown.valid) {
    put($('#view'), h`<div class="waiting"><p>The ${tabOf(f)} comes back when the JSON is valid again.</p><button class="btn" data-a="tab" data-k="json">Open JSON</button></div>`);
  } else shown.render(f);
  if (split) keepFocus($('#insp'), renderInspector);
}

export function select(node, choice, tab) {
  const before = S.node;
  const f = current();
  if (tab) setTab(f, tab);
  if (node !== before) {
    S.line = 0;
    S.choice = 0;
  }
  if (choice !== undefined) S.choice = choice;
  S.node = node;
  closePops();
  route();
  if (tab) {
    render();
    if (tab === 'json') V.goToPath(pathOf({node}));
    return;
  }
  renderTop();
  const shown = viewOf(f);
  if (shown.selected) shown.selected(node, before);
  keepFocus($('#insp'), renderInspector);
}
onSelect(select);

export function openFile(key, o = {}) {
  const f = file(key);
  if (!f) return;
  const changed = S.key !== key;
  S.key = key;
  S.view = 'file';
  S.variant = -1;
  if (o.instance) S.instance = o.instance;
  if (changed) S.where = 'template';
  closePops();
  if (o.tab || !isDialogue(f)) setTab(f, o.tab);
  if (isDialogue(f) && !broken(f)) {
    if (o.node) {
      S.node = o.node;
      S.line = o.line || 0;
      S.choice = o.choice || 0;
    } else if (changed) {
      S.node = firstNode(f);
      S.line = 0;
      S.choice = 0;
    }
  }
  render();
  if (isDialogue(f) && !broken(f)) viewOf(f).opened(o, changed);
  revealInTree();
  route();
}

export function showTab(tab) {
  const f = current();
  setTab(f, tab);
  render();
  route();
  if (isDialogue(f) && !broken(f)) viewOf(f).shown();
}

const scriptSoon = debounce(() => {
  const f = open();
  if (f && isDialogue(f) && !broken(f) && viewOf(f) === VIEWS.script) VIEWS.script.render();
}, 400);

function typed(data) {
  const f = current();
  const own = data.file === f;
  renderTop();
  treeSoon();
  statSoon();
  if (own && data.json) {
    renderNotice();
    return;
  }
  if (own && data.live) {
    if (isForm(f) && formOf(f).typed) formOf(f).typed();
    return;
  }
  const active = document.activeElement;
  const shown = viewOf(f);
  if (own && active && active.closest('#script')) {
    if (data.node === S.node) keepFocus($('#insp'), renderInspector);
  } else {
    if (shown.typed && isDialogue(f)) shown.typed(data.node || S.node);
    refreshTyping();
  }
  renderPreview(false);
}

const HEARD = {
  change: data => {
    if (!S.loaded) return;
    if (data.typing && open()) typed(data);
    else render();
  },
  files: () => render(),
  view: () => render(),
  problems: () => {
    if (S.view === 'home' || !S.loaded) return;
    renderStat();
    renderDrawer();
    treeSoon();
    const f = current();
    if (!f) return;
    if (V.jsonShown()) V.jsonStatus();
    else if (usable(f) && viewOf(f).problems) viewOf(f).problems(f);
  },
  saving: () => renderTop(),
  live: () => {
    renderTop();
    const f = open();
    if (f && usable(f) && viewOf(f).live) viewOf(f).live(f);
  },
  status: () => {
    renderBanner();
    renderTop();
  },
  openFile: key => openFile(key),
  draftsFull: () => toast('The unsaved changes are too large to be kept when this tab is reloaded. Save soon.')
};
listen((what, data) => HEARD[what](data));

function refreshTyping() {
  const a = document.activeElement;
  if (!a || a.tagName !== 'TEXTAREA' || !a.closest('#ibody')) return;
  const hl = a.previousElementSibling;
  if (hl) put(hl, highlight(a.value));
}

function refreshErrors() {
  const f = current();
  const a = document.activeElement;
  if (!isDialogue(f) || tabOf(f) === 'json' || S.node === '@start' && !$('#ibody')) return;
  if (a && a.closest('#ibody') && a.tagName === 'TEXTAREA') {
    const ctx = F.context();
    const v = M.view(f);
    if (!v.nodes.has(S.node)) return;
    const n = M.norm(v.nodes.get(S.node).raw);
    const box = $$('#ibody .errs');
    const kind = a.dataset.k;
    const target = box.find(x => a.closest('.wf').compareDocumentPosition(x) & Node.DOCUMENT_POSITION_FOLLOWING);
    const i = Number(a.dataset.i);
    const path = kind === 'line' ? [...ctx.base, ...n.listPath, ...(n.lone ? [] : [i])] : kind === 'choice' ? [...ctx.base, 'choices', i] : kind === 'hint' ? [...ctx.base, 'choices', i] : [...ctx.base, 'prompt'];
    if (target) target.replaceWith(make(F.problemLines(ctx, path)));
    return;
  }
  const keep = $('#ibody').scrollTop;
  keepFocus($('#insp'), renderInspector);
  $('#ibody').scrollTop = keep;
}
