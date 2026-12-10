export const MAX_DEPTH = 64;
export const MAX_COLUMNS = 140;
const BOM = 0xFEFF;

export class JsonError extends Error {
  constructor(message, line, column, position) {
    super(message);
    this.line = line || 0;
    this.column = column || 0;
    this.position = position || 0;
  }
}

export class Raw {
  constructor(text) {
    this.text = text;
  }
}

const isDigit = c => c >= 48 && c <= 57;

function isNumber(word) {
  return /^-?(0|[1-9][0-9]*)(\.[0-9]+)?([eE][+-]?[0-9]+)?$/.test(word);
}

export function isJsonNumber(word) {
  return isNumber(word);
}

export function lineColumn(text, position) {
  let line = 1;
  let column = 1;
  const end = Math.min(position, text.length);
  for (let i = 0; i < end; i++) {
    if (text.charCodeAt(i) === 10) {
      line++;
      column = 1;
    } else {
      column++;
    }
  }
  return {line, column};
}

class Parser {
  constructor(text) {
    this.text = text;
    this.pos = text.charCodeAt(0) === BOM ? 1 : 0;
  }

  fail(message) {
    const {line, column} = lineColumn(this.text, this.pos);
    return new JsonError(`Invalid JSON at line ${line}, column ${column}: ${message}`, line, column, this.pos);
  }

  skip() {
    const t = this.text;
    let p = this.pos;
    for (;;) {
      const c = t.charCodeAt(p);
      if (c !== 32 && c !== 10 && c !== 13 && c !== 9) break;
      p++;
    }
    this.pos = p;
  }

  value(depth) {
    if (depth > MAX_DEPTH) throw this.fail('nested deeper than ' + MAX_DEPTH);
    if (this.pos >= this.text.length) throw this.fail('unexpected end');
    const c = this.text.charCodeAt(this.pos);
    if (c === 123) return this.object(depth);
    if (c === 91) return this.array(depth);
    if (c === 34) {
      const start = this.pos;
      const string = this.string();
      return {kind: 'string', start, end: this.pos, string};
    }
    return this.literal();
  }

  object(depth) {
    const start = this.pos++;
    const members = [];
    const keys = new Set();
    let duplicateKeys = false;
    this.skip();
    if (this.take(125)) return {kind: 'object', start, end: this.pos, members, duplicateKeys};
    for (;;) {
      this.skip();
      if (this.text.charCodeAt(this.pos) !== 34) throw this.fail('expected a key');
      const keyStart = this.pos;
      const key = this.string();
      const keyEnd = this.pos;
      this.skip();
      if (!this.take(58)) throw this.fail("expected ':'");
      this.skip();
      const value = this.value(depth + 1);
      members.push({key, keyStart, keyEnd, value});
      if (keys.has(key)) duplicateKeys = true;
      keys.add(key);
      this.skip();
      if (this.take(125)) return {kind: 'object', start, end: this.pos, members, duplicateKeys};
      if (!this.take(44)) throw this.fail("expected ',' or '}'");
    }
  }

  array(depth) {
    const start = this.pos++;
    const items = [];
    this.skip();
    if (this.take(93)) return {kind: 'array', start, end: this.pos, items};
    for (;;) {
      this.skip();
      items.push(this.value(depth + 1));
      this.skip();
      if (this.take(93)) return {kind: 'array', start, end: this.pos, items};
      if (!this.take(44)) throw this.fail("expected ',' or ']'");
    }
  }

  literal() {
    const start = this.pos;
    const t = this.text;
    let p = start;
    for (;;) {
      const c = t.charCodeAt(p);
      if (!(c >= 97 && c <= 122 || c >= 65 && c <= 90 || isDigit(c) || c === 45 || c === 43 || c === 46)) break;
      p++;
    }
    const word = t.slice(start, p);
    if (word !== 'true' && word !== 'false' && word !== 'null' && !isNumber(word)) {
      throw this.fail(`unexpected '${word === '' ? t.charAt(start) : word}'`);
    }
    this.pos = p;
    return {kind: 'literal', start, end: p};
  }

