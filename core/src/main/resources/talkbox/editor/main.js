import './actions.js';
import './input.js';
import './media.js';
import {prefs} from './actions.js';
import {connect} from './api.js';
import * as M from './model.js';
import {openFile, render, select} from './panes.js';
import {readRoute, route} from './route.js';
import {S, broken, current, file, isDialogue, list, load, pollNow, startPolling, unreachable} from './store.js';
import {on, storage, toast} from './util.js';

const TABS = ['graph', 'script', 'json', 'form'];
let connected = false;
let again = 0;

on({
  retry: async () => {
    if (!S.loaded) return start();
    try {
      await load();
      await pollNow();
      toast('Connected again.');
    } catch (e) {
      unreachable(e);
      toast('Still no answer.');
    }
  }
});

addEventListener('hashchange', () => {
  if (!location.hash.startsWith('#!') && location.hash.length > 1) {
    connected = false;
    start();
    return;
  }
  const r = readRoute();
  if (r && r !== 'home' && file(r.key)) openFile(r.key, {node: r.node || undefined, tab: r.tab});
});

async function start() {
  clearTimeout(again);
  try {
    if (!connected) await connect();
    connected = true;
    S.status = 'ok';
    await load();
  } catch (e) {
    unreachable(e);
    render();
    if (S.status === 'gone') again = setTimeout(start, 3000);
    return;
  }
  startPolling();
  if (S.view === 'file' && current()) {
    render();
    route();
    return;
  }
  S.tab = storage('localStorage', prefs() + 'tab') || 'graph';
  const r = readRoute();
  const known = r && r !== 'home' ? file(r.key) : null;
  if (known) {
    const found = isDialogue(known) && !broken(known) && (r.node === '@start' || M.view(known).nodes.has(r.node));
    openFile(known.key, {node: found ? r.node : undefined, tab: TABS.includes(r.tab) ? r.tab : undefined});
  } else if (r === 'home' || !list('dialogue').length) {
    S.view = 'home';
    render();
  } else {
    const dialogues = list('dialogue');
    openFile((dialogues.find(x => /(^|\/)main$/.test(x.short)) || dialogues[0]).key);
  }
}

const theme = storage('localStorage', 'talkbox.theme');
if (theme === 'light' || theme === 'dark') document.documentElement.dataset.theme = theme;
start();

export {openFile, select};
