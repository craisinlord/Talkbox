# Getting started

Make an NPC that talks, remembers you and gives a reward. It takes about ten minutes, a text editor and no code.

You need Minecraft with Talkbox installed and a world with cheats on (or operator level 2 on a server).

## 1. Make a pack folder

Talkbox loads packs from a folder next to your `mods` folder, in every world. Make these folders:

```
<game folder>/talkbox/packs/mypack/data/mypack/talkbox/npc/
<game folder>/talkbox/packs/mypack/data/mypack/talkbox/dialogue/mira/
```

The second `mypack` is your **namespace**, the first part of every id. Use your own name, in lowercase letters, digits and `_`. If you change it, change it in the files below too.

## 2. Write what the NPC says

Save this in your pack:

`data/mypack/talkbox/dialogue/mira/main.json`

```json
{
  "format": 1,
  "speaker": "mypack:mira",
  "entries": [
    { "goto": "hello" }
  ],
  "nodes": {
    "hello": ["Oh! A new face.", "Welcome to the bakery."]
  }
}
```

A dialogue is made of **nodes**. `entries` say which node a conversation starts with, and `hello` is a node with two lines.

## 3. Write who the NPC is

`data/mypack/talkbox/npc/mira.json`

```json
{
  "format": 1,
  "name": "Mira",
  "title": "Baker",
  "speaker": "mypack:mira",
  "dialogue": "mypack:mira/main"
}
```

`mypack:mira/main` is the file from step 2: the namespace, then the path below `dialogue/` without `.json`.

## 4. Try it

In the game, run these commands:

```
/talkbox reload
/talkbox lint
/talkbox summon mypack:mira
```

`reload` reads your files, `lint` lists every mistake with file and place, and `summon` puts Mira where you stand. Right-click her to talk. Enter, Space or a click goes on, number keys pick choices, `H` shows what was said before.