  string() {
    const t = this.text;
    let p = this.pos + 1;
    let from = p;
    let out = '';
    while (p < t.length) {
      const c = t.charCodeAt(p);
      if (c === 34) {
        out += t.slice(from, p);
        this.pos = p + 1;
        return out;
      }
      if (c < 32) {
        this.pos = p;
        throw this.fail('a control character in a string');
      }
      if (c !== 92) {
        p++;
        continue;
      }
      out += t.slice(from, p);
      p++;
      if (p >= t.length) break;
      const e = t.charAt(p++);
      if (e === '"' || e === '\\' || e === '/') out += e;
      else if (e === 'b') out += '\b';
      else if (e === 'f') out += '\f';
      else if (e === 'n') out += '\n';
      else if (e === 'r') out += '\r';
      else if (e === 't') out += '\t';
      else if (e === 'u') {
        const hex = t.slice(p, p + 4);
        if (!/^[0-9a-fA-F]{4}$/.test(hex)) {
          this.pos = p;
          throw this.fail('a broken \\u escape');
        }
        out += String.fromCharCode(parseInt(hex, 16));
        p += 4;
      } else {
        this.pos = p;
        throw this.fail('unknown escape \\' + e);
      }
      from = p;
    }
    this.pos = p;
    throw this.fail('a string that does not end');
  }

  take(code) {
    if (this.text.charCodeAt(this.pos) === code) {
      this.pos++;
      return true;
    }
    return false;
  }
}

export function parse(text) {
  const parser = new Parser(text);
  parser.skip();
  const root = parser.value(1);
  parser.skip();
  if (parser.pos < text.length) throw parser.fail('unexpected text after the end');
  return root;
}

export function toValue(text, span) {
  switch (span.kind) {
    case 'string':
      return span.string;
    case 'object': {
      const out = Object.create(null);
      for (const m of span.members) out[m.key] = toValue(text, m.value);
      return out;
    }
    case 'array':
      return span.items.map(i => toValue(text, i));
    default: {
      const word = text.slice(span.start, span.end);
      return word === 'true' ? true : word === 'false' ? false : word === 'null' ? null : Number(word);
    }
  }
}

export function parseValue(text) {
  return toValue(text, parse(text));
}

export const isContainer = span => span.kind === 'object' || span.kind === 'array';
const sizeOf = span => span.kind === 'object' ? span.members.length : span.items.length;
const childStart = (span, i) => span.kind === 'object' ? span.members[i].keyStart : span.items[i].start;
const childEnd = (span, i) => span.kind === 'object' ? span.members[i].value.end : span.items[i].end;
const indexOfKey = (span, key) => span.members.findIndex(m => m.key === key);

export function pathText(path) {
  return path.map(s => typeof s === 'number' ? `[${s}]` : '/' + s).join('');
}

export function find(root, path) {
  let span = root;
  for (const step of path) {
    if (!span) return null;
    if (typeof step === 'number') {
      if (span.kind !== 'array') return null;
      span = span.items[step];
    } else {
      if (span.kind !== 'object') return null;
      const i = indexOfKey(span, step);
      span = i < 0 ? null : span.members[i].value;
    }
  }
  return span || null;
}

export function resolve(root, path) {
  let span = root;
  for (const step of path) {
    if (typeof step === 'number') {
      if (span.kind !== 'array' || step >= span.items.length || step < 0) throw new JsonError('Nothing at ' + pathText(path));
      span = span.items[step];
    } else {
      if (span.kind !== 'object') throw new JsonError('Nothing at ' + pathText(path));
      if (span.duplicateKeys) throw new JsonError('A key appears twice on the way to ' + pathText(path));
      const i = indexOfKey(span, step);
      if (i < 0) throw new JsonError('Nothing at ' + pathText(path));
      span = span.members[i].value;
    }
  }
  return span;
}

function lineStart(text, offset) {
  const start = offset > 0 ? text.lastIndexOf('\n', offset - 1) + 1 : 0;
  return start === 0 && offset > 0 && text.charCodeAt(0) === BOM ? 1 : start;
}

export function lineIndent(text, offset) {
  const start = lineStart(text, offset);
  let end = start;
  while (end < offset && (text.charCodeAt(end) === 32 || text.charCodeAt(end) === 9)) end++;
  return text.slice(start, end);
}

const columnOf = (text, offset) => offset - lineStart(text, offset);

