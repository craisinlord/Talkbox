import * as J from './json.js';
import {S, derived, list, value} from './store.js';
import {asList, isObject, pretty} from './util.js';
import {textOf} from './model.js';

const COMPARE = [['equals', 'is'], ['not_equals', 'is not'], ['min', 'at least'], ['max', 'at most'], ['greater_than', 'more than'], ['less_than', 'less than']];
const bare = id => String(id).replace(/^talkbox:/, '');
const local = id => String(id).replace(/^[a-z0-9_.-]+:/, '');
const show = v => v === undefined ? '' : typeof v === 'object' && v !== null ? '…' : String(v);
const compare = o => COMPARE.filter(([k]) => o[k] !== undefined).map(([k, w]) => w + ' ' + show(o[k])).join(' and ') || 'anything';

const NUMBERS = [['min', 'num', 'At least'], ['max', 'num', 'At most'], ['equals', 'any', 'Exactly']];
const NPC = ['npc', 'npc', 'NPC'];
const QUEST = ['quest', 'quest', 'Quest'];
const FACTION = ['faction', 'faction', 'Faction'];
const SIDES = ['hostile', 'player', 'default'];
const IDLE = ['stand', 'wander', 'patrol', 'sit', 'sleep', 'vanilla', 'default'];
const THEN = ['stay', 'resume', 'home'];
const ACTIVITIES = ['walk', 'follow', 'ally', 'lead', 'stand', 'wander', 'patrol', 'sit', 'sleep', 'home'];
const STATES = ['completed', 'active', 'started', 'not_started', 'not_completed', 'available', 'locked', 'failed', 'unknown'];
const TIERS = [['min', 'any', 'At least', 'haven, frontier, ascent, summit, pinnacle or 1 to 5'], ['max', 'any', 'At most'], ['equals', 'any', 'Exactly']];
const who = o => o.npc ? pretty(show(o.npc)) : 'the NPC';
const external = c => show(c.quest ?? c.task) + ' is ' + show(c.state ?? 'completed');
const AMOUNT = ['amount', 'num', 'Amount (empty: 1)'];
const where = v => Array.isArray(v) ? v.join(' ') : show(v);
const battle = c => c.battle ? local(show(c.battle)) : 'a battle';
const spec = (say, ...fields) => ({say, fields});
const said = text => ({say: typeof text === 'string' ? () => text : text});

