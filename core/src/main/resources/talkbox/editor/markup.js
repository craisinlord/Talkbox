import {Html, color, esc, h} from './util.js';

const RANGE = new Set(['b', 'i', 'u', 's', 'color', 'gradient', 'small', 'big', 'font', 'shake', 'wave', 'rainbow', 'speed', 'noskip', 'mood', 'voice']);
const POINT = new Set(['pause', 'player', 'npc', 'var', 'affinity', 'affinity_tier', 'reputation', 'reputation_tier', 'item', 'sound', 'music', 'camera', 'gesture', 'emote', 'action', 'mood', 'voice']);
const PAUSE = new Map([['short', 0.25], ['medium', 0.5], ['long', 1]]);

function tagEnd(text, open) {
  let quoted = false;
  for (let i = open + 1; i < text.length; i++) {
    const c = text[i];
    if (quoted) {
      if (c === '\\' && i + 1 < text.length) i++;
      else if (c === '"') quoted = false;
      else if (c === '\n') return -1;
    } else if (c === '"') quoted = true;
    else if (c === ']') return i;
    else if (c === '[' || c === '\n') return -1;
  }
  return -1;
}

const NAME = /^[A-Za-z_][A-Za-z0-9_-]*(?::[A-Za-z_][A-Za-z0-9_-]*)?/;

function readValue(s) {
  if (!s || /^\s/.test(s)) return null;
  if (s[0] !== '"') {
    const m = /^\S+/.exec(s);
    return [m[0], m[0].length];
  }
  let out = '';
  for (let i = 1; i < s.length; i++) {
    if (s[i] === '\\' && i + 1 < s.length) out += s[++i];
    else if (s[i] === '"') return [out, i + 1];
    else out += s[i];
  }
  return null;
}

function lex(body) {
  const s = body.trim();
  if (!s) return {form: 'broken'};
  if (s === '/') return {form: 'closeAll'};
  if (s[0] === '/') {
    const name = s.slice(1).trim();
    const m = NAME.exec(name);
    return m && m[0] === name ? {form: 'close', name: name.toLowerCase()} : {form: 'broken'};
  }
  const point = s.endsWith('/');
  let rest = point ? s.slice(0, -1) : s;
  const m = NAME.exec(rest);
  if (!m) return {form: 'broken'};
  rest = rest.slice(m[0].length);
  let value = null;
  if (rest[0] === '=') {
    const v = readValue(rest.slice(1));
    if (!v) return {form: 'broken'};
    value = v[0];
    rest = rest.slice(1 + v[1]);
  }
  const attributes = new Map();
  while (rest.trim()) {
    if (!/^\s/.test(rest)) return {form: 'broken'};
    rest = rest.trimStart();
    const k = NAME.exec(rest);
    if (!k) return {form: 'broken'};
    rest = rest.slice(k[0].length);
    let av = 'true';
    if (rest[0] === '=') {
      const v = readValue(rest.slice(1));
      if (!v) return {form: 'broken'};
      av = v[0];
      rest = rest.slice(1 + v[1]);
    }
    attributes.set(k[0].toLowerCase(), av);
  }
  return {form: point ? 'point' : 'open', name: m[0].toLowerCase(), value, attributes};
}

function styleOf(stack) {
  const a = {scale: 1, speed: 1};
  for (const x of stack) {
    const n = x.name;
    if (n === 'b' || n === 'i' || n === 'u' || n === 's') a[n] = true;
    else if (n === 'color') {
      a.color = x.value;
      a.gradient = a.rainbow = null;
    } else if (n === 'gradient') {
      a.gradient = x;
      a.color = a.rainbow = null;
    } else if (n === 'rainbow') {
      a.rainbow = x;
      a.color = a.gradient = null;
    } else if (n === 'small') a.scale *= 0.75;
    else if (n === 'big') a.scale *= 1.5;
    else if (n === 'wave') a.wave = true;
    else if (n === 'shake') a.shake = true;
    else if (n === 'speed') a.speed *= Number(x.value) || 0;
  }
  a.scale = Math.min(3, Math.max(0.4, a.scale));
  return a;
}

