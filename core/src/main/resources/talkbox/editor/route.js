import {tabOf} from './kinds.js';
import {S, current, isDialogue} from './store.js';
import {wellFormed} from './keys.js';

export function route() {
  const f = S.view === 'home' ? null : current();
  const hash = f ? '#!' + [f.category, f.id, f.source, isDialogue(f) ? S.node : '', tabOf(f)].map(x => encodeURIComponent(wellFormed(x || ''))).join('/') : '#!home';
  if (location.hash !== hash) history.replaceState(null, '', location.pathname + location.search + hash);
}

export function readRoute() {
  let parts = [];
  try {
    if (location.hash.startsWith('#!')) parts = location.hash.slice(2).split('/').map(decodeURIComponent);
  } catch (e) {
    return null;
  }
  if (parts.length < 3) return parts[0] === 'home' ? 'home' : null;
  return {key: parts[0] + '|' + parts[1] + '|' + parts[2], node: parts[3] || '', tab: parts[4] || 'graph'};
}