const COND = [
  ['Combine', {
    all: spec(c => asList(c.conditions).map(condText).join(' and ') || 'always', ['conditions', 'conds', 'All of these pass']),
    any: spec(c => asList(c.conditions).length ? '(' + asList(c.conditions).map(condText).join(' or ') + ')' : 'never', ['conditions', 'conds', 'One of these passes'])
  }],
  ['Memory', {
    flag: spec(c => c.equals !== undefined ? show(c.flag) + ' is ' + show(c.equals) : show(c.flag) + ' is set', ['flag', 'flag', 'Flag'], ['equals', 'any', 'Has the value (empty: is set)']),
    variable: spec(c => show(c.variable ?? c.counter) + ' ' + compare(c), ['variable', 'text', 'Variable'], ...NUMBERS),
    first_meeting: spec(() => 'first meeting', NPC),
    has_met: spec(c => 'has met ' + (c.npc ? pretty(show(c.npc)) : 'this NPC'), NPC),
    times_talked: spec(c => 'times talked ' + compare(c), NPC, ...NUMBERS),
    seen_node: spec(c => 'has been at ' + show(c.node), ['node', 'node', 'Node'], ['dialogue', 'dialogue', 'Dialogue']),
    node_visits: spec(c => 'visits to ' + show(c.node) + ' ' + compare(c), ['node', 'node', 'Node'], ['dialogue', 'dialogue', 'Dialogue'], ...NUMBERS),
    choice_taken: spec(c => 'has picked ' + show(c.choice), ['choice', 'text', 'Choice', 'node:id, or dialogue#node:id for another dialogue']),
    has_resume_point: spec(() => 'can pick up a conversation', NPC, ['dialogue', 'dialogue', 'Dialogue'])
  }],
  ['Items and quests', {
    has_item: spec(c => 'has ' + show(c.count ?? 1) + ' × ' + pretty(show(c.item)), ['item', 'text', 'Item or #tag', 'An id such as minecraft:diamond. A tag starts with #.'], ['count', 'num', 'At least this many']),
    quest_available: spec(c => 'quest ' + local(show(c.quest)) + ' is available', ['quest', 'quest', 'Quest']),
    quest: spec(c => 'quest ' + local(show(c.quest)) + ' is ' + show(c.state ?? 'active'), ['quest', 'quest', 'Quest'], ['state', ['active', 'completed', 'turned_in', 'failed', 'not_started'], 'State']),
    advancement: spec(null, ['advancement', 'text', 'Advancement']),
    xp_level: spec(c => 'level ' + compare(c), ...NUMBERS),
    killed: spec(c => 'has killed ' + show(c.count ?? 1) + ' × ' + pretty(show(c.entity)), ['entity', 'text', 'Entity or #tag'], ['count', 'num', 'At least this many'])
  }],
  ['Relationship', {
    affinity: spec(c => 'affinity ' + compare(c), NPC, ...NUMBERS),
    affinity_tier: spec(c => 'affinity tier ' + show(c.tier), NPC, ['tier', 'text', 'Tier'], ['exact', 'bool', 'Exactly this tier', false]),
    gifted_today: spec(null, NPC),
    reputation: spec(c => 'reputation with ' + local(show(c.faction)) + ' ' + compare(c), FACTION, ...NUMBERS),
    reputation_tier: spec(c => 'reputation tier with ' + local(show(c.faction)) + ' ' + show(c.tier), FACTION, ['tier', 'text', 'Tier'], ['exact', 'bool', 'Exactly this tier', false])
  }],
  ['Battles', {
    battle_active: spec(c => 'in ' + battle(c), ['battle', 'battle', 'Battle (empty: any)']),
    battle_started: spec(c => battle(c) + ' has started', ['battle', 'battle', 'Battle']),
    battle_won: spec(c => battle(c) + ' was won', ['battle', 'battle', 'Battle']),
    battle_lost: spec(c => battle(c) + ' was lost', ['battle', 'battle', 'Battle']),
    npc_side: spec(c => (c.npc ? pretty(show(c.npc)) : 'this NPC') + ' is on the ' + show(c.side ?? 'hostile') + ' side', NPC, ['side', SIDES.slice(0, 2), 'Side']),
    npc_escaped: spec(c => (c.npc ? pretty(show(c.npc)) : 'this NPC') + ' got away', NPC, ['at_least', 'num', 'At least this many times'])
  }],
  ['World', {
    time: spec(c => 'time: ' + (c.period !== undefined ? show(c.period) : show(c.from) + ' to ' + show(c.to)), ['period', ['day', 'night', 'dawn', 'dusk'], 'Time of day'], ['from', 'num', 'or from (ticks, 0 to 24000)'], ['to', 'num', 'to']),
    weather: spec(c => 'weather: ' + show(c.weather), ['weather', ['clear', 'rain', 'thunder'], 'Weather']),
    dimension: spec(null, ['dimension', 'text', 'Dimension']),
    biome: spec(null, ['biome', 'text', 'Biome or #tag']),
    random: spec(c => 'chance ' + show(c.chance), ['chance', 'num', 'Chance, 0 to 1'], ['per', ['check', 'day', 'session'], 'Rolled again every'], ['key', 'text', 'Shared under the name']),
    day: spec(c => 'day ' + (c.modulo !== undefined ? 'mod ' + show(c.modulo) + ' ' : '') + compare(c), ['modulo', 'num', 'Remainder after dividing by (empty: the day number)'], ...NUMBERS),
    distance: spec(c => 'distance to the NPC ' + compare(c), ...NUMBERS)
  }],
  ['Behavior', {
    npc_activity: spec(c => who(c) + ' is doing: ' + show(c.activity), ['activity', ACTIVITIES, 'Activity'], NPC),
    npc_alive: spec(c => who(c) + ' is alive', NPC),
    schedule: spec(c => who(c) + ' is in schedule block ' + show(c.block), ['block', 'text', 'Schedule block id'], NPC),
    voyage: spec(c => who(c) + "'s ship is " + show(c.state ?? 'on its voyage') + (c.stop ? ' at ' + show(c.stop) : ''), NPC, ['state', ['docked', 'sailing'], 'State'], ['stop', 'text', 'Stop'])
  }],
  ['Ships', {
    on_ship: spec(c => (c.who === 'npc' ? 'the NPC' : 'the player') + ' is on ' + (c.ship ? show(c.ship) : 'a ship'), ['ship', 'text', 'Ship (empty: any)'], ['who', ['player', 'npc'], 'Who']),
    ship_near: spec(c => show(c.ship) + ' is within ' + show(c.radius ?? 16) + ' blocks', ['ship', 'text', 'Ship'], ['radius', 'num', 'Blocks (empty: 16)'], ['at', 'pos', 'Of the spot (empty: the player)']),
    ship_moving: spec(c => show(c.ship) + ' is moving', ['ship', 'text', 'Ship'], ['speed', 'num', 'Faster than, blocks a second (empty: 0.5)'], ['dimension', 'text', 'Dimension (empty: any)'])
  }],
  ['Mods', {
    ftb_quest: spec(c => 'FTB ' + external(c), ['quest', 'text', 'Quest id'], ['task', 'text', 'or task id'], ['state', STATES, 'State'], ...NUMBERS),
    embers_quest: spec(c => "Ember's quest " + external(c), ['quest', 'text', 'Quest (chapter/name)'], ['task', 'text', 'Task (index or id)'], ['state', STATES, 'State'], ...NUMBERS),
    antos_task: spec(c => 'AntOS task ' + external(c), ['task', 'text', 'Task'], ['state', STATES, 'State']),
    external_quest: spec(c => show(c.system) + ' ' + external(c), ['system', 'text', 'Quest system'], ['quest', 'text', 'Quest'], ['task', 'text', 'Task'], ['state', STATES, 'State'], ...NUMBERS),
    antcoins: spec(c => 'Antcoins ' + compare(c), ...NUMBERS),
    currency: spec(c => show(c.currency) + ' ' + compare(c), ['currency', 'text', 'Currency', 'antcoins or an id'], ...NUMBERS),
    waystone_activated: spec(c => 'waystones activated' + (c.name ? ' named ' + show(c.name) : '') + ' ' + compare(c), ['name', 'text', 'Only the waystone named'], ...NUMBERS),
    wears_curio: spec(c => 'wears ' + pretty(show(c.item)), ['item', 'text', 'Item'], ['slot', 'text', 'Slot (empty: any)']),
    in_team: spec(c => 'in a team' + (['min', 'max', 'equals'].some(k => c[k] !== undefined) ? ' of ' + compare(c) : ''), ...NUMBERS),
    world_tier: spec(c => 'world tier ' + compare(c), ...TIERS),
    knows_glyph: spec(c => 'knows glyph ' + show(c.glyph), ['glyph', 'text', 'Glyph']),
    knows_spell: spec(c => 'knows spell ' + show(c.spell), ['spell', 'text', 'Spell']),
    max_mana: spec(c => 'max mana ' + compare(c), ['mod', ['irons_spellbooks', 'ars_nouveau'], 'Mod'], ...NUMBERS)
  }],
  ['Other', {
    expression: spec(c => show(c.expression), ['expression', 'expr', 'Expression']),
    mod_loaded: spec(null, ['mod', 'text', 'Mod id']),
    scoreboard: spec(c => 'score ' + show(c.objective) + ' ' + compare(c), ['objective', 'text', 'Objective'], ...NUMBERS),
    statistic: spec(c => 'statistic ' + local(show(c.stat)) + ' ' + compare(c), ['stat', 'text', 'Statistic'], ['stat_type', 'text', 'Statistic type', 'Empty: minecraft:custom'], ...NUMBERS),
    predicate: spec(null, ['predicate', 'text', 'Loot predicate']),
    build: spec(c => 'build ' + local(show(c.id)) + (c.stage_done ? ' past ' + show(c.stage_done) : c.stage ? ' at ' + show(c.stage) : ' is ' + pretty(show(c.state ?? 'done'))), ['id', 'text', 'Build'], ['state', ['not_started', 'needs_items', 'building', 'blocked', 'done'], 'State'], ['stage', 'text', 'At stage'], ['stage_done', 'text', 'Past stage'])
  }]
];

