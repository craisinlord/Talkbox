import {plain} from './markup.js';
import {textOf} from './model.js';
import {S, value} from './store.js';
import {h, isObject, pretty} from './util.js';

const KINDS = new Map();
const OTHER = {views: ['json'], tab: 'jsonTab', labels: {}, search: () => ''};

function kind(category, o) {
  KINDS.set(category, {...OTHER, category, ...o});
}

const object = f => {
  const v = value(f);
  return isObject(v) ? v : null;
};
const titled = f => {
  const v = object(f);
  return v && textOf(v.title) ? h`${textOf(v.title)}` : null;
};
const nodes = {views: ['graph', 'script', 'json'], tab: 'tab'};

kind('npc', {
  title: 'NPCs', views: ['form', 'json'], tab: 'npcTab', labels: {form: 'NPC'}, flat: true,
  label: f => {
    const v = object(f);
    return v ? h`${textOf(v.name) || f.short} <small>${textOf(v.title)}</small>` : null;
  },
  search: f => {
    const v = object(f);
    return v ? textOf(v.name) : '';
  }
});
kind('dialogue', {title: 'Dialogues', icon: 'dialogue', ...nodes});
kind('template', {title: 'Dialogue templates', ...nodes});
kind('quest', {title: 'Quests', label: titled, search: f => object(f) ? plain(textOf(object(f).title)) : ''});
kind('trade', {title: 'Trades'});
kind('sequence', {title: 'Cutscenes'});
kind('bark', {title: 'Barks'});
kind('trigger', {title: 'Triggers'});
kind('relationship', {title: 'Relationships'});
kind('faction', {title: 'Factions'});

export const kinds = () => [...KINDS.values()];
export const kindOf = category => KINDS.get(category) || {...OTHER, category, title: pretty(category)};

export function tabOf(f) {
  const k = kindOf(f.category);
  return k.views.includes(S[k.tab]) ? S[k.tab] : k.views[0];
}

export function setTab(f, tab) {
  const k = kindOf(f.category);
  S[k.tab] = k.views.includes(tab) ? tab : k.views[0];
}

export const isForm = f => tabOf(f) === 'form';
