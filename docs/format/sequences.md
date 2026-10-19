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
| `hide_hud` | `false` | Hide the HUD while it plays. |
| `letterbox` | `false` | Cinematic bars that slide in at the start: `true`, or `{ "size": 0.12 }` (fraction of the screen height per bar). |
| `participants` | none | Short names for the NPCs you use, mapped to NPC ids: `{ "brom": "example:brom" }`. Steps refer to NPCs by these names. When the sequence plays inside a conversation, the conversation's NPC entities are used. `player` and `world` are reserved. |
| `tracks` | required | An object of named tracks. Each track is a list of steps. Tracks run in parallel. |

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

For `look_at` and `npc_look`'s `target`, a bare `"player"` or participant name aims at eye height (1.62 blocks up). Positions relative to an NPC follow that NPC as it moves.

## Step types

Every step has `type`, and may have `at` and `async`.

### Camera

| Type | Fields |
|---|---|
| `camera_key` | `position` **or** a [`shot`](#shots) (one is required); with `position` also `look_at` **or** `yaw`/`pitch` (degrees, Minecraft convention); `fov`; `roll` (tilt in degrees, -180 to 180, positive tips the camera clockwise; default `0`); `duration` (seconds to travel from the previous key, `0` = cut, default `0`); `easing` (`linear`, `ease_in`, `ease_out`, `ease_in_out`, `smooth`; default `ease_in_out`); `path` (`spline` default, or `linear`). |
| `camera_release` | Gives the camera back to the player. |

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

### World (run on the server)

| Type | Fields |
|---|---|
| `npc_move` | `npc`, `to`, `speed` (multiplier, default `1`), `wait` (pause the track until the NPC arrives; default `true`), `timeout` (default `10`). |
| `npc_look` | `npc`, `target`. |
| `npc_gesture` | `npc`, `gesture` (`wave`, `nod`, `shake_head`, `point`, `shrug`, …; see [gestures](gestures.md)), `duration` (seconds; default: the gesture's own length). |
| `npc_emote` | `npc`, `emote` (`!`, `?`, `heart`, …; see [emotes](../FORMAT.md#46-emotes)), `duration` (seconds, default `2`). Works on Talkbox NPCs, bound entities and bound blocks. |
| `particles` | `particle` (id), `position`, `count` (default `1`), `spread` (`[x, y, z]`), `speed`. |
| `sound` | `sound` (id), `position` (default: the player), `volume`, `pitch`. |
| `music` | `mode` (`play` default, `stop`, `fade`), `track` (a sound event id, required for `play`), `fade` (seconds: fade-in for `play`, fade-out for `stop`/`fade`; `fade` defaults to 1 s when `0`), `volume` (`0` to `1`, scaled by the player's music volume). Plays as a Talkbox music track on the client: vanilla background music is paused while it plays and comes back on its own afterwards. A `stop`/`fade` with a `track` only stops that track. The track always fades out over 1 s when the sequence ends or is skipped (and stops at once on disconnect), and dialogue music (`[music=…]`) that was playing before resumes. |
| `run_actions` | `actions` (any Talkbox actions, same as in dialogues), `on_skip` (`run` default, or `skip`). |

### Control

| Type | Fields |
|---|---|
| `wait` | `seconds`, **or** `until` (an event id) with an optional `timeout` (seconds, `0` = forever). An event only counts once the track has reached the wait. |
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
- Remaining `npc_look` steps are applied, so the world ends in the same state as if the sequence had played out. Remaining `music` steps are dropped, since sequence music stops when the sequence ends anyway.
- Remaining `run_actions` run unless they have `"on_skip": "skip"`. Use `skip` for purely decorative actions, and keep the default `run` for anything the story depends on (flags, items, quest changes).
- Gestures, emotes, particles, sounds and all screen and camera effects are dropped.
- Steps from other mods decide for themselves what is left of them.

## Accessibility

Players' client settings always win:

- **Disable shake and wave**: no screen shake and no flashes, and the camera stays level (`roll` is ignored).
- **Disable camera motion**: camera keys cut straight to their position instead of moving.
- **Disable FOV change**: `fov` and the `zoom` of shots are ignored.

## What the linter checks

| Problem | Severity |
|---|---|
| A step uses a participant that is not declared under `participants` | error |
| A participant points at an unknown NPC id | warning |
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
