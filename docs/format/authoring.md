# Authoring tools

Tools for writing and reviewing Talkbox content: the dev-mode file watcher, markup preview, lint, script and graph exports, pack statistics, and an offline command-line tool that does the same without starting Minecraft.

All in-game commands need operator level 2 or the matching [permission node](permissions.md).

| Command | What it does |
|---|---|
| `/talkbox dev watch [on\|off]` | Shows or toggles the dev-mode file watcher. |
| `/talkbox test <npc> [<node>]` | Plays the NPC's dialogue for you without the NPC. See [Testing a dialogue](#testing-a-dialogue). |
| `/talkbox wand [<npc>]` | Gives a [wand](#the-wand), with the NPC as its preset if you name one. |
| `/talkbox ship`, `/talkbox ship name <name>` | With Create Aeronautics: the ship you stand on, its controls and your spot on it, or gives it a name. See [Ships](abilities.md#ships). |
| `/talkbox ship assemble <name> [piece]`, `/talkbox ship moor`, `/talkbox ship unmoor` | With Create Aeronautics: turns the structure piece you stand in into a moored ship, or moors and unmoors the ship you stand on. See [Lift-off](abilities.md#ships). |
| `/talkbox gesture <entity> <name> [seconds]`, `/talkbox emote <entity> <name> [seconds]` | Plays a [gesture](gestures.md) or [emote](../FORMAT.md#46-emotes) on a bound NPC, for everyone near it. |
| `/talkbox preview <markup>` | Parses markup and reports the plain text, spans, events and any markup problems. |
| `/talkbox lint` | Lists every error and warning in the loaded content. |
| `/talkbox edit [<dialogue> <node>]` | Opens the [quick-fix panel](editor.md) for a text. |
| `/talkbox reload` | Reloads Talkbox content only (datapacks as Minecraft last loaded them, plus the global and dev folders). |
| `/talkbox stats [<namespace or dialogue>]` | Counts and findings in chat. |
| `/talkbox export script [<namespace or dialogue>] [csv\|md]` | Every line with its stable id, for proofreading and voice work. |
| `/talkbox export graph <namespace or dialogue> [mermaid\|html]` | Dialogue flowchart. |
| `/talkbox export lang [<namespace or dialogue>] [json\|report]` | A language file of every translated text, or a comparison with the existing ones. See [Translations](translations.md#commands). |
| `/talkbox export stats [<namespace or dialogue>]` | The stats report as Markdown. |

The scope is a namespace (`example`), a dialogue id (`example:brom/main`), or nothing (everything loaded). Exports are written to `<game dir>/talkbox/exports/` as `<kind>-<scope>-<yyyyMMdd-HHmmss>.<ext>`, and the command reply gives the full path. On a dedicated server the game dir is the server folder.

## The wand

`/talkbox wand` gives a Talkbox Wand; it needs operator level 2 or `talkbox.wand` to be used.

| With the wand | Does |
|---|---|
| Right-click an entity or block, no preset | Opens the list of NPCs. **Bind** binds it, **Unbind** removes its NPC, **Set on wand** makes the selected NPC the wand's preset. |
| Right-click an entity or block, with a preset | Binds the preset at once; if it is already bound to that NPC, unbinds it. |
| Right-click the air | Opens the list to choose or clear the preset. |
| Sneak + right-click | Shows the UUID or position, the bound NPC and the preset. |

The list shows the name and id of every loaded NPC definition. Type to search both (every word must match); arrow keys and Page Up/Down move, Enter or a double click binds, Esc closes. It holds the first 1,000 NPCs by id; name the others in `/talkbox wand <npc>`. The choice is refused when the wand is no longer held, or the target is gone or more than 16 blocks away.

One press does one thing: holding the button does not bind and unbind again.

## Testing a dialogue

`/talkbox test example:brom` starts the same conversation as right-clicking Brom: the variant that applies to you picks the dialogue, the entry rules pick where it starts, and `[npc/]`, `npc.*` variables and affinity are Brom's. `/talkbox test example:brom work_offer` starts at a node of that dialogue instead; put names with a `/` in quotes (`"shop/open"`).

- It is a **real conversation**: actions run, items are given, and it counts for memory, quests and relationships. The reply shows the command that resets your memory of the NPC.
- There is no NPC, so the camera stays still and its gestures, emotes and walking do nothing. Actions that name an NPC (`"npc": "example:pip"`) still move the nearest one. NPCs from the dialogue's `cast` that stand near you still take part.
- An NPC you cannot see in the world (`visible_to`) can be tested too; the reply says so.

With `/talkbox debug on` the overlay shows which entry won and why.

## Dev-mode file watcher

The watcher reloads Talkbox content as soon as you save a file, without typing a command. It is **off by default**.

Turn it on with `"devMode": true` in `config/talkbox/talkbox.json`. The feature toggle `devFileWatcher` (default `true`) can keep dev mode on but the watcher off. `/talkbox dev watch on|off` overrides the config until the server stops (Talkbox never writes the pack config). In dev mode Talkbox also loads the dev overlay folder `<game dir>/talkbox/dev/<pack>/data/...`.

**What it watches**

- the global pack folder `<game dir>/talkbox/packs/` (unless `globalPacks` is off),
- the dev overlay folder `<game dir>/talkbox/dev/` (dev mode only),
- the world datapack folder `<world>/datapacks/` (folder packs only, not zips).

Only `data/<namespace>/talkbox/<category>/**.json` matters. Other datapack folders, `assets/` (speakers, themes and cameras reload with F3+T on the client), `pack.mcmeta`, and editor temp and backup files (`~`, `.swp`, `.tmp`, `.bak`, JetBrains safe-write files, dot files) are ignored. A folder that doesn't exist yet is picked up when it appears (checked every 2 seconds). It also works while single-player is paused, so a change shows in the open conversation.

**What happens on save**

1. Changes are collected until no new change has arrived for 0.4 s (or 3 s after the first change, if you keep saving). Several saves of one file count once.
2. Talkbox content is reloaded; vanilla resources, recipes and tags are not. The content loader reloads all Talkbox categories together, because lint cross-checks references between them (a dialogue that points at a quest, for example). That takes milliseconds for normal packs.
3. Open conversations, trades and cutscenes go on where they can, see [What a reload does to what is open](#what-a-reload-does-to-what-is-open). NPC presentation, markers, barks, triggers and relationships pick up the new content.
4. Every operator online (and the singleplayer host) gets a chat summary: the changed files, the file count and the number of errors and warnings, followed by up to 8 problems, problems in the changed files first. Each problem shows `pack/data/.../file.json:line`. **Click a problem to copy `full/path/file.json:line` to the clipboard**, then paste it into your editor's "go to file" box. Minecraft doesn't let a server open files on the client, so the line is copied rather than opened.

**World datapacks.** Minecraft reads datapack files when the world loads and on `/reload`, so the watcher reads a changed world datapack file itself and puts it in place of the old version. That covers editing, adding and deleting files inside an enabled folder datapack. Adding, removing or renaming a whole datapack folder still needs `/reload` (the watcher says so). Until the next `/reload`, a file the watcher read wins even if a higher-priority datapack has the same id, and `/talkbox reload` goes back to what Minecraft last loaded.

**Safety.** The watcher runs on one daemon thread (`Talkbox dev file watcher`) that only queues file events; parsing, reloading and chat happen on the server thread during the tick. The thread is stopped when the server stops, which includes leaving a singleplayer world and switching worlds, and when you turn the watcher off. It works the same on dedicated servers. It is meant for development: on a live server, leave dev mode off.

### What a reload does to what is open

`/talkbox reload`, `/reload` and the watcher all work the same way: Talkbox compares the old and the new content and touches only what uses changed files. Whitespace does not count as a change; a changed template or parameter changes the dialogues built from it. The reload message says how many conversations, trades and cutscenes were kept, refreshed and ended.

| Open | Unchanged | Changed |
|---|---|---|
| Conversation | goes on untouched, with its timers, waits and actions | goes on in the new version when its node still exists |
| Trade | stays open | shows the new offers and prices; closes when the table is gone |
| Cutscene | plays on | is skipped to its end, and its conversation goes on |

A changed conversation:
- shows the current line or prompt again only if what the player sees is different. Actions and text cues that already ran do not run again, and the rest comes from the new file. Cues are recognized by what they do, wherever they stand now; a cue that ran does not run again with other values. `actions` lists are counted: Talkbox goes on after as many actions as already ran, so an action added before the ones that ran makes the last of them run again. Add new actions at the end while players are in the conversation.
- finds the current line by its id. An unnamed line whose text was edited is found by its place between its neighbors.
- rebuilds a choice menu and keeps the time that is left if `timeout` is the same.
- ends, as it did before, when the dialogue, the node, the current line or the place it would return to is gone, when the node became another kind of node, when nothing can be chosen any more, or while it offers to [resume](resume.md) or plays the resume bridge. A resumable conversation keeps its resume point. A file that no longer loads counts as gone.
- keeps its box theme, camera and pause until the next conversation.

Changing an NPC does not end its conversations; removing it does. A node type of another mod that is waiting for an answer keeps waiting, with the links it had when it was entered. A failed reload changes nothing.

## Missing NPCs

An entity or block stays bound to its NPC when the NPC's file is deleted, renamed or fails to load. Talkbox then tells operators instead of failing silently:

- a bubble with **Missing NPC** and the id above the entity or block, within 32 blocks (hidden for players who turned barks off in their settings),
- an explanation in chat when the operator right-clicks it: the missing id, the file to restore, a similar id if there is one, and the command to unbind it (click a line to copy the important part),
- one warning per missing id in the server log, until the next reload.

Operators are players with the permission `talkbox.notify.orphans`, which without a permission mod means operator level 2 (see [Permissions](permissions.md)). Everyone else sees nothing, and right-clicking does what it would do without Talkbox.

The bubble goes away by itself when the NPC loads again or the entity or block is unbound. `/talkbox unbind <entity>` unbinds an entity. For a block, get a wand for the missing id with `/talkbox wand <id>` and right-click the block.

## Lint

`/talkbox lint` (and the offline tool's `lint`) lists the problems the loader found; [FORMAT.md §5](../FORMAT.md#5-what-the-linter-checks) has the full list of checks. The authoring tools add these checks:

| Check | Severity |
|---|---|
| A flag or variable is read but nothing sets it, and a flag in the same scope with a name one or two letters away is set (`player.hammer_retruned` vs `player.hammer_returned`) | warning |
| One translation key with two different fallbacks | warning |
| A translation key without a fallback | info |

Flags that are only read, or only set, are not lint problems because commands, KubeJS, other mods and the API can set and read them. They are listed by `stats` instead.

## Script export

One row per piece of text, in dialogue flow order: each dialogue starts at its entries and follows `then`, choices (in order), branches and calls depth-first; nodes nothing reaches come last, in file order. Dialogues are sorted by id. With a namespace or everything as the scope, bark lines and quest text (title, description, stage journal, objective labels) follow the dialogues.

| Column | Meaning |
|---|---|
| `line_id` | Stable id: `dialogue#node:line` for lines and choices (the line's `id`, or one [made from its text](../FORMAT.md#43-lines-and-text) when it has none), `dialogue#node:@prompt` for prompts, `choice@hint` for locked hints, `barkset#bark:line` for barks, `quest#@title`, `quest#stage:journal` and `quest#stage/objective:label` for quests. |
| `kind` | `line`, `prompt`, `choice`, `locked_hint`, `bark`, `quest_title`, `quest_description`, `quest_journal`, `quest_objective`. |
| `source`, `node` | Dialogue, bark set or quest id; node, bark or stage. |
| `speaker`, `speaker_name` | Resolved speaker id (line, then node, then dialogue) and the name of the NPC that uses that speaker. |
| `text_markup`, `text_plain` | The text as written, and without markup. Substitutions show as placeholders: `{player}`, `{var=player.nickname}`, `{affinity_tier}`. Translated lines show the fallback; with no fallback the plain text is `{translation.key}`. |
| `condition` | The line's `if`, the choice's `if`, the bark's conditions, or the stage's `fail_if`, in words. |
| `choices` | On a prompt row: the numbered choices with their targets. |
| `goto` | Where the conversation goes next (on the last line of a node, and on choices). `(end)` means the node has no exit. |
| `voice_clip`, `mood` | The line's `voice` and `mood`. |
| `translate_key` | The key, for translated text. |
| `words` | Words in the plain text. |
| `notes` | Line mode (`cycle`, `once`…), actions, `once`/`shown locked` choices, timeouts, objective counts. |

**CSV** opens directly in Excel and LibreOffice: UTF-8 with a byte-order mark, every cell quoted, CRLF line ends, and cells starting with `=`, `+`, `@` or a non-number `-` get a leading `'` so spreadsheets treat them as text (`@trade:…` targets would otherwise become formulas). **Markdown** groups the same rows into one table per node, with the entries of each dialogue listed above it.

[Template](templates.md) instances are exported as the dialogues they become, with their own line ids; the section lists the template. A [resumable](resume.md) dialogue lists its settings, its bridge line (`dialogue#@resume:bridge`) and the texts of its offer.

## Graph export

A Mermaid flowchart per dialogue. Dialogues built from a template name it in their title, and a bridge node gets a dotted `on resume` edge from Start.

- Shapes: rectangles are `lines` nodes (with the first line), diamonds are choices, hexagons are branches, slanted boxes are action nodes, double-edged boxes are calls, rounded boxes are `hand_in`, `input` and `gift`, flags are jumps. Start, End and Return are circles. Trades and sequences are cylinders; other dialogues are trapezoids.
- Edges carry the choice text and its condition (`Got any work? [if Not (Requires flag player.hammer_returned)]`), branch conditions (`if …`, `else`), entry conditions and priorities, `timeout`, and the outcome for hand-in, input and gift nodes. Calls are dotted (`call`, then `after call`). A node with no exit gets a dotted `no exit` edge to End.
- Unreachable nodes are grey and dashed; links to missing nodes are red.

`mermaid` writes a `.mmd` file: one flowchart with a subgraph per dialogue, and links between dialogues in the scope drawn as direct edges. Paste it into any Mermaid viewer (GitHub, GitLab, Obsidian, mermaid.live).

`html` writes one self-contained page: a diagram per dialogue, a table of every node with its type, text and exits, and links between dialogues. Clicking a node in a diagram jumps to its row; exits into other dialogues in the export link to their section (export a namespace to follow every link). The page loads Mermaid 10.9.1 from a pinned jsdelivr URL, because the Mermaid library itself is about 3 MB. Without a connection the node tables and links still work and each diagram shows its Mermaid source instead.

## Stats

`/talkbox stats` prints the totals, the five longest dialogues, the speakers, and up to four items per finding; `/talkbox export stats` writes all of it as Markdown.

| Section | Meaning |
|---|---|
| Totals | Dialogues, nodes, lines, choices, words; bark lines and quest texts. Every template instance counts as a dialogue of its own (a note says how many there are). |
| Per dialogue | Nodes, lines, choices, words, unreachable nodes, nodes without an exit. |
| Per speaker | Dialogue lines, prompts and bark lines by resolved speaker, with words and how many dialogues or bark sets use them. |
| Files that failed to load | Files skipped because of errors (see `/talkbox lint`). |
| Triggers pointing at missing content | A trigger `start` to an unknown dialogue, node, trade or sequence; an unknown `npc`; a `quest` event for an unknown quest. |
| Flags that look like typos | As in Lint above. |
| Unreachable nodes, loops with no way out | From the lint graph analysis. |
| Nodes that end the conversation without `@end` | `lines`, `action`, `branch` (`else`), `call` and `input` nodes with no exit, in dialogues that have entries. These end the conversation, or return to the caller when the dialogue was entered with `call`. Often fine, listed so endings are a choice. |
| Flags read but never set, flags set but never read | From every condition, action, expression, input node and `[var=…/]` tag in every category. |
| Quests no start_quest action offers | Quests that no `talkbox:start_quest` action anywhere starts. |
| Dialogues nothing uses | No NPC, call, jump, trigger or action points at them. |
| Sequences nothing references, bark sets no NPC uses | Only commands could play them. |
| Speaker files nothing uses, speakers without a speaker file | Only when speaker files are visible: in game, folder packs under the global and dev folders, `<world>/datapacks/` and `<game dir>/resourcepacks/`; offline, the pack's own `assets/`. Built-in speakers (`talkbox:narrator`, `talkbox:voice_*`) always count as present. |
| Gestures without a gesture file, emotes without an emote file | Names with a namespace that no file has. Only when such files are visible, in the same places as speaker files. A gesture can still be an animation of a custom model, or come from a zipped resource pack. |
| Models without a file, files nothing uses, problems in model files, poses a model has no animation for | Only when model files are visible, in the same places. See [models](models.md). |

## Offline tool

Core has no Minecraft code, so the same loader, lint and exports run from the command line. From the Talkbox project folder:

```
.\gradlew.bat talkboxTool --args="lint examples/talkbox-example"
.\gradlew.bat talkboxTool --args="stats examples/talkbox-example example"
.\gradlew.bat talkboxTool --args="export script examples/talkbox-example example:brom/main md"
.\gradlew.bat talkboxTool --args="export graph examples/talkbox-example example html --out build/graphs"
.\gradlew.bat talkboxTool --args="export lang examples/talkbox-example report"
.\gradlew.bat talkboxTool --args="export all examples/talkbox-example --out build/authoring-samples"
.\gradlew.bat talkboxTool --args="edit examples/talkbox-example"
```

`<pack>` is a pack folder (one with `data/`) or a folder of packs, loaded in name order like the global pack folder. Exports go to `build/talkbox-exports/` unless `--out` names another folder, and offline file names have no timestamp. `lint` prints `full/path/file.json:line` after each problem and exits with code 1 when there are errors, so it can run in CI. `edit` opens the [editor page](web-editor.md). The tool uses the default pack config and only the built-in conditions and actions: content that uses conditions or actions from KubeJS or another mod gets "unknown type" errors offline.
