# Integrations

Talkbox works on its own. Each integration below switches on only when its mod is installed, and `/talkbox integrations` lists which are active.

Content that uses a missing integration still loads. The loader adds an info note, conditions are always false, and actions do nothing. The first time it happens, the server log gets a warning.

## Quest mods

### Conditions
| Type | Fields | Notes |
|---|---|---|
| `talkbox:ftb_quest` | `quest` or `task` (FTB hex id), `state`, optional comparison on task progress (`min`, `max`, `equals`, …) | Progress comparisons need `task` |
| `talkbox:embers_quest` | `quest` (`chapter/name`), optional `task`, `state`, optional progress comparison | `task` needs `quest` |
| `talkbox:antos_task` | `task` (e.g. `antos:intro`), `state` | |
| `talkbox:external_quest` | `system`, then the same fields as above | For quest systems other mods register |

`state` can be one of these (default `completed`):

| `state` | Matches |
|---|---|
| `unknown`, `locked`, `available`, `active`, `completed`, `failed` | Exactly that state |
| `started` | `active`, `completed` or `failed` |
| `not_started` | `locked` or `available` |
| `not_completed` | Anything except `completed` |

```json
{ "type": "talkbox:ftb_quest", "quest": "1A2B3C4D5E6F7A8B", "state": "started" }
{ "type": "talkbox:embers_quest", "quest": "story/find_the_queen", "task": "mypack:collect_jelly", "min": 3 }
{ "type": "talkbox:antos_task", "task": "antos:first_login" }
```

### Actions
| Type | Fields |
|---|---|
| `talkbox:ftb_complete` | `quest` or `task` |
| `talkbox:ftb_progress` | `task`, optional `amount` (default 1) |
| `talkbox:ftb_reset` | `quest` or `task` |
| `talkbox:embers_accept` / `embers_complete` / `embers_fail` / `embers_reset` | `quest` |
| `talkbox:embers_progress` | `quest`, `task`, optional `amount` |
| `talkbox:antos_grant_task` | `task` |
| `talkbox:antos_unlock_archive` | `entry` |
| `talkbox:external_quest_action` | `system`, `verb`, `quest` and/or `task`, optional `amount` |

### The quest mod's side
- **AntOS:** use the task objective types `talkbox:talk_to_npc` (target is the NPC id) and `talkbox:dialogue_node` (target is `<dialogue>/<node>`).
- **FTB Quests:** adds a "Talk to NPC" task type and a "Set Talkbox flag" reward type.
- **Ember's Questing:** uses EQ's built-in `custom` task, `custom` reward and `custom` condition with these ids:
  - Talk to an NPC: task `{ "type": "custom", "id": "talkbox:talk/<npc namespace>/<npc path>", "count": 1 }`. It advances by 1 each time a conversation with that NPC starts (e.g. `talkbox:talk/mypack/queen`).
  - Reach a dialogue node: task `{ "type": "custom", "id": "talkbox:node/<dialogue namespace>/<dialogue path>/<node>" }`. It advances by 1 each time that node is reached. The node name is lower-cased, and a node whose name has characters outside `a-z 0-9 _ - . /` can't be tracked.
  - Rewards: `{ "type": "custom", "id": "talkbox:set_flag/<variable>" }` sets the flag to true, and `talkbox:clear_flag/<variable>` sets it to false. `talkbox:set_variable/<variable>/<value>` sets a variable (`true`/`false` become booleans, numbers become numbers, anything else is text). `talkbox:add_variable/<variable>/<number>` adds to a number (the number can be negative). Reward ids must be valid resource locations, so variable names are limited to `a-z 0-9 _ - . /`. A `global.` or `player.` scope prefix works.
  - Condition: `{ "type": "custom", "id": "talkbox:flag/<variable>" }` is true when the variable is truthy. `talkbox:flag/<variable>=<value>` is true when the variable equals the value: numbers compare as numbers, anything else as exact text, and `talkbox:flag/x=` matches an unset variable. Condition ids are plain strings, so any Talkbox variable name works here.
  - Talkbox quests as conditions: `{ "type": "custom", "id": "talkbox:quest/<quest namespace>/<quest path>" }` is true once the Talkbox quest was turned in at least once; `…=<state>` compares the state (`not_started`, `active`, `completed`, `turned_in`, `failed`) and `…>=<n>` the completion count (e.g. `talkbox:quest/example/pip/daily_greens>=5`).
  - Talkbox quests as tasks: `{ "type": "custom", "id": "talkbox:quest/<quest namespace>/<quest path>/<kind>" }` advances by 1 each time that quest is `started`, `turned_in` (including repeat turn-ins), `failed` or `abandoned`.
  - Overhead markers on NPCs refresh whenever an EQ quest is accepted, unlocked, completed, failed or abandoned.

