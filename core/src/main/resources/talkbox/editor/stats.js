import {api} from './api.js';
import {closeBox, show} from './dialogs.js';
import {openFile} from './panes.js';
import {S, file} from './store.js';
import {$, h, on, toast} from './util.js';

const totalLabels = [['dialogues', 'Dialogues'], ['nodes', 'Nodes'], ['lines', 'Lines'], ['choices', 'Choices'], ['words', 'Words'], ['barkLines', 'Bark lines'], ['questTexts', 'Quest texts']];

function item(row) {
  const target = row.category && row.id ? [...S.files.values()].find(f => f.winner && f.category === row.category && f.id === row.id) : null;
  return target ? h`<button class="statrow" data-a="statOpen" data-k="${target.key}" data-node="${row.node || ''}">${row.text}</button>` : h`<div class="statrow plain">${row.text}</div>`;
}

function view(data) {
  return h`<div class="statsview"><div class="dt"><h2>Pack stats</h2><span class="grow"></span><button class="btn sm" data-a="boxCancel">Close</button></div><div class="statsbody"><div class="statnums">${totalLabels.map(([key, label]) => h`<div><b>${data.totals[key]}</b><span>${label}</span></div>`)}</div><p class="dim">${data.findingCount ? data.findingCount + ' findings' : 'No findings'}</p>${data.groups.map(group => h`<section><h3>${group.name}<span class="dim small">${group.items.length}</span></h3>${group.items.map(item)}</section>`)}<section><h3>Flags and variables <span class="dim small">${data.flags.length}</span></h3>${data.flags.map(flag => h`<div class="flagrow"><b>${flag.name}</b><div>Set: ${flag.sets.length ? flag.sets.map(use => h`<button class="inlineLink" data-a="flagOpen" data-category="${use.category}" data-id="${use.id}" data-location="${use.location}">${use.category} ${use.id} ${use.location}</button>`) : 'nowhere'}</div><div>Read or shown: ${flag.reads.length ? flag.reads.map(use => h`<button class="inlineLink" data-a="flagOpen" data-category="${use.category}" data-id="${use.id}" data-location="${use.location}">${use.category} ${use.id} ${use.location}</button>`) : 'nowhere'}</div></div>`)}</section></div></div>`;
}

export async function openStats() {
  try {
    show(view(await api.stats()), 'stats');
  } catch (e) {
    toast('Stats could not be loaded: ' + (e.message || 'server error'));
  }
}

on({statOpen: b => {
  const f = file(b.dataset.k);
  if (!f) return;
  const node = b.dataset.node || undefined;
  closeBox(true);
  openFile(f.key, {node, tab: f.category === 'dialogue' || f.category === 'template' ? undefined : 'form'});
}, flagOpen: b => {
  const f = [...S.files.values()].find(x => x.winner && x.category === b.dataset.category && x.id === b.dataset.id);
  if (!f) return;
  closeBox(true);
  openFile(f.key, {tab: f.category === 'dialogue' || f.category === 'template' ? 'json' : 'form'});
}});
