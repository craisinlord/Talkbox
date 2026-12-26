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
| resource pack files in a folder in `<game dir>/resourcepacks/` | writes there; in game the resources reload by themselves |

- **New** dialogues, NPCs and packs go to `talkbox/packs` (or an existing dev pack).
- **Save** shows what will change first; Ctrl+S saves at once. Both stop when the pack would get new errors (**Save anyway** is possible) or when a file was changed on disk in the meantime: then you see both texts and choose. JSON that cannot be read is never saved.
- In game, saving reloads the content the same way as the quick-fix panel. The old file is kept in `talkbox/editor/history/` and the change is noted in `talkbox/editor/audit.log`. Without the game no old versions are kept; use version control.
- Files changed by another program show up in the page by themselves.
- Lines and choices without an `id` get the name they are remembered under as `"id"` before they are moved or their text changes ([why](../FORMAT.md#43-lines-and-text)).
- Renaming a node changes the links to it in the same file and lists the other files that name it. What players have seen of that node is forgotten.

Every kind of file has a form next to its JSON:

| Kind | Form |
|---|---|
| Dialogues, templates | graph and script |
| NPCs | name, dialogue, looks, equipment, behavior (places, schedules, patrol, home, respawn), relationship, combat, mount, pet, backpack, curios, auto-bind |
| Quests | header, stages with their objectives (fields per objective type, waypoints), rewards, failure; the side shows the quest as the journal does and which files use it |
| Trades | the Shop form: offers, costs and results, stock and restock |
| Cutscenes | a timeline: one row per track, each step at its start time; click a step for its fields, drag it to set `at` |
| Barks, triggers, relationships, factions, battles | a form made from the [schemas](../../schema/); the side says in plain words what the file does |
| Speakers, themes, camera presets, gestures, emotes, models, styles | a form made from the schemas; themes show their box and name plate, other files the pictures they name; gestures and emotes have **Try in game** |
| Translations | one table per namespace: every text key the pack uses, one column per language file, empty cells for missing ones |

- A field that can take several shapes (a line or a list of lines, a trigger by name or with details) has a small select that switches between them.
- Fields that name another file (an NPC, quest, dialogue, shop, faction, …) list the ones in the packs, with **Open**, and **New** when empty.
- Positions take `x y z`; in game **Here** fills in where you stand (or, for block areas, the block you look at). For a trigger area, press **Here** on each corner; it also fills in the dimension when that is empty. Areas inside a structure piece count from the piece, so they have no **Here**.
- The `⋯` button above a file duplicates, renames or deletes it. Renaming also changes the files in the same pack that name it, also in markup tags and expressions, and lists those it cannot change. Deleting asks first and cannot be undone.
- **New file of another kind** in the file list makes a quest, shop, bark set, trigger, relationship, faction, battle, cutscene, speaker, theme, camera preset, gesture, emote, model, style or translation with a small start.
- The side of every form lists the files that use this one (**Used by**).
- **Stats** shows the same findings as `/talkbox stats` (unreachable nodes, unused files, flags set but never read, …) and where each flag and variable is set and read, with links.
- **?** opens the help page for the kind of file that is open.
- Conditions and actions have a form for each type. **All of** and **One of** groups can sit inside each other, and the actions of a `talkbox:sequence` open as their own list (**Change these**, then **Keep these** to go back).
- An expression is checked while you type: the page names the mistake and where it is, or what the expression reads. The buttons below it add operators, functions and the flags the packs use.
- Saving any file other than a dialogue needs the right to change powerful content (see [who may use it](editor.md#who-may-use-it)).

Resource pack files are only changed in folders in `resourcepacks/`, because the game reads them only from there; turn the pack on under Options, Resource Packs. In game the ones in `talkbox/packs` are shown but not changed. Zipped resource packs and mods are not changed. With `edit` without the game, the `assets/` folder of the pack is changed; press F3+T in game afterwards.

## Pictures and sounds

**Pictures and sounds** lists every PNG under `assets/<namespace>/textures/` and every Ogg sound under `assets/<namespace>/sounds/` in the packs, with a preview, a play button, its size and **Copy id**.

- **Add files**, or drop files on the list, puts them into a resource pack folder: pick the namespace, folder and name. Pictures must be PNG (up to 2 MB, 8192 pixels a side); sounds must be Ogg Vorbis (up to 6 MB). JPEG, WebP, GIF, WAV, MP3, FLAC and Ogg Opus are refused with a note on how to convert them.
- Sounds can be added to the namespace's `sounds.json` as a sound event of the same name, which the `play_sound` action and other mods need. Voice clips, sound steps and music play the file either way. Sounds longer than 12 seconds are streamed.
- **Replace** keeps the id, so every file that uses it shows the new one. **Delete** asks first and also removes the sound event it made. In game the old file is kept in `talkbox/editor/history/`.
- Fields that take a picture or a sound (NPC skin, portraits, theme and model textures, voice clips, voice blips, sound steps, music, `play_sound`) have **Choose**, which lists the matching files and can add a new one.
- Stereo sounds do not fade with distance; the page says so when you add one.

## With the game

- **Play this node in game** starts the dialogue at that node, as the NPC that uses it when there is one; if that NPC is within 8 blocks of you, with that one. It counts as a real conversation. Unsaved changes are saved first.
- **Summon in game** puts the NPC in front of you, **Talk to it** starts its dialogue.
- **Try in game** on a gesture or emote plays it on the nearest NPC beside you (within 16 blocks); summon one first.
- **Play in game** plays a cutscene for you. **Play from here** starts every track at the time of the chosen step; the camera, fade and letterbox are set as they would be at that point. Times after a step that waits are guessed.

The preview in the page shows the words, effects and pauses. Your theme, fonts and portraits only show in the game.

## Safety

- The page is served at `127.0.0.1` with a random port; other computers cannot reach it, also not in a LAN world.
- The address has a secret code. From the game it works once and for ten minutes, so a copy of it in a log or in the browser history is worth nothing; `/talkbox editor` makes a new one. Without a code the page gets no data and cannot change anything, so other websites cannot use it. The address that `edit` prints works until you stop it.
- Only Talkbox content files inside packs, and PNG and Ogg files in resource pack folders, can be read and written.
- Packs can run commands. Open packs from others with the same care as before.
