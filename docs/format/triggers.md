# Triggers

Triggers start a dialogue, a sequence or a list of actions when something happens in the world, without the player clicking an NPC: walking into a region, using an item, joining for the first time, dying, earning an advancement, a quest changing, a variable changing, or a custom event from a command or another mod.

- Schema for editor autocomplete: [`schema/trigger.schema.json`](../../schema/trigger.schema.json).
- Working example: [`examples/talkbox-example/data/example/talkbox/trigger/chapter1.json`](../../examples/talkbox-example/data/example/talkbox/trigger/chapter1.json) has a welcome on first join, a region at the village, a letter that opens when used, and Brom reacting to your first iron.

Triggers need no client change and no new network messages; a start uses the normal conversation and sequence messages. The feature toggle `triggers` in `config/talkbox/talkbox.json` (default `true`) turns the whole system off.

## Trigger sets

A trigger set lives at `data/<namespace>/talkbox/trigger/<path>.json`. Its id comes from the path, like every other file (`data/example/talkbox/trigger/chapter1.json` is `example:chapter1`).

```json
{
  "format": 1,
  "triggers": [
    { "id": "mill_enter",
      "event": { "type": "region", "on": "enter", "dimension": "minecraft:overworld",
                 "box": { "from": [100, 60, -40], "to": [120, 80, -20] } },
      "if": { "type": "talkbox:flag", "flag": "player.met_brom" },
      "once": true, "priority": 10, "busy": "queue",
      "start": "@sequence:example:mill_intro",
      "actions": [ { "type": "talkbox:set_flag", "flag": "player.saw_mill" } ] },
    { "id": "well_whisper",
      "event": { "type": "region", "sphere": { "center": [0, 64, 0], "radius": 6 } },
      "cooldown": 600, "start": "@dialogue:example:well/whisper", "npc": "example:pip" },
    { "id": "mom_letter", "event": { "type": "item_use", "item": "minecraft:paper" },
      "start": "@dialogue:example:letters/mom", "speaker": "example:mom", "consume": 0 },
    { "id": "welcome", "event": "first_join", "start": "@dialogue:example:narrator/welcome" },
    { "id": "nether", "event": { "type": "dimension_change", "to": "minecraft:the_nether" },
      "once": true, "start": "@dialogue:example:pip/nether_warning", "npc": "example:pip" },
    { "id": "after_death", "event": "respawn", "max_per_day": 1, "delay": 1, "start": "@dialogue:example:narrator/again" },
    { "id": "slayer", "event": { "type": "kill", "entity": "#minecraft:undead" }, "cooldown": 60,
      "actions": [ { "type": "talkbox:add", "variable": "player.undead_kills" } ] },
    { "id": "bridge_done", "event": { "type": "flag", "variable": "global.bridge_repaired", "to": true },
      "scope": "world", "once": true, "start": "@sequence:example:bridge_celebration" }
  ]
}
```

Each trigger's memory (how often and when it fired) is keyed `<set id>#<trigger id>`, the same way bark memory is, so give every trigger a stable `id`.

## Trigger fields

| Field | Default | Meaning |
|---|---|---|
| `id` | made from `event` and `start` | Stable key for memory. A trigger without one is a warning: changing its event or `start` forgets that it fired. |
| `event` | required | What happens: a type name (`"first_join"`) or an object with `type` and its fields (below). |
| `if` | always | Condition, checked with the player's context when the event happens and again when the start is dispatched. |
| `once` | `false` | Fires at most once per scope. |
| `cooldown` | `0` | Seconds before it can fire again. |
| `max_per_day` | `0` (unlimited) | Fires at most this many times per Minecraft day. |
| `scope` | `player` | `world` shares once, cooldown and per-day memory between all players, so a world-scope `once` trigger fires for one player only. |
| `priority` | `0` | Order among triggers that fire together, and the priority of the conversation it starts (used by `interrupt`). |
| `busy` | `queue` (`skip` for `item_use`) | What to do when the player is already in a conversation or sequence: `queue`, `skip` or `interrupt`. |
| `expire` | `30` | Seconds a queued start waits before it is dropped. `0` keeps it until the queue is full. |
| `when_calm` | `false` | Waits until the player has not lost health for 5 seconds, for 30 seconds at most, and then starts anyway. `expire` counts from the end of those 30 seconds. A player who leaves the game while it waits gets it after they join again. A `region` trigger with `on: enter` only starts while the player is still in the region; walking back in fires it again. Good for scenes that play on arriving somewhere dangerous. |
| `inside` | none | Structure id or `#tag` the player has to stand in when it starts. If they walk out, die or leave the game before it starts, it is kept and starts when they are back in such a structure. It never expires while it waits. Use it for scenes that show the structure the player just reached. |
| `delay` | `0` | Seconds between the event and the start. Conditions and limits are checked again when the delay ends. A reload keeps waiting triggers as long as a trigger with the same id and event type still exists. |
| `start` | none | `@dialogue:<id>[#node]` or `@sequence:<id>`. Other targets are an error. |
| `npc` | none | Speaker NPC: the nearest loaded entity bound to that NPC that the player can see, or else a virtual NPC (no entity). |
| `require_npc` | `false` | Skip the trigger when no loaded, visible `npc` is near the player. |
| `speaker` | none | Speaker for the lines when there is no NPC: an item participant for `item_use`, the narrator otherwise. |
| `actions` | none | Run right before `start`, when it is dispatched. Without a `start` they run at once, even while the player is busy. |
| `consume` | `0` | `item_use` only: items taken from the used stack when the start launches. Never taken in creative. |