const ACT = [
  ['Memory', {
    set_flag: spec(a => 'Set flag ' + show(a.flag) + (a.value !== undefined && a.value !== true ? ' to ' + show(a.value) : ''), ['flag', 'flag', 'Flag'], ['value', 'any', 'Value (empty: true)']),
    set_variable: spec(a => 'Set ' + show(a.variable) + ' to ' + show(a.value), ['variable', 'text', 'Variable'], ['value', 'any', 'Value']),
    add: spec(a => 'Add ' + show(a.amount ?? 1) + ' to ' + show(a.variable ?? a.counter), ['variable', 'text', 'Variable'], ['amount', 'num', 'Amount']),
    remove_variable: spec(a => 'Forget ' + show(a.variable ?? a.flag), ['variable', 'text', 'Variable']),
    clear_resume: spec(a => a.all ? 'Forget every paused conversation' : 'Forget the paused conversation', NPC, ['dialogue', 'dialogue', 'Dialogue'], ['all', 'bool', 'All of them', false])
  }],
  ['Items and quests', {
    give_item: spec(a => 'Give ' + show(a.count ?? 1) + ' × ' + pretty(show(a.item)), ['item', 'text', 'Item'], ['count', 'num', 'Count'], ['toast', 'bool', 'Show a toast', true]),
    take_item: spec(a => 'Take ' + show(a.count ?? 1) + ' × ' + pretty(show(a.item)), ['item', 'text', 'Item or #tag'], ['count', 'num', 'Count']),
    give_xp: spec(a => 'Give ' + (a.levels !== undefined ? show(a.levels) + ' levels' : show(a.amount ?? 0) + ' XP'), ['amount', 'num', 'Points'], ['levels', 'num', 'or levels']),
    give_loot: spec(a => 'Give loot from ' + local(show(a.loot_table)), ['loot_table', 'text', 'Loot table'], ['toast', 'bool', 'Show a toast', true]),
    grant_advancement: spec(null, ['advancement', 'text', 'Advancement'])
  }],
  ['Quests', {
    start_quest: spec(a => 'Start quest ' + local(show(a.quest)), QUEST),
    advance_quest: spec(a => 'Next stage of ' + local(show(a.quest)), QUEST),
    set_quest_stage: spec(a => 'Quest ' + local(show(a.quest)) + ' to stage ' + show(a.stage), QUEST, ['stage', 'text', 'Stage key']),
    quest_progress: spec(a => 'Progress ' + show(a.objective) + ' of ' + local(show(a.quest)) + ' by ' + show(a.amount ?? 1), QUEST, ['objective', 'text', 'Objective key'], ['amount', 'num', 'Amount']),
    complete_quest: spec(a => 'Complete quest ' + local(show(a.quest)), QUEST),
    turn_in_quest: spec(a => 'Turn in quest ' + local(show(a.quest)), QUEST),
    choose_quest_reward: spec(a => 'Pick reward ' + show(a.option) + ' of ' + local(show(a.quest)), QUEST, ['group', 'text', 'Reward group key'], ['option', 'text', 'Option key']),
    fail_quest: spec(a => 'Fail quest ' + local(show(a.quest)), QUEST),
    abandon_quest: spec(a => 'Abandon quest ' + local(show(a.quest)), QUEST),
    reset_quest: spec(a => 'Reset quest ' + local(show(a.quest)), QUEST)
  }],
  ['Show and hear', {
    gesture: spec(a => 'Gesture ' + show(a.gesture), ['gesture', 'gesture', 'Gesture'], ['duration', 'num', 'Seconds (empty: its own time)']),
    emote: spec(a => 'Emote ' + show(a.emote), ['emote', 'emote', 'Emote']),
    play_sound: spec(a => 'Play sound ' + local(show(a.sound)), ['sound', 'sound', 'Sound'], ['volume', 'num', 'Volume'], ['pitch', 'num', 'Pitch']),
    toast: spec(a => 'Toast "' + textOf(a.title) + '"', ['title', 'text', 'Title'], ['subtitle', 'text', 'Subtitle'], ['icon', 'text', 'Icon item'])
  }],
  ['Flow', {
    wait: spec(a => 'Wait ' + (a.ticks !== undefined ? show(a.ticks) + ' ticks' : show(a.seconds ?? 0) + ' s'), ['seconds', 'num', 'Seconds'], ['ticks', 'num', 'or ticks']),
    end: spec(() => 'End the conversation'),
    sequence: spec(a => asList(a.actions).map(actText).join(', then ') || 'Nothing', ['actions', 'acts', 'Actions, one after another']),
    run_function: spec(a => 'Run function ' + show(a.function), ['function', 'text', 'Function'])
  }],
  ['Moving', {
    walk_to: spec(a => 'Walk to ' + where(a.to), NPC, ['to', 'pos', 'To', 'A place name, home, player, or x y z'], ['speed', 'num', 'Speed'], ['wait', 'bool', 'Wait until it arrives', false], ['timeout', 'num', 'Stop waiting after seconds'], ['then', THEN, 'Then']),
    follow: spec(() => 'Follow the player', NPC, ['distance', 'num', 'Distance'], ['speed', 'num', 'Speed'], ['teleport_distance', 'num', 'Teleport when farther than'], ['duration', 'num', 'Seconds (empty: until stopped)']),
    ally: spec(() => 'Fight beside the player', NPC, ['distance', 'num', 'Distance'], ['speed', 'num', 'Speed'], ['teleport_distance', 'num', 'Teleport when farther than'], ['duration', 'num', 'Seconds (empty: until stopped)'], ['cross_dimensions', 'bool', 'Follow through portals', false]),
    lead: spec(a => 'Lead the player to ' + where(a.to), NPC, ['to', 'pos', 'To', 'A place name, home, or x y z'], ['speed', 'num', 'Speed'], ['wait_distance', 'num', 'Wait when the player is farther than'], ['resume_distance', 'num', 'Go on when closer than'], ['arrive_distance', 'num', 'Arrived within'], ['give_up', 'num', 'Give up after seconds'], ['then', THEN, 'Then']),
    stop_moving: spec(() => 'Stop moving', NPC, ['then', THEN, 'Then']),
    go_home: spec(() => 'Go home', NPC),
    set_home: spec(a => 'Set home to ' + where(a.to ?? 'here'), NPC, ['to', 'pos', 'Home', 'here, a place name, or x y z']),
    pilot_to: spec(a => 'Fly a ship to ' + where(a.to), NPC, ['to', 'pos', 'To', 'A place name, home, or x y z'], ['ship', 'text', 'Ship (empty: the one it is on)'], ['player_ship', 'bool', "Fly the player's ship", false], ['speed', 'num', 'Blocks a second (empty: 8)'], ['assist', 'num', 'Assist, 0 to 1 (empty: 1)'], ['altitude', 'num', 'Altitude'], ['land', 'bool', 'Land there', false]),
    set_idle: spec(a => 'Idle: ' + show(a.idle), NPC, ['idle', IDLE, 'Activity'], ['at', 'text', 'At place'], ['duration', 'num', 'Seconds (empty: until cleared)'])
  }],
  ['Relationship', {
    add_affinity: spec(a => 'Add ' + show(a.amount) + ' affinity', NPC, ['amount', 'num', 'Amount'], ['spill', 'bool', 'Also changes its factions', true], ['notify', ['none', 'tier', 'always'], 'Toast']),
    set_affinity: spec(a => 'Set affinity to ' + show(a.value), NPC, ['value', 'num', 'Value']),
    reset_affinity: spec(() => 'Reset affinity', NPC),
    add_reputation: spec(a => 'Add ' + show(a.amount) + ' reputation with ' + local(show(a.faction)), FACTION, ['amount', 'num', 'Amount'], ['spill', 'bool', 'Also changes related factions', true]),
    set_reputation: spec(a => 'Set reputation with ' + local(show(a.faction)) + ' to ' + show(a.value), FACTION, ['value', 'num', 'Value'])
  }],
  ['Battles', {
    start_battle: spec(a => 'Start battle ' + local(show(a.battle)), ['battle', 'battle', 'Battle']),
    end_battle: spec(a => 'End ' + battle(a) + (a.outcome === 'lost' ? ' as lost' : ''), ['battle', 'battle', 'Battle (empty: the current one)'], ['outcome', ['won', 'lost'], 'Outcome']),
    set_side: spec(a => (a.npc ? pretty(show(a.npc)) : 'This NPC') + ' joins the ' + show(a.side) + ' side', NPC, ['side', SIDES, 'Side'])
  }],
  ['World', {
    supply_build: spec(a => 'Take what build ' + local(show(a.id)) + ' needs', ['id', 'text', 'Build']),
    build: spec(a => 'Build ' + local(show(a.structure)), ['structure', 'text', 'Structure file'], ['piece', 'text', 'In place of this piece'], ['find', 'bool', 'Find a free place instead'], ['replaces', 'text', 'Only change what differs from this file'], ['id', 'text', 'Name (empty: the structure file)'], ['speed', 'num', 'Blocks a second (empty: 40)'], ['effects', 'bool', 'Sounds and particles', true], ['flag', 'text', 'Village or global flag to set when done'])
  }],
  ['Magic', {
    unlock_glyph: spec(a => 'Unlock glyph ' + show(a.glyph), ['glyph', 'text', 'Glyph']),
    learn_spell: spec(a => 'Learn spell ' + show(a.spell), ['spell', 'text', 'Spell'])
  }],
  ['Mods', {
    open_book: spec(a => 'Open book ' + local(show(a.book)) + (a.entry ? ' at ' + local(show(a.entry)) : ''), ['book', 'text', 'Book'], ['entry', 'text', 'Entry'], ['page', 'num', 'Page (empty: 0)']),
    give_currency: spec(a => 'Give ' + show(a.amount) + ' ' + show(a.currency), ['currency', 'text', 'Currency', 'antcoins or an id'], ['amount', 'num', 'Amount']),
    take_currency: spec(a => 'Take ' + show(a.amount) + ' ' + show(a.currency), ['currency', 'text', 'Currency', 'antcoins or an id'], ['amount', 'num', 'Amount']),
    give_antcoins: spec(a => 'Give ' + show(a.amount) + ' Antcoins', ['amount', 'num', 'Amount']),
    take_antcoins: spec(a => 'Take ' + show(a.amount) + ' Antcoins', ['amount', 'num', 'Amount']),
    ftb_complete: spec(a => 'Complete FTB ' + show(a.quest ?? a.task), ['quest', 'text', 'Quest id'], ['task', 'text', 'or task id']),
    ftb_progress: spec(a => 'Progress FTB task ' + show(a.task), ['task', 'text', 'Task id'], AMOUNT),
    ftb_reset: spec(a => 'Reset FTB ' + show(a.quest ?? a.task), ['quest', 'text', 'Quest id'], ['task', 'text', 'or task id']),
    embers_accept: spec(a => "Accept Ember's quest " + show(a.quest), ['quest', 'text', 'Quest (chapter/name)']),
    embers_complete: spec(a => "Complete Ember's quest " + show(a.quest), ['quest', 'text', 'Quest (chapter/name)']),
    embers_fail: spec(a => "Fail Ember's quest " + show(a.quest), ['quest', 'text', 'Quest (chapter/name)']),
    embers_reset: spec(a => "Reset Ember's quest " + show(a.quest), ['quest', 'text', 'Quest (chapter/name)']),
    embers_progress: spec(a => "Progress Ember's quest " + show(a.quest), ['quest', 'text', 'Quest (chapter/name)'], ['task', 'text', 'Task (index or id)'], AMOUNT),
    antos_grant_task: spec(a => 'Grant AntOS task ' + show(a.task), ['task', 'text', 'Task']),
    antos_unlock_archive: spec(a => 'Unlock AntOS entry ' + show(a.entry), ['entry', 'text', 'Archive entry']),
    external_quest_action: spec(a => show(a.verb) + ' ' + show(a.system) + ' ' + show(a.quest ?? a.task), ['system', 'text', 'Quest system'], ['verb', 'text', 'Verb'], ['quest', 'text', 'Quest'], ['task', 'text', 'Task'], AMOUNT)
  }],
  ['Other', {
    run_command: spec(a => 'Run ' + show(a.command), ['command', 'text', 'Command', '{player}, {uuid}, {npc} and {dialogue} are filled in'], ['as', ['server', 'player'], 'Run as'])
  }]
];

