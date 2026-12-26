# Conditions and actions

Conditions decide (`when`, `if`, `visible_to`, …). Actions do something (`actions`). Both work the same way in dialogues, NPCs, barks, quests, triggers, trades and cutscenes.

Types without a namespace mean `talkbox`: `"type": "flag"` is `talkbox:flag`.

## Writing a condition

| Form | Example |
|---|---|
| Type with fields | `{ "type": "talkbox:has_item", "item": "wheat", "count": 3 }` |
| Type without fields | `"talkbox:first_meeting"` |
| [Expression](#expressions) | `"player.coins >= 5 && met()"` |
| All of a list | `["talkbox:first_meeting", "time() < 6000"]` |
| `all`, `any`, `not` | `{ "any": ["raining()", { "not": "met()" }] }` |
| Fixed | `true`, `false` |

## Variables and flags

Names start with where they are kept: `player.` (this player), `npc.` (this player and this NPC), `team.` (the player's [team](integrations.md#teams-embers-claims); the player alone when they have none), `village.` (the [village](builds.md#which-village), shared by everyone), `global.` (the whole world) or `session.` (until the conversation ends). Without one of these, conditions, actions and `[var=…/]` mean `player.`; expressions need it written. A value is a number, text, or true/false. A flag is a variable that is true. A variable that was never set counts as 0, empty and false.

## Comparisons

Where a table says *comparison*, give one or more of `equals`, `not_equals`, `min` (at least), `max` (at most), `greater_than`, `less_than`. All must hold: `{ "type": "talkbox:day", "min": 3, "max": 10 }`.

## Conditions

| Type | Fields | Passes when |
|---|---|---|
| `talkbox:all`, `talkbox:any` | `conditions` | every one passes, or at least one |
| `talkbox:not` | `condition` | it fails |
| `talkbox:expression` | `expression` | the expression is true |
| `talkbox:first_meeting` | `npc` | the player has never talked to the NPC; true when their first conversation starts |
| `talkbox:has_met` | `npc` | the player has talked to the NPC before |
| `talkbox:times_talked` | `npc`, comparison | the number of conversations matches |
| `talkbox:seen_node` | `node`, `dialogue` | the player has been at the node |
| `talkbox:node_visits` | `node`, `dialogue`, comparison | the number of visits matches |
| `talkbox:choice_taken` | `choice` | the player has picked it: `dialogue#node:id`, or `node:id` in the same dialogue. Give the choice an `id`; a position (`node:0`) works, with a warning |
| `talkbox:has_resume_point` | `npc`, `dialogue` | there is an interrupted conversation to [resume](resume.md) |
| `talkbox:flag` | `flag`, `equals` | the flag is true, or has that value |
| `talkbox:variable`, `talkbox:counter` | `variable` (or `counter`), comparison | the variable matches |
| `talkbox:has_item` | `item` (id or `#tag`), `count` (1), `components` | the player carries at least that many |
| `talkbox:advancement` | `advancement` | the player has it |
| `talkbox:killed` | `entity` (id or `#tag`), `count` (1) | the player has killed that many |
| `talkbox:statistic` | `stat`, `stat_type` (`minecraft:custom`), comparison | the vanilla statistic matches |
| `talkbox:scoreboard` | `objective`, comparison | the player's score matches |
| `talkbox:time` | `period` (`day`, `night`, `dawn`, `dusk`), or `from` and `to` in day ticks (0 to 24000) | it is that time of day |
| `talkbox:day` | `modulo`, comparison | the overworld's day number matches, in every dimension; with `modulo` the remainder, such as 7 for weekdays |
| `talkbox:weather` | `weather` (`clear`, `rain`, `thunder`) | it is that weather |
| `talkbox:dimension` | `dimension` (id or list) | the player is there |
| `talkbox:biome` | `biome` (id, `#tag` or list) | the player is in one of them |
| `talkbox:xp_level` | comparison | the player's level matches |
| `talkbox:random` | `chance` (0 to 1), `per` (`check`, `day`, `session`), `key` | by chance; `day` and `session` keep the result that long, `key` makes two conditions share one result |
| `talkbox:predicate` | `predicate` | the vanilla loot predicate passes |
| `talkbox:mod_loaded` | `mod` | the mod is installed |
| `talkbox:distance` | comparison | the distance to the NPC in blocks matches |

`npc` defaults to the NPC of the conversation and `dialogue` to the current one.

More: `talkbox:build` ([Builds](builds.md#how-far-along-is-it)), `talkbox:npc_activity`, `talkbox:schedule` ([Behaviors](behaviors.md)), `talkbox:voyage`, `talkbox:on_ship`, `talkbox:ship_near`, `talkbox:ship_moving` ([Ships](abilities.md#ships)), `talkbox:npc_alive` ([Respawning](respawning.md)), `talkbox:affinity` (also `talkbox:relationship`), `talkbox:affinity_tier`, `talkbox:reputation`, `talkbox:reputation_tier`, `talkbox:gifted_today` ([Relationships](relationships.md)), `talkbox:quest`, `talkbox:quest_available` ([Quests](quests.md)), `talkbox:battle_active`, `talkbox:battle_started`, `talkbox:battle_won`, `talkbox:battle_lost`, `talkbox:npc_side`, `talkbox:npc_escaped` ([Battles](battles.md)), `talkbox:waystone_activated`, `talkbox:wears_curio`, `talkbox:knows_glyph`, `talkbox:knows_spell`, `talkbox:max_mana` ([Mounts, pets, spells and curios](abilities.md)), `talkbox:in_team` ([Integrations](integrations.md#teams-embers-claims)), `talkbox:world_tier` ([Integrations](integrations.md#world-tiers-apotheosis)), and those of other mods ([Integrations](integrations.md)).

## Actions

| Type | Fields | Does |
|---|---|---|
| `talkbox:set_flag` | `flag`, `value` (true) | sets a flag |
| `talkbox:set_variable` | `variable`, `value` | sets a variable |
| `talkbox:add`, `talkbox:add_counter` | `variable` (or `counter`), `amount` (1) | adds to a number; a negative amount subtracts |
| `talkbox:remove_variable` | `variable` (or `flag`) | forgets it |
| `talkbox:give_item` | `item`, `count` (1), `components`, `toast` (true) | gives an item, with an [item toast](toasts.md) |
| `talkbox:take_item` | `item` (id or `#tag`), `count` (1), `components` | takes items |
| `talkbox:give_loot`, `talkbox:give_loot_table` | `loot_table`, `toast` (true) | gives what a loot table rolls |
| `talkbox:give_xp` | `amount` (points) or `levels` | gives experience |
| `talkbox:run_command` | `command`, `as` (`server` or `player`) | runs a command; `{player}`, `{uuid}`, `{npc}` and `{dialogue}` are filled in |
| `talkbox:run_function` | `function` | runs a datapack function |
| `talkbox:play_sound` | `sound`, `volume` (1), `pitch` (1) | plays a sound to the player |
| `talkbox:grant_advancement` | `advancement` | grants it |
| `talkbox:toast` | `title`, `subtitle`, `icon` | shows a [toast](toasts.md) |
| `talkbox:gesture` | `gesture`, `duration` | the NPC plays a [gesture](gestures.md) |
| `talkbox:emote` | `emote` | the NPC shows an [emote](../FORMAT.md#46-emotes) |
| `talkbox:wait` | `seconds` or `ticks` | the conversation waits. In a line's `actions`, a click during the wait counts when the wait is over. |
| `talkbox:end` | | ends the conversation |
| `talkbox:clear_resume` | `npc`, `dialogue`, or `all` | forgets a [resume point](resume.md) |
| `talkbox:sequence` | `actions` | runs a list as one action |

More: `talkbox:supply_build` ([Builds](builds.md#stages-and-materials)), `talkbox:walk_to`, `talkbox:follow`, `talkbox:lead`, `talkbox:stop_moving` (also `talkbox:stop_following`), `talkbox:go_home`, `talkbox:set_home`, `talkbox:set_idle`, `talkbox:ally` ([Behaviors](behaviors.md)), `talkbox:pilot_to` ([Ships](abilities.md#ships)), `talkbox:start_battle`, `talkbox:end_battle`, `talkbox:set_side` ([Battles](battles.md)), `talkbox:build` ([Builds](builds.md)), `talkbox:add_affinity`, `talkbox:set_affinity` (also `talkbox:set_relationship`), `talkbox:reset_affinity`, `talkbox:add_reputation`, `talkbox:set_reputation` ([Relationships](relationships.md)), the quest actions ([Quests](quests.md)), `talkbox:open_book` ([Integrations](integrations.md#books-patchouli)), `talkbox:unlock_glyph`, `talkbox:learn_spell` ([Mounts, pets, spells and curios](abilities.md#teaching-magic)), and those of other mods ([Integrations](integrations.md)).

Item, entity, advancement, sound, loot table, dimension, biome and predicate ids default to `minecraft`; functions and Talkbox ids default to the namespace of the file.

## Expressions

Expressions compare and combine variables, numbers, `'text'` and functions:

```text
player.coins >= 5 && !flag('global.bridge_repaired')
times_talked() % 3 == 0 || affinity() > 50
quest('example:lost_hammer') == 'active'
```

Operators, from weakest to strongest: `||`, `&&`, `==` `!=`, `<` `<=` `>` `>=`, `+` `-`, `*` `/` `%`, then `!` and a leading `-`. Parentheses group.

| Function | Gives |
|---|---|
| `flag(name)`, `var(name)` | a flag as true/false, a variable's value |
| `items(item)`, `has_item(item, count)` | how many the player carries; at least that many (`count` 1) |
| `met()`, `times_talked()` | about the NPC of the conversation |
| `seen(node)`, `visits(node)` | about a node; `seen(dialogue, node)` and `visits(dialogue, node)` for another dialogue |
| `chose(choice)` | the choice was picked |
| `advancement(id)`, `kills(entity)`, `score(objective)`, `xp_level()` | about the player |
| `day()`, `time()`, `dimension()`, `biome()`, `raining()`, `thundering()` | about the world |
| `distance()`, `npc_activity()`, `schedule_block()` | about the NPC |
| `affinity(npc)`, `affinity_tier(npc)`, `gifted_today(npc)` | relationship; without `npc` the NPC of the conversation |
| `reputation(faction)`, `reputation_tier(faction)` | standing with a faction |
| `quest(id)`, `stage(id)`, `quest_completions(id)`, `quest_time_left(id)` | quest state, current stage, times completed, seconds left (-1 without a timer) |
| `build_state(id)`, `build_percent(id)`, `build_stage(id)`, `build_missing(id)` | how far a [build](builds.md#how-far-along-is-it) is |
| `mod(id)` | the mod is installed |
| `random()` | a random number from 0 to 1 |
| `min(a, b)`, `max(a, b)`, `abs(a)`, `floor(a)` | numbers |
