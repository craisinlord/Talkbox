# Markup

Tags in square brackets style a text, pace it and make things happen while it types.

```text
[wave]Welcome[/wave], [player/]![pause=short/] That will be [color=gold]5 coins[/color].
```

Try a text with `/talkbox preview <text>`. It shows the plain text and every mistake.

## Rules

- A **range tag** has a start and an end: `[b]bold[/b]`. Ranges can be nested: `[b]bold and [i]both[/i][/b]`. Close the inner one first.
- A **point tag** stands at one place and ends with a slash: `[pause=short/]`.
- `[b][i]everything[/]` closes all open tags at once. Tags still open at the end of the line are closed there, with a warning.
- A tag can have a value, `[shake=2]text[/shake]`, and named values, `[wave a=3 s=2]text[/wave]`. A value with spaces goes in double quotes.
- For a bracket in the text write `\[` and `\]`, for a backslash `\\`. **In a JSON file every backslash is doubled**, so it is `\\[` there.
- Quotes inside a tag need a backslash in JSON: `[var=player.title default=\"my friend\"/]`.
- Tag names ignore case. Numbers use a dot: `0.5`.

Dialogue is checked when it loads: a mistake in a line, prompt, choice or bark is an error with its column, and the file is skipped. A mistake in a translation shows the tag as plain text instead.

## Style