## Events

| `type` | Fields | Fires when |
|---|---|---|
| `region` | `on`: `enter` (default) or `leave`; `dimension` (optional, any if omitted); exactly one of `box {from, to}` (inclusive block corners) or `sphere {center, radius}`. Or, inside a structure: `structure`, optional `piece`, optional `box` or `sphere` in the piece's axes ([below](#regions-in-structure-pieces)) | The player crosses the region's edge. |
| `item_use` | `item` (id or `#tag`, required); `sneaking` (optional `true`/`false`) | The player right-clicks with the item in hand (not on a block or entity). |
| `first_join` | none | A brand-new player joins for the first time. With a `delay`, a player who leaves before it ends gets it on their next join. |
| `join` | none | Any player joins. |
| `advancement` | `advancement` (optional) | The player earns an advancement. Without an id, any advancement except recipe unlocks (`*:recipes/*`). |
| `quest` | `quest`, `state` (`active`, `completed`, `turned_in`, `failed`, `abandoned`), `stage`, `reason` (`time_limit`, `condition`, `requested`, `abandoned`), `repeat` (with `turned_in`: `true` for repeat turn-ins only, `false` for the first only), all optional | A quest starts, changes stage, completes, is turned in, fails or is abandoned. `abandoned` only matches triggers that ask for it. See [quests.md](quests.md). |
| `death` | `damage` (damage type id or `#tag`), `killer` (entity type id or `#tag`), optional | The player dies. |
| `respawn` | none | The player respawns after dying (not when leaving the End). |
| `dimension_change` | `from`, `to` (optional) | The player arrives in another dimension. |
| `sleep` | `phase`: `wake` (default) or `start` | `start` when the player lies down; `wake` only when they wake up in the morning, not when they get out of bed at night. |
| `kill` | `entity` (id or `#tag`, optional) | The player kills an entity. |
| `flag` | `variable` (a `player.*`, `team.*`, `village.*` or `global.*` variable, required; a `team.*` change reaches every online member); `to` (optional `true`, `false`, number or string) | The variable's value actually changes (and equals `to`, if given). |
| `affinity_tier` | `npc` (optional, any NPC if omitted); `tier` (optional, any tier if omitted); `direction`: `up`, `down` or `any` (default) | The player's affinity with the NPC moves into another tier (and that tier is `tier`, if given). See [Relationships](relationships.md). |
| `npc_died` | `npc` (optional, any NPC if omitted); `by_player`: `true` or `false` (default) | An NPC dies. Fires for every online player, or with `by_player` only for the player who killed it. |
| `npc_respawned` | `npc` (optional, any NPC if omitted) | An NPC comes back to life. Fires for every online player. See [Respawning](respawning.md). |
| `custom` | `event` (id, required) | `/talkbox event <player> <id>` or `TalkboxServerApi.postEvent(player, id)`. |
| `othermod:event` | whatever that mod defines | A trigger event from another mod ([Java API](../api.md#trigger-events)). Without that mod, the trigger file does not load, so keep such triggers in a file of their own. |

Ids in `item`, `damage`, `killer`, `entity`, `dimension`, `from`, `to`, `advancement`, `structure` and `piece` default to the `minecraft` namespace; `quest` and `custom` ids default to the file's namespace.

### Regions in structure pieces

Generated structures have no fixed coordinates, and in a jigsaw structure the rooms move between seeds. A region with a `structure` is anchored to the structure's pieces instead of the world, so a scene can start in one room:

```json
{ "id": "echo_grand_library",
  "event": { "type": "region", "structure": "integrated_stronghold:stronghold",
             "piece": "integrated_stronghold:grand_library/grand_library",
             "box": { "from": [-3, -2, -3], "to": [3, 2, 3] } },
  "once": true, "start": "@sequence:example:echo/grand_library" }
```

| Field | Default | Meaning |
|---|---|---|
| `structure` | required | A structure id or `#tag` the player must be inside. |
| `piece` | any | The template id of the jigsaw piece, a list of them, or a prefix ending in `*` (`"integrated_stronghold:portal_room/*"`). Without it, any piece of the structure counts. |
| `box` | whole piece | `{ "from": [x, y, z], "to": [x, y, z] }`: corners in blocks from the center of the piece's bounding box, in the piece's own axes. Decimals are allowed, and the corners are not widened by a block the way world boxes are, so `[-3, -2, -3]` to `[3, 2, 3]` is 6 blocks across. |
| `sphere` | whole piece | `{ "center": [x, y, z], "radius": r }`, the center an offset from the piece's center (default `[0, 0, 0]`). |
| `on`, `dimension` | | As for any region. |

Offsets turn with the piece: `[0, 0, -5]` is always the same side of the room, whichever way it generated. x and z are the axes of the template as saved in its structure block (rotation `none`); y is up and does not turn. A box only counts inside the piece's own bounding box.

The player is in the smallest piece around them, so where a corridor's box overlaps a room's, the corridor wins in the overlap. Only pieces built from a single template have a template id (`PoolElementStructurePiece`s from vanilla and Integrated API jigsaw pools); other pieces, such as those of vanilla strongholds or mansions, only match without `piece`.

`/talkbox regions` prints the structure and piece each player stands in, with its template id, rotation, bounding box and the player's offset from its center in the piece's axes: stand where the scene should start and copy the numbers.

Cost: the structure lookup runs on the same sampled position as other regions, only while some trigger names a structure, and only for the structures the triggers name. The piece the player is in is kept until they leave its box, so walking around a room reads no world data.

### How each event is detected

- **Regions and dimension changes** use the player's position, sampled about once a second when they have moved at least a block. A region thinner than 2 blocks can be crossed between samples. Being inside a region when you log in does not count as entering it, and neither does being inside after `/reload`: the first position after either only records where you are. Leaving a dimension counts as leaving its regions; a region without `dimension` is left and entered again on the other side.
- **Advancements**, **kills** and **quest changes** come from the same events the quest system uses.
- **Flags** fire when an action, a dialogue, a quest reward, a command or `TalkboxServerApi.setVariable` changes the value. A `player.*` change goes to that player. A `global.*` change goes to every online player, each checked against their own memory; use `"scope": "world"` with `"once": true` for a single fire. A `village.*` change goes to the players in that village. A trigger never answers a change made by its own actions or start: not for the same player, and for a `global.*` change or a world-scope trigger not for anyone.
- **Order:** triggers on a flag, a quest or an affinity tier run when the change that caused them is finished: a quest has reached its new stage, another trigger's actions and memory are done. This is still the same tick, and before the next line of a conversation. A chain of more than 16 triggers causing each other is cut off with a warning in the log.
- **Custom events** come only from `/talkbox event` and the API. Advancement ids posted as story events (for sequences and barks) do not fire `custom` triggers, so an advancement never fires twice.

## Item data (no JSON needed)

Any item stack carrying a `talkbox` compound in its custom data starts a dialogue or sequence when used:

| Key | Meaning |
|---|---|
| `dialogue` | `"ns:id"` or `"ns:id#node"` |
| `node` | Node, when it is not in `dialogue` |
| `sequence` | A sequence id; wins over `dialogue` |
| `speaker` | Speaker id for the item's lines |
| `npc` | Speaker NPC, resolved like a trigger's `npc` |
| `consume` | Items taken when it starts (not in creative) |

- 1.21 and 26.x: `/give @p paper[custom_data={talkbox:{dialogue:"example:letters/brom_note",speaker:"example:brom"}}]`
- 1.20.1: `/give @p paper{talkbox:{dialogue:"example:letters/brom_note",speaker:"example:brom"}}`

Stack data wins over JSON `item_use` triggers, which act as the fallback for item types. Item-data starts skip when the player is busy, and have no once or cooldown memory beyond a built-in one-second debounce per player; put conditions in the dialogue's entries instead.

When an item start launches, the vanilla use is cancelled, so a written book does not open and food is not eaten. If the start is queued, skipped or fails, the item works as usual.

## Conflicts, queueing and memory

Every start goes through one busy-aware queue:

- A player is busy while in a conversation or sequence, for half a second after one ends, and while dead.
- An idle player gets the start at once. A busy player gets it according to `busy`: `skip` drops it, `queue` waits (up to 8 per player, best priority first, then oldest), `interrupt` replaces the current conversation only if its priority is strictly lower, and otherwise queues. Player interactions start at priority 0 and commands at 1000, so `interrupt` needs a priority of 1 or more.
- Conditions and limits are checked again when a queued start is dispatched. Memory (once, cooldown, per day) is written only when the start actually launches, so a trigger that expires in the queue can fire again later. A trigger already waiting is not queued a second time.
- When several triggers fire for one player at once they go in order of priority, then of how specific the event is (an exact item beats a tag, a named advancement beats any); each follows its own `busy` policy.
- Events while the player is dead (including the death itself) are held and replayed 20 ticks after they respawn. The death itself is saved, so a player who quits on the death screen gets their `death` triggers once they come back and respawn; the other held events are lost.

Memory lives in the player's data (section `triggers`, schema 1) and, for world-scope triggers, in the world's global data (also `triggers`). Region positions and the queue are in memory only. A trigger set off by the actions of a cutscene that is wrapped up [because the player left](sequences.md#skipping) is saved and starts on their next join instead.

## Commands

| Command | Does |
|---|---|
| `/talkbox triggers list [<player>]` | Every loaded trigger; with a player (or when run by one), how often it fired for them and whether it is ready. |
| `/talkbox triggers reset <player> [<set> [<id>]]` | Forgets trigger memory: all of the player's, one set or one trigger (world-scope entries too). |
| `/talkbox triggers fire <player> <set> <id> [force]` | Fires a trigger now. Without `force` its condition and limits still apply. |
| `/talkbox regions [<player>]` | Which trigger regions each player is in, the structure pieces they stand in (template, rotation, box, offset from the piece's center), and every piece region. |
| `/talkbox event <player> <id>` | Posts a custom event (also advances `custom` quest objectives, resumes waiting sequences and plays matching barks). |

The server log at debug level has a line for every trigger that fires or is skipped, with the reason.

## API

- `TalkboxServerApi.postEvent(player, id)` posts a custom event to triggers and quest objectives.
- `TalkboxServerApi.runTrigger(player, set, id, force)` fires one trigger.
- `TalkboxListener.triggerFired(player, set, id)` is called after a trigger launches.

## Lint

| Problem | Severity |
|---|---|
| Unknown event type | error |
| Region with neither or both of `box`/`sphere`; radius ≤ 0 | error |
| `piece` without `structure`; a piece region with both `box` and `sphere` | error |
| A `piece` prefix with a `*` that is not last, or without a namespace | error |
| `start` that is not `@dialogue:` or `@sequence:` | error |
| Unknown dialogue, node or sequence | error |
| Unknown `npc` | error |
| Duplicate ids (the later trigger is dropped) | error |
| Negative `cooldown`, `delay` or `expire` | error |
| `item_use` without `item` | error |
| `flag` with an invalid variable, or one that is not `player.*`, `team.*`, `village.*` or `global.*` | error |
| Missing `id` | warning |
| `once` together with `cooldown` or `max_per_day` | warning |
| `consume` on a non-item trigger | warning |
| Neither `start` nor `actions` | warning |
| `require_npc` without `npc` | warning |
| `quest` event naming an unknown quest | warning |
| Empty set | warning |
| `busy: interrupt` with priority ≤ 0 | info |
| A piece region's `structure` that is not a registered structure or structure tag (on load in the log, and in `/talkbox lint`) | warning |
| Region without `dimension` (world regions only) | info |
| A piece region's box or sphere spanning more than 256 blocks | info |
| Region thinner than 2 blocks horizontally | info |
| `first_join` with `once` (redundant) | info |
