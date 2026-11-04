# Editing texts in game

The quick-fix panel changes the text you are looking at, while you talk to an NPC: a line, a choice, a prompt or the hint of a locked choice. It writes the pack's own JSON file and changes nothing else in it, so a fixed typo is one changed line in your version control.

It does not add lines, nodes or choices, and it does not change conditions, actions or NPCs. Use the [editor page](web-editor.md) in your browser for those (**Open editor**, in your own world), or a text editor with [reload on save](authoring.md#dev-mode-file-watcher).

## Opening it

| How | Opens |
|---|---|
| The pencil in the corner of the dialogue box | what is on screen |
| The **Edit This Line** key (unbound; Controls › Talkbox) | what is on screen, or the last text you saw |
| `/talkbox edit` | the last text you saw |
| `/talkbox edit <dialogue> <node>` | every text of a node; put node names with special characters in quotes |

The panel stays open when the conversation ends under it. On servers the world goes on meanwhile.

## The panel

- **Which text:** with several texts (a menu and its choices), the first button goes through them. The choice you had selected comes first.
- **Where:** when a dialogue is built from a [template](templates.md), the second button chooses what to change.

| Where | Changes |
|---|---|
| In this dialogue | The dialogue's own file. |
| In the template (n dialogues) | The template, so every dialogue that takes this node from it. |
| Only here | Copies the node into this dialogue and changes it there. |
| Parameter *name* | The value this dialogue gives to the template's parameter. |

- The text is shown as it is in the file, with [markup](markup.md) and `{param.…}`. The buttons below it insert tags where the cursor is, or put them around the selected text.
- **Preview** uses the speaker, theme and fonts of your resource packs. Values show a sample: your own name, the `default` of a variable or its name. **Replay** types it again. Gestures, sounds and cameras do not run.
- Mistakes in the markup show while you type. After a short pause the server checks the text with the real loader and shows new problems.
- **Save** (Ctrl+S) writes and reloads. Conversations with this text show the new one right away, everybody else's goes on ([what a reload does](authoring.md#what-a-reload-does-to-what-is-open)). If the file would no longer load, Save says so and becomes **Save anyway**.
- **Undo** and **Redo** (Ctrl+Z, Ctrl+Y) take back typing first, then saves. Undoing a save puts back exactly the old file. It is refused when the file has been changed since.
- **Close** (Esc) asks once when something is not saved.

**Lines without an `id`.** What players have seen is remembered under a name made from the text ([stable ids](../FORMAT.md#43-lines-and-text)). So that a new text does not count as new, saving writes that name into the file as `"id"`: `"Hello"` becomes `{ "id": "_k3xq7abd", "text": "Hi" }`. You can rename it, but then players see the line as new. The panel says when the memory cannot be kept: for a template parameter, or for the other dialogues of a template line with parameters in it.

**Translated texts.** The panel changes the `fallback`. When your language has the key, it says that what you see comes from the language file, which the panel does not change.

## Which files

| The text comes from | Saving |
|---|---|
| `<game dir>/talkbox/packs/<pack>/` and, in dev mode, `talkbox/dev/<pack>/` | writes there |
| a folder in `<world>/datapacks/`, when Minecraft uses that pack's file | writes there and applies it without `/reload` |
| a zipped datapack or a mod | makes a copy in `<game dir>/talkbox/packs/editor/`, which wins from then on |

- The copy stays when the original is updated. The panel then says that the original has changed; delete the copy to use it.
- Files that are not UTF-8, too large, behind a link to another folder, or with a key twice in one object are not written.
- A file that was changed on disk is not overwritten: if only other parts changed, your text goes in; if the text itself changed, the panel loads the current one and keeps yours in the box. Files that are newer on disk than in the game are reloaded first, for the owner of a single-player world and players with `talkbox.command.reload`; others are asked to have it reloaded. A file that would not load is left alone.
- A save that changes nothing writes nothing.
- Everybody else is kept out of a file while you edit it, until you close the panel or do nothing for ten minutes. **Take over** takes it from someone.

Before each write the old file is kept in `talkbox/editor/history/`, at most 50 per file and about 64 MB together; the newest of each file always stays. `talkbox/editor/audit.log` has a line for every change: who, when, which file. Other players with `talkbox.notify.dev` are told in chat.

## Who may use it

In `config/talkbox/talkbox.json`:

```json
"editor": { "enabled": "auto", "maxFileBytes": 524288, "allowPowerful": true, "historyPerFile": 50 }
```

| Field | Meaning |
|---|---|
| `enabled` | `"auto"`: the owner of a single-player or LAN world. `true`: also players with the permission, on servers too. `false`: nobody. Anything else counts as `false`. |
| `maxFileBytes` | Larger files are not edited. |
| `allowPowerful` | `false`: nobody but the owner of a single-player world may change powerful content. |
| `historyPerFile` | Old versions kept of each file. |

Changes apply when the server starts. Permissions ([how they work](permissions.md)):

| Node | Allows | Operator level when not set |
|---|---|---|
| `talkbox.editor` | Using the panel | 3 |
| `talkbox.editor.powerful` | Changing powerful content | 4 |
| `talkbox.editor.takeover` | Taking over a file | 3 |

**Powerful content.** A text can run actions with `[action=…/]`, and a template parameter can end up in a condition or a command. Without `talkbox.editor.powerful` a save may only change what players read. Talkbox compares everything before and after, with all templates filled in, and refuses a save that

- changes anything but the text of lines, prompts, choices and locked hints, for example a condition, a target or an action that uses the same template parameter;
- adds, removes or changes an action tag. Only `gesture`, `emote`, `play_sound`, `toast`, `wait` and `end` are free. Everything else counts as powerful, such as flags, variables, items and commands, and so does every action of another mod. In a text with a powerful tag, no gesture, emote or action tag may be added, removed or moved past another;
- puts a template parameter into a tag;
- makes an already taken choice new, or a line that is said only once or runs something powerful;
- keeps a file with powerful content, or an NPC, from loading.

Other text in a line with a powerful tag can be changed.

The server decides everything: it finds the file itself from what it shows you, so a changed client cannot name a file. Grant `talkbox.editor` with care all the same: it changes what every player reads.