| Markup | Effect |
|---|---|
| `[b]bold[/b]` | bold |
| `[i]italic[/i]` | italic |
| `[u]underlined[/u]` | underlined |
| `[s]struck through[/s]` | struck through |
| `[color=#ff8800]orange[/color]` | a color, see [Colors](#colors) |
| `[gradient=#ff0000,gold,#0000ff]sunset[/gradient]` | colors blended from letter to letter, two or more, without spaces |
| `[small]quiet[/small]` | 0.75 times the size |
| `[big]LOUD[/big]` | 1.5 times the size |
| `[font=mypack:runes]text[/font]` | another [font](styling.md#fonts) from a resource pack; also `[font id=mypack:runes]text[/font]` |
| `[item=minecraft:diamond/]` | the item's icon |

Sizes multiply when nested. An inner color replaces an outer color, gradient or rainbow.

### Colors

Write `#rgb`, `#rrggbb`, `#aarrggbb`, a name, or a Minecraft color. Talkbox looks in this order:

1. the speaker's `palette`,
2. the theme's `palette` (built-in themes have `accent`, `muted`, `danger`, `success`, `warning`),
3. Minecraft's colors: `black`, `dark_blue`, `dark_green`, `dark_aqua`, `dark_red`, `dark_purple`, `gold`, `gray`, `dark_gray`, `blue`, `green`, `aqua`, `red`, `light_purple`, `yellow`, `white`.

A name that is in none of them changes nothing. Palette names let a theme choose colors that fit its box, so they are the better choice for packs that work with every theme.

## Moving text

| Markup | Effect |
|---|---|
| `[shake]text[/shake]` | letters tremble. `[shake=2]text[/shake]` or `[shake a=2 s=0.5]text[/shake]`: `a` is how far in pixels (default 1, up to 64), `s` how fast (default 1). |
| `[wave]text[/wave]` | letters bob up and down. `[wave=3]text[/wave]` or `[wave a=3 s=2]text[/wave]`: `a` (default 2, up to 64) and `s` (default 1: one wave a second). |
| `[rainbow]text[/rainbow]` | colors run through the letters, one round in 2 seconds. `[rainbow=2]text[/rainbow]` or `[rainbow s=2]text[/rainbow]` is twice as fast, `[rainbow=0]text[/rainbow]` stands still. |

Players can turn movement off ("Disable shake and wave"); the rainbow then stands still. Other mods can add [effects of their own](../api.md#text-tags-and-effects).

## Typing

| Markup | Effect |
|---|---|
| `[pause=0.6/]` | waits that many seconds, up to 60. Also `[pause=short/]` (0.25), `[pause=medium/]` (0.5) and `[pause=long/]` (1). |
| `[pause=1 fixed=true/]` | the same, but the player's text speed does not shorten or lengthen it |
| `[speed=0.5]slowly[/speed]` | typing speed: 2 is twice as fast, 0 is at once. Nested speeds multiply. |
| `[noskip]Wait for it.[/noskip]` | cannot be skipped: the first press completes the line only up to here, and the part plays in full |

Talkbox already pauses after punctuation: briefly after commas, longer after the end of a sentence, longest after `...`. Numbers such as 3.5 and abbreviations such as "Mr." have no pause.

## Names and values

These are replaced by text before the line is shown.

| Markup | Becomes |
|---|---|
| `[player/]` | the player's name |
| `[npc/]` | the name of the NPC this conversation is with, as the player knows it |
| `[var=player.coins/]` | a variable: `player.`, `npc.`, `village.`, `global.` or `session.` (without one of these it means `player.`). `[var=player.title default=stranger/]` gives the text for when it is not set. |
| `[affinity/]` | how much the NPC likes the player. `[affinity=mypack:mira/]` names another NPC. |
| `[affinity_tier/]` | the same as a word, such as "Friend"; also `[affinity_tier=mypack:mira/]` |
| `[reputation=mypack:bakers/]` | the player's standing with a faction |
| `[reputation_tier=mypack:bakers/]` | the same as a word |

The text put in is never read as markup, so a player name cannot add tags. Other mods can add [tags of their own](../api.md#text-tags-and-effects).

**In a translation** (a text with `translate`) the tags of the `fallback` and those listed in `values` work. See [Values in a translation](translations.md#values-in-a-translation).

## Sound, face and camera

| Markup | Effect |
|---|---|
| `[mood=angry/]` | from here on another portrait and voice [mood](speakers.md#voice). As a range, `[mood=angry]text[/mood]`, it only changes the voice. |
| `[voice=talkbox:voice_deep]text[/voice]` | another voice: a speaker's, or a sound. `[voice=talkbox:voice_deep/]` changes it for the rest of the line. |
| `[sound=minecraft:block.anvil.land/]` | plays a sound, with `[sound=minecraft:block.anvil.land volume=0.5 pitch=1.5/]` if wanted (volume 0 to 10, pitch 0.5 to 2). Skipping the line skips the sound. |
| `[music=minecraft:music.creative/]` | changes the music; `[music=minecraft:music.creative fade=2/]` fades over 2 seconds, `[music=none/]` stops it |
| `[camera=two_shot/]` | moves the [camera](camera.md); also `[camera=face duration=0 ease=linear/]`. [Options](camera.md#options) change the shot: `[camera=wide side=left distance=1.5 height=1/]`, `[camera=face zoom=2 roll=-10/]`. |

## Cues

| Markup | Effect |
|---|---|
| `[gesture=wave/]` | the NPC plays a [gesture](gestures.md), `[gesture=wave duration=4/]` for 4 seconds |
| `[emote=heart/]` | an [emote](../FORMAT.md#46-emotes) over the NPC's head, `[emote=heart duration=2/]` for 2 seconds |
| `[action=talkbox:give_xp amount=5/]` | runs an [action](gestures.md#text-cues) when the text gets here. `[action=reward/]` runs one of the dialogue's own `actions`. |

## Where each tag works

| | Dialogue lines and prompts | Choices | Barks | Cutscene lines and titles | Trade title and description |
|---|---|---|---|---|---|
| Style, colors and moving text | yes | yes | yes | yes | yes, without palette names |
| Item icons | yes | yes | no | yes | yes |
| Typing | yes | no | yes | no | no |
| Names and values | yes | yes | yes | yes; `[npc/]` only in a conversation | only `[player/]` |
| Sound, face and camera | yes | no | no | no | no |
| Cues | lines only | no | no | no | no |

Locked hints of choices take names and values; other markup in them is left out. NPC names and titles, quest texts and [toasts](toasts.md) are plain text.

Text in a box with no tag for it keeps the speaker's font and the theme's color. "Clean font" replaces fonts, and "High contrast" brightens colors, for players who turned them on.

## Mistakes

| Written | Problem |
|---|---|
| `[wav]Hi[/wav]` | There is no such tag. |
| `[pause=short]` | A point tag needs its slash at the end. |
| `[b/]` | A range tag needs a start and an end. |
| `[b][i]Hi[/b][/i]` | The inner tag has to close first. |
| `[color=#12]Hi[/color]` | Not a color. |
| `[shake=lots]Hi[/shake]` | Not a number. |
| `[wave a=2 x=1]Hi[/wave]` | The tag has no such value. |
| `[Give 3 diamonds]` | Brackets that should be text: write `\[Give 3 diamonds\]`, and `\\[Give 3 diamonds\\]` in JSON. |