const COND_SAY = {
  counter: said(c => show(c.variable ?? c.counter) + ' ' + compare(c)),
  not: said(c => 'not ' + condText(c.condition))
};
const ACT_SAY = {
  add_counter: said(a => 'Add ' + show(a.amount ?? 1) + ' to ' + show(a.variable ?? a.counter)),
  stop_following: said('Stop moving'),
  set_relationship: said(a => 'Set affinity to ' + show(a.value)),
  give_loot_table: said(a => 'Give loot from ' + local(show(a.loot_table))),
  relationship: said(c => 'affinity ' + compare(c))
};

const index = (groupList, more) => {
  const m = new Map(Object.entries(more).map(([k, o]) => ['talkbox:' + k, o]));
  for (const [, types] of groupList) for (const k of Object.keys(types)) m.set('talkbox:' + k, types[k]);
  return m;
};
const KINDS = {cond: {groups: COND, types: index(COND, COND_SAY)}, act: {groups: ACT, types: index(ACT, ACT_SAY)}};

function sayType(kind, o) {
  const name = bare(o.type === undefined ? '' : o.type);
  const known = KINDS[kind].types.get('talkbox:' + name);
  if (known && known.say) return known.say(o);
  const rest = Object.keys(o).filter(k => k !== 'type').map(k => k + ' ' + show(o[k])).join(', ');
  return (name ? name.replace(/_/g, ' ') : 'JSON') + (rest ? ': ' + rest : '');
}

