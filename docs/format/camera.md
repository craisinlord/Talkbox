# Conversation camera

How the view is framed while a player talks to an NPC. For cutscenes with free camera paths, see [Sequences](sequences.md).

```json
{ "format": 1, "camera": "over_shoulder", "nodes": { } }
```

```
[camera=two_shot/]So here we are. [camera=face duration=0 zoom=1.3/]Tell me the truth.
```

## Presets

| Preset | What the player sees |
|---|---|
| `default` | Their own eyes, turned to the NPC, with a small zoom. |
| `face` | Close to the NPC's face. The distance follows the NPC's size. |
| `extreme_close` | Very close to the NPC's eyes, zoomed in 1.4 times. |
| `player_face` | Close to the player's own face, slightly from the side. |
| `over_shoulder` | From behind the player's shoulder, the player at one side and the NPC in the middle. |
| `reverse` | From behind the NPC's shoulder, looking at the player. Stays on the same side of the two as `over_shoulder`. |
| `two_shot` | From the side, player and NPC both in frame. |
| `wide` | Like `two_shot` from 5 to 16 blocks away and higher up. Shows the place. |
| `low_angle` | From below at the side, looking up at the NPC. |
| `high_angle` | From above, looking down at the NPC. |
| `none` | The camera is not touched. |
| `auto` | A director that picks the shot for every line, see [Auto](#auto). |

Ids without a namespace mean `talkbox`. A pack can add [presets of its own](#your-own-presets), and other mods can add them with the [Java API](../api.md#camera-presets).

- `camera` on a dialogue counts for the dialogue the conversation starts with. It is a plain id; for options, write a preset of your own.
- `[camera=…/]` changes the preset when the text reaches it, until the next tag. `duration` is the time of the move in seconds (`0` is a cut, default 0.5), `ease` is `linear`, `ease_in`, `ease_out`, `ease_in_out` or `smooth`.
- `[camera=none/]` inside a line leaves the camera where it is and stops further moves. `[camera=default/]` returns to the player's own eyes.
- In a [scene](scenes.md) the preset and its options stay and frame whoever speaks.
- A conversation with a bound block or without an NPC has no camera until an NPC from its `cast` speaks.

## Auto

With `"camera": "auto"` the camera follows the conversation instead of holding one shot all the way:

- The first line is a `two_shot` that settles in.
- A shot holds for three lines, then glides (1.4 s) to the next of `over_shoulder`, `two_shot` and `face`.
- A short line ending in `!` cuts straight to `low_angle`.
- While the player chooses a reply, the camera glides to `reverse`, looking at the player over the NPC's shoulder. The next line glides back to the shot from before the reply.
- A hand-in settles on `over_shoulder`.

A `[camera=…/]` tag in a line still wins for that line. The camera stays on one side of the two all conversation, so cuts never flip the picture.

## Options

A `[camera=…/]` tag can change its preset:

```
[camera=low_angle side=left roll=8 distance=1.5/]Who goes there?
```

| Option | Values | Effect |
|---|---|---|
| `side` | `left`, `right` | The side to try first. The other one is used when it is blocked. |
| `zoom` | 0.5 to 4 | `1` is normal, `2` shows everything twice as large. Changes the field of view. |
| `distance` | 0.25 to 4 | Multiplies the preset's distance. |
| `height` | -4 to 4 | Blocks the camera is raised or lowered. It still looks at its subject. |
| `roll` | -45 to 45 | Tilts the picture (a Dutch tilt), in degrees. Positive tips the camera clockwise. |

- Options last until the next `[camera=…/]` tag.
- `default` and presets from Java mods only take `zoom` and `roll`.
- `face` and `extreme_close` have no side.

## Walls and tight rooms

The camera does not go through blocks. Presets with a side start on the player's right, or on the `side` you name, and use the other side when that one is blocked. Once on a side they stay there when the preset or speaker changes, as long as there is room. Presets with their own `position` start where it says. When there is no room, or a two-shot would have to be more than 9 blocks away, the view is the same as `default`. A camera that becomes blocked looks for a better place once a second.

## Your own presets

A preset is a JSON file in a **resource pack**:

```
assets/<namespace>/talkbox/cameras/<path>.json     camera presets
```

`assets/mypack/talkbox/cameras/tense.json` is the preset `mypack:tense`. Use it like a built-in one: `[camera=mypack:tense/]`, `"camera": "mypack:tense"`, or as a [shot in a cutscene](sequences.md#shots).

- Schema for editor autocomplete: [`schema/camera.schema.json`](../../schema/camera.schema.json).
- Working example: [`tilted.json`](../../examples/talkbox-styling/assets/styling/talkbox/cameras/tilted.json), used by Ivy in [`examples/talkbox-styling`](../../examples/talkbox-styling/).

One way is to take another preset and add options:

```json
{ "format": 1, "base": "over_shoulder", "side": "left", "zoom": 1.3, "duration": 1.5, "ease": "smooth" }
```

The other is to choose the place of the camera:

```json
{
  "format": 1,
  "position": { "from": "npc", "offset": [1.5, 0.6, -2] },
  "look_at": "npc",
  "roll": 5
}
```

This camera is 1.5 blocks to the right of the NPC's eyes, 0.6 above them and 2 blocks closer to the player.

| Field | Default | Meaning |
|---|---|---|
| `format` | required | `1`. |
| `base` | `default` | The preset to start from: a built-in one except `none`, another JSON preset, or one from a Java mod. Without a namespace it means `talkbox`. |
| `position` | none | Where the camera is, see below. With it, only the options of `base` count. |
| `look_at` | `npc` | `npc`, `player` or `middle`. Only with `position`, otherwise an error. |
| `mirror` | `true` | Use the mirrored place on the other side when this one is blocked. Only with `position`, otherwise an error. |
| `side`, `zoom`, `distance`, `height`, `roll` | none | As in the tag, with the same ranges. See [Options](#options). |
| `fov` | none | A fixed field of view in degrees, 10 to 150. `zoom` is applied to it. |
| `duration` | none | Seconds of the move to this preset, 0 to 60. `0` is a cut. |
| `ease` | none | `linear`, `ease_in`, `ease_out`, `ease_in_out` or `smooth`. |

| In `position` | Default | Meaning |
|---|---|---|
| `from` | `npc` | What the offset counts from: the eyes of the `npc` or the `player`, or the `middle` between both pairs of eyes. |
| `offset` | required | `[right, up, forward]` in blocks. Right and forward are as the player sees them while looking at the NPC. At most 32 blocks. `distance` multiplies it, `height` is added, and `"side": "left"` starts at the mirrored place. |

Options of `base`, the preset and the tag work together:

| Option | Result |
|---|---|
| `zoom`, `distance` | Multiplied, and kept in their range. |
| `height`, `roll` | Added, and kept in their range. |
| `side`, `fov`, `duration`, `ease` | The outermost one counts: the tag, then the preset, then its `base`. |

With `"roll": 10` in the preset, `[camera=mypack:tense roll=-4/]` tilts by 6 degrees.

- Built-in presets cannot be replaced.
- A file with an unknown `base`, or with presets that are each other's `base`, is an error and is not loaded. Unknown fields are warnings. Problems are written to the log; press **F3+T** after a change.
- Presets are loaded by the player's game, so the server cannot check them. A misspelled id in `talkbox` or in the namespace of a mod that adds presets is a lint warning. Any other misspelled id is only reported in the player's log. In both cases the default camera is used.

## The player

While the camera is away from their eyes, the player sees their own character, turned to the NPC. After the conversation the view eases back to where they were looking before.

Player settings:

- **Disable camera motion** turns all of this off.
- **Disable FOV change** keeps the field of view: `zoom` and `fov` are ignored. The camera still moves.
- **Disable shake and wave** keeps the camera level (`roll` is ignored) and makes moves without a `duration` twice as long.
