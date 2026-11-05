# Styling guide

How to give your pack its own dialogue boxes, colors, fonts and portraits. Everything here lives in a **resource pack** and needs no code.

The working example is [`examples/talkbox-styling`](../../examples/talkbox-styling/). It has [gestures and an emote](gestures.md#your-own-gestures) of its own, but no pictures: it builds on a built-in theme and on pictures that come with Minecraft. Copy it, rename the `styling` folders to your own namespace, and add your art.

| You want to change | You write | Section |
|---|---|---|
| The box, name plate, colors, animations | a theme | [Themes](#themes) |
| A character's name color, font, portrait, voice | a speaker | [Speakers](#speakers) and [speakers.md](speakers.md) |
| Letters and icons | a Minecraft font | [Fonts](#fonts) |
| A character's picture | PNG files | [Portraits](#portraits) |
| The camera of a conversation | a camera preset | [camera.md](camera.md#your-own-presets) |
| One word in a line | markup in the dialogue | [Styling inside a line](#styling-inside-a-line) |

## Try the example

1. Copy `examples/talkbox-styling` into `<world>/datapacks/` (the NPC and dialogue) **and** into `<game dir>/resourcepacks/` (everything you see).
2. Turn the resource pack on in Options → Resource Packs, and run `/reload`.
3. Run `/talkbox summon styling:ivy` and talk to Ivy.

While you edit, press **F3+T** to reload themes, speakers, cameras, fonts and pictures. Problems in theme, speaker and camera files are written to the log with the file and field.

## Where files go

```
assets/<namespace>/talkbox/themes/<name>.json       themes
assets/<namespace>/talkbox/speakers/<name>.json     speakers
assets/<namespace>/talkbox/cameras/<name>.json      camera presets
assets/<namespace>/font/<name>.json                 fonts (vanilla format)
assets/<namespace>/textures/...                     box, portrait and font pictures
assets/<namespace>/sounds/talkbox/voices/*.ogg      voice blips, see speakers.md
```

A file `assets/styling/talkbox/themes/ember.json` has the id `styling:ember`. In **themes and speakers**, texture ids are full paths: `styling:textures/gui/box.png`. In **font files**, Minecraft adds `textures/` itself: `styling:font/letters.png`.

## Themes

```json
{
  "format": 1,
  "box": { "texture": "talkbox:textures/gui/theme/parchment/box.png", "slice": 5, "texture_size": [32, 32] },
  "name_plate": { "texture": "talkbox:textures/gui/theme/parchment/name_plate.png", "slice": 4, "texture_size": [32, 16] },
  "padding": [12, 10],
  "text_color": "#3b2814",
  "name_color": "#7a2a12",
  "choice_colors": { "normal": "#4a3520", "hover": "#9a3a10", "locked": "#a8946e", "dimmed": "#7d6a4c" },
  "continue_indicator": { "texture": "talkbox:textures/gui/theme/parchment/continue.png", "animation": "bob", "period_ms": 1000 },
  "box_opacity": 1.0,
  "open_animation": { "type": "pop", "duration_ms": 200 },
  "close_animation": { "type": "fade", "duration_ms": 140 },
  "portrait": "left",
  "max_text_width": 300,
  "palette": { "accent": "#1f5a8a", "muted": "#7d6a4c", "danger": "#a01e1e", "success": "#2e6b1e", "warning": "#a85a00" }
}
```

Schema for editor autocomplete: [`schema/theme.schema.json`](../../schema/theme.schema.json).

This is the built-in [`talkbox:parchment`](../../common-shared/src/main/resources/assets/talkbox/talkbox/themes/parchment.json).

Every field except `format` is optional. A field you leave out comes from `parent`, or from the built-in look if there is no parent.

| Field | Meaning |
|---|---|
| `parent` | A theme to start from. [`ember.json`](../../examples/talkbox-styling/assets/styling/talkbox/themes/ember.json) is a full theme in a few lines. A child's `palette` adds to its parent's. |
| `box` | The dialogue box picture, see below. Also used for the portrait frame and panels. |
| `name_plate` | The name plate picture. It is always 16 pixels high and stretches sideways with the name. |
| `textures` | Names for textures, used as `"#name"`. See [Texture names](#texture-names-and-base-themes). |
| `abstract` | `true` makes a [base theme](#texture-names-and-base-themes): only a parent for other themes, never used by itself. |
| `requires` | One file or a list of files that must exist, such as `othermod:textures/block/planks.png`. If one is missing, the theme is left out without an error. `"#name"` stands for one of the `textures` in the same file. |
| `decoration` | Pictures on the conversation box only. See [Decoration](#decoration). |
| `padding` | Space between the box edge and the text: one number, `[sides, top and bottom]`, or `[left, top, right, bottom]`. Make it at least as big as your frame. Talkbox's smaller boxes, such as barks, keep their text off the frame by themselves when the box is made of layers. |
| `text_color`, `name_color` | `#rrggbb`, a Minecraft color name, or a `palette` name. A speaker's own `name_color` wins. |
| `choice_colors` | `normal`, `hover`, `locked` (cannot be picked), `dimmed` (picked before). |
| `continue_indicator` | The little mark that shows the line is done. Drawn at 8×8. It has a `texture` or [`layers`](#layers). `animation`: `none`, `bob` or `blink`; `period_ms`: one cycle. |
| `box_opacity` | `0` to `1`, for the box and name plate. |
| `open_animation`, `close_animation` | `type`: `none`, `fade`, `slide` or `pop`, and `duration_ms`. |
| `portrait` | `left`, `right` or `none` (no portraits in this theme). |
| `max_text_width` | How wide the text may get. The box also never gets wider than the screen. |
| `palette` | Named colors for markup (`[color=accent]`). Talkbox's own screens use `accent`, `muted`, `danger`, `success` and `warning`, so set those five. |

### Drawing the box

`box` and `name_plate` are cut into nine parts. Corners keep their size; edges and middle **repeat** to fill the box.

```
 slice            slice
+-----+----------+-----+
|corner|  edge   |corner|   slice: how far the corners reach in
+-----+----------+-----+   texture_size: the size the picture is drawn at
| edge|  middle  | edge|
+-----+----------+-----+
|corner|  edge   |corner|
+-----+----------+-----+
```

- `slice` takes the same forms as `padding`. It must cover your corner ornaments; everything between the corners has to repeat without a visible seam. Make that middle part 1 px or at least 8 px: anything in between needs many small pieces and is slow to draw, so Talkbox logs a warning. (For `layers` the same goes for `fill` and `nine_slice`. For `edges`, and for a `fill` with a `side`, 4 px is enough.)
- `texture_size` is how big the picture counts, in interface pixels. A 96×96 PNG with `"texture_size": [48, 48]` gives a box with twice the detail.
- Parts of the picture may be see-through.
- Keep the middle calm. Text sits on it, and a busy pattern makes it hard to read.

### Layers

Instead of one picture, `box` and `name_plate` can be built from pieces of textures that are already there, such as blocks. The game draws the player's own textures, so the box follows their resource pack. The [wood](../../common-shared/src/main/resources/assets/talkbox/talkbox/themes/base/wood.json) and [lantern](../../common-shared/src/main/resources/assets/talkbox/talkbox/themes/base/lantern.json) themes are made this way.

```json
"box": {
  "slice": 7,
  "layers": [
    { "type": "fill", "texture": "minecraft:textures/block/spruce_planks.png", "inset": 7, "tint": "#d1cfcd" },
    { "type": "edges", "texture": "minecraft:textures/block/spruce_log.png", "region": [4, 0, 7, 16] },
    { "type": "edges", "color": "#150c04" },
    { "type": "corners", "texture": "minecraft:textures/block/spruce_log_top.png", "region": [4, 4, 7, 7] }
  ]
}
```

The first layer is at the back. `slice` is how thick the frame is; portraits and the continue mark stay inside it. A portrait is drawn over the layers before the first `edges` or `corners` and under the rest, so put the fill first and the frame after it.

| `type` | What it draws |
|---|---|
| `fill` | Repeats over the whole box, or over a strip of `size` pixels with `side`: `top`, `bottom`, `left` or `right`. |
| `edges` | A strip along all four sides. The texture is the left side; it is turned for the top and bottom. With `"turn": false` nothing is turned: each side is cut from the region as it is, `size` pixels thick. |
| `corners` | The same piece in all four corners. |
| `picture` | One piece at `position` `[x, y]`, counted inward from the `anchor`: `top_left` (the default), `top`, `top_right`, `left`, `center`, `right`, `bottom_left`, `bottom` or `bottom_right`. |
| `nine_slice` | Cut into nine parts with its own `slice`, as above. |

| Field | For | Meaning |
|---|---|---|
| `texture` or `color` | all | What to draw with. `#aarrggbb` makes a color see-through. A `palette` name works too. |
| `size` | `edges` and `corners` with a color, `edges` that are not turned | How thick they are. |
| `flip`, `shadow` | `picture` with a texture | `true` mirrors it left to right, or puts a soft shadow under it. |
| `inset` | all but `picture` | Pixels inward from the edge of the box. Below 0 it reaches outside. |
| `texture_size` | textures | As above; 16 if left out. |
| `region` | textures, all but `nine_slice` | The part of the texture to use: `[x, y, width, height]`. |
| `tint` | textures | A color the texture is multiplied with, to darken it under light text. |
| `frames` | textures | `true` for a block texture that is a column of animation frames, such as a lantern. The first frame is drawn, and `texture_size` is the size of one frame. |

A field that does nothing in a layer is reported in the log.

### Decoration

`decoration` puts pictures on the box of a conversation or cutscene, over the box and under the text. Portraits, choices, barks and screens do not get it.

```json
"textures": { "item": "minecraft:textures/item/bow.png" },
"decoration": {
  "room": 40,
  "layers": [
    { "type": "picture", "texture": "#item", "anchor": "bottom_right", "position": [17, 9], "shadow": true }
  ]
}
```

- `layers` are the same as above. A `position` below 0 reaches outside the box.
- `room` is how much space the text leaves free on the right.
- `min_width`: narrower boxes get no decoration, so small screens keep their space for text. 240 if left out.
- `"decoration": "none"` takes the parent's decoration away.

The items of the built-in villager and place themes are named `item_1`, `item_2` and so on, so you can change only those:

```json
{ "format": 1, "parent": "talkbox:fletcher", "textures": { "item_1": "minecraft:textures/item/crossbow_standby.png" } }
```

### Texture names and base themes

Several themes that differ only in their textures and colors can share one base. The base draws with names, and each theme says what the names mean:

```json
{
  "format": 1,
  "abstract": true,
  "box": {
    "slice": 5,
    "layers": [
      { "type": "fill", "texture": "#planks", "inset": 5, "tint": "shade" },
      { "type": "edges", "texture": "#log", "region": [5, 0, 5, 16] }
    ]
  },
  "palette": { "shade": "#ffffff" }
}
```

```json
{
  "format": 1,
  "parent": "mypack:base",
  "textures": { "planks": "minecraft:textures/block/oak_planks.png", "log": "minecraft:textures/block/oak_log.png" },
  "palette": { "shade": "#9a8c75" }
}
```

- `"#name"` works wherever a theme names a texture: `box`, `name_plate`, `continue_indicator`, `decoration`, their layers, and `textures` itself.
- A child's `textures` and `palette` add to its parent's and win over them, also in the pictures it inherits. `text_color`, `name_color` and `choice_colors` keep the color they had in the parent.
- An `abstract` theme may use names it does not set. Any other theme needs them all, or it is left out with an error in the log.
- Talkbox has bases to build on: `talkbox:base/wood` (set `planks`, `log` and `log_end`), `talkbox:base/stripped` (`planks` and `log`) and `talkbox:base/lantern` (`lantern`). Their palette names `edge`, `planks_tint`, `log_tint`, `glow` and `haze` can be changed too.
- An `abstract` theme is not in the theme list. For a dialogue or speaker that asks for it, it counts as a theme that does not exist.

Talkbox's own bases are `talkbox:base/wood`, `talkbox:base/stripped` and `talkbox:base/lantern`. A wood theme for your mod's planks is as short as [`oak.json`](../../common-shared/src/main/resources/assets/talkbox/talkbox/themes/oak.json); use `talkbox:base/wood_dark` or `talkbox:base/wood_deep` (dark text) for light planks, and `talkbox:base/wood_animated` for a log texture with animation frames. `stripped` has `_dark` and `_deep` too.

### Which theme is used

The first of these that exists: the player's theme setting, the dialogue's `"theme"`, the speaker's `"theme"`, the theme the conversation opened with, and the server's `defaultTheme`. The box changes when a speaker with another theme talks. To restyle the whole pack, set `defaultTheme` in `config/talkbox/talkbox.json`.

The built-in themes are `talkbox:default`, `talkbox:parchment`, `talkbox:map`, `talkbox:lantern`, `talkbox:soul_lantern`, `talkbox:dream_lantern`, `talkbox:terminal`, one for every wood (`talkbox:oak`, `talkbox:spruce`, `talkbox:birch`, `talkbox:jungle`, `talkbox:acacia`, `talkbox:dark_oak`, `talkbox:mangrove`, `talkbox:cherry`, `talkbox:bamboo`, `talkbox:crimson`, `talkbox:warped`, `talkbox:pale_oak`, `talkbox:poplar`) and its stripped log (`talkbox:stripped_oak` and so on), one for every villager (`talkbox:armorer`, `talkbox:butcher`, `talkbox:cleric`, `talkbox:farmer`, `talkbox:fisherman`, `talkbox:fletcher`, `talkbox:leatherworker`, `talkbox:librarian`, `talkbox:mason`, `talkbox:shepherd`, `talkbox:toolsmith`, `talkbox:weaponsmith`, `talkbox:wandering_trader`, and the map for cartographers), places (`talkbox:amethyst`, `talkbox:badlands`, `talkbox:bastion`, `talkbox:bees`, `talkbox:castle`, `talkbox:deep_dark`, `talkbox:desert`, `talkbox:dripstone_cave`, `talkbox:geode`, `talkbox:ice`, `talkbox:jungle_temple`, `talkbox:lush_cave`, `talkbox:mineshaft`, `talkbox:mushroom_island`, `talkbox:nether_fortress`, `talkbox:ocean_monument`, `talkbox:pale_garden`, `talkbox:plains`, `talkbox:snowy_cabin`, `talkbox:soul_sand_valley`, `talkbox:swamp`, `talkbox:the_end`, `talkbox:trial_chamber`), and `talkbox:high_contrast` (for the [high contrast setting](settings.md#player-tab); keep it dark if you replace it). You can use any of them as `parent`, or replace one for everybody with your own `assets/talkbox/talkbox/themes/spruce.json`. Pale oak, poplar, the pale garden and the trial chamber are there only in versions that have their blocks. With the mod Antarchy there are also `antarchy:cranberry`, `antarchy:nadir`, `antarchy:ouranwood`, `antarchy:mossy_ouranwood`, `antarchy:peach`, `antarchy:royal` and `antarchy:truffalo`, and stripped ones for all but the mossy one.

## Speakers

A speaker points at everything else. [`ivy.json`](../../examples/talkbox-styling/assets/styling/talkbox/speakers/ivy.json) sets a theme, a live portrait, a color of its own and a voice; [`sign.json`](../../examples/talkbox-styling/assets/styling/talkbox/speakers/sign.json) sets only a theme and a font. All fields are in [speakers.md](speakers.md).

A speaker's `palette` is looked up before the theme's, so `[color=lamplight]` works in Ivy's lines only.

## Fonts

Talkbox uses ordinary Minecraft fonts, so any font tutorial for resource packs works. Give a speaker a font with `"font": "styling:large"`, or use it for a few words with `[font=styling:large]...[/font]`. Built in: `minecraft:default`, `minecraft:uniform`, `minecraft:alt` and `minecraft:illageralt`.

**A picture font** is one PNG with a grid of letters. ([`font/large.json`](../../examples/talkbox-styling/assets/styling/font/large.json) does this with Minecraft's own letters at twice the size.)

```json
{
  "providers": [
    { "type": "reference", "id": "minecraft:include/space" },
    { "type": "bitmap", "file": "styling:font/letters.png", "height": 8, "ascent": 7,
      "chars": ["ABCDEFGHIJKLMNOP", "QRSTUVWXYZabcdef"] },
    { "type": "reference", "id": "minecraft:include/default" }
  ]
}
```

- Each string in `chars` is one row of the picture, each character one cell. All rows need the same length; fill the rest with `\u0000`.
- Draw letters in white so text colors work on them.
- The last line takes every letter you did not draw from the normal font. Without it, missing letters show as boxes. The first line gives you spaces.
- `height` and `ascent` set the drawn size. Talkbox makes lines taller when a font needs it.

**A TTF or OTF font** goes in `assets/<namespace>/font/`:

```json
{
  "providers": [
    { "type": "ttf", "file": "styling:myfont.ttf", "size": 11.0, "oversample": 4.0, "shift": [0.0, 0.0] },
    { "type": "reference", "id": "minecraft:include/default" }
  ]
}
```

Line height for TTF fonts is estimated from `size`; if letters touch, move them with `shift`. Check that the font's license lets you ship it.

**Icons** ([`font/icons.json`](../../examples/talkbox-styling/assets/styling/font/icons.json)) are pictures mapped to private-use characters, from `\ue000` up: `[font=styling:icons]\ue000[/font]`. The example uses two Minecraft item pictures. Text colors tint icons, so wrap them in `[color=#ffffff]...[/color]` to keep their own colors.

Players can turn on **clean font** in the settings. Letters then use the normal font, while private-use icons still show, so put icons on private-use characters rather than on letters.

The name plate, and the names in the journal, always use Minecraft's normal font.

## Portraits

A portrait is a square picture shown in a 56×56 frame, 50×50 of it visible. Sizes that divide evenly stay sharp: **25×25, 50×50 or 100×100** (other sizes work, but pixels come out uneven).

```json
"portraits": {
  "neutral": "mypack:textures/portraits/brom.png",
  "angry": "mypack:textures/portraits/brom_angry.png"
}
```

Mood names are up to you; `neutral` is the one used when a mood has no picture. Pick a mood for a line with `"mood": "angry"`, or in the middle of a line with `[mood=angry/]`.

No art needed: `"live": true` shows the character in 3D (the example does this), and `"face": true` shows the front of their skin. See [Scenes](scenes.md#portraits).

## NPC skins

`"skin": "example:textures/entity/brom.png"` in an NPC file takes a player skin picture: 64×64, or any larger size with the same layout. Old 64×32 skins work too; Talkbox converts them when they load. For a skin drawn with slim arms, set `"slim_arms": true`. Without it the NPC keeps wide arms and Talkbox widens the arms of the skin to fit, as long as the arm columns a slim skin does not use are transparent.

## Styling inside a line

| Markup | Effect |
|---|---|
| `[b]` `[i]` `[u]` `[s]` | bold, italic, underlined, struck through |
| `[color=#ff8800]`, `[color=red]`, `[color=accent]` | a color, a Minecraft color, a palette color |
| `[gradient=#ff0000,#0000ff]` | color per letter |
| `[rainbow]`, `[shake]`, `[wave]` | moving text (players can turn it off) |
| `[small]`, `[big]` | smaller, larger |
| `[font=styling:large]` | another font |
| `[mood=angry/]` | another portrait and voice from here on |

Close range tags with their name (`[/color]`). All tags: [Markup](markup.md). Test a line in game with `/talkbox preview <text>`.

## If something looks wrong

| You see | Usually |
|---|---|
| Purple and black checkers | A texture id is wrong. Themes and speakers need the full path with `textures/` and `.png`. |
| The plain dark box instead of your theme | The theme id is wrong or the file has an error (check the log), or the player picked a theme in the settings. |
| Corners cut off or repeated | `slice` is smaller than the corner art, or `texture_size` does not match the shape of the picture. |
| Stripes in the middle of the box | The middle part does not repeat cleanly. |
| Text touches the frame | Raise `padding`. |
| A theme is missing from the list | It is `abstract`, a file it `requires` is missing, or it has an error (check the log). |
| Letters are boxes | The font has no fallback provider, see [Fonts](#fonts). |
| The name shows, but no portrait | The theme has `"portrait": "none"`, or the speaker has no `neutral` picture and none for this mood. |
| Other players see the plain look | They need the resource pack too: as the server resource pack, or in the modpack. |
