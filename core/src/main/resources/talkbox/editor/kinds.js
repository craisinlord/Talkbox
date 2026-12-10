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
kind('quest', {title: 'Quests', views: ['form', 'json'], tab: 'questTab', labels: {form: 'Quest'}, label: titled, search: f => object(f) ? plain(textOf(object(f).title)) : ''});
kind('trade', {title: 'Trades', views: ['form', 'json'], tab: 'tradeTab', labels: {form: 'Shop'}, label: titled, search: f => object(f) ? plain(textOf(object(f).title)) : ''});
const form = {views: ['form', 'json'], tab: 'formTab', labels: {form: 'Form'}};
kind('sequence', {title: 'Cutscenes', views: ['timeline', 'form', 'json'], tab: 'formTab', labels: {timeline: 'Timeline', form: 'Form'}});
kind('bark', {title: 'Barks', ...form});
kind('trigger', {title: 'Triggers', ...form});
kind('relationship', {title: 'Relationships', ...form});
kind('faction', {title: 'Factions', ...form, label: f => object(f) && textOf(object(f).name) ? h`${textOf(object(f).name)}` : null});
kind('battle', {title: 'Battles', ...form});
for (const [category, title, schema] of [['asset:speakers', 'Speakers', 'speaker'], ['asset:themes', 'Themes', 'theme'], ['asset:cameras', 'Cameras', 'camera'], ['asset:gestures', 'Gestures', 'gesture'], ['asset:emotes', 'Emotes', 'emote'], ['asset:models', 'Models', 'model'], ['asset:styles', 'Styles', 'style']]) kind(category, {title, views: ['form', 'json'], tab: 'formTab', labels: {form: 'Form'}, schema});
kind('asset:lang', {title: 'Translations', views: ['form', 'json'], tab: 'formTab', labels: {form: 'Translations'}});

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
