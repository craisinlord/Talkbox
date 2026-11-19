# Gestures and text cues

A **gesture** is a short animation of an NPC: a wave, a nod, a shrug. A **text cue** is a tag in a line that does something when the text reaches it: plays a gesture, shows an emote or runs an action.

```json
"lines": [
  "Ah, it's you![gesture=wave/] Come in, come in.",
  "The bridge?[gesture=shake_head/] Gone.[pause=0.5/][emote=sweat/] Washed away.",
  "Here, take this.[gesture=offer/][action=talkbox:give_item item=bread count=3/] You look hungry."
]
```

## Built-in gestures

| Gesture | Also accepted | Seconds | What it looks like |
|---|---|---|---|
| `wave` | `hello`, `goodbye` | 2.2 | right arm up, waving |
| `nod` | `yes`, `agree` | 1.05 | head down and up |
| `shake_head` | `no`, `disagree` | 1.4 | head from side to side |
| `point` | | 1.9 | right arm straight ahead |
| `shrug` | | 1.5 | both arms out, shoulders up |
| `bow` | | 2.0 | upper body forward, one arm across |
| `clap` | `applaud` | 2.4 | hands together in front |
| `cheer` | `celebrate` | 2.4 | both arms up |
| `salute` | | 1.9 | right hand to the brow |
| `think` | `ponder` | 3.0 | hand to the chin |
| `facepalm` | | 2.2 | hand to the face, head down |
| `beckon` | | 2.0 | "come here" with the right arm |
| `laugh` | | 2.2 | hands on the belly, shaking |
| `sigh` | | 2.1 | shoulders up, then down with the head |
| `startled` | `flinch` | 1.1 | quick jerk back, arms up |
| `offer` | `give` | 1.9 | right arm held out |
| `shake_fist` | `threaten` | 1.9 | raised fist, shaking |
| `cry` | | 2.8 | hands to the face, sobbing |
| `cross_arms` | | 2.6 | arms crossed for a moment |