In `talkbox:embers_quest` and `talkbox:embers_progress`, `task` is either a 0-based task index (`"0"`, `"2"`) or the `id` of a `custom` task in that quest (`"mypack:collect_jelly"`; no namespace means `minecraft:`, which is how EQ reads it). EQ tasks have no ids of their own, so these are the only two ways to name one. A task's `state` is `completed` once its progress reaches the target, and otherwise matches its quest's state. For `talkbox:embers_progress`, an index sets that task's progress to its current value plus `amount` (this also works while the player is offline). A custom id calls EQ's `QuestApi.progress`, which advances every visible `custom` task with that id in any quest, so it needs the player online. `embers_fail` reports the fail trigger `talkbox`. Quest state reads need the player online and are `unknown` otherwise. Unknown quest ids make conditions read `unknown` and make actions do nothing.

## Currency (AntOS Antcoins)
| Type | Fields |
|---|---|
| condition `talkbox:antcoins` | comparison (`min`, `max`, …) on the balance |
| condition `talkbox:currency` | `currency` (`antcoins` or an id), comparison |
| action `talkbox:give_antcoins` / `take_antcoins` | `amount` |
| action `talkbox:give_currency` / `take_currency` | `currency`, `amount` |

Trade offers priced in Antcoins work when AntOS is installed (see [trades](trades.md)).

## Mounts, pets, spells and curios
Ice and Fire, Iron's Spells 'n Spellbooks, Ars Nouveau, Better Combat, Create, Create Aeronautics, Familiars, Waystones and Curios (NeoForge 1.21.1). On Fabric 1.21.1: Ice and Fire, Better Combat, Waystones, Accessories (in place of Curios), Player Animation Lib and Combat Roll. On Forge 1.20.1: all of the NeoForge ones except Create Aeronautics, plus Player Animation Lib and Combat Roll. NPCs ride dragons, cast spells, swing Better Combat weapons, sit on contraptions, live on and fly Aeronautics ships, keep familiars, arrive by waystone and wear curios. Conditions: `talkbox:waystone_activated` (`name`, comparison), `talkbox:wears_curio` (`item`, `slot`), `talkbox:knows_glyph`, `talkbox:knows_spell` and `talkbox:max_mana`; actions `talkbox:unlock_glyph` and `talkbox:learn_spell`. Combat Roll lets fighting NPCs roll out of the way of hits. On 26.1, 26.2 and 26.3 (NeoForge and Fabric): Better Combat, Combat Roll, Waystones and Player Animation Library, plus Curios on NeoForge and Ice and Fire on NeoForge 26.1. See [Mounts, pets, spells and curios](abilities.md).

## Recipe viewers and tooltips
- **JEI** (all versions) and **EMI** (1.20.1 and 1.21.1 only) show every trade table as a "Talkbox Trades" recipe category. The server sends the list only to players who have one of them.
- **Jade:** looking at a Talkbox NPC shows its name as the tooltip header, then its title and a "Right-click to talk" hint. Bound entities show their title and the hint under their name. Bound blocks add the NPC's name, title and the hint under the block name. On 1.20.1 Jade only asks the server about blocks that have a block entity (chests, lecterns, signs…), so other bound blocks show no Talkbox lines there.
- **WTHIT** (every version: 8.21.2 on Forge 1.20.1, 12.10 on 1.21.1, 19.0 / 20.0 / 21.0 on 26.1 / 26.2 / 26.3): the same lines as Jade. A Talkbox NPC's name replaces the object name line, then its title and the talk hint; bound entities get title and hint; bound blocks get name, title and hint. The server half (`TalkboxWthitCommon`) resolves bindings, so the server needs WTHIT too, as with Jade. The plugin is declared in `wthit_plugins.json` and WTHIT only loads it when WTHIT is installed.
- **Jade and WTHIT together with the nameplate:** names and titles in the tooltip are the per-player ones. While either draws a tooltip for a Talkbox NPC, its floating plate is not drawn for that player (the marker stays), and neither shows a tooltip during conversations or cutscenes. Bound mobs keep their vanilla name tag.
- **Jade on 1.21.1** also shows a line with the NPC's marker (`!`, `?` or `…`) and the player's relationship tier with it, when there is one.