She looks like a default player. Give her a skin, a pose, equipment or the shape of another mob with [`appearance`](FORMAT.md#3-npc-files).

**Nothing happens?** See [If something does not work](#if-something-does-not-work).

## 5. Add choices, memory and a reward

Replace the dialogue with this one. Now Mira greets you differently the second time, asks for wheat and pays with bread, once.

`data/mypack/talkbox/dialogue/mira/main.json`

```json
{
  "format": 1,
  "speaker": "mypack:mira",
  "entries": [
    { "when": "talkbox:first_meeting", "priority": 10, "goto": "hello" },
    { "goto": "greeting" }
  ],
  "nodes": {
    "hello": { "lines": ["Oh! A new face.", "Welcome to the bakery."], "then": "menu" },
    "greeting": { "mode": "cycle", "lines": ["Back again?", "Smells good, doesn't it?"], "then": "menu" },
    "menu": {
      "type": "choice",
      "choices": [
        { "id": "help", "text": "Need any help?", "if": "!flag('player.mira_helped')", "goto": "ask" },
        { "id": "business", "text": "How is business?", "if": "flag('player.mira_helped')", "goto": "thanks" },
        { "id": "bye", "text": "Bye.", "goto": "@end" }
      ]
    },
    "ask": { "lines": ["I'm out of wheat. Could you bring me three?"], "then": "wheat" },
    "wheat": {
      "type": "hand_in",
      "prompt": "Three wheat, please.",
      "item": "minecraft:wheat",
      "count": 3,
      "on_success": "reward",
      "on_cancel": "menu"
    },
    "reward": {
      "lines": ["Wonderful! Here, fresh from the oven."],
      "actions": [
        { "type": "talkbox:give_item", "item": "minecraft:bread", "count": 2 },
        { "type": "talkbox:set_flag", "flag": "player.mira_helped" }
      ],
      "then": "menu"
    },
    "thanks": { "lines": ["Busy, thanks to you."], "then": "menu" }
  }
}
```

Run `/talkbox reload` and talk to her again.

| New here | What it does |
|---|---|
| `when`, `priority` | Conditions on entries. Of the entries that pass, the highest priority wins. One entry without `when` must be there as the fallback. |
| `then`, `goto` | Where to go next: a node, or `@end`. More in [Targets](FORMAT.md#44-targets). |
| `"mode": "cycle"` | One line per visit, in turn. |
| `"type": "choice"` | A menu. `if` hides a choice. |
| `"type": "hand_in"` | Asks for items and takes them. |
| `actions` | What happens, after the lines of the node: giving items, setting flags and [much more](format/logic.md). |
| `player.mira_helped` | A **flag**, saved for this player. `global.` flags are shared by everyone. |

You have already met Mira, so to see the first meeting again, make her forget you (with your own name):

```
/talkbox memory YourName mypack:mira reset
```

She forgets the meeting and her affinity, but `player.` flags stay. `/talkbox memory YourName reset` clears everything Talkbox remembers about you.

## 6. Make the text come alive

Text can have [markup](format/markup.md): tags in square brackets. Change the reward line to:

```text
Wonderful![pause=short/] Here, [wave]fresh[/wave] from the [color=gold]oven[/color], [player/].
```

Test a line without opening a dialogue:

```
/talkbox preview Here, [wave]fresh[/wave] from the oven.
```

## 7. Give her a voice and a color

How a character looks and sounds in the box is called a **speaker**. Speakers belong in a resource pack, because the player's game draws them. Make the folder `<game folder>/resourcepacks/mypack/` with these two files:

`pack.mcmeta`

```json
{
  "pack": {
    "description": "My Talkbox speakers",
    "pack_format": 15,
    "supported_formats": [15, 999],
    "min_format": 15,
    "max_format": 999
  }
}
```

`assets/mypack/talkbox/speakers/mira.json`

```json
{
  "format": 1,
  "display_name": "Mira",
  "name_color": "#ffb0c0",
  "voice": { "sound": "minecraft:block.note_block.harp", "pitch": 1.2, "variance": 0.1 }
}
```

Turn the pack on in Options → Resource Packs (if Minecraft says it was made for another version, use it anyway) and talk to Mira. After a change, press **F3+T**. Portraits, fonts and more: [Speakers](format/speakers.md). Your own dialogue box: [Styling guide](format/styling.md).

## 8. Turn a villager into Mira

`summon` makes a new NPC. Any mob or block can be one too:

1. Run `/talkbox wand`.
2. Right-click a villager with the wand and pick Mira from the list.
3. Put the wand away and right-click the villager.

More about [the wand](format/authoring.md#the-wand).

## Work faster

- **Reload on save:** set `"devMode": true` in `config/talkbox/talkbox.json` and restart the world. Talkbox then reloads as soon as you save a file and writes mistakes into the chat. See [Dev mode](format/authoring.md#dev-mode-file-watcher).
- **Test without the NPC:** `/talkbox test mypack:mira`, or start at a node with `/talkbox test mypack:mira reward`.
- **See what happens:** `/talkbox debug on` shows which entry, lines and conditions were used.
- **Autocomplete:** editors such as VS Code can complete and check the files. Add a `"$schema"` line with the path to the matching file in [`schema/`](../schema/), as the [example pack](../examples/talkbox-example/) does.

## If something does not work

| You see | Look at |
|---|---|
| `Unknown NPC` | Folder names and namespace; `/talkbox reload`; `/talkbox lint`. |
| The NPC does nothing when clicked | `dialogue` in the NPC file, and `/talkbox lint`. A file with an error is skipped. |
| An error about JSON | A missing comma, quote or bracket near the line it names. Quotes inside a text need a backslash: `\"`. |
| An error about markup | A tag that is not closed or misspelled, or a `[` that should be text: write `\\[` in JSON. See [Mistakes](format/markup.md#mistakes). |
| No voice and no name color | The resource pack is off, or the speaker id differs from the file name. |
| A change does not show | `/talkbox reload` for dialogues and NPCs, **F3+T** for speakers and themes. |

Still stuck? Ask on the [Discord](https://discord.com/invite/72a7jmc5mb).

## Share your pack

- **Modpack:** ship `talkbox/packs/mypack` and the resource pack.
- **Datapack:** put a `pack.mcmeta` next to `data` and copy the folder into `<world>/datapacks/`. After that, `/reload` instead of `/talkbox reload` reads new files.
- **Server:** the dialogues go on the server, the resource pack to the players.

## Where to go next

- [Content format](FORMAT.md): every field of NPCs and dialogues
- [Markup](format/markup.md): everything you can do inside a line
- [Quests](format/quests.md), [trades](format/trades.md), [cutscenes](format/sequences.md), [barks](format/barks.md), [relationships](format/relationships.md)
- [Example pack](../examples/talkbox-example/): a village smith with a quest, shop, gifts and an apprentice.
- [Authoring tools](format/authoring.md): lint, exports and statistics
