const FILES = new Map([
  ['trade', {title: 'Trades', icon: 'trade', sub: 'Opens the trade'}],
  ['sequence', {title: 'Cutscenes', icon: 'film', sub: 'Plays the cutscene'}],
  ['dialogue', {title: 'Other dialogues', icon: 'dialogue', sub: 'From its entries'}]
]);
const ICONS = {node: 'jump', none: 'stop', end: 'stop', return: 'back', param: 'input', bad: 'err'};

export const targetFiles = () => FILES;
export const targetIcon = x => FILES.has(x.k) ? FILES.get(x.k).icon : ICONS[x.k];

export function target(t) {
  if (t === undefined || t === null) return {k: 'none', label: 'ends here'};
  const v = String(t).trim();
  if (v.includes('{param.')) return {k: 'param', label: v};
  if (v === '@end') return {k: 'end', label: 'end'};
  if (v === '@return') return {k: 'return', label: 'return'};
  if (v[0] !== '@') return {k: 'node', id: v, label: v};
  const colon = v.indexOf(':');
  const k = v.slice(1, colon);
  const id = v.slice(colon + 1);
  if (colon > 0 && FILES.has(k) && id) return {k, id, label: id.replace(/^[^:]*:/, '')};
  return {k: 'bad', label: v};
}
