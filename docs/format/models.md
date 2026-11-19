# Custom NPC models

An NPC can look like a model you made in [Blockbench](https://www.blockbench.net/), with your own animations. Players need [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib) next to Talkbox; a server does not. Without GeckoLib, the NPC shows its disguise (`entity_type`) or its skin instead, so nothing breaks.

This is for the Talkbox NPC (`talkbox:npc`). Bound mobs and blocks keep their own look.

## The files

A model is client-side, so it goes in a resource pack. For a model `example:smith`:

```
assets/example/talkbox/models/smith.json             the definition (this page)
assets/example/talkbox/models/smith.geo.json         the model, from Blockbench
assets/example/talkbox/models/smith.animation.json   its animations, from Blockbench
assets/example/textures/entity/smith.png             its texture
```

The same layout works on every Minecraft version. Talkbox reads the files itself, so they do not go in GeckoLib's own folders.

The smallest definition, `smith.json`:

```json
{
  "format": 1
}
```

Then name the model in the NPC's `appearance`, in the datapack:

```json
{
  "format": 1,
  "name": "Brom",
  "appearance": { "model": "example:smith" }
}
```

After a change to the files, press **F3+T**.

## Making a model in Blockbench

1. Install the plugin **GeckoLib Animation Utils** (File → Plugins), then start a **GeckoLib Animated Model** of type Entity. A Bedrock Entity works too.
2. Build the model facing **north**, with its feet at height 0. 16 units are one block.
3. Give the bone with the head the name `head`, with its pivot at the neck. It turns to look at players.
4. For held items, add empty bones `right_item` and `left_item` inside the arms, with the pivot in the palm.
5. In the Animate tab, make animations. Names such as `idle`, `walk`, `talk`, `sit` and `wave` are found without any setup. `animation.smith.idle` works as well: only the part after the last dot counts.
6. Export: the geometry (File → Export → GeckoLib/Bedrock Geometry) as `smith.geo.json`, the animations (Animation → Save) as `smith.animation.json`, and the texture as `smith.png`.

Only cubes are drawn, not meshes.

## Fields

```json
{
  "format": 1,
  "animations": {
    "idle": "animation.smith.breathe",
    "sit": "animation.smith.on_stool",
    "sit_talk": "animation.smith.on_stool_talking",
    "lean": "none"
  },
  "gestures": {
    "wave": "animation.smith.big_wave",
    "example:hammer": "animation.smith.hammer"
  },
  "label_height": 2.4,
  "eye_height": 2.0,
  "shadow": 0.7
}
```

| Field | Default | Meaning |
|---|---|---|
| `format` | **required** | `1` |
| `geometry` | `<namespace>:talkbox/models/<path>.geo.json` | The model file. `.geo.json` may be left out. Several definitions can share one. |
| `texture` | `<namespace>:textures/entity/<path>.png` | The texture file. `.png` may be left out. |
| `animation_file` | `<namespace>:talkbox/models/<path>.animation.json` | The animation file. `.animation.json` may be left out. Without this field the file does not have to exist. |
| `animations` | by name | State to animation, see below. |
| `gestures` | by name | [Gesture](gestures.md) to animation, see below. |
| `head` | `"head"` | The bone that looks at players. `""` for none. |
| `right_item`, `left_item` | `"right_item"`, `"left_item"` | The bones that hold items. Without such a bone the item is not shown. |
| `scale` | `1` | Size of the model, 0.01 to 64. The NPC's own `scale` is multiplied with it. |
| `shadow` | `0.5` | Shadow radius in blocks. `0` for none. |
| `label_height` | the hitbox | Height of the model in blocks. Nameplate, marker, emotes and barks start there, and the camera frames it. |
| `eye_height` | the NPC's eyes | Height of the eyes in blocks, for the camera and live portraits. |
| `blend` | `0.25` | Seconds to blend from one animation to the next, 0 to 5. |

`label_height` and `eye_height` are measured at the NPC's `scale` 1 and grow with it. Where an animation is named, the full name or the part after the last dot works, and `"none"` means no animation.

### States

| State | Plays |
|---|---|
| `idle` | when nothing else does |
| `walk` | while the NPC moves |
| `talk` | while the NPC's line or bark is typing, or its voice clip plays |
| `sit`, `sleep`, `lean`, `arms_crossed`, `kneel` | in that [pose](../FORMAT.md#3-npc-files) |
| `sit_talk`, `lean_talk`, `arms_crossed_talk`, `kneel_talk` | while talking in that pose |

A state the model has no animation for falls back: from the talking pose to the pose, then to `talk` while talking, then to `idle`. Walking comes before a pose, except `sit` and `sleep`. A model without any animations stands still.

States loop, unless the animation is set to *Hold on last frame* in Blockbench. Poses do not move the model by themselves: a `sit` animation also has to lower it, and a `sleep` animation has to lay it down.

### Gestures

When a [gesture](gestures.md) plays, the model plays its animation over the state's. The name is looked up in `gestures`, then among the animations. So a wave needs nothing but an animation called `wave`, and a gesture of your own, `[gesture=example:hammer/]`, plays `hammer`. Other names of a gesture (`hello` for `wave`) are the same gesture.

- A looping animation repeats for as long as the gesture lasts. Any other plays once to its end, even when the gesture is shorter, and holds its last frame when the gesture is longer.
- Only the bones the gesture animates leave the state's pose, so an NPC can wave while it sits.
- A sleeping NPC does not gesture. A gesture the model has no animation for shows nothing.

Animations run on real time, so they also play while single-player is paused by a conversation. Sound keyframes play; particle and instruction keyframes do nothing. Molang works with time (`query.anim_time`, `query.life_time`) and the world, but not with queries about the entity, such as `query.ground_speed`: a model that uses one is not drawn.

## With everything else

- **Per player and per story stage:** `model` works in [variants](../FORMAT.md#3-npc-files) like `skin` does. A variant with `"model": "none"` drops the NPC's model.
- **Disguise:** with both `model` and `entity_type`, the model is drawn and the disguise is what players without GeckoLib see.
- **Equipment:** held items show on the item bones. Armor is not drawn on a model.
- **Hitbox:** stays the NPC's, so only `scale` in `appearance` changes it.
- **Portraits:** a live portrait shows the model, and so does `face` (a model has no skin to take a face from).

## Gestures on other mods' mobs

A disguise that is another mod's GeckoLib mob plays a gesture too, when its animation file has an animation with the gesture's name. Otherwise it swings an arm once, if its model can. While single-player is paused, such a mob's animations stand still.

## When something is wrong

If a model cannot be drawn, the log says why, once, and the NPC shows its disguise or skin until resources are reloaded (F3+T).

`/talkbox stats` (and the [offline checker](authoring.md)) lists models without a file, files nothing uses, mistakes in them, and poses an NPC uses that its model has no animation for. It needs to see the resource pack's folder.

| Lint | Level |
|---|---|
| `model` and a disguise on one NPC or variant | info |
| A variant's disguise that the NPC's model hides | warning |
| `model` on an NPC that `auto_bind` gives to a mob | warning |

## GeckoLib versions

| Minecraft | GeckoLib |
|---|---|
| 1.20.1, 1.21.1 | 4 (built against 4.8.4) |
| 26.1, 26.2, 26.3 | 5.5 |

A pack's files are the same for both. GeckoLib 4 blends a gesture back by starting the state's animation again, GeckoLib 5 lets it run on.