export function condText(c) {
  if (c === undefined || c === null) return 'always';
  if (Array.isArray(c)) return c.length ? c.map(condText).join(' and ') : 'always';
  if (typeof c === 'boolean') return c ? 'always' : 'never';
  if (typeof c === 'string') return /^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(c) ? bare(c).replace(/_/g, ' ') : c;
  if (typeof c !== 'object') return String(c);
  if (c.not !== undefined && c.type === undefined) {
    const n = c.not;
    return isObject(n) && bare(n.type) === 'flag' && n.equals === undefined ? show(n.flag) + ' is not set' : 'not ' + condText(n);
  }
  if (Array.isArray(c.all)) return c.all.length ? c.all.map(condText).join(' and ') : 'always';
  if (Array.isArray(c.any)) return c.any.length ? '(' + c.any.map(condText).join(' or ') + ')' : 'never';
  return sayType('cond', c);
}

export function actText(a) {
  if (typeof a === 'string') return bare(a).replace(/_/g, ' ');
  return isObject(a) ? sayType('act', a) : show(a);
}

const HIDDEN = new Set(['not', 'counter', 'relationship', 'add_counter', 'give_loot_table', 'set_relationship', 'stop_following'].map(x => 'talkbox:' + x));

export function groups(kind) {
  const known = new Set(S.catalog[kind === 'cond' ? 'conditions' : 'actions']);
  const used = new Set();
  const out = KINDS[kind].groups.map(([title, types]) => [title, Object.keys(types).map(k => 'talkbox:' + k).filter(t => {
    used.add(t);
    return !known.size || known.has(t);
  })]);
  const rest = [...known].filter(t => !used.has(t) && !HIDDEN.has(t)).sort();
  if (rest.length) out.push(['Written as JSON', rest]);
  return out.filter(g => g[1].length);
}

