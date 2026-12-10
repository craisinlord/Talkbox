import {storage} from './util.js';

const TOKEN = 'talkbox.token';
let token = '';

export class ApiError extends Error {
  constructor(kind, message, status) {
    super(message);
    this.kind = kind;
    this.status = status || 0;
  }
}

let pending = '';

function takeCode() {
  const fragment = location.hash.slice(1);
  if (!fragment || fragment.startsWith('!')) return pending;
  history.replaceState(null, '', location.pathname + location.search);
  const m = /^c-([A-Za-z0-9_-]{1,200})$/.exec(fragment);
  return m ? m[1] : pending;
}

export async function connect() {
  const code = pending = takeCode();
  token = storage('sessionStorage', TOKEN) || '';
  if (!code) return;
  try {
    const answer = await call('POST', 'session', {code}, true);
    pending = '';
    token = String(answer.token);
    storage('sessionStorage', TOKEN, token);
  } catch (e) {
    if (e.kind !== 'gone') pending = '';
    if (e.kind !== 'denied' || !token) throw e;
  }
}

async function call(method, path, body, bare) {
  let response;
  try {
    response = await fetch('/api/' + path, {
      method,
      headers: {...bare ? {} : {'X-Talkbox-Token': token}, ...body === undefined ? {} : {'Content-Type': 'application/json'}},
      body: body === undefined ? undefined : JSON.stringify(body),
      cache: 'no-store',
      credentials: 'omit',
      redirect: 'error'
    });
  } catch (e) {
    throw new ApiError('gone', 'The editor server is not answering.');
  }
  if (response.status === 401) throw new ApiError('denied', 'This page is no longer connected.', 401);
  let data;
  try {
    data = await response.json();
  } catch (e) {
    throw new ApiError(response.ok ? 'gone' : 'error', 'The editor server sent an unreadable answer.', response.status);
  }
  if (!response.ok) throw new ApiError('error', String(data && data.error || 'Error ' + response.status), response.status);
  return data;
}

export const api = {
  workspace: since => call('POST', 'workspace', since ? {since} : {}),
  state: () => call('GET', 'state'),
  check: changes => call('POST', 'check', {changes}),
  save: (changes, force) => call('POST', 'save', {changes, force: !!force}),
  pack: name => call('POST', 'pack', {name}),
  play: (dialogue, node) => call('POST', 'play', {dialogue, node}),
  sequence: (sequence, track, step = 0) => call('POST', 'sequence', {sequence, track, step}),
  summon: npc => call('POST', 'summon', {npc}),
  talk: npc => call('POST', 'talk', {npc}),
  animate: (kind, name) => call('POST', 'animate', {kind, name}),
  here: () => call('GET', 'here'),
  stats: () => call('GET', 'stats'),
  lang: () => call('GET', 'lang'),
  media: () => call('GET', 'media'),
  mediaChange: body => call('POST', 'media', body),
  expression: text => call('POST', 'expression', {text}),
  asset: async (pack, path) => {
    let response;
    try {
      response = await fetch('/api/asset?pack=' + encodeURIComponent(pack) + '&path=' + encodeURIComponent(path), {
        headers: {'X-Talkbox-Token': token}, cache: 'no-store', credentials: 'omit', redirect: 'error'
      });
    } catch (e) {
      throw new ApiError('gone', 'The editor server is not answering.');
    }
    if (!response.ok) throw new ApiError(response.status === 401 ? 'denied' : 'error', response.status === 404 ? 'The file was not found.' : 'The file could not be loaded.', response.status);
    const blob = await response.blob();
    return await new Promise((ok, fail) => {
      const reader = new FileReader();
      reader.onload = () => ok(String(reader.result));
      reader.onerror = () => fail(new ApiError('error', 'The file could not be read.'));
      reader.readAsDataURL(blob);
    });
  },
  doc: name => call('GET', 'doc/' + encodeURIComponent(name))
};