export function detectStyle(text, root) {
  let crlf = 0;
  let lf = 0;
  for (let i = text.indexOf('\n'); i >= 0; i = text.indexOf('\n', i + 1)) {
    if (i > 0 && text.charCodeAt(i - 1) === 13) crlf++;
    else lf++;
  }
  const votes = new Map();
  const colons = [0, 0];
  collect(text, root, votes, colons);
  let indent = '  ';
  let best = 0;
  for (const [k, n] of votes) {
    if (n > best || n === best && k > indent) {
      indent = k;
      best = n;
    }
  }
  return {indent, newline: crlf > lf ? '\r\n' : '\n', minified: colons[0] > 0 && colons[1] === 0 && crlf + lf <= 1};
}

function collect(text, span, votes, colons) {
  if (span.kind === 'object') {
    for (const m of span.members) {
      colons[m.value.start - m.keyEnd > 1 ? 1 : 0]++;
      collect(text, m.value, votes, colons);
    }
  } else if (span.kind === 'array') {
    for (const i of span.items) collect(text, i, votes, colons);
  } else {
    return;
  }
  if (sizeOf(span) > 0) {
    const child = childStart(span, 0);
    if (text.slice(span.start, child).includes('\n')) {
      const outer = lineIndent(text, span.start);
      const inner = lineIndent(text, child);
      if (inner.length > outer.length && inner.startsWith(outer)) {
        const step = inner.slice(outer.length);
        votes.set(step, (votes.get(step) || 0) + 1);
      }
    }
  }
}

const high = c => c >= 0xD800 && c <= 0xDBFF;
const low = c => c >= 0xDC00 && c <= 0xDFFF;

function lone(text, i) {
  const c = text.charCodeAt(i);
  if (high(c)) return !low(text.charCodeAt(i + 1));
  return low(c) && !high(text.charCodeAt(i - 1));
}

export function stringBody(text) {
  let out = '';
  for (let i = 0; i < text.length; i++) {
    const c = text.charCodeAt(i);
    if (c === 34) out += '\\"';
    else if (c === 92) out += '\\\\';
    else if (c === 10) out += '\\n';
    else if (c === 13) out += '\\r';
    else if (c === 9) out += '\\t';
    else if (c === 8) out += '\\b';
    else if (c === 12) out += '\\f';
    else if (c < 32 || c === 127 || lone(text, i)) out += '\\u' + c.toString(16).padStart(4, '0');
    else out += text[i];
  }
  return out;
}

export const string = text => '"' + stringBody(text) + '"';

export function inline(value, minified) {
  if (value instanceof Raw) return value.text;
  if (value === null || value === undefined) return 'null';
  if (typeof value === 'string') return string(value);
  if (typeof value !== 'object') return String(value);
  const comma = minified ? ',' : ', ';
  if (Array.isArray(value)) return '[' + value.map(v => inline(v, minified)).join(comma) + ']';
  const keys = Object.keys(value);
  if (!keys.length) return '{}';
  const pad = minified ? '' : ' ';
  return '{' + pad + keys.map(k => string(k) + (minified ? ':' : ': ') + inline(value[k], minified)).join(comma) + pad + '}';
}

export function write(value, style, indent, column) {
  const flat = inline(value, style.minified);
  const simple = value === null || typeof value !== 'object' || value instanceof Raw;
  if (style.minified || simple || column + flat.length <= MAX_COLUMNS && !flat.includes('\n')) return flat;
  const inner = indent + style.indent;
  const parts = Array.isArray(value)
    ? value.map(v => inner + write(v, style, inner, inner.length))
    : Object.keys(value).map(k => {
      const key = string(k) + ': ';
      return inner + key + write(value[k], style, inner, inner.length + key.length);
    });
  if (!parts.length) return flat;
  const [open, close] = Array.isArray(value) ? '[]' : '{}';
  return open + style.newline + parts.join(',' + style.newline) + style.newline + indent + close;
}

const patch = (text, from, to, after) => ({offset: from, before: text.slice(from, to), after});

export function applyPatch(text, p) {
  if (!text.startsWith(p.before, p.offset)) throw new JsonError('The text has changed');
  return text.slice(0, p.offset) + p.after + text.slice(p.offset + p.before.length);
}

export const inverse = p => ({offset: p.offset, before: p.after, after: p.before});

function container(root, path) {
  const span = resolve(root, path);
  if (!isContainer(span)) throw new JsonError('There is no list or object at ' + pathText(path));
  if (span.duplicateKeys) throw new JsonError('A key appears twice at ' + pathText(path));
  return span;
}