export function parseMarkup(text, sample) {
  const out = [];
  const tokens = [];
  const stack = [];
  let style = styleOf(stack);
  let from = 0;
  let i = 0;
  const flush = to => {
    if (to > from) tokens.push({s: from, e: to, k: ''});
  };
  const token = (s, e, k) => {
    flush(s);
    tokens.push({s, e, k});
    from = e;
  };
  const push = (c, value) => {
    const o = {k: 'c', c, style, value: !!value};
    if (style.gradient) o.g = style.gradient.length = (style.gradient.length || 0) + 1;
    out.push(o);
  };
  const pushText = (t, value) => {
    for (const c of t) push(c, value);
  };
  while (i < text.length) {
    const c = text[i];
    if (c === '\\' && i + 1 < text.length && '[]\\'.includes(text[i + 1])) {
      push(text[i + 1]);
      i += 2;
      continue;
    }
    if (c === '{') {
      const m = /^\{param\.[^{}]*\}/.exec(text.slice(i, i + 200));
      if (m) {
        token(i, i + m[0].length, 'par');
        pushText(m[0], true);
        i += m[0].length;
        continue;
      }
    }
    if (c === ']') {
      token(i, i + 1, 'bad');
      push(c);
      i++;
      continue;
    }
    if (c !== '[') {
      const point = text.codePointAt(i);
      const ch = String.fromCodePoint(point);
      push(ch);
      i += ch.length;
      continue;
    }
    const end = tagEnd(text, i);
    if (end < 0) {
      token(i, i + 1, 'bad');
      push('[');
      i++;
      continue;
    }
    const tag = lex(text.slice(i + 1, end));
    let bad = false;
    if (tag.form === 'broken') bad = true;
    else if (tag.form === 'closeAll') stack.length = 0;
    else if (tag.form === 'close') {
      const at = stack.map(x => x.name).lastIndexOf(tag.name);
      if (at < 0 || at !== stack.length - 1) bad = true;
      if (at >= 0) stack.length = at;
    } else if (tag.form === 'open') {
      if (POINT.has(tag.name) && !RANGE.has(tag.name)) bad = true;
      else stack.push(tag);
    } else if (RANGE.has(tag.name) && !POINT.has(tag.name)) bad = true;
    else if (tag.name === 'pause') out.push({k: 'p', t: PAUSE.get(String(tag.value).toLowerCase()) ?? Math.min(60, Math.max(0, Number(tag.value) || 0))});
    else if (tag.name === 'player') pushText(sample.player, true);
    else if (tag.name === 'npc') pushText(sample.npc, true);
    else if (tag.name === 'var') pushText(tag.attributes.get('default') || String(tag.value || 'value').split('.').pop(), true);
    else if (tag.name === 'affinity' || tag.name === 'reputation') pushText('42', true);
    else if (tag.name === 'affinity_tier' || tag.name === 'reputation_tier') pushText('Friend', true);
    else out.push({k: 'q', name: tag.name, value: tag.value});
    style = styleOf(stack);
    token(i, end + 1, bad ? 'bad' : 'tag');
    i = end + 1;
  }
  flush(text.length);
  return {out, tokens};
}

const NO_SAMPLE = {player: 'Player', npc: 'NPC'};

export function fillParams(text, params) {
  if (!params || !text.includes('{param.')) return text;
  return text.replace(/\{param\.([^{}]*)\}/g, (m, name) => {
    const v = params.get(name);
    return v === undefined ? m : typeof v === 'object' && v !== null ? String(v.fallback ?? m) : String(v);
  });
}

export function plain(text, params) {
  const t = fillParams(String(text ?? ''), params);
  if (!/[[\]\\]/.test(t)) return t;
  return parseMarkup(t, NO_SAMPLE).out.filter(o => o.k === 'c').map(o => o.c).join('');
}

export function highlight(text) {
  const t = String(text ?? '');
  const parts = parseMarkup(t, NO_SAMPLE).tokens.map(k => {
    const s = esc(t.slice(k.s, k.e));
    return k.k ? '<span class="' + k.k + '">' + s + '</span>' : s;
  });
  return new Html(parts.join('') + '\u200b');
}

function rgb(value) {
  let v = color(value).slice(1);
  if (v.length === 3) v = [...v].map(x => x + x).join('');
  return [0, 2, 4].map(k => parseInt(v.slice(k, k + 2), 16) || 0);
}

function blend(stops, f) {
  const at = f * (stops.length - 1);
  const k = Math.min(Math.floor(at), stops.length - 2);
  const a = rgb(stops[k]);
  const b = rgb(stops[k + 1]);
  return 'rgb(' + a.map((x, n) => Math.round(x + (b[n] - x) * (at - k))).join(',') + ')';
}

export function render(text, sample, params) {
  const parsed = parseMarkup(fillParams(String(text ?? ''), params), sample);
  const words = [];
  let word = [];
  let n = 0;
  for (const o of parsed.out) {
    if (o.k !== 'c') continue;
    const s = o.style;
    const css = [];
    const cls = ['c'];
    if (s.b) css.push('font-weight:700');
    if (s.i) css.push('font-style:italic');
    if (s.u || s.s) css.push('text-decoration:' + [s.u && 'underline', s.s && 'line-through'].filter(Boolean).join(' '));
    if (s.scale !== 1) css.push('font-size:' + s.scale + 'em');
    if (s.color) css.push('color:' + color(s.color, 'inherit'));
    if (s.gradient) {
      const stops = String(s.gradient.value || '').split(',').map(x => x.trim());
      if (stops.length > 1) css.push('color:' + blend(stops.slice(0, 32), s.gradient.length > 1 ? (o.g - 1) / (s.gradient.length - 1) : 0));
    }
    if (s.wave) {
      cls.push('wv');
      css.push('animation-delay:' + (-(n % 20) * 0.09).toFixed(2) + 's');
    }
    if (s.shake) {
      cls.push('sk');
      css.push('animation-delay:' + (-(n * 37 % 28) / 100).toFixed(2) + 's');
    }
    if (s.rainbow) {
      cls.push('rb');
      css.push('color:#ff6b6b', 'animation-delay:' + (-(n % 40) * 0.09).toFixed(2) + 's');
    }
    if (o.value) cls.push('val');
    n++;
    if (o.c === ' ' || o.c === '\n') {
      words.push(h`<span class="w">${word}</span>${o.c === '\n' ? new Html('<br>') : ' '}`);
      word = [];
    } else {
      word.push(h`<span class="${cls.join(' ')}" style="${css.join(';')}">${o.c}</span>`);
    }
  }
  words.push(h`<span class="w">${word}</span>`);
  return {html: h`${words}`, out: parsed.out};
}

export function wordCount(text) {
  return (plain(text).match(/\S+/g) || []).length;
}
