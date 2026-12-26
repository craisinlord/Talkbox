# Permissions

Talkbox asks the server's permission mod, such as LuckPerms, before letting a player run a command, use the wand or see messages meant for authors and operators. Without a permission mod, or when a node is not set, the operator level in the table decides, so nothing changes for servers that only use `/op`.

| Node | Allows | Operator level when not set |
|---|---|---|
| `talkbox.command.reload` | Reload Talkbox content | 2 |
| `talkbox.command.lint` | List problems in the loaded content | 2 |
| `talkbox.command.integrations` | List the active mod integrations | 2 |
| `talkbox.command.start` | Start a dialogue for players | 2 |
| `talkbox.command.test` | Play an NPC's dialogue without the NPC | 2 |
| `talkbox.command.summon` | Summon an NPC | 2 |
| `talkbox.command.bind` | Bind an entity to an NPC | 2 |
| `talkbox.command.unbind` | Unbind an entity from its NPC | 2 |
| `talkbox.command.wand` | Get a Talkbox Wand; `/talkbox ship` | 2 |
| `talkbox.command.memory` | View and reset what NPCs remember about players | 2 |
| `talkbox.command.quest` | View and change quest progress | 2 |
| `talkbox.command.debug` | Toggle the debug overlay | 2 |
| `talkbox.command.preview` | Preview dialogue markup, gestures and emotes | 2 |
| `talkbox.command.sequence` | Play a cutscene for players | 2 |
| `talkbox.command.bark` | Make an NPC bark | 2 |
| `talkbox.command.event` | Fire a Talkbox event for players | 2 |
| `talkbox.command.trades` | Reset trade stock | 2 |
| `talkbox.command.resume` | View and clear saved conversation positions | 2 |
| `talkbox.command.behavior` | View and change NPC behavior | 2 |
| `talkbox.command.respawn` | List, bring back and cancel dead NPCs | 2 |
| `talkbox.command.triggers` | List, fire and reset triggers | 2 |
| `talkbox.command.regions` | List the regions and structure pieces players are in | 2 |
| `talkbox.command.battle` | Start, stop and list battles | 2 |
| `talkbox.command.build` | Start and list structure builds | 2 |
| `talkbox.command.relationship` | View and change relationships | 2 |
| `talkbox.command.reputation` | View and change faction reputation | 2 |
| `talkbox.command.dev` | Control the content file watcher | 2 |
| `talkbox.command.export` | Export scripts, graphs, language files and statistics | 2 |
| `talkbox.command.stats` | View dialogue statistics | 2 |
| `talkbox.wand` | Use the Talkbox Wand on entities and blocks | `wandPermissionLevel` in `config/talkbox/talkbox.json` (2) |
| `talkbox.editor` | Edit dialogue texts in game ([editor](editor.md#who-may-use-it)), where the config turns it on | 3 |
| `talkbox.editor.powerful` | Change which commands, functions, items and rewards a dialogue has, in the editor | 4 |
| `talkbox.editor.takeover` | Take over a file another player is editing | 3 |
| `talkbox.notify.dev` | See the content file watcher's reload messages | 2, or the singleplayer host |
| `talkbox.notify.orphans` | See which NPCs lost their definition ([missing NPCs](authoring.md#missing-npcs)) | 2 |

A player who may run at least one command sees `/talkbox` with only the commands they may run. For example, with LuckPerms:

```
/lp group moderator permission set talkbox.command.memory true
/lp group builder permission set talkbox.wand true
```

## Where the answer comes from

| Loader | API |
|---|---|
| Forge 1.20.1, NeoForge | The loader's own permission API. All nodes are registered, so permission mods can list them. |
| Fabric 1.21.1 | `fabric-permissions-api` (`fabric-permissions-api-v0`), which permission mods such as LuckPerms bring with them. |
| Fabric 26.1, 26.2, 26.3 | Fabric API's permission API, then `fabric-permissions-api` if it is installed and the first gave no answer. |

If the permission mod fails during a check, the operator level is used and the error is logged once.

## Things to know

- **Consoles, command blocks, functions and dialogue actions** are not checked against nodes; their own command level counts. A `run_command` action that runs as the player uses that player's nodes.
- **A command that runs at a different operator level than the player's own** (raised or lowered by another mod) uses that level and ignores the player's nodes. The comparison is made against the level in the table.
- **Each command node covers the whole command.** `talkbox.command.memory` includes resetting memory, and `talkbox.command.relationship` includes setting values.
- **Commands act with the pack's power.** `talkbox.command.start`, `test`, `sequence`, `event` and `triggers` can run dialogue actions, which may give items or run commands as the server. `export` writes files on the server. Grant them with the same care as operator level 2.
- **Selectors** such as `@a` stay limited by Minecraft to players who may use them; everyone else types a player name.
- **`talkbox.command.wand` gives a wand, `talkbox.wand` lets it work.** A builder usually needs both, plus `talkbox.command.bind` and `unbind` to do the same by command.
- **After changing a node, the command list in chat may be out of date** until the player rejoins, unless the permission mod refreshes it.
