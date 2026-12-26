import {asList} from './util.js';

const LENGTHS = new Map([
  ['fade', 1], ['flash', 0.3], ['shake', 0.5], ['letterbox', 0.5], ['npc_emote', 2], ['npc_gesture', 2], ['camera_orbit', 8]
]);
export const GAP = 1;

function textLength(value) {
  if (typeof value === 'string') return value.replace(/\[[^\]]*\]/g, '').length;
  if (value && typeof value === 'object') return textLength(value.fallback || value.translate || '');
  return 0;
}

const num = (v, d) => Number.isFinite(v) ? Math.max(0, v) : d;

function lengthOf(step) {
  if (!step || typeof step !== 'object') return {length: 0, open: false};
  const type = String(step.type || '').replace(/^talkbox:/, '');
  if (type === 'wait') return step.until !== undefined ? {length: 0, open: true} : {length: num(step.seconds, 0), open: false};
  if (type === 'wait_for_tracks' || type === 'dialogue' || type.includes(':')) return {length: 0, open: true};
  if (type === 'line' && step.wait_for_input) return {length: 0, open: true};
  if (type === 'npc_move' && step.wait !== false) return {length: 0, open: true};
  if (Number.isFinite(step.duration)) return {length: Math.max(0, step.duration), open: false};
  if (type === 'title') return {length: num(step.fade_in, 0.5) + num(step.hold, 2) + num(step.fade_out, 0.5), open: false};
  if (type === 'line') return {length: Math.max(2, textLength(step.text) / 15), open: false};
  return {length: LENGTHS.get(type) || 0, open: false};
}

export function layout(tracks) {
  const result = Object.create(null);
  for (const [name, steps] of Object.entries(tracks || {})) {
    let base = 0;
    let cursor = 0;
    let relative = false;
    result[name] = asList(steps).map(step => {
      const info = lengthOf(step);
      const at = step && Number.isFinite(step.at) ? Math.max(0, step.at) : null;
      const start = at === null ? cursor : base + at;
      const item = {start: relative ? null : start, shown: start, base, length: info.length, open: info.open, relative, at: at !== null};
      if (info.open && !step.async) {
        relative = true;
        base = start + GAP;
        cursor = base;
      } else if (!step || !step.async) {
        cursor = start + info.length;
      }
      return item;
    });
  }
  return result;
}