export const typeLabel = t => (t.startsWith('talkbox:') ? t.slice(8) : t).replace(/_/g, ' ');

const grouped = v => isObject(v) && v.type === undefined && Object.keys(v).length === 1 && ['all', 'any'].find(k => Array.isArray(v[k])) || null;

export function termType(kind, v) {
  if (typeof v === 'string') return kind === 'act' || /^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(v) ? v.includes(':') ? v : 'talkbox:' + v : 'expression text';
  if (isObject(v) && typeof v.type === 'string') return v.type.includes(':') ? v.type : 'talkbox:' + v.type;
  if (kind === 'cond' && grouped(v)) return 'talkbox:' + grouped(v);
  return null;
}

const FITS = {
  num: v => typeof v === 'number', bool: v => typeof v === 'boolean', any: v => typeof v !== 'object' || v === null, text: v => typeof v === 'string',
  pos: v => typeof v === 'string' || Array.isArray(v) && v.length === 3 && v.every(x => typeof x === 'number'),
  acts: v => typeof v === 'string' || Array.isArray(v) || isObject(v), conds: v => Array.isArray(v), sound: v => typeof v === 'string', expr: v => typeof v === 'string'
};

export function form(kind, v) {
  const t = termType(kind, v);
  if (t === 'expression text') return {type: t, fields: [['expression', 'expr', 'Expression']], plain: true, extra: []};
  if (kind === 'cond' && grouped(v)) return {type: t, fields: [[grouped(v), 'conds', grouped(v) === 'any' ? 'One of these passes' : 'All of these pass']], extra: []};
  const known = t && KINDS[kind].types.get(t);
  if (!known || !known.fields) return null;
  if (typeof v === 'string') return {type: t, fields: known.fields, short: true, extra: []};
  for (const [name, how] of known.fields) {
    if (v[name] === undefined) continue;
    const fits = FITS[Array.isArray(how) ? 'text' : how] || FITS.text;
    if (!fits(v[name])) return null;
  }
  const names = known.fields.map(x => x[0]);
  return {type: t, fields: known.fields, extra: Object.keys(v).filter(k => k !== 'type' && !names.includes(k))};
}

