# Translations

Any text of a pack can follow the language of each player. Write it as an object instead of a string:

```json
"name": { "translate": "mypack.npc.mira", "fallback": "Mira" }
```

- `translate` is a key in a language file of a **resource pack**.
- `fallback` is shown when the player's language file does not have the key. Always write one: the server also uses it for lint, exports, stats and the script. Without it the player sees the key.

In lines, choices and bark lines the two fields stand next to the others:

```json
{ "id": "hi", "translate": "mypack.mira.hi", "fallback": "Good morning, [player/]!" }
```

The language files are ordinary ones:

`assets/mypack/lang/de_de.json`

```json
{
  "mypack.npc.mira": "Mira",
  "mypack.mira.hi": "Guten Morgen, [player/]!"
}
```

## What can be translated

Lines, prompts, choices, locked hints, text input and hand-in prompts, barks, NPC names and titles, speaker names, quest titles, journal texts, objective and group labels, waypoint labels, trade titles, descriptions and hints, tier and faction names and descriptions, cutscene lines, titles and subtitles, and the texts of a resume offer. [Toasts](toasts.md) and the quest `category` are plain strings: when the string is a key of the player's language file, the translation is shown.

Texts are translated on the player's own client when they arrive. A player who changes the language sees the new one in everything that is shown from then on; the journal changes after rejoining.

Not translated: what another mod adds through the API (waypoint labels, currency names), a hint Talkbox makes itself for a locked choice without `locked_hint`, and command replies.

Talkbox's own texts are keys too (`talkbox.tier.friend`, `talkbox.objective.talkbox.collect`, …), so a resource pack can translate them.

## Values in a translation

A translated text can use the same [value tags](markup.md#names-and-values) as any other: `[var=…/]`, `[affinity/]`, `[affinity_tier/]`, `[reputation=…/]`, `[reputation_tier=…/]`, `[npc/]`, `[player/]` and those of other mods.

The server fills them in and does not know the translation. So it sends the values of

- every tag in the **fallback**, and
- every tag listed in **`values`**:

```json
{ "id": "pay", "translate": "mypack.mira.pay", "fallback": "That will be [var=player.price/] coins.",
  "values": ["affinity_tier", "var=player.nickname"] }
```

An entry is a tag without its brackets. At most 16.

A tag that is only in a translation shows

- `[player/]`: the player's name,
- `[npc/]`: the name of the speaker,
- `[var=… default=…/]`: the default,
- anything else: nothing.

Good to know:

- Write a tag in the translation the way it is in the fallback: `[affinity_tier=mypack:mira/]` and `[affinity_tier/]` are two tags, even if they mean the same. `[var=coins/]` and `[var=player.coins/]` are the same, and a `default` may differ: it is shown when the variable is not set.
- A value that is translatable itself, such as a tier name or the NPC's name, is shown in the player's language, also inside a text that is not translated.
- Values are never read as markup. A line with its choices carries at most 32 values of 512 characters each; a longer value is cut off.

[Text cues](gestures.md#text-cues) are read from the fallback. Keep the same cues in the same order.

## Commands

| Command | What it does |
|---|---|
| `/talkbox export lang [<namespace or dialogue>]` | Writes a language file with every `translate` key and its fallback, sorted by key. Copy it to `assets/<namespace>/lang/en_us.json` and give it to translators. Keys without a fallback are taken from your `en_us.json`; the reply names those that are in neither. |
| `/talkbox export lang [<namespace or dialogue>] report` | Compares the keys with the language files and writes the differences as Markdown. |

The [offline tool](authoring.md#offline-tool) has both as `export lang <pack> [scope] [json|report]`.

The report has, for each language:

| Section | Meaning |
|---|---|
| Missing | The language file lacks the key. |
| Unused | No text uses the key. Only keys that start like one of the pack's keys (the same first two parts, `mypack.npc.…`) are looked at, so item names do not show up. |
| Different from the fallback | Only for `en_us`: the file and the fallback say different things, for example because one of them was edited. |
| Problems | Markup mistakes in the translation, other cues than in the fallback, and value tags that are neither in the fallback nor in `values`. |

It reads folder packs: the global and dev folders, `<world>/datapacks/` and `<game dir>/resourcepacks/`; offline, the pack's own `assets/`. Zipped packs are not read.

Lint warns about one key with two different fallbacks, and notes keys without a fallback.

## Your own language

Minecraft lets a resource pack add a language, also an invented one. Add it to the `pack.mcmeta`, next to `"pack"`:

```json
"language": {
  "mp_elvish": { "name": "Elvish", "region": "My Pack", "bidirectional": false }
}
```

and put the texts into `assets/mypack/lang/mp_elvish.json`. It appears in Options → Language. For letters Minecraft does not have, use a [font](styling.md) in the speaker or in `[font=…]`.

## Line breaks

Chinese and Japanese text breaks between characters. Closing punctuation, small kana and `ー` do not start a line, opening brackets do not end one, and Latin words and numbers in the text stay whole. Korean breaks at spaces.

Text is laid out from left to right. Right-to-left scripts such as Arabic and Hebrew are not supported: their letters appear in the wrong order.
