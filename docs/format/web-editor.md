# Editor page

A page in your browser for writing dialogues and NPCs: a graph of every dialogue, the same dialogue as a script, forms, live checks and a preview. It runs on your own computer only. Nothing is uploaded and it works without internet.

## Opening it

| How | Works on |
|---|---|
| `/talkbox editor` (also without cheats) | the world you are playing |
| **Open editor** in the [quick-fix panel](editor.md) | the world you are playing |
| `.\gradlew.bat talkboxTool --args="edit <folder>"`, from the Talkbox project folder | a pack folder (one with `data/`) or a folder of packs, without the game |

In game only the owner of a single-player world (also when it is open to LAN) can open it, and only while the world is open. Dedicated servers never have it. `"enabled": false` in the [`editor` settings](editor.md#who-may-use-it) turns it off too.

In game Minecraft asks before it opens the link. `edit` prints the address; open it yourself. It takes `--port <number>` (1024 or higher). Stop it with Ctrl+C.

## What it changes

Every edit changes only its own place in the JSON file; spaces, order and line endings stay as they are. Fields the forms do not know are kept and shown as JSON.

| Where the file is | Saving |
|---|---|
| `<game dir>/talkbox/packs/<pack>/` and, in dev mode, `talkbox/dev/<pack>/` | writes there |
| a folder in `<world>/datapacks/`, when Minecraft uses that pack's file | writes there and applies it without `/reload` |
| a zipped datapack or a mod | makes a copy in `<game dir>/talkbox/packs/editor/`, which wins from then on |

- **New** dialogues, NPCs and packs go to `talkbox/packs` (or an existing dev pack).
- **Save** shows what will change first; Ctrl+S saves at once. Both stop when the pack would get new errors (**Save anyway** is possible) or when a file was changed on disk in the meantime: then you see both texts and choose. JSON that cannot be read is never saved.
- In game, saving reloads the content the same way as the quick-fix panel. The old file is kept in `talkbox/editor/history/` and the change is noted in `talkbox/editor/audit.log`. Without the game no old versions are kept; use version control.
- Files changed by another program show up in the page by themselves.
- Lines and choices without an `id` get the name they are remembered under as `"id"` before they are moved or their text changes ([why](../FORMAT.md#43-lines-and-text)).
- Renaming a node changes the links to it in the same file and lists the other files that name it. What players have seen of that node is forgotten.

Quests, trades, cutscenes and other files open as JSON with the same checks. Resource pack files (speakers, themes, translations) are not changed.

## With the game

- **Play this node in game** starts the dialogue at that node, as the NPC that uses it when there is one; if that NPC is within 8 blocks of you, with that one. It counts as a real conversation. Unsaved changes are saved first.
- **Summon in game** puts the NPC in front of you, **Talk to it** starts its dialogue.

The preview in the page shows the words, effects and pauses. Your theme, fonts and portraits only show in the game.

## Safety

- The page is served at `127.0.0.1` with a random port; other computers cannot reach it, also not in a LAN world.
- The address has a secret code. From the game it works once and for ten minutes, so a copy of it in a log or in the browser history is worth nothing; `/talkbox editor` makes a new one. Without a code the page gets no data and cannot change anything, so other websites cannot use it. The address that `edit` prints works until you stop it.
- Only Talkbox content files inside packs can be read and written.
- Packs can run commands. Open packs from others with the same care as before.
