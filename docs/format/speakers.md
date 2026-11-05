# Speakers

A speaker is how a character looks and sounds in the dialogue box: name color, font, typing speed, voice blips, portraits and theme. Speakers live in a **resource pack** (they are client-side), while NPCs and dialogues live in a datapack. NPCs, dialogues, lines, barks and sequence lines point at a speaker by id.

- Schema for editor autocomplete: [`schema/speaker.schema.json`](../../schema/speaker.schema.json).
- Making your own look step by step: [Styling guide](styling.md).
- Working examples: [`examples/talkbox-example/assets/example/talkbox/speakers/`](../../examples/talkbox-example/assets/example/talkbox/speakers/).
- Built-in speakers: [`talkbox:narrator`](../../common-shared/src/main/resources/assets/talkbox/talkbox/speakers/narrator.json), [`talkbox:player`](scenes.md#player-lines) and the voice presets below.

## Where files go

```
assets/<namespace>/talkbox/speakers/<path>.json     speakers
assets/<namespace>/sounds/talkbox/voices/*.ogg       custom blip sounds and voice clips (no sounds.json needed)
```

`assets/example/talkbox/speakers/brom.json` is the speaker `example:brom`. If a speaker id has no file on the client, Talkbox falls back to the narrator style (no voice).

## Fields

```json
{
  "format": 1,
  "display_name": "Brom",
  "name_color": "#e0a050",
  "font": "minecraft:default",
  "text_speed": 32,
  "theme": "talkbox:default",
  "voice": {
    "sound": "minecraft:block.note_block.bass",
    "pitch": 0.8,
    "variance": 0.08,
    "per_word_pitch": true,
    "min_interval_ms": 85,
    "volume": 0.7,
    "end_sound": "minecraft:entity.villager.ambient",
    "moods": {
      "angry": { "pitch": 0.65, "variance": 0.16, "min_interval_ms": 65 }
    }
  },
  "portraits": { "neutral": "example:textures/portraits/brom.png", "angry": "example:textures/portraits/brom_angry.png" }
}
```

| Field | Default | Meaning |
|---|---|---|
| `format` | required | Always `1`. |
| `display_name` | none | Name shown when the server sends none (the NPC's name normally wins). A string, or `{ "translate": key, "fallback": text }`. |
| `name_color` | theme color | `#rrggbb`, a Minecraft color name, or a name from `palette`. |
| `font` | Minecraft default | A font id, e.g. `minecraft:uniform` or a font from your resource pack. Players with "clean font" turned on get the default font for all letters, in dialogue, choices, barks and cutscenes; private-use characters inside `[font=...]` keep their font, so icon glyphs still show. Lines grow to fit fonts taller than vanilla (from the font file: `height`/`ascent` for bitmaps, estimated from `size` for TTF). |
| `text_speed` | player setting | Characters per second before the player's speed setting. |
| `theme` | see right | Dialogue box theme id (`box_style` is an older alias). Order: the player's theme setting, the dialogue's `theme`, the speaker's `theme`, the theme the conversation opened with (its first speaker's), the server's default theme. The box changes when a speaker with another theme talks. |
| `portraits` | none | A texture id, or a map of mood to texture. `"live": true` renders the speaking entity instead, `"face": true` the front of its skin. See [Scenes](scenes.md#portraits). |
| `palette` | none | Named colors (`{ "accent": "#ff8800" }`) that this speaker's colors and color markup can refer to. |
| `voice` | silent | Voice blips, see below. |

### Voice

| Field | Default | Meaning |
|---|---|---|
| `sound` / `sounds` | none | One sound event id, or a list (picked at random, never the same twice in a row). Any registered sound works, including vanilla ones like `minecraft:block.note_block.bass`. |
| `pitch` | `1.0` | Base pitch, `0.5` to `2.0`. |
| `variance` | `0` | Random pitch spread (pitch ± variance). |
| `per_word_pitch` | `false` | Roll the pitch once per word instead of once per blip. |
| `min_interval_ms` | `60` | Minimum time between blips. Higher sounds slower and calmer. |
| `skip_punctuation` | `true` | No blips on spaces and punctuation. |
| `end_sound` | none | Played once when a line finishes typing. |
| `volume` | `1.0` | Blip volume, `0` to `4`, scaled by the player's "Voice volume" slider. |
| `moods` | none | Mood name to a partial voice. Each mood inherits every field it leaves out. Lines pick a mood with `"mood"` or `[mood=angry/]`. |

## Voice presets

Talkbox ships three generic voices built from vanilla note block sounds, so a pack gets decent blips without any sound files:

| Id | Sound | Feel |
|---|---|---|
| `talkbox:voice_deep` | bass, pitch 0.75 | slow, low, gruff |
| `talkbox:voice_warm` | harp, pitch 1.0 | neutral, friendly |
| `talkbox:voice_bright` | xylophone, pitch 1.4 | quick, high, young |

Use one as a speaker (`"speaker": "talkbox:voice_warm"`), or switch voices mid-line with `[voice=talkbox:voice_deep]...[/voice]`: when `[voice=…]` names a speaker, that speaker's voice is used. To build on a preset, copy its file into your own namespace and change what you need.

## Voice clips

A line can have a recorded clip instead of blips. Put the recording into the resource pack as an `.ogg` file and name it in the line's `voice`:

```
assets/example/sounds/talkbox/voices/brom/hello.ogg
```

```json
{ "id": "hello", "text": "Welcome to my forge!", "voice": "example:talkbox/voices/brom/hello" }
```

- The id is the path below `sounds/` without `.ogg`. A sound event from a `sounds.json` works too. If neither exists, the line is silent and the log says so once.
- The clip starts with the line. Finishing the text early does not stop it; going to the next line, answering or leaving does. Fast-forward plays no clips for lines the player has seen.
- [Auto-advance](settings.md#player-tab) waits for the clip.
- The text does not follow the recording. Set the pace with [`[speed]` and `[pause]`](markup.md#typing).
- Give voiced lines an `id`. `/talkbox export script` lists every line with its id and clip for a recording session.
- [Barks](barks.md) have `voice` as well. Choice prompts and sequence lines do not; in a [sequence](sequences.md) use a `sound` step.

## Loading the example's speakers

Resource packs are not read from a world's `datapacks/` folder, so the example's `assets/` half has to be loaded as a resource pack. `examples/talkbox-example/` has a `pack.mcmeta` and works as both:

- **Datapack:** copy the folder into `<world>/datapacks/` (the `assets/` folder in it is ignored there).
- **Resource pack:** copy the same folder into `<game dir>/resourcepacks/` and enable it in Options → Resource Packs. If Minecraft marks it as made for another version, it still loads.

On a server, ship the speakers to players as the server resource pack or as part of the modpack.