const BARE = new Set(['first_meeting', 'has_met', 'gifted_today', 'has_resume_point', 'battle_active', 'clear_resume', 'follow', 'ally', 'stop_moving', 'go_home', 'set_home', 'reset_affinity', 'end_battle'].map(x => 'talkbox:' + x));

export function blank(kind, type) {
  const known = KINDS[kind].types.get(type);
  if (type === 'talkbox:all' || type === 'talkbox:any') return J.inline({[type.slice(8)]: []});
  if (!known || !known.fields) return J.inline({type});
  if (!known.fields.length || BARE.has(type)) return J.string(type);
  const v = {type};
  const [name, how] = known.fields[0].length && known.fields[0][1] === 'npc' && known.fields[1] ? known.fields[1] : known.fields[0];
  if (type === 'talkbox:expression') v.expression = 'true';
  else if (how === 'acts' || how === 'conds') v[name] = [];
  else if (Array.isArray(how)) v[name] = how[0];
  else if (how === 'gesture') v[name] = S.catalog.gestures[0] || 'wave';
  else if (how === 'emote') v[name] = S.catalog.emotes[0] || 'heart';
  else if (['quest', 'faction', 'battle'].includes(how)) v[name] = list(how).length ? list(how)[0].id : '';
  else if (how === 'pos') v[name] = 'home';
  else if (how === 'num') v[name] = name === 'chance' ? 0.5 : 1;
  else if (name === 'item') v[name] = 'minecraft:diamond';
  else v[name] = '';
  return J.inline(v);
}