## GeckoLib (NPC models)
With [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib) on the client, NPCs can be drawn as [your own Blockbench models](models.md), and disguises that are GeckoLib mobs play gestures. GeckoLib 4 on 1.20.1 and 1.21.1, GeckoLib 5.5 on 26.1, 26.2 and 26.3, on every loader. Without it, such NPCs show their disguise or skin. A server does not need it.

## Map mods (quest waypoints)
- **JourneyMap** (Fabric and NeoForge 1.21.1, 26.1, 26.2, 26.3): a JourneyMap API v2 client plugin mirrors Talkbox quest waypoints, and those other mods add through the Java API, as non-persistent JourneyMap waypoints owned by `talkbox`, replaced whenever the tracked quests change. Not available on Forge 1.20.1 (only the older API v1 exists there). 26.3 compiles against the 26.2 API, the newest published.
- **Ember's Atlas** (NeoForge and Fabric 1.21.1, 26.1 and 26.2, Forge 1.20.1): tracked quest waypoints show as Atlas waypoints in a "Talkbox" group, replaced whenever the tracked quests change. Atlas keeps markers on disk, so Talkbox removes its own group each time before adding the current ones.
- **Xaero's Minimap / World Map:** not integrated; Xaero has no public API for adding waypoints.
- Talkbox always draws its own world marker and tracker arrow, with or without a map mod. Details: [quests.md](quests.md#waypoints).

## Teams (Ember's Claims)
With Ember's Claims (NeoForge and Fabric 1.21.1, 26.1 and 26.2, Forge 1.20.1), or its newer version Ember's Teams and Claims (NeoForge 1.21.1), `team.` variables are shared by everyone in the player's party. A player without a party, or in their personal team, keeps `team.` variables to themselves.

Joining a party merges the player's `team.` variables into it: a flag that is true on either side stays true, the higher number wins, and the party's text is kept. Leaving a party gives the player a copy of its variables. If the player comes back to the same party, copies they have not changed since are not merged again, so what the party reset stays reset. Changes made while a player is offline are caught up when they join the server.

```json
{ "type": "talkbox:set_flag", "flag": "team.found_the_map" }
{ "type": "talkbox:in_team" }
{ "type": "talkbox:in_team", "min": 3 }
```

`talkbox:in_team` passes when the player is in a party, optionally with a comparison on its member count. The `teamRelationships` feature also shares [relationships](relationships.md#sharing-with-a-team). NPC memory and Talkbox quests stay per player.

## Books (Patchouli)
`talkbox:open_book` opens a Patchouli book for the player (NeoForge and Fabric 1.21.1 and 26.1, Forge 1.20.1): `book` (id; the namespace defaults to `patchouli`), optional `entry` (namespace defaults to the book's) and `page` (default 0). Opening a book closes the conversation screen, so put it on a node that ends the conversation.

```json
{ "type": "talkbox:open_book", "book": "pack:lore", "entry": "pack:stronghold/library", "page": 2 }
```

## Inventories (Sophisticated Backpacks, Inventorio)
`talkbox:has_item`, `talkbox:take_item`, hand-ins, trade costs and collect objectives also count items inside the backpacks a player carries or wears (Sophisticated Backpacks) and in Inventorio's utility belt, tool belt and deep pockets (NeoForge and Fabric 1.21.1, Forge 1.20.1; on Fabric, Sophisticated Backpacks is the unofficial port). On 26.1, 26.2 and 26.3 only Sophisticated Backpacks on NeoForge counts; there is no Inventorio and no Fabric Sophisticated Backpacks there. Items are taken from the main inventory first.

## Carry On
Talkbox NPCs, and the mounts and pets they own, cannot be picked up with Carry On (NeoForge and Fabric 1.21.1, 26.1, 26.2 and 26.3, Forge 1.20.1).

## World tiers (Apotheosis)
`talkbox:world_tier` compares the player's Apotheosis world tier (NeoForge 1.21.1 and 26.1). Apotheosis for 1.20.1 has no world tiers, so there is none on Forge 1.20.1. Use the tier names `haven`, `frontier`, `ascent`, `summit` and `pinnacle`, or the numbers 1 to 5, with any comparison.

```json
{ "type": "talkbox:world_tier", "min": "frontier" }
{ "type": "talkbox:world_tier", "equals": "pinnacle" }
```

## Guard Villagers
Guards never target friendly Talkbox NPCs or their mounts and pets (NeoForge 1.21.1, 26.1, 26.2 and 26.3, Forge 1.20.1, and the unofficial Guard Villagers Fabric/Quilt port on Fabric 1.21.1, 26.1 and 26.2). When a mob hurts a friendly NPC, or a `hostile` NPC hurts anyone or is hit by a player, guards within 16 blocks that have nothing else to fight go after it.

## Tick optimizers
Immersive Optimization never slows down an NPC that is talking, scripted by a sequence, fighting, flying a mount or acting in a cutscene, nor its mount and pet while it is; idle NPCs are left to it. This uses the vanilla `noCulling` flag on the server, which other tick optimizers that respect it also honour. Entity Culling only skips drawing what the camera cannot see, cutscene cameras included, so it needs nothing.

## Settings screen
- **Mod Menu** (Fabric 1.21.1 and 26.x, optional): the Talkbox entry's config button opens the Talkbox settings screen (`modmenu` entrypoint).
- **NeoForge** (1.21.1 and 26.x): the Mods list's Config button opens it (`IConfigScreenFactory`).
- **Forge 1.20.1**: the Mods list's Config button opens it (`ConfigScreenHandler.ConfigScreenFactory`).
- Everywhere: the "Settings" link in the journal header, the `Open Talkbox Settings` key (unbound by default, under Controls › Talkbox) and the client command `/talkboxsettings`.

See [settings](settings.md) for what the screen contains.

## Controllers (Controlify)
Controlify is supported on Fabric and NeoForge for 1.21.1 (Controlify 3.0.1 LTS), 26.1, 26.2 and 26.3 (Controlify 3.5.3), and 26.4 (Controlify 4.1.0). Forge 1.20.1 has no Controlify build (Controlify's 1.20.1 releases are Fabric-only), so there is no controller support there.

Talkbox registers its own Controlify binds (category "Talkbox", rebindable in Controlify's settings):

| Bind | Default | Dialogue | Journal | Settings |
|---|---|---|---|---|
| Continue or confirm | A / Cross | continue, choose the highlighted choice, offer a hand-in | track the highlighted quest | toggle or cycle |
| Back or leave | B / Circle | leave (closes history first) | close | done (saves) |
| Move up / down | D-pad up / down | move the choice highlight, scroll history | move the quest highlight, scroll People | move between options |
| Decrease / increase | D-pad left / right | | | change the value |
| Conversation history | X / Square | open or close history | | |
| Fast-forward, skip or reset | Y / Triangle | hold to fast-forward | open settings | reset the option |
| Previous / next tab | LB / RB | | Quests / People | Player / Server |
| Open journal | unbound | opens the journal in game | | |

- While a cutscene plays, Continue advances cutscene lines and holding Y skips (same as the keyboard skip key).
- When a controller is the active input, the dialogue, journal and settings screens show button hints along the bottom, drawn with Controlify's own button glyphs.
- Talkbox screens turn off Controlify's virtual mouse. Text-input prompts keep Controlify's normal navigation, so its on-screen keyboard can type the answer.
- The integration is loaded by Controlify itself: the Fabric `controlify` entrypoint and, on NeoForge, a `META-INF/services` entry for `ControlifyEntrypoint`. Without Controlify nothing is loaded.

## KubeJS
KubeJS is supported on Forge 1.20.1, NeoForge 1.21.1 and NeoForge 26.1, the only targets KubeJS ships for.
- **Global binding `Talkbox`:** read and set flags and variables, start dialogues, post quest events.
- **Server events `TalkboxEvents.*`:** conversation started, node reached, choice made, conversation ended, quest changed (kinds include `failed` and `abandoned`).
- **Startup event:** scripts can register custom conditions and actions.

## Java API
Other mods use the stable package `com.craisinlord.talkbox.core.api`: conditions, actions, objectives, node types, trigger events, text tags and effects, camera presets, currencies, quest systems, events and player state. See [Java API](../api.md).

Other mods can show their own waypoints and read all of them, for example for a map: [Waypoints in the Java API](../api.md#waypoints).
