# Barks

Barks are short lines that float over an NPC's head: a greeting as you walk past, a grumble when you hit them, a remark about the rain or the diamond in your hand. They use the same conditions, actions and markup as dialogues, but they open no screen and move no camera.

- Schema for editor autocomplete: [`schema/bark.schema.json`](../../schema/bark.schema.json).
- Working example: [`examples/talkbox-example/data/example/talkbox/bark/brom/barks.json`](../../examples/talkbox-example/data/example/talkbox/bark/brom/barks.json).

## Where files go

```
data/<namespace>/talkbox/bark/<path>.json      bark sets
```

`data/example/talkbox/bark/brom/barks.json` is the bark set `example:brom/barks`. An NPC uses it through its `barks` field:

```json
{ "format": 1, "name": "Brom", "speaker": "example:brom", "barks": "example:brom/barks" }
```

Several NPCs may share one set. Memory (cooldowns, `once`, `max_per_day`) is kept per player and per bark, so a shared set also shares that memory.

## A bark set

```json
{
  "format": 1,
  "speaker": "example:brom",
  "global_cooldown": 6,
  "barks": [
    {
      "id": "greet_first",
      "trigger": { "type": "proximity", "radius": 6 },
      "priority": 10,
      "once": true,
      "lines": ["[wave]Oi![/wave] New face. Mind the anvil, it bites."]
    },
    {
      "id": "greet_repeat",
      "trigger": { "type": "proximity", "radius": 6 },
      "cooldown": 120,
      "lines": ["Back again, [player/]?", "[i]Hmph.[/i] You again."]
    }
  ]
}
```

| Field | Default | Meaning |
|---|---|---|
| `speaker` | the NPC's speaker | Speaker style (name, colors, voice blips) used for the bubble. |
| `global_cooldown` | `0` | Seconds the NPC stays quiet after any bark from this set. |
| `barks` | required | The list of barks. |

## A bark

| Field | Default | Meaning |
|---|---|---|
| `id` | made from its first line | Stable key. Memory is stored under `<set id>#<id>`, so give every bark an explicit `id`; renaming one, or rewording the first line of one without, resets its cooldowns. |
| `trigger` | none | One trigger or a list (see below). A bark without a trigger never plays (warning). |
| `if` | always | Condition, same syntax as dialogue conditions. |
| `priority` | `0` | Higher wins. |
| `weight` | `1` | Relative chance when several barks tie. |
| `lines` | required | One line or a list of variants (see below). |
| `cooldown` | `0` | Seconds before this bark can play again for the same player. |
| `once` | `false` | Plays at most once per player, ever. |
| `max_per_day` | `0` (unlimited) | Plays at most this many times per player per Minecraft day. |
| `audience` | `"player"` | `"player"`: only the player who triggered it sees it. `"nearby"` or `{ "type": "nearby", "radius": 16 }`: every player within the radius of the NPC sees it. |
| `duration` | `"auto"` | Seconds on screen (0.5 to 30), or `"auto"`: about 1.5 s plus 0.07 s per character, between 2 and 10 seconds. The bubble always stays until the text has finished typing. |
| `actions` | none | Server actions run when the bark plays, e.g. `{ "type": "talkbox:set_flag", "flag": "player.annoyed_brom" }`. Actions that wait (`talkbox:wait`) stop the list there. |
| `interrupt` | `false` | Ignores the NPC's rate limit and replaces whatever bubble is showing. Good for `hit`. |
| `style` | none | One or a list of `instant` (no typewriter), `shout` (bigger text), `whisper` (smaller, quieter), `no_voice` (no blips). |
| `speaker` | set speaker | Speaker for this bark only. |

### Lines

A line is a string or an object:

```json
{ "id": "watch_it", "text": "[shake]Oi![/shake] Watch it!", "mood": "angry" }
{ "id": "steel", "translate": "example.bark.brom.steel", "fallback": "Steel doesn't shape itself." }
```

