const K = new Uint32Array(64);
const H0 = new Uint32Array(8);

(() => {
  const primes = [];
  for (let n = 2; primes.length < 64; n++) {
    if (primes.every(p => n % p)) primes.push(n);
  }
  const frac = x => Math.floor((x - Math.floor(x)) * 4294967296);
  primes.forEach((p, i) => {
    K[i] = frac(Math.cbrt(p));
    if (i < 8) H0[i] = frac(Math.sqrt(p));
  });
})();

const rotr = (x, n) => x >>> n | x << 32 - n;

export function sha256(bytes) {
  const length = bytes.length;
  const blocks = new Uint8Array((length + 9 + 63 >> 6) << 6);
  blocks.set(bytes);
  blocks[length] = 128;
  const view = new DataView(blocks.buffer);
  view.setUint32(blocks.length - 8, Math.floor(length / 536870912));
  view.setUint32(blocks.length - 4, length << 3 >>> 0);
  const h = Uint32Array.from(H0);
  const w = new Uint32Array(64);
  for (let o = 0; o < blocks.length; o += 64) {
    for (let i = 0; i < 16; i++) w[i] = view.getUint32(o + i * 4);
    for (let i = 16; i < 64; i++) {
      const a = w[i - 15];
      const b = w[i - 2];
      w[i] = w[i - 16] + (rotr(a, 7) ^ rotr(a, 18) ^ a >>> 3) + w[i - 7] + (rotr(b, 17) ^ rotr(b, 19) ^ b >>> 10);
    }
    let [a, b, c, d, e, f, g, j] = h;
    for (let i = 0; i < 64; i++) {
      const t1 = j + (rotr(e, 6) ^ rotr(e, 11) ^ rotr(e, 25)) + (e & f ^ ~e & g) + K[i] + w[i] | 0;
      const t2 = (rotr(a, 2) ^ rotr(a, 13) ^ rotr(a, 22)) + (a & b ^ a & c ^ b & c) | 0;
      j = g;
      g = f;
      f = e;
      e = d + t1 | 0;
      d = c;
      c = b;
      b = a;
      a = t1 + t2 | 0;
    }
    [a, b, c, d, e, f, g, j].forEach((x, i) => { h[i] += x; });
  }
  const out = new Uint8Array(32);
  const result = new DataView(out.buffer);
  h.forEach((x, i) => result.setUint32(i * 4, x));
  return out;
}

const encoder = new TextEncoder();
export const wellFormed = text => text.replace(/[\uD800-\uDBFF][\uDC00-\uDFFF]|[\uD800-\uDFFF]/g, m => m.length === 2 ? m : '?');

export function fingerprint(identity) {
  const digest = sha256(encoder.encode(wellFormed(identity)));
  let bits = 0n;
  for (let i = 0; i < 5; i++) bits = bits << 8n | BigInt(digest[i]);
  let key = '_';
  for (let i = 7; i >= 0; i--) key += 'abcdefghijklmnopqrstuvwxyz234567'[Number(bits >> BigInt(i * 5) & 31n)];
  return key;
}

const isObject = v => v !== null && typeof v === 'object' && !Array.isArray(v);

export const isNamed = v => isObject(v) && v.id !== undefined && v.id !== null;
const explicit = v => isNamed(v) && typeof v.id === 'string' ? v.id : null;

export function textIdentity(v) {
  if (typeof v === 'string') return 'text ' + v;
  if (!isObject(v)) return '';
  if (typeof v.translate === 'string') return 'key ' + v.translate;
  return v.text === undefined ? '' : textIdentity(v.text);
}

export function assignKeys(list) {
  const items = Array.isArray(list) ? list : [list];
  const taken = new Set();
  items.forEach(v => {
    const id = explicit(v);
    if (id !== null) taken.add(id);
  });
  return items.map(v => {
    const id = explicit(v);
    if (id !== null) return id;
    const base = fingerprint(textIdentity(v));
    let key = base;
    for (let n = 2; taken.has(key); n++) key = base + '-' + n;
    taken.add(key);
    return key;
  });
}

export function readableId(text, taken, fallback) {
  const words = text.normalize('NFKD').toLowerCase().replace(/[\u0300-\u036f'\u2019]/g, '').match(/[a-z0-9]+/g) || [];
  let base = '';
  for (const w of words.slice(0, 4)) {
    if (base && base.length + w.length > 24) break;
    base += (base ? '_' : '') + w;
  }
  base = base.slice(0, 30);
  if (!base || /^[0-9]+$/.test(base)) base = fallback + (base ? '_' + base : '');
  let id = base;
  for (let n = 2; taken.has(id); n++) id = base + '_' + n;
  return id;
}

export const validKey = key => /^[A-Za-z0-9_\-./]+$/.test(key);
