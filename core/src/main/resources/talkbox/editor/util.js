export const $ = (s, r = document) => r.querySelector(s);
export const $$ = (s, r = document) => [...r.querySelectorAll(s)];

const MAP = new Map([['&', '&amp;'], ['<', '&lt;'], ['>', '&gt;'], ['"', '&quot;'], ["'", '&#39;'], ['`', '&#96;']]);
export const esc = v => String(v).replace(/[&<>"'`]/g, c => MAP.get(c));

export class Html {
  constructor(s) {
    this.s = s;
  }

  toString() {
    return this.s;
  }
}

function part(v) {
  if (v instanceof Html) return v.s;
  if (v === null || v === undefined || v === false || v === true) return '';
  if (Array.isArray(v)) {
    let out = '';
    for (const x of v) out += part(x);
    return out;
  }
  return esc(v);
}

export function h(strings, ...values) {
  let out = strings[0];
  for (let i = 0; i < values.length; i++) out += part(values[i]) + strings[i + 1];
  return new Html(out);
}

export function put(el, html) {
  if (!(html instanceof Html)) throw new Error('not Html');
  el.innerHTML = html.s;
}

const shown = new WeakMap();

export function putNew(el, html) {
  if (shown.get(el) === html.s) return false;
  put(el, html);
  shown.set(el, html.s);
  return true;
}

export function make(html) {
  const t = document.createElement('template');
  put(t, html);
  return t.content.firstElementChild;
}

const ICON = {
  lines: 'M2.5 3.5h11v7h-6l-3 2.5v-2.5h-2z', choice: 'M2.5 8h4M6.500 8c2 0 1.500-4.500 4-4.500h3M6.500 8c2 0 1.500 4.500 4 4.500h3M6.500 8h7', branch: 'M8 2l5.500 6L8 14 2.500 8z',
  action: 'M9 1.800L3.500 9H7.500L6.800 14.200 12.500 6.800H8.500z', call: 'M3 4h7.500a3 3 0 0 1 0 6H5M7.500 7.500L5 10l2.500 2.500', jump: 'M3 8h10M9.500 4.500L13 8l-3.500 3.500',
  end: 'M4 4h8v8H4z', hand: 'M8 2v7M5 6l3 3 3-3M2.500 9.500v4h11v-4', input: 'M2 4.500h12v7H2zM4.500 7v2', addon: 'M6 2.500h4v3h3.500v8h-11v-8H6zM6 5.500h4',
  gift: 'M2.500 6h11v2.500h-11zM3.500 8.500v5h9v-5M8 6v7.500M8 6C6 6 4.500 5 5 3.700S7.500 3.500 8 6c.500-2.500 2.500-3.600 3-2.300S10 6 8 6',
  search: 'M7 12A5 5 0 1 0 7 2a5 5 0 0 0 0 10zM10.700 10.700L14 14', chev: 'M6 3.500L10.500 8 6 12.500', down: 'M3.500 6L8 10.500 12.500 6',
  undo: 'M6 3L2.500 6.500 6 10M3 6.500h6.500a3.700 3.700 0 0 1 0 7.400H7', redo: 'M10 3l3.500 3.500L10 10M13 6.500H6.500a3.700 3.700 0 0 0 0 7.400H9',
  check: 'M3 8.500l3.300 3.300L13 4.500', play: 'M4.500 2.800v10.400L13 8z', grip: 'M6 4h.010M10 4h.010M6 8h.010M10 8h.010M6 12h.010M10 12h.010',
  cond: 'M2.500 3h11L9.500 8v4.500l-3 1.200V8z', plus: 'M8 3v10M3 8h10', x: 'M4 4l8 8M12 4l-8 8', minus: 'M3 8h10',
  warn: 'M8 2L14.500 13.500h-13zM8 6.500v3M8 11.500h.010', err: 'M8 14A6 6 0 1 0 8 2a6 6 0 0 0 0 12zM6 6l4 4M10 6l-4 4', info: 'M8 14A6 6 0 1 0 8 2a6 6 0 0 0 0 12zM8 7.500v3.500M8 5h.010',
  back: 'M6.500 3.500L3 7l3.500 3.500M3 7h7a3 3 0 0 1 3 3v2.500', lock: 'M4 7.500h8v6H4zM5.500 7.500V5a2.500 2.500 0 0 1 5 0v2.500',
  sun: 'M8 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8 1.500v1.300M8 13.200v1.300M1.500 8h1.300M13.200 8h1.300M3.400 3.400l.9.9M11.700 11.700l.9.9M3.400 12.600l.9-.9M11.700 4.300l.9-.9',
  replay: 'M3.500 8a4.500 4.500 0 1 0 1.600-3.400L3 6.500M3 3v3.500h3.500', fit: 'M2.500 6V2.500H6M10 2.500h3.500V6M13.500 10v3.500H10M6 13.500H2.500V10',
  file: 'M4 2h5l3 3v9H4zM9 2v3h3', dots: 'M3.500 8h.010M8 8h.010M12.500 8h.010', stop: 'M3 8h7M11.500 4v8',
  trade: 'M2.500 5.500h9M9 3l2.500 2.500L9 8M13.500 10.500h-9M7 8l-2.500 2.500L7 13', film: 'M2.500 3.500h11v9h-11zM2.500 6.500h11M5 3.500l1.500 3M9 3.500l1.500 3',
  gesture: 'M8 5.500a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM3 5l3 3v6M13 5l-3 3v6M6 8h4', copy: 'M5.500 5.500h8v8h-8zM10.500 5.500v-3h-8v8h3', trash: 'M3 4.500h10M6 4.500V3h4v1.500M4.500 4.500l.500 9h6l.500-9',
  image: 'M2.500 3.500h11v9h-11zM2.500 10.500l3-3 3 3 2-2 3 3M10.500 6h.010', sound: 'M2.500 6h2.500L8.500 3v10L5 10H2.500zM11 5.500a3.500 3.500 0 0 1 0 5',
  upload: 'M8 10.500V2.500M5 5.500l3-3 3 3M3 10.500v3h10v-3'
};

const ICONS = new Map(Object.entries(ICON).map(([k, d]) => [k, new Html('<svg class="i" viewBox="0 0 16 16" aria-hidden="true"><path d="' + d + '"/></svg>')]));
export const icon = name => ICONS.get(name) || ICONS.get('file');

export const isObject = v => v !== null && typeof v === 'object' && !Array.isArray(v);
export const has = (o, k) => isObject(o) && Object.prototype.hasOwnProperty.call(o, k);
export const asList = v => v === undefined || v === null ? [] : Array.isArray(v) ? v : [v];
export const plural = (n, one, many) => n + ' ' + (n === 1 ? one : many || one + 's');

export function pretty(id) {
  const s = String(id);
  if (s[0] === '{') return s;
  return s.replace(/^#/, '').replace(/^[\w.-]+:/, '').split('/').pop().replace(/_/g, ' ').replace(/\b[a-z]/g, c => c.toUpperCase());
}

export function debounce(fn, ms) {
  let t = 0;
  const run = (...a) => {
    clearTimeout(t);
    t = setTimeout(() => fn(...a), ms);
  };
  run.cancel = () => clearTimeout(t);
  return run;
}

export function storage(area, key, value) {
  try {
    const s = window[area];
    if (value === undefined) return s.getItem(key);
    if (value === null) s.removeItem(key);
    else s.setItem(key, value);
    return true;
  } catch (e) {
    return value === undefined ? null : false;
  }
}

const NAMES = new Map(Object.entries({
  black: '#777777', dark_blue: '#5a6fd0', dark_green: '#3fae3f', dark_aqua: '#2fb0b0', dark_red: '#c94848', dark_purple: '#b35cc0', gold: '#ffaa00', gray: '#aaaaaa', dark_gray: '#888888',
  blue: '#7a8cff', green: '#55ff55', aqua: '#55ffff', red: '#ff6b6b', light_purple: '#ff8bff', yellow: '#ffff55', white: '#ffffff', accent: '#ffd27a', muted: '#9aa4a6', danger: '#ff7a6b',
  success: '#7fd48a', warning: '#f0c060'
}));

export function color(value, fallback) {
  const v = String(value || '');
  if (/^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/.test(v)) return v;
  if (/^#[0-9a-fA-F]{8}$/.test(v)) return '#' + v.slice(3);
  return NAMES.get(v.toLowerCase()) || fallback || '#f0f1ee';
}

let selector = null;
export const onSelect = f => { selector = f; };
export const emitSelect = (...a) => selector(...a);

const handlers = new Map();
export const on = map => Object.entries(map).forEach(([k, f]) => handlers.set(k, f));
export const handler = name => handlers.get(name);

let toastTimer = 0;
export function toast(text) {
  const e = $('#toast');
  e.textContent = text;
  e.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { e.hidden = true; }, Math.max(4200, text.length * 55));
}

const focusKey = el => ['data-a', 'data-i', 'data-p', 'data-k', 'data-n', 'data-fk', 'id', 'aria-label'].map(a => el.getAttribute(a) || '').join('|') + el.tagName;

export let refocusing = false;

export function keepFocus(root, fn) {
  const a = document.activeElement;
  const inside = a && a !== document.body && root.contains(a);
  const key = inside ? focusKey(a) : null;
  let sel = null;
  if (inside && (a.tagName === 'TEXTAREA' || a.tagName === 'INPUT')) {
    try {
      sel = [a.selectionStart, a.selectionEnd];
    } catch (e) {
      sel = null;
    }
  }
  fn();
  if (!inside || root.contains(document.activeElement)) return;
  const next = $$(a.tagName, root).find(e => focusKey(e) === key);
  if (!next) return;
  refocusing = true;
  next.focus({preventScroll: true});
  refocusing = false;
  if (sel && sel[0] !== null) {
    try {
      next.setSelectionRange(sel[0], sel[1]);
    } catch (e) {
      sel = null;
    }
  }
}

export function lineDiff(a, b) {
  const A = a.split('\n');
  const B = b.split('\n');
  let s = 0;
  while (s < A.length && s < B.length && A[s] === B[s]) s++;
  let e = 0;
  while (e < A.length - s && e < B.length - s && A[A.length - 1 - e] === B[B.length - 1 - e]) e++;
  const out = [];
  for (let i = 0; i < s; i++) out.push({k: ' ', t: A[i], o: i + 1, n: i + 1});
  const MA = A.slice(s, A.length - e);
  const MB = B.slice(s, B.length - e);
  let i = 0;
  let j = 0;
  const del = () => {
    out.push({k: 'd', t: MA[i], o: s + i + 1});
    i++;
  };
  const add = () => {
    out.push({k: 'a', t: MB[j], n: s + j + 1});
    j++;
  };
  if (MA.length * MB.length <= 4000000) {
    const w = MB.length + 1;
    const L = new Int32Array((MA.length + 1) * w);
    for (let x = MA.length - 1; x >= 0; x--) {
      for (let y = MB.length - 1; y >= 0; y--) L[x * w + y] = MA[x] === MB[y] ? L[(x + 1) * w + y + 1] + 1 : Math.max(L[(x + 1) * w + y], L[x * w + y + 1]);
    }
    while (i < MA.length || j < MB.length) {
      if (i < MA.length && j < MB.length && MA[i] === MB[j]) {
        out.push({k: ' ', t: MA[i], o: s + i + 1, n: s + j + 1});
        i++;
        j++;
      } else if (i < MA.length && (j >= MB.length || L[(i + 1) * w + j] >= L[i * w + j + 1])) del();
      else add();
    }
  } else {
    while (i < MA.length) del();
    while (j < MB.length) add();
  }
  for (let x = 0; x < e; x++) out.push({k: ' ', t: A[A.length - e + x], o: A.length - e + x + 1, n: B.length - e + x + 1});
  return out;
}
