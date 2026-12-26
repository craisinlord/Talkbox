# Talkbox

Talkbox adds NPCs to Minecraft that talk, remember the player and react to the world: branching dialogue, quests, trades, cutscenes, barks and relationships. All of it is data-driven, made with the [editor page](#editor-page) or as JSON in a data pack and a resource pack.

This README is the reference for modpack developers. Start with the [quick start](#quick-start). Working examples are in [`examples/talkbox-example`](examples/talkbox-example) (a village) and [`examples/talkbox-styling`](examples/talkbox-styling) (a look of its own). Each section links to a page in [`docs/format`](docs/format) with every field and lint check.

[Mod page](https://www.curseforge.com/minecraft/mc-mods/talkbox) · [Discord](https://discord.com/invite/72a7jmc5mb)

## Contents

- [Requirements and integrations](#requirements-and-integrations)
- [Configuration](#configuration)
- [Quick start](#quick-start)
- [Making content in the game](#making-content-in-the-game)
- [Shared concepts](#shared-concepts): file locations, text, variables, [conditions](#conditions), [actions](#actions), [expressions](#expressions)
- Content types: [NPCs](#npcs) · [Dialogues](#dialogues) · [Quests](#quests) · [Trades](#trades) · [Barks](#barks) · [Triggers](#triggers) · [Relationships](#relationships) · [Cutscenes](#cutscenes)
- Inside a line: [Text markup](#text-markup) · [Gestures](#gestures) · [Emotes](#emotes) · [Camera](#camera)
- [Appearance](#appearance): speakers, themes, fonts, NPC models
- [Translations](#translations) · [Toasts and advancements](#toasts-and-advancements) · [Integrations](#integrations) · [Java API](#java-api)
- [Commands](#commands) · [Checking and exporting](#checking-and-exporting) · [Troubleshooting](#troubleshooting)

## Requirements and integrations

Minecraft 1.20.1 on Forge, and 1.21.1, 26.1.2, 26.2 and 26.3 on Fabric and NeoForge. Talkbox is needed on the client and the server. Fabric needs Fabric API. The rest is optional:

| Mod | What it adds |
| --- | --- |
| GeckoLib | Blockbench [NPC models](#npc-models). Only players need it. |
| AntOS | Antcoin prices, task conditions and actions, task objectives |
| FTB Quests, Ember's Questing | Conditions and actions on their quests, and talking to NPCs as a task |
| KubeJS | Scripts. Forge 1.20.1, NeoForge 1.21.1 and NeoForge 26.1 only |
| JEI, EMI | Trades as recipes (EMI on 1.20.1 and 1.21.1) |
| Jade, WTHIT | NPC name, title and talk hint. Needed on the server too. |
| JourneyMap | Quest waypoints on the map (not on Forge 1.20.1) |
| Controlify | Controller support (not on Forge 1.20.1) |
| Ice and Fire, Iron's Spells, Ars Nouveau, Better Combat, Create, Create Aeronautics, Familiars, Waystones, Curios | [Mounts, pets, spells and curios](docs/format/abilities.md): dragon riders, spellcasting allies, weapon combos, contraption seats, familiars, waystone arrivals, curios on NPCs. NeoForge 1.21.1 only |
| Player Animation Lib, Ember's Atlas, Ember's Claims, Patchouli, Sophisticated Backpacks, Inventorio, Carry On | NPC swing and cast animations, quest waypoints on the Atlas, `team.` variables, opening books, items in backpacks and Inventorio slots counted, backpacks on NPCs, NPCs safe from Carry On. NeoForge 1.21.1 only |
| Apotheosis, Guard Villagers, Combat Roll | `talkbox:world_tier`, guards that defend NPCs, NPCs that dodge-roll in fights. NeoForge 1.21.1 only |
| Mod Menu | A button for the settings (Fabric) |
| LuckPerms and others | [Permissions](#permissions) for every command |

Content that uses a missing integration still loads; its conditions are false and its actions do nothing.

## Configuration

| File | Contents | Ship it in a modpack? |
| --- | --- | --- |
| `config/talkbox/talkbox.json` | Pack and server settings. Created on first launch and never written to afterwards. | Yes |
| `talkbox/client.json` (in the game directory) | Each player's own settings | No |

On a server, the server's file counts. A setting that is wrong logs a warning and uses its default.

```json
{
  "configVersion": 1,
  "wandPermissionLevel": 2,
  "devMode": false,
  "defaultTheme": "talkbox:default",
  "limits": {
    "maxNodesPerDialogue": 512,
    "maxChoices": 9,
    "maxStepsPerTick": 256,
    "maxSeenRefs": 4096,
    "maxTakenChoices": 65536,
    "maxNodeVisits": 65536
  },
  "features": {
    "quests": true,
    "trades": true,
    "journal": true,
    "questMarkers": true,
    "cutscenes": true,
    "voiceBlips": true,
    "globalPacks": true,
    "npcBehaviors": true,
    "triggers": true,
    "relationships": true,
    "questWaypoints": true,
    "devFileWatcher": true,
    "itemToasts": true,
    "airshipLiftOff": true,
    "teamRelationships": false
  },
  "server": {
    "allowSkipCutscenes": true,
    "pauseSingleplayer": true,
    "allowInstantText": true,
    "endOnDamage": false
  },
  "editor": {
    "enabled": "auto",
    "maxFileBytes": 524288,
    "allowPowerful": true,
    "historyPerFile": 50
  }
}
```

Each `features` key turns its system off when `false`. Saved progress is kept, disabled cutscenes still run their actions, and `globalPacks: false` stops loading `talkbox/packs`.

| Key | Effect |
| --- | --- |
| `devMode` | [Reload on save](#reload-on-save) and the dev folder. Leave it `false` in a pack you publish. |
| `limits.maxStepsPerTick` | Nodes a conversation may run through in one tick before it is stopped as a loop. |
| `limits.maxSeenRefs`, `maxTakenChoices`, `maxNodeVisits` | How much is remembered per player. The oldest is forgotten first. |
| `server.endOnDamage` | A conversation ends when its player loses health. A dialogue's `end_on_damage` wins over it. |
| `editor.enabled` | `"auto"`: the owner of a single-player or LAN world. `true`: also players with `talkbox.editor`, on servers too (quick-fix panel only). `false`: nobody. |
| `editor.allowPowerful` | `false`: only the owner of a single-player world may change actions and commands in the quick-fix panel. |

All settings: [Settings](docs/format/settings.md).

## Quick start

You need cheats on, or operator level 2. This makes Mira, a baker who greets you differently the second time, asks for wheat and pays with bread, once.

Talkbox loads packs from `<game folder>/talkbox/packs/`, in every world. `mypack` is your namespace: use your own, in lowercase letters, digits and `_`.

**1. The dialogue.** `entries` pick the node a conversation starts with. In `talkbox/packs/mypack/`:

`data/mypack/talkbox/dialogue/mira/main.json`

```json
{
  "format": 1,
  "speaker": "mypack:mira",
  "entries": [
    { "when": "talkbox:first_meeting", "priority": 10, "goto": "hello" },
    { "goto": "greeting" }
  ],
  "nodes": {
    "hello": { "lines": ["Oh! A new face.", "Welcome to the bakery."], "then": "menu" },
    "greeting": { "mode": "cycle", "lines": ["Back again?", "Smells good, doesn't it?"], "then": "menu" },
    "menu": {
      "type": "choice",
      "choices": [
        { "id": "help", "text": "Need any help?", "if": "!flag('player.mira_helped')", "goto": "ask" },
        { "id": "business", "text": "How is business?", "if": "flag('player.mira_helped')", "goto": "thanks" },
        { "id": "bye", "text": "Bye.", "goto": "@end" }
      ]
    },
    "ask": { "lines": ["I'm out of wheat. Could you bring me three?"], "then": "wheat" },
    "wheat": {
      "type": "hand_in",
      "prompt": "Three wheat, please.",
      "item": "minecraft:wheat",
      "count": 3,
      "on_success": "reward",
      "on_cancel": "menu"
    },
    "reward": {
      "lines": ["Wonderful![pause=short/] Here, [wave]fresh[/wave] from the [color=gold]oven[/color], [player/]."],
      "actions": [
        { "type": "talkbox:give_item", "item": "minecraft:bread", "count": 2 },
        { "type": "talkbox:set_flag", "flag": "player.mira_helped" }
      ],
      "then": "menu"
    },
    "thanks": { "lines": ["Busy, thanks to you."], "then": "menu" }
  }
}
```

**2. The NPC.**

`data/mypack/talkbox/npc/mira.json`

```json
{
  "format": 1,
  "name": "Mira",
  "title": "Baker",
  "speaker": "mypack:mira",
  "dialogue": "mypack:mira/main"
}
```

**3. Try it.** Run these, then right-click her:

```
/talkbox reload
/talkbox lint
/talkbox summon mypack:mira
```

To see the first meeting again, run `/talkbox memory <your name> reset`.

**4. The speaker.** How a character looks and sounds in the box is a speaker. It goes in a resource pack, in `resourcepacks/mypack/`:

`pack.mcmeta`

```json
{
  "pack": {
    "description": "My Talkbox speakers",
    "pack_format": 15,
    "supported_formats": [15, 999],
    "min_format": 15,
    "max_format": 999
  }
}
```

`assets/mypack/talkbox/speakers/mira.json`

```json
{
  "format": 1,
  "display_name": "Mira",
  "name_color": "#ffb0c0",
  "voice": { "sound": "minecraft:block.note_block.harp", "pitch": 1.2, "variance": 0.1 }
}
```

If Minecraft says the pack was made for another version, use it anyway.

**5. Use a villager.** Run `/talkbox wand`, right-click a villager with it and pick Mira.

To ship it, put `talkbox/packs/mypack` and the resource pack in the modpack. As a data pack, add a `pack.mcmeta` next to `data` and put the folder in `<world>/datapacks/`. On a server, the data goes on the server and the resource pack to the players.

## Making content in the game

### Editor page

`/talkbox editor` opens a page in your browser for the world you are playing. It shows each dialogue as a graph or a script, has forms for conditions, actions and NPCs, marks mistakes before you save, and plays a node in the game. It runs locally and works offline.

Only the owner of a single-player world can open it (also while open to LAN); dedicated servers never have it. Without the game, `.\gradlew.bat talkboxTool --args="edit <folder>"` opens a pack folder. Saving keeps the file's spacing and order. See [Editor page](docs/format/web-editor.md).

### Using the editor for more than dialogues

Open `/talkbox editor`, choose a pack and use **New file of another kind** to create a battle, cutscene, faction, relationship, translation, theme, gesture, emote or other supported file. Open a dialogue and switch between graph and script views; use the forms to edit conditions, actions and NPC fields. **Check** reports problems before saving. **Used by** shows incoming references, **Stats** locates flags and variables, and **?** opens the relevant format guide inside the editor.

For a cutscene, open its sequence file, edit the tracks and steps in the timeline, then use **Play in game** to run it or select a step and choose **Play from here**. For pictures and sounds, open **Pictures and sounds** to upload PNG or Ogg files into a resource pack; use **Choose** beside supported fields to assign them. Save an asset into an enabled folder under `resourcepacks/`, then the game reloads resources. In offline folder mode, save the files and press F3+T in game.

To make an NPC fight, add a `combat` block to its NPC file with a `role` such as `melee`, `ranged`, `caster`, `guard` or `support`. Set `side` to `player` for allies or `hostile` for named enemies. Use the `talkbox:ally` action to have an NPC follow and defend the player, or create a battle file with `allies`, `enemies`, a `boss` and an `end_when` rule. See [Allies and battles](docs/format/battles.md) for complete examples and limits.

For Create Aeronautics (Sable) on NeoForge 1.21.1, use `npc_board` to seat an NPC on a ship and `npc_pilot` or `talkbox:pilot_to` to fly it to a destination. Ships recorded in the same fleet follow the piloted ship in formation; Talkbox also supports mooring, assembling ships and Integrated Villages airship lift-off. See [Ships](docs/format/abilities.md#ships).

### Quick-fix panel

Edits the line, choice or prompt on screen while you talk to an NPC, with a live preview. Open it with the pencil in the corner of the box, the **Edit This Line** key (unbound) or `/talkbox edit [<dialogue> <node>]`. On servers it needs `editor.enabled: true` and `talkbox.editor`. See [Quick-fix panel](docs/format/editor.md).

Both editors save to the same places:

| The file is in | Saving |
| --- | --- |
| `talkbox/packs/<pack>/` or `talkbox/dev/<pack>/` | writes there |
| a folder in `<world>/datapacks/` | writes there and applies it without `/reload` |
| a zipped data pack or a mod | makes a copy in `talkbox/packs/editor/`, which wins from then on |

Old versions are kept in `talkbox/editor/history/`, and every change is logged in `talkbox/editor/audit.log`.

### Wand

`/talkbox wand [<npc>]` gives a wand, optionally with that NPC as its preset. Right-click an entity or block to bind or unbind it, the air to pick the preset, and sneak-right-click to see what is bound. Things bound to an NPC whose file is gone show **Missing NPC** to operators.

### Reload on save

With `"devMode": true`, Talkbox reloads when you save a file in `talkbox/packs`, `talkbox/dev` or `<world>/datapacks`, and operators get the mistakes in chat. A conversation whose file changed goes on in the new version if its node still exists.

`/talkbox test <npc> [<node>]` plays an NPC's dialogue without the NPC. It is a real conversation: actions run and it counts for memory and quests. `/talkbox debug on` shows which entry, lines and conditions were used.

## Shared concepts

### File locations

A file's ID is `<namespace>:<path>`, the path under the folder below without `.json`.

| Content | Path |
| --- | --- |
| [NPC](#npcs) | `data/<ns>/talkbox/npc/<path>.json` |
| [Dialogue](#dialogues) | `data/<ns>/talkbox/dialogue/<path>.json` |
| [Dialogue template](#templates) | `data/<ns>/talkbox/template/<path>.json` |
| [Quest](#quests) | `data/<ns>/talkbox/quest/<path>.json` |
| [Trade](#trades) | `data/<ns>/talkbox/trade/<path>.json` |
| [Bark set](#barks) | `data/<ns>/talkbox/bark/<path>.json` |
| [Trigger set](#triggers) | `data/<ns>/talkbox/trigger/<path>.json` |
| [Relationship profile](#relationships) | `data/<ns>/talkbox/relationship/<path>.json` |
| [Faction](#factions) | `data/<ns>/talkbox/faction/<path>.json` |
| [Cutscene](#cutscenes) | `data/<ns>/talkbox/sequence/<path>.json` |
| [Speaker](#speakers-and-voices) | `assets/<ns>/talkbox/speakers/<path>.json` |
| [Theme](#themes) | `assets/<ns>/talkbox/themes/<path>.json` |
| [Camera preset](#camera) | `assets/<ns>/talkbox/cameras/<path>.json` |
| [Gesture](#gestures) | `assets/<ns>/talkbox/gestures/<path>.json` |
| [Emote](#emotes) | `assets/<ns>/talkbox/emotes/<path>.json` |
| [NPC model](#npc-models) | `assets/<ns>/talkbox/models/<path>.json` |
| [Translations](#translations) | `assets/<ns>/lang/<language>.json` |
| [Voice clips](#speakers-and-voices) | `assets/<ns>/sounds/talkbox/voices/*.ogg` |

`data` files are read from data packs, then `talkbox/packs/<pack>/`, then (in dev mode) `talkbox/dev/<pack>/`. The later one wins on the same ID.

- Every file starts with `"format": 1`.
- Inside a file you may leave out your own namespace: `"speaker": "mira"` in a `mypack` file means `mypack:mira`. Minecraft IDs default to `minecraft`.
- The [`schema`](schema) folder has JSON schemas for editor completion; point `"$schema"` at the right one.
- A file with an error is skipped and reported with its place, such as `nodes.menu.choices[2].goto`.
- What players did is saved under `<world>/talkbox/`. Removing a file from the pack does not delete what was saved for it.

### Text

Any text is a string or `{"translate": key, "fallback": text}`. [Markup](#text-markup) works in lines, prompts, choices, barks, cutscenes and trades. Names, titles, quest texts and toasts are plain.

### Variables and flags

A variable's name starts with where it is kept: `player.`, `npc.` (this player and this NPC), `global.` or `session.` (until the conversation ends). Conditions, actions and `[var=…/]` default to `player.`; expressions need it written. A flag is a variable that is true. A variable that was never set counts as 0, empty and false.

### Conditions

`when`, `if`, `visible_to` and the like take a type with fields (`{ "type": "talkbox:has_item", "item": "wheat", "count": 3 }`), a type name (`"talkbox:first_meeting"`), an [expression](#expressions), a list (all must pass), `{ "all" }`, `{ "any" }`, `{ "not" }`, or `true`/`false`. Numbers are compared with `equals`, `not_equals`, `min`, `max`, `greater_than` and `less_than`. `npc` defaults to the NPC of the conversation.

| About | Types (all `talkbox:`) |
| --- | --- |
| memory | `first_meeting`, `has_met`, `times_talked`, `seen_node`, `node_visits`, `choice_taken` (`dialogue#node:id`), `has_resume_point` |
| variables | `flag`, `variable`, `counter`, `expression` |
| the player | `has_item`, `advancement`, `killed`, `statistic`, `scoreboard`, `xp_level`, `distance` |
| the world | `time`, `day`, `weather`, `dimension`, `biome`, `random`, `predicate`, `mod_loaded` |
| NPCs | `npc_activity`, `schedule`, `npc_alive` |
| relationships | `affinity`, `affinity_tier`, `reputation`, `reputation_tier`, `gifted_today` |
| quests | `quest`, `quest_available` |

### Actions

`actions` takes one action or a list, each an ID (`"talkbox:end"`) or an object with `type`.

| About | Types (all `talkbox:`) |
| --- | --- |
| variables | `set_flag`, `set_variable`, `add`, `add_counter`, `remove_variable` |
| the player | `give_item`, `take_item`, `give_loot`, `give_xp`, `grant_advancement`, `play_sound`, `toast` |
| commands | `run_command` (`{player}`, `{uuid}`, `{npc}`, `{dialogue}` are filled in), `run_function` |
| the conversation | `wait`, `end`, `clear_resume`, `sequence` (a list as one action) |
| the NPC | `gesture`, `emote`, and the [movement actions](#moving-npcs-from-dialogue) |
| relationships | `add_affinity`, `set_affinity`, `reset_affinity`, `add_reputation`, `set_reputation` |
| quests | see [Quests](#quests) |

Fields of every condition and action: [Conditions and actions](docs/format/logic.md). Types from other mods are under [Integrations](#integrations).

### Expressions

```text
player.coins >= 5 && !flag('global.bridge_repaired')
times_talked() % 3 == 0 || affinity() > 50
quest('mypack:flour') == 'active'
```

The usual operators and parentheses work. Functions: `flag`, `var`, `items`, `has_item`, `met`, `times_talked`, `distance`, `npc_activity`, `schedule_block`, `seen`, `visits`, `chose`, `advancement`, `kills`, `score`, `xp_level`, `day`, `time`, `dimension`, `biome`, `raining`, `thundering`, `affinity`, `affinity_tier`, `gifted_today`, `reputation`, `reputation_tier`, `quest`, `stage`, `quest_completions`, `quest_time_left`, `mod`, `random`, `min`, `max`, `abs` and `floor`.

## NPCs

An NPC file says who a character is. In the world it is a Talkbox NPC (`/talkbox summon`), or any mob or block bound with the [wand](#wand), `/talkbox bind` or `auto_bind`.

`data/mypack/talkbox/npc/tobin.json`

```json
{
  "format": 1,
  "name": "Tobin",
  "title": "Miller",
  "unknown_name": "Dusty Man",
  "name_known": { "type": "talkbox:has_met" },
  "speaker": "mypack:tobin",
  "dialogue": "mypack:tobin/main",
  "barks": "mypack:tobin",
  "behavior": {
    "idle": "wander",
    "wander_radius": 5,
    "places": { "bed": { "relative_to": "home", "offset": [4, 0, 2] }, "mill": { "relative_to": "home", "offset": [0, 0, 8] } },
    "sleep_at_night": { "at": "bed" },
    "schedule": [{ "id": "work", "from": "08:00", "to": "12:00", "at": "mill", "idle": "stand", "pose": "lean" }]
  },
  "appearance": { "skin": "mypack:textures/entity/tobin.png", "pose": "arms_crossed", "equipment": { "mainhand": "minecraft:wheat" } },
  "variants": [{ "id": "festival", "when": { "type": "talkbox:flag", "flag": "global.festival" }, "title": "Master of the Feast" }],
  "relationship": { "factions": ["mypack:village"], "gifts": { "loved": ["minecraft:cake"], "hated": ["minecraft:rotten_flesh"] } }
}
```

| Field | Meaning |
| --- | --- |
| `unknown_name`, `name_known` | The name shown until the condition passes. |
| `dialogue` | Dialogue ID, or `{"template": …, "params": {…}}` for a [template](#templates). |
| `variants` | The passing one with the highest `priority` can replace `name`, `title`, `dialogue` and parts of `appearance`. |
| `visible_to` | Players who fail this condition do not get the NPC at all. A bound block cannot be hidden, only its markers and dialogue. |
| `auto_bind` | Turns matching entities into this NPC: `entity_type` (required), `tag`, `name`. |

Name, title, skin, pose and equipment are worked out per player, so a `player.` flag can change how one player sees a Talkbox NPC. On a bound mob only the name and nameplate are.

### NPC behavior

`behavior` also takes `invulnerable` (`true`), `respawn`, `interaction_range` (`4.0`), `proximity_dialogue`, `home` and `patrol`. `idle` is `stand`, `wander`, `patrol`, `sit`, `sleep` or `vanilla`. A place is a name from `places`, `"home"`, `[x, y, z]`, `{ "pos", "dimension" }` or `{ "relative_to": "home", "offset" }`.

Schedule blocks take `from` and `to` as ticks or `"HH:MM"` (`06:00` is tick 0), or a `period`. Their `if` is checked without a player, so only `global.` variables and world state work there.

Behaviors run within about 48 blocks of a player. On bound mobs, `sit` and `sleep` only mean "stay there", and villagers follow their own schedule now and then. With `invulnerable: false`, `"respawn": { "delay": "5m", "at": "home" }` brings the NPC back as the same entity; `/kill` removes it for good. See [Behaviors](docs/format/behaviors.md) and [Respawning](docs/format/respawning.md).

`appearance` takes `skin` (a texture or a player name), `slim_arms`, `entity_type` (a disguise), `model`, `pose` (`stand`, `sit`, `lean`, `arms_crossed`, `kneel`), `equipment`, `show_armor`, `scale`, `nameplate_visible` and `show_marker`.

### Moving NPCs from dialogue

```json
{ "type": "talkbox:walk_to", "to": "mill", "wait": true, "timeout": 30, "then": "stay" }
{ "type": "talkbox:follow", "distance": 3, "teleport_distance": 24, "duration": 0 }
{ "type": "talkbox:lead", "to": "mill", "via": ["bridge"], "wait_distance": 8, "give_up": 300,
  "on_arrive": { "start": "@dialogue:mypack:tobin/mill", "actions": [] }, "then": "stay" }
```

Also `talkbox:stop_moving`, `go_home`, `set_home` (saved) and `set_idle`. All take `npc`. `then` is `stay`, `resume` (its schedule) or `home`. The events `talkbox:lead_waiting`, `lead_arrived`, `npc_arrived` and `follow_lost` reach its [barks](#barks) as `custom` triggers.

## Dialogues

`data/mypack/talkbox/dialogue/tobin/main.json`

```json
{
  "format": 1,
  "speaker": "mypack:tobin",
  "entries": [
    { "when": "talkbox:first_meeting", "priority": 10, "goto": "intro" },
    { "when": { "type": "talkbox:quest", "quest": "mypack:flour", "state": "completed" }, "priority": 5, "goto": "delivered" },
    { "goto": "menu" }
  ],
  "nodes": {
    "intro": { "lines": ["Mind the [shake]millstone[/shake].", { "id": "name", "text": "Name's Tobin.[pause=0.4/][gesture=wave/] I grind the flour.", "mood": "happy" }], "then": "menu" },
    "menu": {
      "type": "choice",
      "prompt": "What do you need?",
      "choices": [
        { "id": "work", "text": "Any work?", "if": { "type": "talkbox:quest_available", "quest": "mypack:flour" }, "goto": "work" },
        { "id": "wares", "text": "Show me your wares.", "goto": "@trade:mypack:mill" },
        { "id": "gift", "text": "I brought you something.", "if": { "not": "talkbox:gifted_today" }, "goto": "gift" },
        { "id": "view", "text": "How far can you see from here?", "goto": "@sequence:mypack:mill_view" },
        { "id": "bye", "text": "Bye.", "goto": "@end" }
      ]
    },
    "work": { "lines": ["Take this flour to Mira."], "actions": { "type": "talkbox:start_quest", "quest": "mypack:flour" }, "then": "@end" },
    "delivered": { "lines": ["She got it? Good."], "actions": { "type": "talkbox:turn_in_quest", "quest": "mypack:flour" }, "then": "menu" },
    "gift": { "type": "gift", "on_loved": "loved", "then": "polite" },
    "loved": { "lines": ["For me?[emote=heart/] You shouldn't have."], "then": "menu" },
    "polite": { "lines": ["Hm. Thank you."], "then": "menu" }
  }
}
```

Other top-level fields: `cast` ([scenes](#scenes-and-resuming)), `theme`, `camera`, `end_on_damage`, `resumable` and `resume`, `actions` (named actions for `[action=name/]`), and `extends` with `params` for [templates](#templates). For `camera` and `end_on_damage`, only the dialogue the conversation starts with counts. A dialogue without entries is a library that others enter at a node.

**Entries.** The entries whose `when` passes are compared by `priority`, then by how many conditions they have, then the one seen longest ago, then by `weight` at random. One entry without `when` must be there as the fallback.

**Targets.** `goto`, `then`, `else` and the `on_…` fields take a node name, `@end`, `@return` (back to the calling dialogue), `@dialogue:mypack:shop` or `@dialogue:mypack:shop#open`, `@trade:mypack:mill` or `@sequence:mypack:mill_view`. A node without an exit ends the conversation, or returns when it was called.

### Node types

| Type | Fields (bold: required) |
| --- | --- |
| `lines` (the default) | **`lines`**, `speaker`, `mode`, `actions` (run after the lines), `then` |
| `choice` | **`choices`**, `prompt`, `speaker`, `timeout` with `on_timeout`, `actions` |
| `branch` | **`branches`**: a list of `{ "if", "goto" }`, the first that passes wins; `else` |
| `action` | **`actions`**, `then` |
| `call` | **`dialogue`** (or `dialogue#node`), `node`, `then`. Plays another dialogue and comes back. |
| `hand_in` | **`item`** (ID, `#tag` or `{ "item" or "tag", "components" }`), `count`, `consume`, `prompt`, **`on_success`**, `on_cancel` |
| `input` | **`variable`**, `prompt`, `max_length`, `validate`, `then`, `on_invalid`. The player types text. |
| `gift` | `on_loved`, `on_liked`, `on_neutral`, `on_disliked`, `on_hated`, `on_refused`, `on_empty`, `on_limit`, `then`. Takes the item in the main hand. |
| `jump`, `end` | **`goto`** for jump |

`mode` of a lines node: `all` plays every line. `cycle`, `shuffle` and `random` play one per visit. `once` plays one per visit and then keeps the last.

Choices take `text` or `translate`, `goto`, `if`, `show_locked` with `locked_hint`, `actions`, `once`, `dim_when_taken` and `id`. Lines take `text` or `translate`, `id`, `speaker` (`talkbox:player` is the player), `if`, `weight`, `actions`, `mood` and `voice`.

**Stable IDs.** What a player has seen and picked is remembered as `dialogue#node:id`. Without an `id`, Talkbox makes one from the text, so rewording a line makes it new. Give lines an `id` when a dialogue is translated or voiced, and choices when a condition names them.

### Scenes and resuming

`"cast": ["mypack:mira"]` brings up to 8 other NPCs into a conversation: the nearest visible one within 48 blocks. A line belongs to a cast NPC when its `speaker` is that NPC's speaker. See [Scenes](docs/format/scenes.md).

```json
"resumable": true,
"resume": { "from": "line", "mode": "offer", "expires": "3d", "bridge": { "id": "bridge", "text": "Where was I?" } }
```

This makes a conversation go on where it was interrupted. See [Resuming](docs/format/resume.md).

### Templates

A template is a dialogue with holes. Write `{param.name}` in any string value.

`data/mypack/talkbox/template/shopkeeper.json`

```json
{
  "format": 1,
  "params": { "shop": "id", "welcome": "text" },
  "entries": [{ "goto": "welcome" }],
  "nodes": {
    "welcome": { "lines": [{ "id": "welcome", "text": "{param.welcome}" }], "then": "menu" },
    "menu": {
      "type": "choice",
      "choices": [
        { "id": "wares", "text": "Show me your wares.", "goto": "@trade:{param.shop}" },
        { "id": "bye", "text": "Bye.", "goto": "@end" }
      ]
    }
  }
}
```

`data/mypack/talkbox/npc/anna.json`

```json
{
  "format": 1,
  "name": "Anna",
  "speaker": "talkbox:voice_bright",
  "dialogue": { "template": "mypack:shopkeeper", "params": { "shop": "mypack:mill", "welcome": "A new face! [wave]Welcome[/wave]." } }
}
```

A dialogue file can also use one with `"extends"` and `"params"`; its own `nodes` replace the template's. Each use becomes a dialogue of its own (`mypack:anna/shopkeeper`) with its own memory. See [Templates](docs/format/templates.md).

## Text markup

Range tags wrap text: `[b]bold[/b]`. Point tags end with a slash: `[pause=short/]`. `[/]` closes everything open. For a bracket in the text write `\[`, which is `\\[` in JSON.

| Markup | Effect |
| --- | --- |
| `[b]text[/b]`, `[i]text[/i]`, `[u]text[/u]`, `[s]text[/s]` | bold, italic, underlined, struck through |
| `[color=#ff8800]text[/color]` | `#rgb`, `#rrggbb`, `#aarrggbb`, a Minecraft color, or a `palette` name (built-in themes have `accent`, `muted`, `danger`, `success`, `warning`) |
| `[gradient=#ff0000,gold,#0000ff]text[/gradient]` | colors from letter to letter |
| `[small]text[/small]`, `[big]text[/big]` | size |
| `[font=mypack:runes]text[/font]` | another [font](#fonts) |
| `[shake]text[/shake]`, `[wave a=3 s=2]text[/wave]` | `a` is how far, `s` how fast |
| `[rainbow]text[/rainbow]`, `[rainbow=2]text[/rainbow]` | running colors |
| `[item=minecraft:diamond/]` | an item's icon |
| `[pause=0.6/]` | also `short`, `medium` and `long`. `[pause=1 fixed=true/]` ignores the player's text speed |
| `[speed=0.5]text[/speed]` | typing speed; 0 is at once |
| `[noskip]text[/noskip]` | cannot be skipped |
| `[player/]`, `[npc/]` | names |
| `[var=player.coins default=none/]` | a variable |
| `[affinity/]`, `[affinity_tier/]`, `[affinity=mypack:mira/]` | affinity with this or another NPC |
| `[reputation=mypack:village/]`, `[reputation_tier=mypack:village/]` | standing with a faction |
| `[mood=angry/]` | portrait and voice mood from here on; as a range only the voice |
| `[voice=talkbox:voice_deep]text[/voice]` | another voice |
| `[sound=minecraft:block.anvil.land volume=0.5 pitch=1.5/]` | a sound |
| `[music=minecraft:music.creative fade=2/]` | music; `[music=none/]` stops it |
| `[camera=two_shot/]` | moves the [camera](#camera) |
| `[gesture=wave duration=4/]`, `[emote=heart duration=2/]` | a [gesture](#gestures) or [emote](#emotes) |
| `[action=talkbox:give_xp amount=5/]` | runs an action when the text gets here |
| `[action=reward/]` | runs one of the dialogue's named `actions` |

Typing works in lines, prompts and barks. Sound, mood and camera work in lines and prompts. Gestures, emotes and actions work in lines only; each runs once, and actions the player skipped past still run. See [Markup](docs/format/markup.md).

## Gestures

Short NPC animations, in a line (`[gesture=wave/]`), as an action or in a cutscene. Built in: `wave`, `nod`, `shake_head`, `point`, `shrug`, `bow`, `clap`, `cheer`, `salute`, `think`, `facepalm`, `beckon`, `laugh`, `sigh`, `startled`, `offer`, `shake_fist`, `cry`, `cross_arms`. A disguise or bound mob swings an arm instead, and an NPC with a [model](#npc-models) plays its own animation of that name.

This is `[gesture=mypack:jig/]`:

`assets/mypack/talkbox/gestures/jig.json`

```json
{
  "format": 1,
  "duration": 2.4,
  "keyframes": {
    "right_arm": { "0": [0, 0, 0], "0.5": [-70, -35, 20], "1.6": { "value": [-70, -35, 30], "ease": "smooth" }, "2.2": [0, 0, 0] },
    "twist": { "0": 0, "0.5": 18, "2.2": 0 },
    "left_arm": [0, 0, -8]
  }
}
```

Parts are `head`, `body`, the arms and legs (`[pitch, yaw, roll]` in degrees), `bend`, `twist`, `lean`, `shoulder_lift`, and `_move` versions for offsets in pixels. `"animation": "dances#animation.npc.jig"` uses a Blockbench animation from `assets/mypack/talkbox/animations/dances.animation.json` instead. See [Gestures](docs/format/gestures.md).

## Emotes

Icon bubbles over an NPC's head: `exclaim`, `question`, `shock`, `interrobang`, `thinking`, `happy`, `sad`, `angry`, `heart`, `music`, `sweat`, `sleep`, `idea`, `star`. Any other text of up to 3 characters is shown as it is.

This is `[emote=mypack:gift/]`:

`assets/mypack/talkbox/emotes/gift.json`

```json
{ "format": 1, "texture": "mypack:textures/emote/gift.png", "size": [16, 16], "frames": 4, "frame_time": 0.15, "sound": "minecraft:entity.item.pickup" }
```

`glyph` with `color` shows text instead of a texture. Built-in pictures are at `assets/talkbox/textures/emote/<name>.png`.

## Camera

`"camera"` on a dialogue, `[camera=face/]` in a line, or a `shot` in a [cutscene](#cutscenes). Presets are `default`, `face`, `extreme_close`, `player_face`, `over_shoulder`, `reverse`, `two_shot`, `wide`, `low_angle`, `high_angle` and `none`. Tag options are `side`, `zoom`, `distance`, `height`, `roll`, `duration` (0 is a cut) and `ease`, as in `[camera=low_angle side=left roll=8 distance=1.5/]`. A blocked shot uses its other side, or the default view.

This is `[camera=mypack:tense/]`:

`assets/mypack/talkbox/cameras/tense.json`

```json
{ "format": 1, "position": { "from": "npc", "offset": [1.5, 0.6, -2] }, "look_at": "npc", "roll": 5 }
```

`from` is `npc`, `player` or `middle`, and `offset` is `[right, up, forward]`. A preset can also start from another with `base`. See [Camera](docs/format/camera.md).

## Quests

`data/mypack/talkbox/quest/flour.json`

```json
{
  "format": 1,
  "title": "Flour for Mira",
  "giver": "mypack:tobin",
  "time_limit": "10m",
  "repeatable": "daily",
  "on_fail": { "type": "talkbox:add_affinity", "npc": "mypack:tobin", "amount": -5 },
  "stages": [{
    "key": "deliver",
    "journal": "Take the flour to the bakery.",
    "objectives": [
      { "key": "mira", "type": "talk_to", "npc": "mypack:mira", "waypoint": "mypack:mira" },
      { "key": "poppies", "type": "collect", "item": "poppy", "count": 3, "optional": true }
    ]
  }],
  "rewards": { "type": "talkbox:give_item", "item": "minecraft:bread", "count": 4 }
}
```

| Field | Meaning |
| --- | --- |
| `giver`, `turn_in` | NPCs with the `!` and `?` marker. `turn_in` defaults to the giver. |
| `requires`, `prerequisites` | Quests that must be turned in; a condition to start. |
| `rewards`, `choose_one` | Actions at the turn-in; reward groups the player picks from. |
| `repeatable` | `true`, `"daily"`, `"weekly"`, a cooldown such as `"12h"`, or `{ "cooldown", "clock": "real", "reset_hour", "limit" }`. |
| `time_limit` | `"10m"`, ticks, or `{ "duration": "1h30m", "clock": "real" }`. The game clock stops while paused. |
| `fail_if`, `on_fail`, `retry` | Condition that fails it, its actions, and whether it can be started again. |

Stages take `key`, `journal`, `objectives`, `order` (`any_order`, `sequential`), `groups` ("any N of these"), `next`, `final`, `on_complete`, `on_fail`, `fail_if` and `time_limit`.

Objective types are `collect`, `hand_in`, `kill`, `talk_to`, `reach_node`, `visit`, `advancement`, `craft`, `interact_block`, `condition` and `custom` (posted by `/talkbox event`). All take `key`, `count`, `label`, `optional`, `bonus`, `group` and `waypoint`.

States are `not_started`, `active`, `completed` (ready to turn in), `turned_in` and `failed`. Actions are `talkbox:start_quest`, `advance_quest`, `set_quest_stage`, `quest_progress`, `complete_quest`, `turn_in_quest`, `choose_quest_reward`, `fail_quest`, `abandon_quest` and `reset_quest`, all with `quest`. See [Quests](docs/format/quests.md).

## Trades

Opened with `@trade:mypack:mill`. The dialogue goes on when the player closes it.

`data/mypack/talkbox/trade/mill.json`

```json
{
  "format": 1,
  "title": "Tobin's Mill",
  "affinity_prices": { "friend": 0.9, "hostile": 1.5 },
  "offers": [
    { "key": "bread", "costs": [{ "item": "minecraft:emerald", "count": 2 }], "results": ["minecraft:bread"], "stock": 8, "restock": "daily",
      "price_modifiers": [{ "if": { "type": "talkbox:flag", "flag": "player.mira_helped" }, "add": -1 }] },
    { "key": "sell_wheat", "kind": "sell", "costs": [{ "item": "minecraft:wheat", "count": 16 }], "results": ["minecraft:emerald"] }
  ]
}
```

`key` is required; stock is saved under it. `costs` are 1 to 3 of an item ID, `#tag`, `{ "item" or "tag", "count", "components" }`, `{ "currency", "amount" }` or `{ "antcoins": 250 }`. An offer gives `results` or runs `actions` for each unit bought. `stock` can be `{ "limit", "scope": "global" }`. At least 1 is always paid. See [Trades](docs/format/trades.md).

## Barks

Short lines over an NPC's head. An NPC names its set in `barks`.

`data/mypack/talkbox/bark/tobin.json`

```json
{
  "format": 1,
  "speaker": "mypack:tobin",
  "global_cooldown": 6,
  "barks": [
    { "id": "greet", "trigger": { "type": "proximity", "radius": 6 }, "cooldown": 120, "lines": ["Back again, [player/]?", "[i]Achoo![/i] Flour."] },
    { "id": "ouch", "trigger": "hit", "interrupt": true, "style": "shout", "lines": [{ "id": "hey", "text": "[shake]Hey![/shake]", "mood": "angry" }] }
  ]
}
```

Triggers are `proximity`, `idle`, `hit`, `item`, `time`, `weather`, `quest`, `dialogue_end` and `custom`. A bark also takes `if`, `priority`, `weight`, `once`, `max_per_day`, `audience` (`"nearby"` shows it to everyone near), `duration`, `actions` and `style` (`instant`, `shout`, `whisper`, `no_voice`). An NPC does not bark at a player it is talking to. See [Barks](docs/format/barks.md).

## Triggers

Triggers start a dialogue, a cutscene or actions when something happens in the world.

`data/mypack/talkbox/trigger/village.json`

```json
{
  "format": 1,
  "triggers": [
    { "id": "mill_enter", "once": true, "start": "@sequence:mypack:mill_view",
      "event": { "type": "region", "on": "enter", "dimension": "minecraft:overworld", "box": { "from": [100, 60, -40], "to": [120, 80, -20] } } },
    { "id": "undead", "cooldown": 60, "event": { "type": "kill", "entity": "#minecraft:undead" },
      "actions": { "type": "talkbox:add", "variable": "player.undead_kills" } }
  ]
}
```

| Field | Meaning |
| --- | --- |
| `id` | Always give one; limits are saved under it. |
| `once`, `cooldown`, `max_per_day`, `scope` | Limits; `scope: "world"` shares them between all players. |
| `npc`, `require_npc`, `speaker` | Who speaks: the nearest visible NPC, or a voice without one. |
| `busy` | When the player is already talking: `queue` (default), `skip` or `interrupt` (needs a higher `priority`). |

Events are `region`, `item_use`, `first_join`, `join`, `respawn`, `advancement`, `quest`, `death`, `dimension_change`, `sleep`, `kill`, `flag`, `affinity_tier`, `npc_died`, `npc_respawned` and `custom` (posted by `/talkbox event <player> <id>`). A `region` can also sit inside one room of a generated structure: give it a `structure`, a jigsaw `piece` template and a `box` in the piece's own axes. See [Triggers](docs/format/triggers.md).

Any item with a `talkbox` compound in its custom data starts something when used, without a trigger file. Keys: `dialogue`, `node`, `sequence`, `speaker`, `npc`, `consume`.

```
/give @p paper[custom_data={talkbox:{dialogue:"mypack:letters/note"}}]
```

On 1.20.1: `/give @p paper{talkbox:{dialogue:"mypack:letters/note"}}`.

## Relationships

Every NPC has an affinity with every player, from -100 to 100, in tiers: `hostile`, `unfriendly` (from -40), `stranger` (-10), `acquaintance` (10), `friend` (30), `close_friend` (60) and `confidant` (90). A profile changes the range, tiers and gift rules. NPCs use `talkbox:default` unless their `relationship` names another `profile`.

`data/mypack/talkbox/relationship/villager.json`

```json
{
  "format": 1,
  "min": -100,
  "max": 100,
  "tiers": [{ "id": "wary", "name": "Wary", "from": -100 }, { "id": "neighbor", "name": "Neighbor", "from": 0 }, { "id": "friend", "name": "Friend", "from": 40 }],
  "gifts": { "per_day": 1, "values": { "loved": 8, "liked": 4, "neutral": 1, "disliked": -4, "hated": -8 } },
  "notify": "tier"
}
```

Gifts are given with a `gift` [node](#node-types), which sets `session.gift_item`, `session.gift_category` and `session.gift_amount`.

### Factions

`data/mypack/talkbox/faction/village.json`

```json
{ "format": 1, "name": "The Village", "description": "Everyone by the river.", "spill": 0.25 }
```

Changing an NPC's affinity by `d` adds `d × spill × weight` to each of its factions. `relations` (`{ "mypack:bandits": -0.5 }`) passes a change on to other factions, one step. See [Relationships](docs/format/relationships.md).

## Cutscenes

A cutscene (a sequence) has tracks of timed steps that run side by side. Play it with `@sequence:mypack:mill_view`, from a trigger, or with `/talkbox sequence <player> <id>`.

`data/mypack/talkbox/sequence/mill_view.json`

```json
{
  "format": 1,
  "hide_hud": true,
  "letterbox": true,
  "participants": { "tobin": "mypack:tobin" },
  "tracks": {
    "camera": [
      { "type": "camera_key", "position": { "relative_to": "tobin", "offset": [8, 16, -12] }, "look_at": "tobin" },
      { "type": "camera_key", "shot": "over_shoulder", "of": "tobin", "duration": 4 },
      { "type": "wait_for_tracks" },
      { "type": "camera_release" }
    ],
    "screen": [{ "type": "fade", "from": 1, "to": 0, "duration": 1.5 }, { "type": "title", "at": 0.5, "title": "[b]The Mill[/b]" }],
    "story": [{ "type": "npc_gesture", "at": 4, "npc": "tobin", "gesture": "point" }, { "type": "line", "text": "All the way to the sea, on a clear day." }]
  }
}
```

A step starts when the one before it has finished. `"at": 2.5` starts it at that second of its track, and `"async": true` starts the next step at the same time.

Steps are `camera_key`, `camera_release`, `fade`, `flash`, `shake`, `title`, `letterbox`, `line`, `dialogue` (opens a conversation mid-scene, with the scene's actors as its cast), `npc_move`, `npc_look`, `npc_gesture`, `npc_emote`, `npc_pose`, `particles`, `sound`, `music`, `run_actions`, `wait` and `wait_for_tracks`. When a cutscene is skipped, NPCs are put where they would have walked to, and `run_actions` still run unless they say `"on_skip": "skip"`. See [Cutscenes](docs/format/sequences.md).

## Appearance

Everything here goes in a resource pack. Mistakes are in the log after F3+T.

### Speakers and voices

A speaker (see Mira's in the [quick start](#quick-start)) takes `display_name`, `name_color`, `font`, `text_speed`, `theme`, `palette`, `portraits` and `voice`. `portraits` is a texture, moods with textures (`neutral` is the fallback), `"live": true` (the character in 3D) or `"face": true`. Square portraits of 25, 50 or 100 pixels stay sharp. `voice` takes `sound` or `sounds`, `pitch`, `variance`, `per_word_pitch`, `skip_punctuation`, `min_interval_ms`, `end_sound`, `volume` and `moods`.

Built in are `talkbox:narrator`, `talkbox:player`, `talkbox:voice_deep`, `talkbox:voice_warm` and `talkbox:voice_bright`.

For a recorded voice clip, put it at `assets/mypack/sounds/talkbox/voices/mira/hello.ogg` and name it in the line: `"voice": "mypack:talkbox/voices/mira/hello"`. No `sounds.json` is needed. See [Speakers](docs/format/speakers.md).

### Themes

The theme used is the player's setting, then the dialogue's `theme`, the speaker's, the one the conversation opened with, then `defaultTheme`.

| Built in | IDs (all `talkbox:`) |
| --- | --- |
| General | `default`, `parchment`, `map`, `terminal`, `lantern`, `soul_lantern`, `dream_lantern`, `high_contrast` |
| Woods, each also as `stripped_…` | `oak`, `spruce`, `birch`, `jungle`, `acacia`, `dark_oak`, `mangrove`, `cherry`, `bamboo`, `crimson`, `warped`, `pale_oak`, `poplar` |
| Villagers | `armorer`, `butcher`, `cleric`, `farmer`, `fisherman`, `fletcher`, `leatherworker`, `librarian`, `mason`, `shepherd`, `toolsmith`, `weaponsmith`, `wandering_trader` |
| Places | `amethyst`, `badlands`, `bastion`, `bees`, `castle`, `deep_dark`, `desert`, `dripstone_cave`, `geode`, `ice`, `jungle_temple`, `lush_cave`, `mineshaft`, `mushroom_island`, `nether_fortress`, `ocean_monument`, `pale_garden`, `plains`, `snowy_cabin`, `soul_sand_valley`, `swamp`, `the_end`, `trial_chamber` |

Pale oak, poplar, the pale garden and the trial chamber only exist in versions that have their blocks.

`assets/mypack/talkbox/themes/bakery.json`

```json
{ "format": 1, "parent": "talkbox:birch", "name_color": "#7a2a12", "portrait": "right", "palette": { "accent": "#1f5a8a" } }
```

A theme also takes `box` and `name_plate` (nine-slice textures, or layers of block textures so it follows the player's resource pack), `padding`, `text_color`, `choice_colors`, `continue_indicator`, `box_opacity`, `open_animation`, `close_animation`, `max_text_width`, `textures`, `abstract`, `requires` and `decoration`. For a wood of your own, use the parent `talkbox:base/wood` and set the `textures` `planks`, `log` and `log_end`. See [Styling](docs/format/styling.md).

### Fonts

Any Minecraft font works: `"font"` on a speaker, or `[font=mypack:runes]text[/font]` in a line. End its providers with `{ "type": "reference", "id": "minecraft:include/default" }`, or letters you did not draw show as boxes.

### NPC models

With GeckoLib, a Talkbox NPC can be a [Blockbench](https://www.blockbench.net/) model. Players without it see the disguise or skin. For `"appearance": { "model": "mypack:smith" }`:

```
assets/mypack/talkbox/models/smith.json             { "format": 1 } is enough
assets/mypack/talkbox/models/smith.geo.json         the model
assets/mypack/talkbox/models/smith.animation.json   its animations
assets/mypack/textures/entity/smith.png             its texture
```

Build it as a GeckoLib entity facing north with its feet at 0. Name the head bone `head` and add empty bones `right_item` and `left_item`. Name animations after what they are for (`idle`, `walk`, `talk`, `sit`, `sleep` and so on) or after a gesture. Only cubes are drawn. See [Models](docs/format/models.md).

## Translations

```json
{ "id": "hi", "translate": "mypack.mira.hi", "fallback": "Good morning, [player/]!" }
```

`translate` is a key in `assets/mypack/lang/<language>.json`. Keep the same gesture, emote and action tags in a translation, in the same order. Value tags such as `[var=player.coins/]` that are only in a translation must be listed in `"values": ["var=player.coins"]`. Right-to-left scripts are not supported. See [Translations](docs/format/translations.md).

## Toasts and advancements

Items from `give_item` and `give_loot` show a toast unless the action says `"toast": false`. The `talkbox:toast` action takes `title`, `subtitle` and `icon`.

Advancement criteria are `talkbox:talked_to` (`npc`, `dialogue`), `talkbox:node_reached` (`dialogue`, `node`, `npc`), `talkbox:quest_completed` (`quest`) and `talkbox:flag_set` (`flag`, `value`, `npc`). Write IDs with their namespace. Advancements must be in a real data pack, not in `talkbox/packs`. See [Toasts](docs/format/toasts.md) and [Advancements](docs/format/advancements.md).

## Integrations

- **AntOS:** conditions `talkbox:antos_task`, `talkbox:antcoins` and `talkbox:currency`, actions `talkbox:antos_grant_task`, `antos_unlock_archive`, `give_antcoins`, `take_antcoins`, `give_currency` and `take_currency`, `{ "antcoins": 250 }` in trade costs, and the task objectives `talkbox:talk_to_npc` and `talkbox:dialogue_node`.
- **FTB Quests:** condition `talkbox:ftb_quest`, actions `talkbox:ftb_complete`, `ftb_reset` and `ftb_progress`, a "Talk to NPC" task and a "Set Talkbox flag" reward.
- **Ember's Questing:** condition `talkbox:embers_quest`, actions `talkbox:embers_accept`, `embers_complete`, `embers_fail`, `embers_reset` and `embers_progress`, and `custom` tasks, rewards and conditions such as `talkbox:talk/<ns>/<npc>`.
- **Mounts, pets, spells and curios** (NeoForge 1.21.1): Ice and Fire dragons, Iron's Spells and Ars Nouveau spells, Better Combat, Create and Aeronautics seats, Familiars, Waystones and Curios. Conditions `talkbox:waystone_activated` and `talkbox:wears_curio`. See [Mounts, pets, spells and curios](docs/format/abilities.md).
- **Teams, books and inventories** (NeoForge 1.21.1): Ember's Claims parties share `team.` variables (`talkbox:in_team`), `talkbox:open_book` opens a Patchouli book, item checks see Sophisticated Backpacks and Inventorio, quest waypoints show on Ember's Atlas, and Carry On cannot pick up NPCs. See [Integrations](docs/format/integrations.md).
- **Progression, guards and mentors** (NeoForge 1.21.1): `talkbox:world_tier` reads the Apotheosis world tier, Guard Villagers defend friendly NPCs and fight hostile ones, Combat Roll lets fighting NPCs dodge, and mentor NPCs check and teach Ars Nouveau glyphs and Iron's spells (`talkbox:knows_glyph`, `talkbox:unlock_glyph`, `talkbox:knows_spell`, `talkbox:learn_spell`, `talkbox:max_mana`). Jade shows an NPC's marker and relationship tier. See [Integrations](docs/format/integrations.md).
- **KubeJS:** `Talkbox` reads and sets flags and variables, starts dialogues and posts quest events. `TalkboxEvents` has `conversationStarted`, `nodeReached`, `choiceMade`, `conversationEnded` and `questChanged`, and `registerLogic` in a startup script adds conditions and actions.

```js
TalkboxEvents.registerLogic(event => {
  event.condition('mypack:is_sneaking', (player, npc, args) => player.isCrouching())
  event.action('mypack:heal', (player, npc, args) => player.heal(args.amount))
})
```

Fields and the full Ember's Questing list: [Integrations](docs/format/integrations.md).

## Java API

Other mods can add conditions, actions, objectives, node types, trigger events, bark triggers, cutscene steps, text tags and effects, camera presets, gestures, emotes, currencies, quest systems and waypoints. The API is `com.craisinlord.talkbox.core.api` and has no Minecraft classes, so one addon class works on every supported version.

```java
public final class MyTalkboxPlugin implements TalkboxPlugin {
    @Override public String modId() { return "mymod"; }
    @Override public void register(TalkboxRegistrar talkbox) {
        talkbox.condition(TbId.of("mymod", "is_raining_cats"), (json, parse) -> context -> Weather.cats(context.player()));
        talkbox.node(TbId.of("mymod", "minigame"), MinigameNode::parse);
    }
}
```

Call `TalkboxPlugins.add(new MyTalkboxPlugin())` from your mod's constructor (Forge, NeoForge) or `onInitialize` (Fabric), on both sides. Compile against the Talkbox jar of your target and do not bundle it. See [the API page](docs/api.md).

## Commands

Commands need operator level 2 or the [permission](#permissions) of their name. `<player>` is a name or a selector.

| Command | Notes |
| --- | --- |
| `/talkbox reload`, `lint`, `integrations`, `stats` | |
| `/talkbox summon <npc> [<pos>] [<entity type>]` | As a Talkbox NPC or as a mob. |
| `/talkbox bind <entity> <npc>`, `unbind <entity>`, `wand [<npc>]` | |
| `/talkbox start <players> <dialogue> [<node>]`, `test <npc> [<node>]` | |
| `/talkbox editor`, `edit [<dialogue> <node>]`, `preview <text>` | |
| `/talkbox gesture <entity> <name> [<seconds>]`, `emote …` | |
| `/talkbox debug [on\|off]`, `dev watch [on\|off]` | |
| `/talkbox memory <player> [<npc>] [reset]` | Several players need `confirm` at the end. |
| `/talkbox quest <player> <quest> [<action>]` | `status`, `start`, `advance`, `complete`, `turn_in`, `fail`, `abandon`, `reset`, `track`, `untrack`. |
| `/talkbox sequence <player> <id>`, `bark <player> [<entity>] <event>`, `event <player> <id>` | |
| `/talkbox triggers list [<player>]` | Also `reset <player> [<set> [<id>]]` and `fire <player> <set> <id> [force]`. |
| `/talkbox regions [<player>]`, `trades reset <player> [global]`, `resume <player> [list\|clear [<id>]]` | |
| `/talkbox battle start <battle> [<player>]`, `stop <battle>\|all [<player>]`, `list` | Stopped battles count as lost. See [Allies and battles](docs/format/battles.md#commands). |
| `/talkbox behavior <entity> [status\|stop\|home\|sethome]`, `respawn [list\|now <npc>\|cancel <npc>]` | |
| `/talkbox relationship <player> [<npc>] [set <n>\|add <n>\|reset]`, `reputation <player> [<faction>] …` | |
| `/talkbox export …` | See [Checking and exporting](#checking-and-exporting). |
| `/talkboxsettings` | Player settings, for everyone. |

### Permissions

Each command has the node `talkbox.command.<name>`. `gesture` and `emote` share `talkbox.command.preview`, and `edit` uses `talkbox.editor`. Without a permission mod, or when a node is not set, the operator level decides.

| Other node | Allows | Operator level |
| --- | --- | --- |
| `talkbox.wand` | Using the wand | `wandPermissionLevel` |
| `talkbox.editor` | The quick-fix panel, where the config allows it | 3 |
| `talkbox.editor.powerful` | Changing actions and commands in it | 4 |
| `talkbox.editor.takeover` | Taking over a file someone else is editing | 3 |
| `talkbox.notify.dev`, `talkbox.notify.orphans` | Reload messages, seeing missing NPCs | 2 |

`start`, `test`, `sequence`, `event` and `triggers` run dialogue actions, which can give items or run commands. Grant them as carefully as operator level 2. See [Permissions](docs/format/permissions.md).

## Checking and exporting

`/talkbox lint` finds missing nodes and dialogues, unreachable nodes, loops, bad markup, likely typos in flags, and unknown NPCs and quests. `/talkbox stats` adds counts and unused content.

| Command | Writes to `talkbox/exports/` |
| --- | --- |
| `/talkbox export script [<scope>] [csv\|md]` | every line with its ID, for proofreading and voice work |
| `/talkbox export graph <scope> [mermaid\|html]` | a flowchart of each dialogue |
| `/talkbox export lang [<scope>] [json\|report]` | a language file, or what is missing from the existing ones |

A scope is a namespace or a dialogue ID. The same works without Minecraft:

```
.\gradlew.bat talkboxTool --args="lint examples/talkbox-example"
.\gradlew.bat talkboxTool --args="export all examples/talkbox-example --out build/exports"
```

`lint` exits with code 1 on errors, so it can run in CI. It does not know the conditions and actions of other mods and scripts. See [Authoring tools](docs/format/authoring.md).

## Troubleshooting

- **The NPC does nothing when clicked.** Check `dialogue` in its file and run `/talkbox lint`: a file with an error is skipped.
- **A change does not show.** `/talkbox reload` for `talkbox/packs`, `/reload` for a data pack, F3+T for resource packs.
- **No voice, portrait or name color.** The resource pack is off, or the speaker ID differs from the file name. On a server, players need the pack too.
- **The plain dark box shows instead of a theme.** Its ID is wrong, its file has an error, or the player picked a theme in the settings.
- **Purple and black checkers.** Texture IDs in themes and speakers need the full path, with `textures/` and `.png`.
- **Letters are boxes.** The font has no fallback; see [Fonts](#fonts).
- **An advancement with a Talkbox criterion is missing.** It must be in a real data pack, in `advancement` (`advancements` on 1.20.1), with full IDs.

Still stuck? Ask on the [Discord](https://discord.com/invite/72a7jmc5mb).

## Building

`.\gradlew.bat fabric121Build` builds one version. The others are `neoforge121Build`, `forge120Build`, and `fabric261Build` to `neoforge263Build`; `RunClient` instead of `Build` starts the game. Jars are in `<version>/build/libs/`.

## License

All Rights Reserved. See [`LICENSE_talkbox.txt`](packaging/resources/LICENSE_talkbox.txt).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
