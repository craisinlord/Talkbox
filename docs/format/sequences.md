# Sequences (cutscenes)

A **sequence** is a cutscene: several **tracks** of timed **steps** that run at the same time. One track can fly the camera, another can fade the screen and show a title card, and a third can make NPCs walk, gesture and talk.

- File location: `data/<namespace>/talkbox/sequence/<path>.json`. The file id is the sequence id, so `data/example/talkbox/sequence/intro_flyover.json` is `example:intro_flyover`.
- Schema for editor autocomplete: [`schema/sequence.schema.json`](../../schema/sequence.schema.json).
- Working example: [`examples/talkbox-example/data/example/talkbox/sequence/intro_flyover.json`](../../examples/talkbox-example/data/example/talkbox/sequence/intro_flyover.json).

Play a sequence from a dialogue with the target `@sequence:<id>` (in a choice's `goto` or a node's `then`). The conversation pauses while it plays and continues from that point when it ends or is skipped. A sequence can also be played on its own, outside any conversation, with `/talkbox sequence` or from [another mod](../api.md#sequence-steps).

```json
{
  "format": 1,
  "skippable": true,
  "hide_hud": true,
  "letterbox": { "size": 0.12 },
  "participants": { "brom": "example:brom" },
  "tracks": {
    "camera": [
      { "type": "camera_key", "position": { "relative_to": "brom", "offset": [8, 16, -12] }, "look_at": "brom" },
      { "type": "camera_key", "position": { "relative_to": "brom", "offset": [1.5, 2.2, -3] }, "look_at": "brom", "duration": 4 },
      { "type": "wait_for_tracks" },
      { "type": "camera_release" }
    ],
    "screen": [
      { "type": "fade", "from": 1, "to": 0, "duration": 1.5 },
      { "type": "title", "at": 0.5, "title": "[b]The Forge[/b]" }
    ],
    "story": [
      { "type": "npc_gesture", "at": 4, "npc": "brom", "gesture": "wave" },
      { "type": "line", "text": "The hammer rings before dawn in this village." }
    ]
  }
}
```

## Sequence fields

| Field | Default | Meaning |
|---|---|---|
| `format` | `1` | File format version. |
| `skippable` | `true` | `true`, `false`, or `"after_seen"` (skippable only once the player has finished it before). The server rule `allowSkipCutscenes` in `config/talkbox/talkbox.json` can forbid skipping everywhere. Players skip by **holding** the skip key for one second (default **Backspace**, rebindable in Controls as "Skip Cutscene (hold)"; a progress bar with the key name is shown while a skippable sequence plays). |
| `lock_player` | `true` | Freeze player movement while it plays. |
| `protect_player` | same as `lock_player` | While it plays and for 2 seconds after, nothing hurts the player and mobs neither target nor attack them. `/kill` and the void still work. Other players are not protected, and mobs may turn to them. Enemies of a running battle go back to the player afterwards. Set it to `false` for a sequence that is meant to hurt the player, for example with `/damage`. |
| `hide_hud` | `false` | Hide the HUD while it plays. |
| `letterbox` | `false` | Cinematic bars that slide in at the start: `true`, or `{ "size": 0.12 }` (fraction of the screen height per bar). |
| `participants` | none | Short names for the NPCs you use, mapped to NPC ids: `{ "brom": "example:brom" }`. Steps refer to NPCs by these names. When the sequence plays inside a conversation, the conversation's NPC entities are used. `player`, `world`, `structure` and `piece` are reserved. |
| `actors` | none | NPCs the sequence brings in for its length, see [Actors](#actors). |
| `tracks` | required | An object of named tracks. Each track is a list of steps. Tracks run in parallel. |

## Actors

A participant has to be nearby already. An actor is brought in: the sequence spawns it when it starts and removes it when it ends or is skipped. Use actors to gather a council, or to have a character step out of a portal.

```json
"actors": {
  "elder": { "npc": "example:elder", "at": { "relative_to": "player", "offset": [0, 0, -4] }, "arrive": "portal" },
  "guard": { "template": "example:guard", "at": { "relative_to": "elder", "offset": [2, 0, 0] }, "look_at": "elder", "if": { "type": "talkbox:flag", "flag": "player.guard_hired" } }
}
```

| Field | Default | Meaning |
|---|---|---|
| `npc` | | The real character. When it is already nearby, that entity is used. Otherwise a stand-in, a copy with its name, skin and dialogue, stands at `at`, and the NPC at home is hidden until the sequence ends, so there is never a second one walking around. |
| `template` | | An NPC file spawned as a fresh copy. Use it for extras. |
| `at` | | Where it stands: any [position](#positions), including `player`, structure positions and participants or actors listed before it. It is put on the ground. |
| `seat` | | Where it sits, instead of `at`. See [Seated actors](#seated-actors). |
| `pose` | none | A pose it holds for the scene: `stand`, `sit`, `lean`, `arms_crossed`, `kneel` or `sleep`. An actor on a `seat` sits. |
| `look_at` | the player | What it faces when it appears. |
| `if` | none | A condition; when false, the actor stays away and steps that use it are left out. |
| `arrive` | `instant` | `instant`, `portal` (portal particles and a sound), or `waystone` (it steps out beside the nearest waystone and walks over; needs Waystones). |
| `leave` | its `arrive` | The effect it vanishes with when the sequence ends. |
| `mount` | none | A mob it rides, as in an NPC's [`mount`](abilities.md#mounts). Not with `seat`. |

Each actor needs exactly one of `npc` and `template`, and exactly one of `at` and `seat`. Steps use an actor's name like a participant's. At most 24 actors. They cost nothing until the sequence plays: they are spawned when it starts and removed when it ends, and while it plays each is one more NPC entity, with no behaviour of its own, so a 24-seat council costs about what 24 NPCs standing in a village do, for the length of the scene. Actors are never saved, so a restart mid-sequence leaves nobody behind, and the hidden NPC at home comes back. An `npc` actor that is away in a [battle](battles.md) is left out. Actors, seats, poses and `dialogue` steps work the same on every version (1.20.1, 1.21.1 and 26.x).

### Seated actors

An actor with a `seat` is put on the stair, bottom slab or seat block (a Create seat, or any block from a quarter to three quarters of a block high) nearest that spot, within one block, and sits there. Without such a block it sits on the ground at the spot. A `pose` without a `seat` holds that pose where the actor stands.

```json
"actors": {
  "craisin": { "npc": "pack:craisin", "seat": { "relative_to": "piece", "piece": "integrated_stronghold:dining_hall/dining_hall", "offset": [-0.5, -16.5, 20.5] } },
  "kaelen": { "npc": "pack:kaelen", "seat": { "relative_to": "piece", "piece": "integrated_stronghold:dining_hall/dining_hall", "offset": [-4.5, -16.5, 9.5] }, "look_at": "craisin", "if": { "type": "talkbox:flag", "flag": "player.guild.tavern" } }
}
```

- An `npc` actor with a `pose` or a `seat` always comes as a stand-in, even when the real NPC is nearby; the real one is hidden until the sequence ends, so its own schedule can't make it get up mid-scene.
- The [`npc_pose`](#world-run-on-the-server) step changes a pose mid-scene, for example to have the table stand at the end. An actor told to `stand` on a Create seat gets off it.
- A disguised NPC (`appearance.entity_type`) has no poses: it stands, and the linter warns.

## Timing

Each step in a track starts when the previous step has **finished** (its `duration`). Use these to change that:

- `"at": 2.5` starts the step 2.5 seconds after the track started (or after the last wait on that track ended). Later steps without `at` follow on from it.
- `"async": true` starts the next step at the same time as this one instead of waiting for it to finish.
- A `wait` step with `seconds` leaves a gap.

Steps that **wait for something** (a `wait` with `until`, a `line` with `wait_for_input`, an `npc_move` with `wait`, `wait_for_tracks`) pause only their own track. Times after them count from the moment the wait ended.

The sequence ends when every track has finished. If the last camera step is not `camera_release`, the camera is released automatically at the end (the linter notes this).

## Positions

Wherever a step takes a position (`position`, `to`, `target`, `look_at`):

| Form | Meaning |
|---|---|
| `[x, y, z]` | World coordinates. |
| `"player"` | The player's feet. |
| `"brom"` | A participant's feet. |
| `{ "relative_to": "brom", "offset": [0, 3, -5] }` | An offset from `"world"`, `"player"` or a participant. Offsets are in world axes (x east, y up, z south). |
| `"structure"` | The center of the structure the player is standing in. |
| `{ "relative_to": "structure", "structure": "example:village", "offset": [0, 30, -1.5], "scale": "footprint" }` | An offset from a structure's center that turns with the structure. See below. |
| `"piece"` | The center of the structure piece (the room) the player is standing in. |
| `{ "relative_to": "piece", "offset": [0, 3, -6] }` | An offset from a piece's center that turns with the piece. See [Piece positions](#piece-positions). |

For `look_at` and `npc_look`'s `target`, a bare `"player"` or participant name aims at eye height (1.62 blocks up). Positions relative to an NPC follow that NPC as it moves.

### Structure positions

Generated structures have no fixed coordinates and can be rotated, so a shot of a whole village can't use world offsets. `"relative_to": "structure"` frames the structure the player is standing in when the sequence starts:

| Field | Default | Meaning |
|---|---|---|
| `structure` | any | A structure id or `#tag`. Without it, the smallest structure around the player. |
| `offset` | `[0, 0, 0]` | From the center of the structure's bounding box, in the structure's own axes: x and z turn with the structure's start piece, so `[0, 0, -10]` is always the same side of the building, whichever way it generated. y is up. |
| `scale` | `blocks` | `blocks`: the offset is in blocks. `size`: each axis counts in half-sizes of the box, so `[1.5, 0, 0]` is half a box-width beyond its edge. `footprint`: x and z count in half-sizes, y stays in blocks, which suits flyovers of villages whose boxes reach underground. |

The structure is found once per run, so every key of a flyover uses the same frame. If the player isn't in a matching structure, the sequence logs a warning and frames a 32 by 32 area around the player.

A flyover of a village, half way round at an even speed, with [`camera_orbit`](#camera-orbit):

```json
{ "type": "camera_orbit", "around": { "relative_to": "structure", "scale": "footprint" }, "radius": 1.4, "from": -90, "to": 90, "height": [32, 22], "duration": 8 }
```

### Piece positions

In a jigsaw structure the rooms move between seeds, so a shot of one room can't use an offset from the whole structure. `"relative_to": "piece"` frames a single piece, the way `structure` frames the whole thing:

| Field | Default | Meaning |
|---|---|---|
| `piece` | the player's piece | A template id, or a prefix ending in `*`: the nearest piece with that template in the structures around the player. Without it, the smallest piece the player is standing in, which for a sequence started by a [piece region](triggers.md#regions-in-structure-pieces) is the room the trigger fired in. |
| `offset` | `[0, 0, 0]` | From the center of the piece's bounding box, in the piece's own axes (the template's axes, as saved): x and z turn with the piece's rotation. y is up. |
| `scale` | `blocks` | As for `structure`: `blocks`, `size` or `footprint`, in half-sizes of the piece's box. |

The piece is found once per run, when the sequence first needs it. If there is none, the sequence logs a warning and frames the player. `/talkbox regions` prints the piece you stand in and your offset from its center, in the same axes as `offset`.

```json
{ "type": "camera_key", "position": { "relative_to": "piece", "offset": [0, 3, -6] }, "look_at": { "relative_to": "piece", "offset": [0, 1, 0] }, "duration": 3 }
```

### Camera orbit

`camera_orbit` moves the camera along an arc around `around`, always facing it (or `look_at`). The angle changes at one steady rate and the whole move eases once, so there are no speed changes partway, which a chain of `camera_key`s can't avoid.

| Field | Default | Meaning |
|---|---|---|
| `around` | required | The center: any position. With a structure anchor, the radius and the angles follow the structure's size and rotation. |
| `radius` | `8` | Distance from the center, or `[x, z]`. In blocks, or in half-sizes when `around` uses `"scale": "size"` or `"footprint"`. |
| `from`, `to` | `0`, `360` | Angles in degrees. `0` is the `-z` side (for a structure, its own `-z` side), `90` the `+x` side. `to` smaller than `from` circles the other way. |
| `height` | `0` | Blocks above the center, or `[start, end]` to rise or sink during the move. |
| `look_at` | `around` | What the camera faces. |
| `fov` | unchanged | Field of view to blend to. |
| `duration` | `8` | Seconds. |
| `easing` | `ease_in_out` | One easing for the whole arc. |

The camera cuts to the start of the arc unless a `camera_key` right before it ends there. A `camera_key` right after it continues from the end of the arc.

## Step types

Every step has `type`, and may have `at` and `async`.

### Camera

| Type | Fields |
|---|---|
| `camera_key` | `position` **or** a [`shot`](#shots) (one is required); with `position` also `look_at` **or** `yaw`/`pitch` (degrees, Minecraft convention); `fov`; `roll` (tilt in degrees, -180 to 180, positive tips the camera clockwise; default `0`); `duration` (seconds to travel from the previous key, `0` = cut, default `0`); `easing` (`linear`, `ease_in`, `ease_out`, `ease_in_out`, `smooth`; default `ease_in_out`); `path` (`spline` default, or `linear`). |
| `camera_orbit` | Circles the camera around a point at an even speed. See [Camera orbit](#camera-orbit). |
| `camera_release` | Gives the camera back to the player. If the sequence has a letterbox and nothing changes it after the last `camera_release`, the bars slide out over 0.7 s from that moment, so leave the sequence running that long after it. |

The first key moves from wherever the camera is when it starts. Back-to-back keys with `"path": "spline"` form one smooth curve through all their positions. Keys without `look_at` or angles keep the previous viewing direction; keys without `fov` keep the previous FOV. `roll` counts for its own key only and is blended between keys.

#### Shots

A `camera_key` can name a [camera preset](camera.md#presets) instead of a position:

```json
{ "type": "camera_key", "shot": "over_shoulder", "of": "brom", "with": "ann", "duration": 2 }
```

This looks over Ann's shoulder at Brom.

| Field | Default | Meaning |
|---|---|---|
| `shot` | none | A preset id: any built-in one except `default` and `none`, or a [JSON preset](camera.md#your-own-presets). Without a namespace it means `talkbox`. |
| `of` | required | Who is framed: a participant, `"player"` or a position, as for `look_at`. Takes the NPC's part in the preset. |
| `with` | `"player"` | The other one, in the same forms. Takes the player's part in the preset. Must differ from `of`. |
| `side` | none | `left` or `right`: the side to try first. |
| `zoom` | `1` | 0.5 to 4; `2` shows everything twice as large. |
| `distance` | `1` | 0.25 to 4; multiplies the preset's distance. |
| `height` | `0` | -4 to 4; blocks the camera is raised or lowered. |

- `fov`, `roll`, `duration`, `easing` and `path` work as on other keys, except that a shot without `fov` uses the player's normal FOV, changed by the shot's zoom.
- `shot` cannot be combined with `position`, `look_at`, `yaw` or `pitch`.
- A [JSON preset](camera.md#your-own-presets) keeps its own `fov` and `roll` unless the key has them. Its `duration` and `ease` are not used in cutscenes.
- The shot follows `of` and `with` while they move.
- A blocked shot uses the other side or moves closer. It does not fall back to the player's eyes.
- Presets that only turn the player's view (presets from Java mods, and JSON presets based on `default` without a `position`) are replaced by `over_shoulder`.

### Screen

| Type | Fields |
|---|---|
| `fade` | `color` (`"#RRGGBB"`, `"black"`, `"white"`; default black), `from` (0–1; omit to continue from the current fade), `to` (default `1`), `duration` (default `1`), `easing` (default `linear`). Fade in from black: `"from": 1, "to": 0`. Fade out: `"to": 1`. |
| `flash` | `color` (default white), `duration` (default `0.3`). |
| `shake` | `amplitude` in degrees (default `1`), `duration` (default `0.5`). Fades out over its duration. |
| `title` | `title` (markup or `{ "translate": key, "fallback": text }`, required), `subtitle` (the same), `fade_in` (0.5), `hold` (2), `fade_out` (0.5). The step lasts the sum of the three. |
| `letterbox` | `enabled` (default `true`), `size` (default `0.12`), `duration` of the slide (default `0.5`). |

### Dialogue

| Type | Fields |
|---|---|
| `line` | `text` (markup, or `{ "translate": key, "fallback": text }`), `speaker` (speaker id, default `talkbox:narrator`), `display` (`subtitle` bar at the bottom, or `box` for the dialogue box), `duration` (default: a reading time from the length, at least 2 s), `wait_for_input` (keep the line up and pause the track until the player presses the "Advance Dialogue" key, default **Enter**, rebindable in Controls; a "Press ... to continue" hint shows the bound key), `timeout` (with `wait_for_input`, continue anyway after this many seconds; `0` waits forever). Markup like `[player/]` works. |

| `dialogue` | `dialogue` (a dialogue id, required), `node` (start node; default: the dialogue's own start), `speaker` (a participant or actor; the conversation's main NPC). Opens a real conversation in the middle of the scene; see [Conversations inside a sequence](#conversations-inside-a-sequence). |

### World (run on the server)

| Type | Fields |
|---|---|
| `npc_move` | `npc`, `to`, `speed` (multiplier, default `1`), `wait` (pause the track until the NPC arrives; default `true`), `timeout` (default `10`). |
| `npc_look` | `npc`, `target`. |
| `npc_gesture` | `npc`, `gesture` (`wave`, `nod`, `shake_head`, `point`, `shrug`, …; see [gestures](gestures.md)), `duration` (seconds; default: the gesture's own length). |
| `npc_pose` | `npc`, `pose` (`stand`, `sit`, `lean`, `arms_crossed`, `kneel` or `sleep`). Talkbox NPCs only. Works on participants and actors; when the sequence ends or is skipped, participants go back to the pose they had before it. |
| `npc_emote` | `npc`, `emote` (`!`, `?`, `heart`, …; see [emotes](../FORMAT.md#46-emotes)), `duration` (seconds, default `2`). Works on Talkbox NPCs, bound entities and bound blocks. |
| `particles` | `particle` (id), `position`, `count` (default `1`), `spread` (`[x, y, z]`), `speed`. |
| `sound` | `sound` (id), `position` (default: the player), `volume`, `pitch`. |
| `music` | `mode` (`play` default, `stop`, `fade`), `track` (a sound event id, required for `play`), `fade` (seconds: fade-in for `play`, fade-out for `stop`/`fade`; `fade` defaults to 1 s when `0`), `volume` (`0` to `1`, scaled by the player's music volume). Plays as a Talkbox music track on the client: vanilla background music is paused while it plays and comes back on its own afterwards. A `stop`/`fade` with a `track` only stops that track. The track always fades out over 1 s when the sequence ends or is skipped (and stops at once on disconnect), and dialogue music (`[music=…]`) that was playing before resumes. |
| `npc_mount`, `npc_dismount`, `npc_fly`, `npc_circle`, `npc_cast`, `npc_board` | Riding, flying, spells and Create seats. See [Mounts, pets, spells and curios](abilities.md#sequence-steps). |
| `run_actions` | `actions` (any Talkbox actions, same as in dialogues), `on_skip` (`run` default, or `skip`). |

### Conversations inside a sequence

A `dialogue` step opens a conversation the player clicks through while the scene goes on around it:

```json
"actors": {
  "craisin": { "npc": "pack:craisin", "seat": { "relative_to": "piece", "piece": "integrated_stronghold:dining_hall/dining_hall", "offset": [-0.5, -16.5, 20.5] } },
  "kaelen":  { "npc": "pack:kaelen",  "seat": { "relative_to": "piece", "piece": "integrated_stronghold:dining_hall/dining_hall", "offset": [-4.5, -16.5, 9.5] }, "if": { "type": "talkbox:flag", "flag": "player.guild.tavern" } }
},
"tracks": {
  "talk": [
    { "type": "dialogue", "dialogue": "pack:council/main", "node": "open", "speaker": "craisin" },
    { "type": "npc_pose", "npc": "kaelen", "pose": "stand" }
  ]
}
```

- **The track waits.** The step's own track pauses until the conversation ends (`@end`, an `end` action, or the player closing it). Other tracks keep playing, so heads can turn and music can change while the player reads.
- **The cast is the scene.** Every participant and every actor that came becomes part of the conversation's cast, so a line whose `speaker` is an NPC id is spoken by that actor's stand-in (or the real NPC). Actors left out by their `if` are not there; give their lines the same condition so they are skipped. The dialogue's own `cast` limit of 8 does not apply: up to 24 actors join.
- **`speaker`** is the main NPC: the one the dialogue's lines default to and the one its conditions and actions mean by "this NPC". If it is an actor left out by its `if`, the conversation opens without a main NPC and a warning is logged.
- **Everything works as in any dialogue**: conditions, choices, actions, `@end`, `goto`.
- **Camera.** The sequence keeps the camera. The conversation uses the `none` camera, unless the dialogue sets its own `camera`, which then takes over while it is open. A conversation opened by a sequence never pauses a singleplayer world.
- **Skipping** closes the conversation at once. Its remaining lines, choices and actions do not run; then the rest of the sequence is skipped as usual.
- A sequence played from inside a conversation (the `@sequence` action) cannot open another one: the step is left out with a warning and its track goes on. The same happens if the dialogue fails to open.

### Control

| Type | Fields |
|---|---|
| `wait` | `seconds`, **or** `until` (an event id) with an optional `timeout` (seconds, `0` = forever). An event counts once the track has reached the wait, or while the waiting step right before it (such as a `dialogue`) is still open. |
| `wait_for_tracks` | `tracks` (a name or list; omit to wait for every other track). |

### Steps from other mods

A type with a namespace, such as `mymod:meteor`, is added by [another mod](../api.md#sequence-steps). Besides `at`, `async` and the mod's own fields, it takes:

| Field | Default | Meaning |
|---|---|---|
| `timeout` | `0` | For a step that waits: continue anyway after this many seconds, `0` waits forever. |
| `if_missing` | none | `"skip"` leaves the step out when its mod is not installed. Without it, the sequence does not load then. |

## Skipping

When the player skips:

- NPCs that are walking, or still have walks ahead of them, are placed at their destinations.
- Remaining `npc_look` and `npc_pose` steps are applied, so the world ends in the same state as if the sequence had played out. Remaining `music` steps are dropped, since sequence music stops when the sequence ends anyway.
- Remaining `run_actions` run unless they have `"on_skip": "skip"`. Use `skip` for purely decorative actions, and keep the default `run` for anything the story depends on (flags, items, quest changes).
- Gestures, emotes, particles, sounds and all screen and camera effects are dropped.
- An open `dialogue` is closed without running its actions; remaining `dialogue` steps are dropped.
- Steps from other mods decide for themselves what is left of them.

When the player leaves or the server stops during a sequence, it ends as if it was skipped, even if `skippable` is `false`, so its remaining `run_actions` are not lost. An NPC that also plays in another player's running sequence is left where it is. The sequence is not skipped when that would pass something the player still has to do: a `wait` with `until` and no `timeout` that is followed by actions, or a `dialogue` that is open or still to come. It is also not skipped while the player is dead. It then ends without its remaining actions. If a trigger started it, it plays again from the beginning shortly after the player is back (and alive), without the trigger's `actions` and without the `run_actions` and finished `dialogue` steps that already ran, even if the trigger is `once`. A `wait` with `until` that was already passed is not waited for again, and one without a `timeout` is given up after 60 seconds, because its event may have come while the player was away. A sequence played from a conversation follows the skip rules above, except that being dead does not matter; if it cannot be skipped, it just ends with the conversation.

## Accessibility

Players' client settings always win:

- **Disable shake and wave**: no screen shake and no flashes, and the camera stays level (`roll` is ignored).
- **Disable camera motion**: camera keys cut straight to their position instead of moving.
- **Disable FOV change**: `fov` and the `zoom` of shots are ignored.

## What the linter checks

| Problem | Severity |
|---|---|
| A step uses a participant that is not declared under `participants` or `actors` | error |
| A participant points at an unknown NPC id | warning |
| An actor points at an unknown NPC id; an actor placed relative to an actor listed after it, or to itself | error |
| An actor without exactly one of `npc` and `template`; without exactly one of `at` and `seat`; an actor named `player`, `world` or like a participant; more than 24 actors; an unknown `pose`, or a `seat` with a `pose` other than `sit` | error |
| A `pose`, `seat` or `npc_pose` on an NPC without poses (disguised, or auto-bound to another entity type) | warning |
| An actor with both `mount` and `seat`; an `npc_mount` without `mount` on an NPC with none in its file or actor entry; a `spell` and `glyphs` together, or neither, in `npc_cast` | error |
| `npc_fly`, `npc_circle` or `npc_dismount` on an NPC that never gets a mount; an actor with both `mount` and `pose` | warning |
| `arrive: waystone` or a spell without its mod installed | info |
| A `dialogue` step with an unknown dialogue id, or a `node` the dialogue does not have | error |
| A negative `at` or duration | error |
| A `camera_key` with neither `position` nor `shot`, or with both; a `shot` without `of`, or with the same `of` and `with`; shot fields without a `shot`; `default`, `none` or an unknown built-in preset as a `shot`; a shot option or `roll` out of its range | error |
| `wait_for_tracks` names an unknown track or its own track | error |
| Tracks wait for each other in a cycle | error |
| Two camera keys on the same track overlap in time | warning |
| `async` on a step that waits | warning |
| Unknown step type, easing, or field | error (unknown field: warning) |
| Bad markup in a `title`, `subtitle` or `line` | error / warning |
| The sequence does not end with `camera_release` | info (released automatically) |
| `@sequence:` in a dialogue points at an unknown sequence | error |
