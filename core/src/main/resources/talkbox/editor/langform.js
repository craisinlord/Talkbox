import {api} from './api.js';
import {ask} from './dialogs.js';
import * as M from './model.js';
import {addFile} from './fileops.js';
import {S, canEdit, current, edit, value} from './store.js';
import {$, h, isObject, on, put, toast} from './util.js';
import {openFile} from './panes.js';
import * as V from './views.js';

let loadedFor = '';
let data = null;

function locale(file) {
  return file.id.slice(file.id.indexOf(':') + 1);
}

function useLink(use) {
  const f = [...S.files.values()].find(x => x.winner && x.category === use.category && x.id === use.id);
  return f ? h`<button class="inlineLink" data-a="langUse" data-k="${f.key}" data-p="${use.location}">${use.category} ${use.id} ${use.location}</button>` : h`<span>${use.category} ${use.id}</span>`;
}

function renderTable(f) {
  const files = [...S.files.values()].filter(x => x.winner && x.category === 'asset:lang' && x.source === f.source && x.ns === f.ns).sort((a, b) => locale(a).localeCompare(locale(b)));
  const langs = files.map(x => locale(x));
  const rows = data ? data.rows : [];
  const json = value(f);
  put($('#npcv'), h`<div class="npcf"><div class="in1"><div class="row wrap"><h1 class="nt">Translations</h1><span class="mono dim grow ell">${f.ns}</span><button class="btn sm" data-a="langAdd" ${canEdit(f) ? '' : h`disabled`}>Add language</button></div>${canEdit(f) ? '' : h`<div class="warnb">${f.note || 'This file cannot be changed.'}</div>`}<p class="dim">Text keys used by this pack, with the translation files in this folder pack.</p>${!data ? h`<p class="mut">Loading translation keys…</p>` : !rows.length ? h`<p class="mut">No translated text keys are used yet.</p>` : h`<div class="langscroll"><table class="langtable"><thead><tr><th>Key</th>${langs.map(code => h`<th>${code}</th>`)}</tr></thead><tbody>${rows.map(row => h`<tr><th><code>${row.key}</code>${row.fallback ? h`<small>${row.fallback}</small>` : ''}<div class="languses">${row.uses.slice(0, 3).map(useLink)}</div></th>${files.map(file => {const entry = value(file); const present = isObject(entry) && typeof entry[row.key] === 'string'; return h`<td>${canEdit(file) ? h`<input class="in langvalue" data-a="langSet" data-file="${file.key}" data-key="${row.key}" value="${present ? entry[row.key] : ''}" placeholder="${row.fallback || 'Missing'}">` : h`<span class="${present ? '' : 'dim'}">${present ? entry[row.key] : 'Missing'}</span>`}</td>`})}</tr>`)}</tbody></table></div>`}</div></div><aside class="npcr"><div class="says"><b>Languages</b>${files.length ? files.map(file => {const entry = value(file); const done = rows.filter(row => isObject(entry) && typeof entry[row.key] === 'string' && entry[row.key] !== '').length; return h`<div><span class="mono">${locale(file)}</span> · ${done} of ${rows.length} filled</div>`}) : h`<div class="dim">No translation files in this pack yet.</div>`}</div><p class="dim small">A key with no translation shows the text written in the file. Saving from the game reloads resources by itself; when the page runs without the game, press F3+T in game.</p></aside>`);
}

export function renderLang() {
  const f = current();
  if (!f) return;
  renderTable(f);
  if (data || loadedFor === f.source + '|' + f.ns) return;
  loadedFor = f.source + '|' + f.ns;
  api.lang().then(answer => {
    if (current() !== f) return;
    data = answer;
    renderTable(f);
  }).catch(error => toast('Translations could not be loaded: ' + (error.message || 'server error')));
}

on({
  langSet: input => {
    const file = S.files.get(input.dataset.file);
    if (!file || !canEdit(file)) return;
    const next = input.value;
    edit(file, M.setField(file, [input.dataset.key], next));
  },
  langAdd: async () => {
    const f = current();
    const code = await ask({title: 'Add language', ok: 'Create', input: {label: 'Language code', value: 'en_us'}, check: value => /^[a-z]{2,3}_[a-z]{2,4}$/.test(value) ? '' : 'Use a language code like en_us.'});
    if (code === null) return;
    if (!/^[a-z]{2,3}_[a-z]{2,4}$/.test(code)) return toast('Use a language code like en_us.');
    const made = addFile('asset:lang', code, f);
    if (typeof made === 'string') return toast(made);
    loadedFor = '';
    data = data || await api.lang().catch(() => null);
    renderLang();
  },
  langUse: button => {
    const f = S.files.get(button.dataset.k);
    if (!f) return;
    openFile(f.key, {tab: f.category === 'dialogue' || f.category === 'template' ? 'json' : 'form'});
    try {
      const location = button.dataset.p;
      if (location) V.goToLocation(location);
    } catch (e) {
      return;
    }
  }
});
