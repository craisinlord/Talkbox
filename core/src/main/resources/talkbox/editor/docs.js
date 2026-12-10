import {api} from './api.js';
import {show} from './dialogs.js';
import {h, on, toast} from './util.js';

const DOCS = {template: 'templates', npc: 'behaviors', trade: 'trades', quest: 'quests', bark: 'barks', trigger: 'triggers', relationship: 'relationships', faction: 'relationships', battle: 'battles', sequence: 'sequences', 'asset:speakers': 'speakers', 'asset:themes': 'styling', 'asset:cameras': 'camera', 'asset:gestures': 'gestures', 'asset:emotes': 'gestures', 'asset:models': 'models', 'asset:styles': 'styling', 'asset:lang': 'translations'};

export const docName = category => DOCS[category] || 'web-editor';
export const docsButton = category => h`<button class="btn ic ghost" data-a="openDoc" data-doc="${docName(category)}" title="Open ${docName(category)} help" aria-label="Open ${docName(category)} help">?</button>`;

const INLINE = /`([^`]+)`|\*\*([^*]+)\*\*|\[([^\]]+)\]\(([^)\s]+)\)/g;

function inline(text) {
  const out = [];
  let last = 0;
  for (const m of text.matchAll(INLINE)) {
    out.push(text.slice(last, m.index));
    if (m[1] !== undefined) out.push(h`<code>${m[1]}</code>`);
    else if (m[2] !== undefined) out.push(h`<b>${m[2]}</b>`);
    else {
      const doc = /^([a-z0-9-]+)\.md(#[a-z0-9-]*)?$/.exec(m[4]);
      out.push(doc ? h`<button class="inlineLink" data-a="openDoc" data-doc="${doc[1]}">${inline(m[3])}</button>` : inline(m[3]));
    }
    last = m.index + m[0].length;
  }
  out.push(text.slice(last));
  return out;
}

const cells = line => line.trim().replace(/^\||\|$/g, '').split(/(?<!\\)\|/).map(c => c.trim().replace(/\\\|/g, '|'));

export function markdown(text) {
  const lines = String(text).replace(/\r/g, '').split('\n');
  const out = [];
  let i = 0;
  while (i < lines.length) {
    const line = lines[i];
    if (/^```/.test(line)) {
      const code = [];
      for (i++; i < lines.length && !/^```/.test(lines[i]); i++) code.push(lines[i]);
      i++;
      out.push(h`<pre><code>${code.join('\n')}</code></pre>`);
    } else if (/^#{1,4} /.test(line)) {
      const level = line.indexOf(' ');
      const body = inline(line.slice(level + 1));
      out.push(level === 1 ? h`<h2>${body}</h2>` : level === 2 ? h`<h3>${body}</h3>` : h`<h4>${body}</h4>`);
      i++;
    } else if (/^\s*\|/.test(line)) {
      const rows = [];
      for (; i < lines.length && /^\s*\|/.test(lines[i]); i++) if (!/^\s*\|[\s:|-]+\|\s*$/.test(lines[i])) rows.push(cells(lines[i]));
      if (rows.length) out.push(h`<table><thead><tr>${rows[0].map(c => h`<th>${inline(c)}</th>`)}</tr></thead><tbody>${rows.slice(1).map(r => h`<tr>${r.map(c => h`<td>${inline(c)}</td>`)}</tr>`)}</tbody></table>`);
    } else if (/^\s*([-*]|\d+\.) /.test(line)) {
      const items = [];
      for (; i < lines.length && (/^\s*([-*]|\d+\.) /.test(lines[i]) || /^\s{2,}\S/.test(lines[i]) && items.length); i++) {
        if (/^\s*([-*]|\d+\.) /.test(lines[i])) items.push(lines[i].replace(/^\s*([-*]|\d+\.) /, ''));
        else items[items.length - 1] += ' ' + lines[i].trim();
      }
      out.push(h`<ul>${items.map(x => h`<li>${inline(x)}</li>`)}</ul>`);
    } else if (!line.trim()) {
      i++;
    } else {
      const para = [];
      for (; i < lines.length && lines[i].trim() && !/^(```|#{1,4} |\s*\||\s*([-*]|\d+\.) )/.test(lines[i]); i++) para.push(lines[i].trim());
      out.push(h`<p>${inline(para.join(' '))}</p>`);
    }
  }
  return out;
}

on({openDoc: async button => {
  try {
    const doc = await api.doc(button.dataset.doc);
    show(h`<div class="docview"><div class="dt"><h2>${doc.name.replace(/-/g, ' ')}</h2><span class="grow"></span><button class="btn sm" data-a="boxCancel">Close</button></div><div class="docbody">${markdown(doc.text)}</div></div>`, 'docbox');
  } catch (e) {
    toast('Help could not be opened: ' + (e.message || 'server error'));
  }
}});