`none` (or `stop`) ends the running gesture. Names ignore case and may carry a `talkbox:` prefix. An unknown name without a namespace is a warning when the pack loads and shows nothing. Names with a namespace, like `mypack:jig`, are [gestures of your own](#your-own-gestures).

Try one with `/talkbox gesture <entity> <name> [seconds]`, for example `/talkbox gesture @e[tag=brom,limit=1] wave`. It needs the permission `talkbox.command.preview`.

## Where to use them

| Place | How |
|---|---|
| In a line | `[gesture=wave/]`, or `[gesture=wave duration=4/]` |
| As an action | `{ "type": "talkbox:gesture", "gesture": "wave", "duration": 4 }` |
| In a cutscene | `{ "type": "npc_gesture", "npc": "brom", "gesture": "wave", "duration": 4 }` |

- `duration` is in seconds (up to 60). Without it the gesture takes its own time. With a longer one, waving keeps waving and pointing holds. A gesture is never shorter than its blend in and out.
- A new gesture blends over the running one.
- Gestures play over every pose (`sit`, `kneel`, `arms_crossed`, …) and go back to it. A sleeping NPC does not gesture.
- They run on real time, so they also play while single-player is paused by a conversation.
- Everyone within 48 blocks who can see the NPC sees the gesture.
- They are made for the Talkbox humanoid. An NPC with a [custom model](models.md#gestures) plays its own animation of that name. A **disguised** NPC and a **bound mob** swing an arm once instead, if their model can; a disguise that is a GeckoLib mob plays its animation with the gesture's name. A bound block does nothing.

## Your own gestures

A gesture is a file in a **resource pack**: `assets/mypack/talkbox/gestures/jig.json` is the gesture `mypack:jig`. Use it everywhere a built-in one works: `[gesture=mypack:jig/]`. The [styling example](../../examples/talkbox-styling/assets/styling/talkbox/gestures/) has two. Schema for editor autocomplete: [`schema/gesture.schema.json`](../../schema/gesture.schema.json).

```json
{
  "format": 1,
  "duration": 2.4,
  "fade_in": 0.2,
  "fade_out": 0.4,
  "keyframes": {
    "right_arm": { "0": [0, 0, 0], "0.5": [-70, -35, 20], "1.6": { "value": [-70, -35, 30], "ease": "smooth" }, "2.2": [0, 0, 0] },
    "twist": { "0": 0, "0.5": 18, "2.2": 0 },
    "left_arm": [0, 0, -8]
  }
}
```

| Field | Default | Meaning |
|---|---|---|
| `format` | **required** | `1` |
| `keyframes` | one of the two | The parts that move, see below. |
| `animation` | one of the two | A [Blockbench animation](#blockbench-animations). |
| `duration` | the last keyframe, or the animation's length | Seconds, 0.05 to 60. |
| `fade_in`, `fade_out` | 0.25, 0.35 (less in a short gesture) | Seconds of blending from and to what the NPC does otherwise. Together not longer than `duration`. |
| `loop` | `false`, or as in the animation | What happens after the last keyframe when the gesture plays on: `true` starts over, `false` holds the last keyframe. |
| `ease` | `ease_in_out` | Ease of the keyframes that name none. |
| `aliases` | none | Up to 16 other names in the same namespace. |

**Parts.** A part that is not listed keeps doing what it does.

| Part | Value | |
|---|---|---|
| `head` | `[pitch, yaw, roll]` in degrees | On top of where the NPC looks. |
| `right_arm`, `left_arm`, `right_leg`, `left_leg` | `[pitch, yaw, roll]` in degrees | Replaces the walk swing and the pose. A pitch of `-90` raises an arm straight ahead. |
| `bend` | degrees | Upper body forward around the hips. The head and the shoulders go along. |
| `twist` | degrees | Shoulders and body turned around the upright axis. |
| `lean` | degrees | Upper body sideways around the hips. |
| `body` | `[pitch, yaw, roll]` in degrees | The body alone around the neck; head and arms stay. |
| `shoulder_lift` | pixels | Both arms up. |
| `move` | `[x, y, z]` in pixels | The whole figure: to its left, up, back. |
| `head_move`, `body_move`, `right_arm_move`, `left_arm_move`, `right_leg_move`, `left_leg_move` | `[x, y, z]` in pixels | One part. |

**Keyframes** are times in seconds with values. A single value instead of keyframes stays the same. A keyframe can be `{ "value": …, "ease": … }`; the ease shapes the way **to** it:

| Ease | |
|---|---|
| `linear` | even speed |
| `step` | jumps when its time comes |
| `smooth` | a curve through the keyframes before and after (Catmull-Rom) |
| `ease_in`, `ease_out`, `ease_in_out` | starts slow, ends slow, both |

### Blockbench animations

Export the animation as a Bedrock animation file and put it into `assets/mypack/talkbox/animations/dances.animation.json`. The gesture then names the file and the animation:

```json
{ "format": 1, "animation": "dances#animation.npc.jig" }
```

- `mypack:dances#…` names a file in another namespace. `#…` can be left out when the file has one animation.
- Animate a model with the bones of the player: separate bones, not inside each other, with the head and body turning at the neck, arms at the shoulders and legs at the hips. Used are `head`, `body` (or `torso`), `rightArm`, `leftArm`, `rightLeg` and `leftLeg`, in any spelling (`right_arm`, `RightArm`, `bipedRightArm`), with rotation and position, and the position of a `root` or `waist` bone as `move`. Other bones and scale are named in a warning and left out.
- Keyframes keep their `pre` and `post` values and smooth (`catmullrom`) interpolation. `easing` values of GeckoLib become the closest of the eases above.
- Only numbers: a channel with a Molang expression (`math.sin(…)`) is left out, with a warning. Turn it into keyframes in Blockbench first.
- `loop` and the length come from the animation, unless the gesture file sets them.

### Good to know

- **Replacing a built-in gesture:** `assets/talkbox/talkbox/gestures/wave.json` replaces `wave` under all its names. The namespace `talkbox` does only that; other names in it are an error.
- Files reload with **F3+T**. The [dev-mode watcher](authoring.md#dev-mode-file-watcher) does not watch resource packs.
- Mistakes are in the game log, with file and place; that gesture is skipped. A resource pack with a gesture of the same id wins by pack order, like any resource.
- Servers do not know resource packs. A name with a namespace is therefore no warning. Where the files can be seen (see [pack statistics](authoring.md#stats)), lint warns about a name that looks like a typo of an existing one, and `/talkbox stats` lists gestures without a file.
- A player without the file sees nothing, with one line in the log.
- Mods can add gestures with the [Java API](../api.md#gestures-and-emotes). A file with the same id wins.
- Limits: 4,096 keyframes in a gesture, 1,024 gesture files, rotations up to 3,600 degrees, offsets up to 256 pixels, ids up to 128 characters.

## Text cues

| Tag | What it does |
|---|---|
| `[gesture=name/]`, `[gesture=name duration=2/]` | Plays a gesture. |
| `[emote=name/]`, `[emote=name duration=2/]` | Shows an [emote](../FORMAT.md#46-emotes). |
| `[action=type field=value …/]` | Runs one action, with its fields as tag values: `[action=talkbox:give_xp amount=5/]`. A value cannot be called `type`. Numbers and `true`/`false` are recognized. Put a value with spaces in quotes. |
| `[action=name/]` | Runs the dialogue's own named action, see below. |

Gestures and emotes are shown on the NPC that **says the line**, also in a [scene](scenes.md) with several NPCs. For the narrator, or a speaker who is not there, they are shown on the NPC of the conversation. Lines by `talkbox:player` show none.

### Named actions

Actions that need lists or nested fields go into the dialogue's `actions`, next to `nodes`:

```json
{
  "format": 1,
  "actions": {
    "reward": [
      { "type": "talkbox:give_item", "item": "minecraft:diamond", "count": 2 },
      { "type": "talkbox:set_flag", "flag": "player.paid" }
    ]
  },
  "entries": [{ "goto": "pay" }],
  "nodes": { "pay": ["A deal is a deal.[pause=0.4/][action=reward/] There."] }
}
```

A name that is neither in `actions` nor an action type is an error, and the file is skipped, like an unknown action anywhere else.

### When they run

- Each cue runs **once**, in the order it stands in the line, when the text reaches it. That also holds when the line is edited or resumed: a cue that ran does not run again, wherever it stands then. The server runs the actions; the client only reports how far the text is.
- If the player skips to the end of the line or goes on, the actions that were not reached still run. Gestures and emotes that were not reached are dropped when the player goes on.
- If the conversation ends in the middle of a line, actions that were not reached do not run. A [resumed](resume.md) line does not run its actions twice.
- `talkbox:end` in a cue ends the conversation right there. Actions that wait (`talkbox:wait`, `walk_to` with `wait`) do not hold up the line.
- A line can have at most 64 cues.
- Cues only work in dialogue lines. In choices, prompts, barks and cutscene lines they do nothing, and Talkbox warns about it when the pack loads.

**Translations.** The server reads the cues from the line's `text` or `fallback`; a line with only `translate` has none. A translation should keep the same cues in the same order, and can move them within the sentence. `/talkbox export lang report` [lists](translations.md#commands) those that do not.
