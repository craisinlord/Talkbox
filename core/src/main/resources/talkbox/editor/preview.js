import {plain, render} from './markup.js';
import * as M from './model.js';
import {S, broken, current, isDialogue} from './store.js';
import {$, $$, color, h, icon, isObject, on, put} from './util.js';

let typing = 0;

export const sample = f => ({player: M.speakerInfo('talkbox:player').name, npc: M.npcName(f.id)});

export function renderPreview(play) {
  const box = $('#prev');
  const f = current();
  if (!box || !isDialogue(f) || broken(f) || S.node === '@start') return;
  const v = M.view(f);
  const entry = v.nodes.get(S.node);
  if (!entry) return;
  const n = M.norm(entry.raw);
  const run = ++typing;
  const smp = sample(f);
  if (n.type === 'choice' && n.choices) {
    const id = isObject(n.raw) && typeof n.raw.speaker === 'string' ? M.lineSpeaker(v, entry.file, n, null) : M.lineSpeaker(v, entry.file, {raw: null}, null);
    const s = M.speakerInfo(id);
    const shown = n.choices.filter(isObject).filter(c => !(S.locked && c.if !== undefined && !c.show_locked && n.choices[S.choice] !== c));
    put(box, h`<div class="ph"><b class="grow">Preview</b><label class="chk"><input type="checkbox" data-a="locked" ${S.locked ? h`checked` : ''}>Conditions fail</label></div><div class="stage"><div class="box">${s.name ? h`<div class="nm" style="color:${color(s.color)}">${s.name}</div>` : ''}${n.raw.prompt !== undefined ? h`<div>${render(M.textOf(n.raw.prompt), smp, v.params).html}</div>` : ''}<div class="opts">${shown.map((c, i) => {
      const lock = S.locked && c.if !== undefined;
      return h`<div class="opt ${n.choices[S.choice] === c ? 'on' : ''} ${lock ? 'lock' : ''}"><span class="num">${i + 1}</span><span class="ell">${render(M.lineText(c), smp, v.params).html}</span>${lock ? h`<small>${c.show_locked ? plain(M.textOf(c.locked_hint)) || 'locked' : 'hidden'}</small>` : ''}</div>`;
    })}</div></div></div>`);
    const on1 = $('#prev .opt.on');
    const b = $('#prev .box');
    if (on1) b.scrollTop = Math.max(0, on1.offsetTop - b.offsetTop - b.clientHeight + 40);
    return;
  }
  const line = n.lines ? n.lines[Math.min(S.line, n.lines.length - 1)] : isObject(n.raw) ? n.raw.prompt : undefined;
  if (line === undefined) {
    put(box, h`<div class="ph"><b>Preview</b></div><div class="stage"><div class="box empty">This node shows no text.</div></div>`);
    return;
  }
  const s = M.speakerInfo(M.lineSpeaker(v, entry.file, n, n.lines ? line : null));
  const m = render(n.lines ? M.lineText(line) : M.textOf(line), smp, v.params);
  const cues = m.out.filter(o => o.k !== 'c').map(o => o.k === 'p' ? 'pause ' + o.t + ' s' : o.name + (o.value ? ' ' + String(o.value).replace(/^talkbox:/, '') : ''));
  if (isObject(line) && typeof line.mood === 'string') cues.unshift('mood ' + line.mood);
  put(box, h`<div class="ph"><b class="grow">Preview</b><span class="dim ell">your theme and fonts show in game</span><button class="btn sm ghost" data-a="replay">${icon('replay')}Replay</button></div><div class="stage"><div class="box">${s.name ? h`<div class="nm" style="color:${color(s.color)}">${s.name}</div>` : ''}<div class="${s.name ? '' : 'narr'}">${m.html}</div></div>${cues.length ? h`<div class="cues">${cues.slice(0, 12).map(c => h`<span>${icon(c.startsWith('pause') ? 'stop' : /^(gesture|emote|mood)/.test(c) ? 'gesture' : 'action')}${c}</span>`)}</div>` : ''}</div>`);
  if (!play || matchMedia('(prefers-reduced-motion:reduce)').matches) return;
  const els = $$('.c', box);
  const seq = [];
  let k = 0;
  m.out.forEach(o => {
    if (o.k === 'p') seq.push({w: o.t * 1000});
    else if (o.k === 'c') {
      if (o.c !== ' ' && o.c !== '\n') seq.push({el: els[k++]});
      seq.push({w: (o.style.speed > 0 ? 1000 / s.speed / o.style.speed : 0) + (/[.!?]/.test(o.c) ? 190 : o.c === ',' ? 90 : 0)});
    }
  });
  els.forEach(e => e.classList.add('hid'));
  let i = 0;
  const step = () => {
    if (run !== typing) return;
    while (i < seq.length) {
      const x = seq[i++];
      if (x.el) x.el.classList.remove('hid');
      else if (x.w > 4) return void setTimeout(step, Math.min(x.w, 60000));
    }
  };
  step();
}

on({
  replay: () => renderPreview(true),
  locked: b => {
    S.locked = b.checked;
    renderPreview(false);
  }
});