function setSpan(text, span, style, value) {
  return patch(text, span.start, span.end, write(value, style, lineIndent(text, span.start), columnOf(text, span.start)));
}

export function stringUnits(text, span) {
  const starts = [];
  let p = span.start + 1;
  const end = span.end - 1;
  while (p < end) {
    starts.push(p);
    if (text.charCodeAt(p) !== 92) p++;
    else p += text[p + 1] === 'u' ? 6 : 2;
  }
  starts.push(end);
  return starts;
}

export function commonEnds(a, b) {
  const max = Math.min(a.length, b.length);
  let s = 0;
  while (s < max && a.charCodeAt(s) === b.charCodeAt(s)) s++;
  let e = 0;
  while (e < max - s && a.charCodeAt(a.length - 1 - e) === b.charCodeAt(b.length - 1 - e)) e++;
  if (s > 0 && high(a.charCodeAt(s - 1))) s--;
  if (e > 0 && low(a.charCodeAt(a.length - e))) e--;
  return [s, e];
}

function replaceString(text, span, next) {
  const old = span.string;
  if (old === next) return patch(text, span.start, span.start, '');
  const [s, e] = commonEnds(old, next);
  const units = stringUnits(text, span);
  return patch(text, units[s], units[old.length - e], middle(next, s, next.length - e));
}

function middle(text, from, to) {
  let out = '';
  for (let i = from; i < to; i++) {
    const c = text.charCodeAt(i);
    if (c < 0xD800 || c > 0xDFFF) out += stringBody(text[i]);
    else out += lone(text, i) ? '\\u' + c.toString(16) : text[i];
  }
  return out;
}

function gap(text, span, child) {
  const between = text.slice(childEnd(span, child - 1), childStart(span, child));
  return between.slice(between.indexOf(',') + 1);
}

function opening(text, span, style) {
  const g = text.slice(span.start + 1, childStart(span, 0));
  return g === '' && !style.minified ? ' ' : g;
}

function colon(text, span) {
  const m = span.members[0];
  return text.slice(m.keyEnd, m.value.start);
}

function insert(text, span, style, edit) {
  const object = span.kind === 'object';
  const size = sizeOf(span);
  const index = edit.index === undefined ? size : edit.index;
  if (index < 0 || index > size) throw new JsonError(`Position ${index} is outside ${pathText(edit.path)}`);
  if (object !== (typeof edit.key === 'string')) throw new JsonError(object ? 'A new field needs a name' : 'A list entry has no name');
  if (object && indexOfKey(span, edit.key) >= 0) throw new JsonError(`'${edit.key}' already exists at ${pathText(edit.path)}`);
  if (size === 0) return insertFirst(text, span, style, edit);
  const name = object ? string(edit.key) + colon(text, span) : '';
  if (index === 0) {
    const at = childStart(span, 0);
    const g = size > 1 ? gap(text, span, 1) : opening(text, span, style);
    const value = write(edit.value, style, lineIndent(text, at), columnOf(text, at) + name.length);
    return patch(text, at, at, name + value + ',' + g);
  }
  const at = childEnd(span, index - 1);
  const neighbor = index < size ? index : size - 1;
  const g = neighbor > 0 ? gap(text, span, neighbor) : opening(text, span, style);
  const ownLine = g.includes('\n');
  const indent = ownLine ? g.slice(g.lastIndexOf('\n') + 1) : lineIndent(text, at);
  const column = (ownLine ? indent.length : columnOf(text, at) + g.length + 1) + name.length;
  return patch(text, at, at, ',' + g + name + write(edit.value, style, indent, column));
}

function insertFirst(text, span, style, edit) {
  const object = span.kind === 'object';
  const name = object ? string(edit.key) + (style.minified ? ':' : ': ') : '';
  const pad = object && !style.minified ? ' ' : '';
  const flat = pad + name + inline(edit.value, style.minified) + pad;
  const from = span.start + 1;
  const to = span.end - 1;
  if (style.minified || columnOf(text, from) + flat.length + 1 <= MAX_COLUMNS && !flat.includes('\n') && !text.slice(from, to).includes('\n')) return patch(text, from, to, flat);
  const indent = lineIndent(text, span.start);
  const inner = indent + style.indent;
  return patch(text, from, to, style.newline + inner + name + write(edit.value, style, inner, inner.length + name.length) + style.newline + indent);
}

