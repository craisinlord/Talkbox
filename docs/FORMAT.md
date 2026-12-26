# Talkbox content format

This is the reference for the files a pack author writes: **NPC definitions** and **dialogues**. Talkbox reads these files on world load, on `/reload` and, in dev mode, whenever you save one.

- JSON Schemas for editor autocomplete: [`schema/npc.schema.json`](../schema/npc.schema.json), [`schema/dialogue.schema.json`](../schema/dialogue.schema.json) and [`schema/template.schema.json`](../schema/template.schema.json).
- A complete working pack: [`examples/talkbox-example/`](../examples/talkbox-example/).
- New to Talkbox? Start with [Getting started](getting-started.md).
- Markup inside text (`[wave]`, `[pause=0.4/]`, …): [Markup](format/markup.md).

## 1. Where files go

```
data/<namespace>/talkbox/npc/<path>.json        NPC definitions
data/<namespace>/talkbox/dialogue/<path>.json   dialogues
data/<namespace>/talkbox/template/<path>.json   dialogue templates
```

Other categories (`trade/`, `sequence/`, `bark/`, `trigger/`, `relationship/`, `faction/`, `battle/`, ...) sit next to these; see [More formats](#more-formats).

Speakers (name color, font, voice blips, portraits) are client-side and go in a resource pack instead: `assets/<namespace>/talkbox/speakers/<path>.json`. See [Speakers](format/speakers.md). Themes (`talkbox/themes/`, see the [Styling guide](format/styling.md)) and camera presets (`talkbox/cameras/`, see [Conversation camera](format/camera.md#your-own-presets)) go there too. [NPC models](format/models.md) go there too: `assets/<namespace>/talkbox/models/<path>.json`.

A file's **id** comes from its location: `data/mypack/talkbox/dialogue/brom/main.json` is the dialogue `mypack:brom/main`. Namespaces and paths use lowercase `a-z 0-9 _ - .` (paths may also use `/`). Files with invalid names are skipped with a warning.

Content is collected from three places, in this order:

1. datapacks (including world datapacks),
2. the global pack folder `<game dir>/talkbox/packs/<pack name>/data/...`, which loads into every world (packs load in folder-name order),
3. the dev-mode overlay `<game dir>/talkbox/dev/<pack name>/data/...` (only with `"devMode": true`; dev mode also turns on the [file watcher](format/authoring.md#dev-mode-file-watcher)).

When two sources contain the same id, the **later one wins**. Each override is logged as an info message, so you can see which pack replaced what.

### Ids in files

Wherever a field takes an id, you may leave out the namespace: `"speaker": "brom"` inside a `mypack` file means `mypack:brom`. Item and entity ids default to `minecraft` instead (`"item": "diamond"` is `minecraft:diamond`).

### Format version

Every file starts with `"format": 1`. If you leave it out, Talkbox assumes `1` and logs an info message. When the format changes in a future version, Talkbox upgrades old files automatically as it loads them, so they keep working. A file with a format newer than the installed Talkbox supports is rejected with an error asking you to update.

You can also add `"$schema"` with a path to the schema file; Talkbox ignores it and your editor uses it for autocomplete.

## 2. Errors and warnings

Loading never crashes the game. Every problem is reported with the file id and a location such as `nodes.menu.choices[2].goto`:

- **Error**: the file is skipped. This covers invalid JSON, wrong value types, missing required fields, unknown node types, broken `goto`s, and a dialogue whose entries have no fallback. A file that refers to a skipped file is checked again, so it gets its own error instead of failing later in game.
- **Warning**: the file loads, but something is probably wrong. Examples: an unknown field (usually a typo; Talkbox suggests the field you probably meant), an unreachable node, a loop with no way out, or a translated line without an `id`.
- **Info**: worth knowing, e.g. a missing `format`, an overridden file, or a folder Talkbox has no loader for.

## 3. NPC files

```json
{
  "format": 1,
  "name": "Brom",
  "title": "Village Smith",
  "unknown_name": "Gruff Smith",
  "name_known": { "type": "talkbox:flag", "flag": "player.met_brom" },
  "speaker": "example:brom",
  "dialogue": "example:brom/main",
  "behavior": { "interaction_range": 4.0, "idle": "stand" },
  "appearance": {
    "skin": "example:textures/entity/brom.png",
    "pose": "arms_crossed",
    "equipment": { "mainhand": "minecraft:iron_axe" }
  },
  "variants": [
    {
      "id": "after_bridge",
      "when": { "type": "talkbox:flag", "flag": "global.bridge_repaired" },
      "priority": 10,
      "title": "Master Smith"
    }
  ],
  "auto_bind": { "entity_type": "minecraft:villager", "tag": "example_brom" }
}
```

| Field | Type | Default | Meaning |
|---|---|---|---|
| `name` | text | **required** | Display name. |
| `title` | text | none | Smaller line under the name. |
| `unknown_name` | text | none | Shown instead of `name` until `name_known` passes (e.g. `"???"`). |
| `name_known` | condition | always | When the real name is shown. Only useful together with `unknown_name`. |
| `speaker` | id | none | Speaker style from the resource pack (font, voice, colors, portraits). |
| `dialogue` | id or object | none | Dialogue started when a player talks to the NPC, or `{"template": ..., "params": {...}}` to build one from a [template](format/templates.md). |
| `barks` | id | none | Ambient one-liners. |
| `behavior` | object | see below | How the NPC acts. |
| `appearance` | object | see below | How the NPC looks. |
| `variants` | list | none | Story-stage overrides, see below. |
| `visible_to` | condition | always | Only players passing this condition can see and talk to the NPC. See below. |
| `auto_bind` | object | none | Turn matching entities into this NPC: `entity_type` (required), plus `tag` and/or `name`. See below. |
| `relationship` | object | `talkbox:default` profile | Affinity profile, start, tiers, factions and gift tastes. See [Relationships](format/relationships.md). |

**`auto_bind`** binds entities that structures, spawners, commands or other mods put into the world. Once a second Talkbox looks at the loaded entities that are not bound yet.

- `tag` is a scoreboard tag (`/tag`, or `Tags` in the entity's data) and `name` the custom name (name tag). What you leave out matches everything.
- If several NPCs match, the one with tag and name wins over the one with a tag, then a name, then neither. On a tie the first id in alphabetical order wins, and Talkbox warns about two NPCs with the same rule.
- The binding is saved with the entity, like one made with the wand, and stays when the rule changes.
- Unbinding a matching entity with the wand or `/talkbox unbind` gives it the tag `talkbox.no_auto_bind`, so it stays unbound. Binding it by hand removes the tag.

**What each player sees.** `name`/`unknown_name`, `title` and the passing variant are worked out for each player, so a `player.*` flag can change the nameplate for one player only. It updates within a tick of a flag, quest or relationship change, and within a second for anything else (time of day, items, …).

| | `talkbox:npc` | Bound mob | Bound block |
|---|---|---|---|
| Name | per player | per player (vanilla name tag) | no nameplate; per player in dialogue, barks and Jade/WTHIT |
| Title | per player | per player in Jade/WTHIT only (no second line over a mob) | per player in Jade/WTHIT |
| Variant `skin`, `slim_arms`, `pose`, `model`, `entity_type`, `nameplate_visible`, `equipment`, `show_armor` | per player | `nameplate_visible` per player, the rest does not apply to mobs | does not apply |
| Variant `scale` | shared | does not apply | does not apply |

`scale` stays shared because it changes the hitbox the server uses. The shared value (and the name other mods read from the entity) ignores `player.*` state: it comes from the `global.*` flags only.

**`visible_to`** hides the whole entity: a player who fails the condition is not sent it, so there is no body, shadow, nameplate, marker, bark, emote, hitbox or Jade/WTHIT tooltip for that player. It works for `talkbox:npc` and for bound mobs, and is re-checked like the names above. A bound block cannot be hidden, but its markers, barks, emotes and dialogue are. Notes:

- An NPC never disappears for a player who is talking to it, and one that is showing stays until a running cutscene ends.
- It stays visible when the server cannot tell: unknown NPC definition, the player's data still loading at login, or a condition that throws.
- The entity still exists on the server. Projectiles can hit it, and a hostile bound mob can still attack a player who cannot see it.
- A mob the player rides, carries or spectates stays visible.

**`behavior`**

| Field | Default | Meaning |
|---|---|---|
| `invulnerable` | `true` | Can't be hurt, on Talkbox NPCs and on bound mobs. Creative players, `/kill` and the void still kill it, as in vanilla. Unbinding a mob takes it away again. |
| `damage_multiplier` | `1.0` | With `invulnerable: false`: damage taken is multiplied by this before armor. `0.5` halves it, `2` doubles it, `0` still shows the hit but hurts nothing. Works on Talkbox NPCs and bound mobs. |
| `can_die` | `true` | With `invulnerable: false`: `false` lets it be hurt but stops at half a heart instead of dying. Like `invulnerable`, neither field holds back creative players, `/kill` or the void. A mod that kills without dealing damage, or a mob with its own damage code, can get around both. |
| `respawn` | none | With `invulnerable: false`: come back after dying. `true`, or an object; see [Respawning](format/respawning.md). Without it, death is permanent. |
| `persistent` | `true` | Never despawns. `false` lets a `talkbox:npc` despawn like a monster far from players; for a bound mob it only means Talkbox does not make it persistent (a name tag or `/talkbox summon` still does). |
| `freeze_ai_while_talking` | `true` | Stands still during a conversation (behaviors pause too). |
| `look_at_player` | `true` | Turns to the player when a conversation pauses the world (single-player): head and body, or only the head for the poses `sit` and `lean`, a rider, a sitting mob, or an NPC that is walking somewhere. A sleeping NPC, a mob without AI and an NPC told to look elsewhere by `npc_look` do not turn. Only the NPC of the conversation turns, not the speakers of single lines. `false` turns this off. While the world runs (multiplayer), NPCs look at nearby players and at whoever they talk to whatever this says. |
| `interaction_range` | `4.0` | Talk distance in blocks (must be above 0). |
| `idle` | `"stand"` | `stand`, `wander`, `patrol`, `sit`, `sleep` or `vanilla`. On bound vanilla mobs it only applies when written. See [Behaviors](format/behaviors.md). |
| `wander_radius` | `0` | Radius for wandering. |
| `proximity_trigger_range` | `0` | Start `proximity_dialogue` when a player comes this close. `0` turns it off. |
| `proximity_dialogue` | none | Dialogue for the proximity trigger ("Hey, you!"). |
| `wander_speed`, `speed` | `0.6`, `1.0` | Walk speed while wandering and while travelling. |
| `home`, `home_radius` | `"spawn"`, `max(8, wander_radius + 4)` | Where the NPC lives and how far it may stray. |
| `places`, `idle_at` | none, `"home"` | Named points, and where `stand`/`sit`/`sleep` happen. |
| `patrol` | none | `points` (2 or more), `mode` (`loop`/`ping_pong`), `pause`, `speed`. |
| `schedule`, `sleep_at_night` | none | Time-of-day blocks that change place and activity. See [Behaviors](format/behaviors.md). |

**`appearance`**

| Field | Default | Meaning |
|---|---|---|
| `model` | none | Your own [Blockbench model](format/models.md) from a resource pack, drawn with GeckoLib. `"none"` in a variant drops the inherited one. |
| `entity_type` | none | Disguise: render as this entity type (e.g. `minecraft:villager`) instead of the Talkbox humanoid. With a `model`, it is what shows when the model cannot. |
| `villager` | none | For the disguise `minecraft:villager` or `minecraft:zombie_villager`: `{ "profession": "librarian", "biome": "snow" }`, both optional. Modded professions work by id. `"texture": "example:textures/entity/brom.png"` gives the villager a skin of its own, laid out like the vanilla villager texture; it covers the whole villager, and a `profession` or `biome` next to it puts those clothes on top. If the file is missing, the normal villager shows. When a resource pack carries villager shapes in `optifine/cem/villager*.jem`, the extra pieces with a texture of their own (tools, pouches, sleeves) are drawn on villager NPCs without another mod; with Entity Model Features installed, that mod draws them. For a different shape, use `model`. Minecraft 1.20.1 and 1.21.1. |
| `skin` | none | Skin texture id or player name. Old 64×32 skin textures are converted. |
| `slim_arms` | `false` | Slim (Alex) arms. A player name always uses that player's own arms. |
| `pose` | `"stand"` | `stand`, `sit`, `lean`, `arms_crossed`, `kneel`, … |
| `equipment` | none | Slots `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`. Each is an item id or `{ "item": ..., "count": ..., "components": ... }`. On a disguise (`entity_type`) the mob's own model decides what shows: a zombie wears all of it, a villager holds an item but wears no armor, a mob that can't show items shows none. |
| `scale` | `1.0` | Size multiplier (must be above 0). Disguises too. |
| `nameplate_visible` | `true` | Show the name above the head. |
| `show_marker` | `true` | Show overhead markers (`!`, `?`, `…`). |
| `show_armor` | `true` | `false` hides the `head`, `chest`, `legs` and `feet` items, on disguises too. They are still worn, so they still protect an NPC that can be hurt. Held items always show. |

**`variants`** let an NPC change as the story moves on. Each variant has a `when` condition (required) and an optional `id` (defaults to its position) and `priority`. The passing variant with the highest priority applies. It can replace `name`, `title` and `dialogue`, and its `appearance` only lists what changes: everything else is inherited from the NPC. In a variant's `equipment`, `null` removes an inherited item.

## 4. Dialogue files

```json
{
  "format": 1,
  "speaker": "example:brom",
  "entries": [
    { "when": "talkbox:first_meeting", "priority": 5, "goto": "intro" },
    { "when": { "type": "talkbox:has_item", "item": "minecraft:diamond", "count": 3 }, "priority": 10, "goto": "diamonds" },
    { "goto": "greeting" }
  ],
  "nodes": {
    "intro": {
      "lines": [
        { "id": "hello", "text": "Well now. [shake]Another[/shake] adventurer." },
        { "id": "name", "text": "Name's Brom.[pause=0.4/] I fix what you break." }
      ],
      "then": "menu"
    },
    "greeting": { "mode": "cycle", "lines": ["Back again?", "Make it quick."], "then": "menu" },
    "diamonds": "Are those diamonds?",
    "menu": {
      "type": "choice",
      "prompt": "What'll it be?",
      "choices": [
        { "text": "Show me your wares.", "goto": "@trade:example:brom_smithing" },
        { "text": "Bye.", "goto": "@end" }
      ]
    }
  }
}
```

| Field | Type | Default | Meaning |
|---|---|---|---|
| `speaker` | id | none | Speaker for lines that don't name one. |
| `cast` | list of NPC ids | none | Other NPCs in this scene; the camera turns to whoever speaks. See [Scenes](format/scenes.md). |
| `theme` | id | none | Dialogue box theme for this conversation. Without it, each [speaker](format/speakers.md)'s own theme is used, then the server default. |
| `camera` | id | `talkbox:default` | How the camera frames this conversation: a [built-in preset](format/camera.md#presets) such as `face`, `over_shoulder`, `wide` or `none`, a [JSON preset](format/camera.md#your-own-presets), or one from [another mod](api.md#camera-presets). Only the dialogue the conversation starts with counts; `[camera=…/]` changes it in a line. |
| `end_on_damage` | boolean | server setting (off) | Whether the conversation ends when the player takes damage. See [Ending on damage](format/settings.md#ending-on-damage). Only the dialogue the conversation starts with counts. |
| `resumable` | boolean | `false` | Resume where the player left off after an interruption. See [Resumable conversations](format/resume.md). |
| `resume` | object | line, automatic | How it resumes: `from`, `mode`, `expires`, `checkpoints`, `bridge`, `bridge_node` and the offer texts. |
| `extends`, `params` | id, object | none | Build this dialogue from a [template](format/templates.md) and override parts of it. |
| `actions` | object | none | Named actions for `[action=name/]` in lines. See [Gestures and text cues](format/gestures.md#named-actions). |
| `entries` | list | none | Where a conversation starts (§4.1). |
| `nodes` | object | none | The nodes, keyed by name (§4.2). Names use letters, digits and `_ - . /`. |

### 4.1 Entries

When a conversation starts, Talkbox keeps the entries whose `when` passes and picks one by **priority**, then **specificity** (entries with more conditions win), then **least recently seen**, then **weight** (random).

| Field | Default | Meaning |
|---|---|---|
| `goto` | **required** | Target (§4.4). |
| `when` | none | Condition. An entry **without** `when` is the **fallback**. |
| `priority` | `0` | Higher wins. |
| `weight` | `1` | Relative chance when several entries tie. |
| `id` | made from `goto` | Stable name for seen-tracking (see §4.3). |
| `marker` | `none` | `quest` shows `!` over the NPC while `when` passes; `turn_in` shows `?`. Use it to point at an NPC who has something for the player, such as a quest from another mod. Needs the `questMarkers` feature. |

A dialogue with entries must have a fallback, so an NPC always has something to say. Leaving it out is an error. A conditional entry whose priority is below a fallback's can never win, which gets a warning.

A dialogue may have **no entries at all**: it's then a library of nodes that other dialogues enter at a named node (`"call"` with `#node`, or `@dialogue:id#node`).

### 4.2 Nodes

A node is an object with a `type`. Without `type`, it's a `lines` node. Two shorthands also make lines nodes:

```json
"wave": "Hey! Over here!",
"ask": ["Oh! Hi.", "I didn't catch your name?"]
```

A type with a namespace, such as `othermod:minigame`, comes from another mod ([Java API](api.md#node-types)). Its fields are that mod's; `if_missing` names where the node goes when the mod is not installed (without it, the dialogue fails to load then).

When a node has no `then` (or other exit), the conversation ends, or returns to the caller if the dialogue was entered with `call`.

#### `lines`

| Field | Default | Meaning |
|---|---|---|
| `lines` | **required** | One line or a list of lines (§4.3). |
| `speaker` | none | Speaker for lines in this node that don't name one. |
| `mode` | `all` | `all`: play every line in order. `cycle`: one line per visit, in order, wrapping around. `shuffle`: one per visit, shuffled. `random`: one at random (by `weight`). `once` (or `once_then_last`): one per visit, then keep repeating the last. |
| `actions` | none | Actions run after the lines, before `then`. To run one at a certain line, put it on that line; inside a line, use [text cues](format/gestures.md#text-cues). |
| `then` | end | Where to go after the lines. |

#### `choice`

| Field | Default | Meaning |
|---|---|---|
| `choices` | **required** | List of choices (below). |
| `prompt` | none | Text shown above the choices. |
| `speaker` | none | Who says the prompt. |
| `timeout` | none | Seconds before `on_timeout` is taken automatically. |
| `on_timeout` | none | Target for a timed choice. Required when `timeout` is set. |
| `actions` | none | Actions run when the menu opens. |

A choice:

| Field | Default | Meaning |
|---|---|---|
| `text` or `translate` | **required** | Choice text (§4.3 explains `translate`, `fallback` and `values`). |
| `goto` | **required** | Target. |
| `if` | always | Show the choice only when this passes. |
| `show_locked` | `false` | When `if` fails, show it greyed out instead of hiding it. |
| `locked_hint` | none | Hover text for a locked choice ("Requires 3 Diamonds"). |
| `actions` | none | Run when the choice is picked. |
| `dim_when_taken` | `true` | Dim the choice on later visits after it was picked. |
| `once` | `false` | Hide the choice for good after it was picked. |
| `id` | made from the text | Stable name (see §4.3). |

#### `branch`

A silent switch: no text, just a jump to the first branch whose condition passes.

```json
"work": {
  "type": "branch",
  "branches": [
    { "if": { "type": "talkbox:flag", "flag": "player.hammer_found" }, "goto": "work_done" },
    { "if": { "type": "talkbox:flag", "flag": "player.hammer_quest" }, "goto": "work_waiting" }
  ],
  "else": "work_offer"
}
```

`branches` is required (each item needs `if` and `goto`); `else` is optional (default: end).

#### `action`

Runs `actions` (required) without showing text, then goes to `then`.

#### `call`

Plays another dialogue like a subroutine. When that dialogue reaches `@return` or a node without an exit, the conversation comes back here and continues at `then`.

```json
"rumors": { "type": "call", "dialogue": "example:shared/rumors", "then": "menu" }
```

`dialogue` is required. Without a node, the called dialogue starts from its entries. To start at a node, write `"dialogue": "example:shared/rumors#pick"` or add `"node": "pick"`.

#### `hand_in`

Asks the player to hand over items.

| Field | Default | Meaning |
|---|---|---|
| `item` | one of `item` or `items` | Item id, `#tag`, or `{ "item" or "tag": ..., "components": ... }`. |
| `count` | `1` | How many. Only with `item`. |
| `items` | one of `item` or `items` | List of up to 32 entries to ask for at once. Each entry is `{ "item": ..., "count": ... }`. |
| `consume` | `true` | Remove the items on success. With `false` the player only shows them. |
| `prompt` | none | Text shown in the hand-in screen. |
| `on_success` | **required** | Target when the player hands them over. |
| `on_cancel` | end | Target when the player backs out. |

An `items` entry takes the same `item` as above, or a plain id or `#tag` for one of it. `count` defaults to `1`. The screen shows one row per entry with what the player holds. The player can offer only when every row is met. On success all entries are taken.

```json
"gear_check": {
  "type": "hand_in",
  "prompt": "Show me your kit.",
  "items": [
    { "item": "minecraft:crossbow" },
    { "item": "#c:ingots/iron", "count": 3 }
  ],
  "consume": false,
  "on_success": "ready",
  "on_cancel": "menu"
}
```

#### `input`

Asks the player to type text and stores it in a variable.

| Field | Default | Meaning |
|---|---|---|
| `variable` | **required** | Variable to set, e.g. `player.nickname` (scope `player` if none is given). |
| `prompt` | none | Text shown above the input box. |
| `max_length` | `32` | Maximum length. |
| `validate` | none | Condition the answer must pass. |
| `then` | end | Target after a valid answer. |
| `on_invalid` | ask again | Target after an answer that fails `validate`. |

#### `gift`

Takes the item in the player's main hand as a gift for the NPC (no prompt) and branches on how the NPC feels about it: `on_loved`, `on_liked`, `on_neutral`, `on_disliked`, `on_hated`, `on_refused` (nothing is taken), `on_empty` (empty hand or fewer than `count`), `on_limit` (daily or weekly limit reached, nothing taken). Any outcome without a target goes to `then`. `npc` defaults to the conversation's NPC. See [Relationships](format/relationships.md#gifts).

#### `jump` and `end`

`{"type": "jump", "goto": "@dialogue:example:pip/hey"}` moves to any target (useful for switching to another dialogue for good). `{"type": "end"}` ends the conversation.

### 4.3 Lines and text

A line is a string or an object:

```json
"lines": [
  "Plain text works.",
  { "id": "pip_reply", "speaker": "example:pip", "text": "I [i]heard[/i] that!", "mood": "annoyed" },
  { "id": "wolves", "translate": "dialogue.example.rumors.wolves", "fallback": "Wolves near the mill.", "weight": 2 }
]
```

| Field | Default | Meaning |
|---|---|---|
| `text` or `translate` | **required** | The line. Use exactly one. |
| `fallback` | none | With `translate`: text shown when the key is missing from the language file. |
| `values` | none | With `translate`: [value tags](format/translations.md#values-in-a-translation) that a translation may use although the fallback does not. |
| `id` | made from the text | Stable line id. |
| `speaker` | node/dialogue speaker | Who says it (`talkbox:player` for the player, see [Scenes](format/scenes.md)). Lines in one node can have different speakers, which is how two characters talk to each other. |
| `if` | always | Skip the line unless this passes. |
| `weight` | `1` | Chance in `random`/`shuffle` modes. |
| `actions` | none | Run when the line is shown. |
| `mood` | none | Portrait/voice mood (e.g. `angry`). |
| `voice` | none | [Voice clip](format/speakers.md#voice-clips) for a fully voiced line. |

**Text** anywhere (names, prompts, choices, lines) is either a string or `{"translate": "key", "fallback": "..."}`, see [Translations](format/translations.md). [Markup](format/markup.md) works in lines, prompts and choices, including inside translations; names and titles are plain text.

**Fixing a typo in game** works with the [quick-fix panel](format/editor.md). Whole dialogues can be written in the [editor page](format/web-editor.md).

**Stable ids.** Every line and choice has an identity `dialogue#node:id` used for seen-tracking, translations and voice clips. Without an `id`, Talkbox makes one such as `_k3xq7abd` from the text, or from the key for `translate`; an entry's comes from its `goto`. It stays the same when you insert, move or remove lines and when you change conditions, actions, speakers or anything else, but changing the text makes it a new line that nobody has seen. Entries of a list with the same text get `-2`, `-3`, … in order. To reword a line and keep its memory, give it its old generated id (see `/talkbox export script`) as `id`. Give lines an `id` whenever a dialogue is translated or voiced; Talkbox warns about literal lines without one in such dialogues. Ids must be unique within their node.

Conditions may still name an unnamed choice by its position (`menu:0`). That means the choice that is there now, and Talkbox warns about it.

### 4.4 Targets

`goto`, `then`, `else`, `on_success` and friends all take a target:

| Target | Goes to |
|---|---|
| `menu` | The node `menu` in this dialogue. |
| `@end` | Ends the conversation. |
| `@return` | Returns to the dialogue that `call`ed this one (ends the conversation if there is none). |
| `@dialogue:mypack:shop` | Another dialogue, starting from its entries. |
| `@dialogue:mypack:shop#open` | Another dialogue, at node `open`. |
| `@trade:mypack:brom_smithing` | Opens a trade table. |
| `@sequence:mypack:intro` | Plays a sequence (cutscene). |

### 4.5 Conditions and actions

Conditions (`when`, `if`, `name_known`, `visible_to`, `validate`) accept:

- an id: `"talkbox:first_meeting"`,
- an expression: `"player.diamonds_given >= 3"`,
- an object with `type`: `{ "type": "talkbox:has_item", "item": "minecraft:diamond", "count": 3 }`,
- `{ "not": ... }`, `{ "all": [...] }`, `{ "any": [...] }`, or a plain list (all must pass),
- `true` / `false`.

Actions (`actions`) are one action or a list, each an id (`"talkbox:end"`) or an object with `type`. All types, their fields and the expression language are in [Conditions and actions](format/logic.md).

### 4.6 Emotes

An emote is a small icon bubble that pops up over an NPC's head and fades out. Show one with `[emote=heart/]` in a line (see [text cues](format/gestures.md#text-cues)), the action `{ "type": "talkbox:emote", "emote": "heart" }` (it lasts 2.5 s) or the sequence step `npc_emote` (with a `duration`). It works on Talkbox NPCs, bound entities and bound blocks, and every player within 48 blocks sees it. A new emote replaces the one showing; `none` clears it.

| Emote | Names |
|---|---|
| `!` | `!`, `exclaim`, `exclamation`, `alert`, `surprised` |
| `?` | `?`, `question`, `confused` |
| `!!` | `!!`, `shock`, `shocked` |
| `!?` | `!?`, `?!`, `interrobang` |
| three dots | `...`, `…`, `ellipsis`, `thinking`, `silence` |
| heart | `heart`, `love` |
| angry face | `angry`, `anger`, `mad` |
| musical notes | `music`, `note`, `sing` |
| sweat drop | `sweat`, `nervous` |
| `Zz` | `sleep`, `sleepy`, `zzz` |
| light bulb | `idea`, `lightbulb` |
| happy face | `happy`, `smile`, `joy` |
| sad face | `sad` |
| star | `star`, `sparkle` |

Names ignore case and may carry a `talkbox:` prefix. Any other text of up to 3 characters is shown as it is (for example `"$"` or `"zzz"`); longer unknown names show nothing, and are a warning in `[emote]` unless they have a namespace.

**Your own emotes** are files in a **resource pack**: `assets/mypack/talkbox/emotes/gift.json` is the emote `mypack:gift`, shown with `[emote=mypack:gift/]`. Schema: [`schema/emote.schema.json`](../schema/emote.schema.json).

```json
{ "format": 1, "texture": "mypack:textures/emote/gift.png", "size": [16, 16], "frames": 4, "frame_time": 0.15, "sound": "minecraft:entity.item.pickup" }
```

| Field | Default | Meaning |
|---|---|---|
| `format` | **required** | `1` |
| `glyph` | one of the two | Up to 8 characters. `color` (default white) is a color like `"#ffcc00"` or `"gold"`. |
| `texture` | one of the two | A picture. |
| `size` | `9` | Height in text pixels (9 is a line of text), or `[width, height]` for a picture. 1 to 64. |
| `frames`, `frame_time`, `loop` | `1`, `0.1`, `true` | Animation: frames stacked from top to bottom in the picture, up to 64, seconds per frame, and whether they start over or stay on the last one. |
| `duration` | `2.5` | Seconds, when the tag or action names none. Up to 30. A cutscene's `npc_emote` always uses its own `duration`. |
| `bubble` | `true` | The theme's box behind the emote. |
| `sound` | none | Played at the NPC: an id, or `{ "sound": id, "volume": 0 to 4, "pitch": 0.5 to 2 }`. |

`assets/talkbox/talkbox/emotes/heart.json` replaces the built-in `heart` under all its names; the namespace `talkbox` does only that. To change only the picture, replace `assets/talkbox/textures/emote/heart.png` (13×13 pixels, or a multiple of it; the files are `exclaim`, `question`, `shock`, `interrobang`, `thinking`, `heart`, `angry`, `music`, `sweat`, `sleep`, `idea`, `happy`, `sad` and `star`). Emotes reload with F3+T. Try one with `/talkbox emote <entity> <name> [seconds]` (permission `talkbox.command.preview`). Lint and statistics treat them like [gestures](format/gestures.md#good-to-know).

## 5. What the linter checks

Besides parse errors, Talkbox checks every loaded file:

| Check | Severity |
|---|---|
| `goto`/`then`/`call` to a node or dialogue that doesn't exist | error |
| `@dialogue:` or `call` without `#node` into a dialogue with no entries | error |
| Dialogue entries without a fallback | error |
| Duplicate entry, line, choice or variant ids | error |
| Unknown camera preset in `camera` or `[camera=…/]`, if its namespace is `talkbox` or one of a mod that adds presets ([JSON presets](format/camera.md#your-own-presets) cannot be checked) | warning |
| Unknown node type, trigger event, condition, action or objective (for example of a mod that is not installed) | error |
| NPC pointing at a missing dialogue (main, variant or proximity) | error |
| Too many nodes, lines or choices (limits are configurable) | error |
| Markup mistakes in lines, choices and prompts | error, with column |
| `@trade:` / `@sequence:` to an unknown id (once those systems are loaded) | error |
| Node no entry or link can reach | warning |
| Nodes that loop forever with no choice, `@end`, or exit | warning |
| Conditional entry that a higher-priority fallback always beats | warning |
| Literal line or choice without `id` in a translated or voiced dialogue | warning |
| One translation key with two different fallbacks; a key without a fallback | warning, info |
| `talkbox:choice_taken` or `chose()` that names a choice by its position | warning |
| Dialogue nobody uses; NPC without dialogue; no speaker on NPC or dialogue | info |
| A disguise next to a `model`, or a `model` on an auto-bound mob, see [Models](format/models.md#when-something-is-wrong) | info, warning |
| Behavior problems (unknown places, bad times, shadowed schedule blocks, poses on disguised NPCs, …), listed in [Behaviors](format/behaviors.md#lint) | error to info |
| Trigger problems (unknown event, bad region, unknown start or NPC, limits that cancel out, …), listed in [Triggers](format/triggers.md#lint) | error to info |
| Combat and battle problems (unknown roles, unknown allies, an `end_when` that cannot happen, …), listed in [Allies and battles](format/battles.md#lint) | error to info |
| Relationship problems (unknown profile or faction, bad ranges, duplicate tiers, unknown tier names, bad gift items, …), listed in [Relationships](format/relationships.md#lint) | error to info |
| Template problems (unknown template, missing, unknown or mistyped parameters, `extends` cycles, unused parameters, …), listed in [Templates](format/templates.md#lint) | error to info |
| Unknown `resume` nodes; `resume` options that have no effect, see [Resumable conversations](format/resume.md#lint) | error, warning |
| A flag read but never set whose name is one or two letters from a flag that is set (likely typo), see [Authoring tools](format/authoring.md#lint) | warning |

NPCs whose definition is gone are shown to operators in the world, see [Missing NPCs](format/authoring.md#missing-npcs).

`/talkbox stats` and the [authoring tools](format/authoring.md) report more: unused speakers, sequences and bark sets, quests nothing offers, flags only set or only read, and nodes that end without `@end`.

## More formats

- [Markup (tags inside text)](format/markup.md)
- [Conditions, actions and expressions](format/logic.md)
- [Dialogue templates and parameters](format/templates.md)
- [Resumable conversations](format/resume.md)
- [Quests (stages, objectives, groups, bonuses, failure and timers, repeatable and daily quests, waypoints)](format/quests.md)
- [Trades](format/trades.md)
- [Sequences (cutscenes, actors)](format/sequences.md)
- [Barks](format/barks.md)
- [NPC behaviors (wander, patrol, schedules, follow and lead)](format/behaviors.md)
- [Respawning NPCs](format/respawning.md)
- [Mounts, pets, spells and curios (riding, dragons, Iron's Spells, Ars Nouveau, Better Combat, Create seats, Familiars, Waystones, Curios)](format/abilities.md)
- [Allies and battles (combat blocks, the ally action, battle files, structure battles, turning hostile, escaping, the Ender Dragon, commands)](format/battles.md)
- [Builds (putting up buildings from structure files)](format/builds.md)
- [Triggers (regions, item use, joins, deaths, advancements, flags and custom events)](format/triggers.md)
- [Relationships (affinity, tiers, gifts, factions, tier prices)](format/relationships.md)
- [Speakers and voices (resource pack)](format/speakers.md)
- [Scenes with several characters and player lines](format/scenes.md)
- [Conversation camera (close-up, over the shoulder, two-shot, wide, options, your own presets)](format/camera.md)
- [Player settings (client.json and the settings screen)](format/settings.md)
- [Styling guide (themes, fonts, portraits, icons; with an example pack)](format/styling.md)
- [Advancement criteria (talked to an NPC, reached a node, completed a quest, set a flag)](format/advancements.md)
- [Custom NPC models (Blockbench, resource pack)](format/models.md)
- [Gestures and text cues (NPC animations, actions inside a line)](format/gestures.md)
- [Toasts (items received, and the pack's own)](format/toasts.md)
- [Java API for other mods](api.md)
- [Permissions (nodes for commands and the wand, LuckPerms)](format/permissions.md)
- [Authoring tools (dev-mode file watcher, preview, lint, script and graph exports, stats, offline tool)](format/authoring.md)