| Field | Meaning |
|---|---|
| `text` or `translate` (+ `fallback`, `values`) | The text. All markup works: effects, colors, `[player/]`, `[npc/]`, `[var=npc.times_talked/]`. |
| `id` | Stable line key (made from the text when left out). |
| `mood` | Mood for the speaker's voice blips (and portrait-capable renderers). |
| `voice` | A [voice clip](speakers.md#voice-clips) played once instead of blips. |
| `weight` | Relative chance among the variants. |
| `if` | The variant is only used when this passes. |

Talkbox never plays the same variant twice in a row for a player when another one is available.

## Triggers

A trigger is a type name (`"hit"`) or an object with `type`. Radii are in blocks, at most 64.

| Type | Fields | Fires when |
|---|---|---|
| `proximity` | `radius` (6), `on`: `enter` (default) or `leave` | A player crosses the radius around the NPC. |
| `idle` | `radius` (8), `interval`: seconds or `[min, max]` (default `[30, 90]`) | Periodically while a player stays within the radius. With several idle barks the NPC uses the shortest interval of those in range; which line plays is chosen normally. |
| `hit` | none | A player hits the NPC: a melee hit, or a projectile the player shot or threw (arrow, trident, snowball, egg, potion…). Other damage the player causes indirectly, such as TNT they lit, also counts. |
| `item` | `item` (id or `#tag`, required), `mode`: `held`, `dropped` or `any` (default), `radius` (5) | A nearby player switches to holding a matching item, or drops one near the NPC. |
| `time` | `phase`: `dawn`, `day`, `dusk` or `night` (any if left out), `radius` (16) | The day phase changes while a player is nearby. |
| `weather` | `to`: `clear`, `rain` or `thunder` (any if left out), `radius` (16) | The weather changes while a player is nearby. |
| `quest` | `quest`, `state` (`active`, `completed`, `turned_in`, `failed`), `stage`, `radius` (16); all optional | A quest that involves this NPC (giver or turn-in) changes for a nearby player. |
| `dialogue_end` | `outcome` (one or a list of `finished`, `closed_by_player`, `ended_by_action`, `replaced`, `stopped`, `error`, `loop_guard`), `dialogue` | A conversation with this NPC ends. |
| `custom` | `event` (required), `radius` (16) | A command, script or other mod posts this event id. |
| `mymod:name` | `radius` (16) and the mod's own fields | Another mod adds it ([Java API](../api.md#bark-triggers)). Without that mod, the file does not load. |

Time, weather, quest, custom and other mods' events that are not aimed at one NPC go to the nearest NPC (within the radius) that has a matching bark.

## How a bark is chosen

When a trigger fires for an NPC, Talkbox looks at every bark in the set:

1. Drop barks whose trigger doesn't match, that are on cooldown, already played `once`, reached `max_per_day`, whose `if` fails, or that have no usable line.
2. Pick by `priority`, then **specificity** (conditions plus how exact the trigger is: an exact item beats a tag, a quest with a state beats any quest), then the bark this player saw **least recently**, then at random by `weight`. This is the same order dialogue entries use.

On top of that, NPCs don't spam:

- An NPC never barks while it is in a conversation with that player, and players in a conversation with it don't receive its barks.
- After a bark, the NPC waits until the bubble is gone, at least 3 seconds and at least the set's `global_cooldown`, before barking again (unless the next bark has `interrupt`).
- A player gets at most one bark every 2 seconds, from any NPC.
- Starting a conversation removes the NPC's bubble for that player.

The server picks the bark and resolves `[player/]`, `[npc/]` and `[var=…/]`; the client renders it with the speaker's style, a faster typewriter than dialogues, voice blips and a short fade and pop-in. Players can turn barks off, and reduced motion removes the pop-in and text effects.

## What the linter checks

- **Errors** (the set is skipped): invalid JSON or field types, unknown trigger types, bad radii, intervals or durations, duplicate bark or line ids, a bark without lines, bad markup in a line.
- **Warnings**: a bark without triggers, `cooldown` or `max_per_day` together with `once` (no effect), a bark that can never play because a higher-priority bark with no condition and no limits always takes the same trigger, unknown quests, dialogues or outcomes, an NPC whose `barks` points at a missing set, unknown fields.
- **Info**: a set no NPC uses, an idle bark without any limit, a zero weight, a bark without a speaker.