function remove(text, root, path) {
  if (!path.length) throw new JsonError('The whole file cannot be removed');
  const span = container(root, path.slice(0, -1));
  resolve(root, path);
  const last = path[path.length - 1];
  const index = typeof last === 'number' ? last : indexOfKey(span, last);
  const size = sizeOf(span);
  if (size === 1) return patch(text, span.start + 1, span.end - 1, '');
  if (index < size - 1) return patch(text, childStart(span, index), childStart(span, index + 1), '');
  return patch(text, childEnd(span, index - 1), childEnd(span, index), '');
}

function move(text, span, edit) {
  const size = sizeOf(span);
  const {from, to} = edit;
  if (from < 0 || to < 0 || from >= size || to >= size) throw new JsonError(`Cannot move ${from} to ${to} at ${pathText(edit.path)}`);
  const children = [];
  for (let i = 0; i < size; i++) children.push(text.slice(childStart(span, i), childEnd(span, i)));
  children.splice(to, 0, children.splice(from, 1)[0]);
  let out = '';
  for (let i = 0; i < size; i++) {
    out += children[i];
    if (i < size - 1) out += text.slice(childEnd(span, i), childStart(span, i + 1));
  }
  return patch(text, childStart(span, 0), childEnd(span, size - 1), out);
}

function rename(text, root, edit) {
  const path = edit.path;
  const old = path[path.length - 1];
  if (typeof old !== 'string') throw new JsonError('There is no field name at ' + pathText(path));
  const span = container(root, path.slice(0, -1));
  resolve(root, path);
  if (old !== edit.key && indexOfKey(span, edit.key) >= 0) throw new JsonError(`'${edit.key}' already exists at ${pathText(path.slice(0, -1))}`);
  const m = span.members[indexOfKey(span, old)];
  return patch(text, m.keyStart, m.keyEnd, string(edit.key));
}

function makePatch(text, root, style, edit) {
  switch (edit.op) {
    case 'set':
      return setSpan(text, resolve(root, edit.path), style, edit.value);
    case 'text': {
      const span = resolve(root, edit.path);
      if (span.kind !== 'string') throw new JsonError('There is no text at ' + pathText(edit.path));
      return replaceString(text, span, edit.text);
    }
    case 'insert':
      return insert(text, container(root, edit.path), style, edit);
    case 'remove':
      return remove(text, root, edit.path);
    case 'move':
      return move(text, container(root, edit.path), edit);
    case 'rename':
      return rename(text, root, edit);
    default:
      throw new JsonError('Unknown edit ' + edit.op);
  }
}

export function apply(text, edits, known) {
  let current = text;
  let root = known || parse(text);
  const patches = [];
  for (const edit of edits) {
    const style = lazyStyle(current, root);
    const p = makePatch(current, root, style, edit);
    if (p.before !== p.after) {
      patches.push(p);
      current = applyPatch(current, p);
      root = parse(current);
    }
  }
  return {text: current, patches, root};
}

function lazyStyle(text, root) {
  let style = null;
  const get = () => style || (style = detectStyle(text, root));
  return {
    get indent() { return get().indent; },
    get newline() { return get().newline; },
    get minified() { return get().minified; }
  };
}

export function normalizedPatch(original, shown) {
  if (original.charCodeAt(0) !== BOM && !original.includes('\r')) {
    if (original === shown) return null;
    const [s, e] = commonEnds(original, shown);
    return patch(original, s, original.length - e, shown.slice(s, shown.length - e));
  }
  const offsets = [];
  let flat = '';
  let i = original.charCodeAt(0) === BOM ? 1 : 0;
  while (i < original.length) {
    offsets.push(i);
    if (original.charCodeAt(i) === 13) {
      flat += '\n';
      i += original.charCodeAt(i + 1) === 10 ? 2 : 1;
    } else {
      flat += original[i++];
    }
  }
  offsets.push(original.length);
  if (flat === shown) return null;
  const [s, e] = commonEnds(flat, shown);
  const crlf = (original.match(/\r\n/g) || []).length;
  const lf = (original.match(/\n/g) || []).length - crlf;
  let after = shown.slice(s, shown.length - e);
  if (crlf > lf) after = after.replace(/\n/g, '\r\n');
  return patch(original, offsets[s], offsets[flat.length - e], after);
}

export function shownText(original) {
  return (original.charCodeAt(0) === BOM ? original.slice(1) : original).replace(/\r\n?/g, '\n');
}