export const flags = derived(() => {
  const set = new Map();
  const read = new Map();
  const put = (m, flag, file, path) => {
    if (!m.has(flag)) m.set(flag, []);
    m.get(flag).push({file, path});
  };
  const walk = (v, file, path) => {
    if (Array.isArray(v)) v.forEach((x, i) => walk(x, file, path.concat(i)));
    else if (isObject(v)) {
      if (typeof v.flag === 'string') {
        const t = bare(v.type);
        if (t === 'set_flag') put(set, v.flag, file, path);
        else if (t === 'flag') put(read, v.flag, file, path);
      }
      for (const k of Object.keys(v)) walk(v[k], file, path.concat(k));
    }
  };
  for (const x of S.files.values()) if (x.winner) walk(value(x), x, []);
  return {set, read};
});

export function flagHelp(flag) {
  if (!flag) return 'Names start with player., npc., village., global. or session.';
  const {set, read} = flags();
  const where = x => x.file.short + (x.path[0] === 'nodes' ? ' · ' + x.path[1] : '');
  const s = [...new Set((set.get(flag) || []).map(where))];
  const r = new Set((read.get(flag) || []).map(where)).size;
  return (s.length ? 'Set in ' + s.slice(0, 2).join(', ') + (s.length > 2 ? ' and ' + (s.length - 2) + ' more' : '') + '.' : 'Nothing in these packs sets it.') + (r ? ' Read in ' + r + (r === 1 ? ' place.' : ' places.') : '');
}
