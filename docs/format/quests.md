# Quests

Quest files live at `data/<ns>/talkbox/quest/<path>.json`. The id is `<ns>:<path>`. Schema: [`schema/quest.schema.json`](../../schema/quest.schema.json). Examples: `examples/talkbox-example/data/example/talkbox/quest/pip/` (a timed delivery with a waypoint and a bonus objective, and a daily quest with an "any one of" group).

```json
{
  "format": 1,
  "title": "Bread for Brom",
  "giver": "example:pip",
  "time_limit": "5m",
  "on_fail": [{ "type": "talkbox:set_flag", "flag": "player.bread_went_cold" }],
  "auto_complete": true,
  "stages": [
    {
      "key": "deliver",
      "journal": "Take the warm bread to Brom before it goes cold.",
      "objectives": [
        { "key": "brom", "type": "talk_to", "npc": "example:brom", "waypoint": "example:brom" },
        { "key": "poppies", "type": "collect", "item": "poppy", "count": 3,
          "bonus": [{ "type": "talkbox:give_item", "item": "minecraft:emerald", "count": 2 }] }
      ]
    }
  ],
  "rewards": [{ "type": "talkbox:give_item", "item": "minecraft:cookie", "count": 4 }]
}
```

## Quest fields

| Field | Default | Meaning |
|---|---|---|
| `title` | **required** | Text or `{"translate": …}`. Shown in the journal, tracker and toasts. |
| `stages` | **required** | At least one stage (below). |
| `description` | none | Journal description. |
| `category` | `main` | Journal group: text or a lang key. |
| `icon` | none | Item id for toasts (namespace defaults to `minecraft`). |
| `giver` | none | NPC that offers it (gets the `!` marker while it can be started). |
| `turn_in` | the giver | NPC that takes the turn-in (gets the `?` marker). |
| `requires` | none | Quest id or list; each must have been turned in at least once. |
| `prerequisites` | always | Condition checked before the quest can start. |
| `rewards` | none | Actions run once per turn-in. |
| `choose_one` | none | Reward groups; the player picks one option per group before the turn-in. |
| `repeatable` | `false` | See [Repeatable quests](#repeatable-daily-and-weekly-quests). |
| `fail_if` | none | Condition. The quest fails when it passes while the quest is active. `fail_when` is the older name; use one of the two. |
| `time_limit` | none | See [Time limits](#time-limits). Counted from the start. |
| `on_fail` | none | Actions run when the quest fails for any reason, including `talkbox:fail_quest`. |
| `retry` | `true` | Whether a failed quest can be started again (from the first stage, with a fresh timer). `false` makes failure permanent. |
| `abandonable` | `true` | Whether the player can abandon it from the journal (and `talkbox:abandon_quest` works). |
| `on_abandon` | none | Actions run after the player abandons it. Lint warns when `abandonable` is `false`. |
| `hidden_until_started` | `false` | Leave it out of "discoverable" lists. |
| `auto_complete` | `false` | Turn in automatically when the last stage completes (no turn-in NPC needed). |
| `track_on_start` | `true` | Pin it to the HUD tracker when it starts (at most 3 are tracked). |

## Stages

| Field | Default | Meaning |
|---|---|---|
| `key` | **required** | Unique within the quest. |
| `journal` | none | Journal text while this stage is current. |
| `objectives` | none | A stage with no required objectives (and no groups) only advances through actions (`talkbox:advance_quest`, `talkbox:set_quest_stage`). |
| `order` | `any_order` | `sequential` makes each required objective wait for the ones before it. A group counts as one step. |
| `groups` | none | "Any N of these" groups (below). |
| `on_complete` | none | Actions run when the stage completes. |
| `next` | the next stage | A stage key or a list of `{"if": …, "stage": …}` / `{"if": …, "complete": true}` branches. |
| `final` | `false` | Completing this stage completes the quest. |
| `fail_if` | none | Fails the quest when it passes while this stage is current. |
| `time_limit` | none | Counted from when the stage is entered. |
| `on_fail` | none | Runs before the quest's `on_fail` when the quest fails during this stage. |

Unknown stage fields are a warning.

## Objectives

| Field | Default | Meaning |
|---|---|---|
| `key` | **required** | Unique within the quest. |
| `type` | **required** | Objective type (table below). |
| `count` (or `required`) | `1` | How many. |
| `label` | per type | Journal text. `{progress}` and `{required}` are replaced, in translations too. Without it, the key `talkbox.objective.<type>` (such as `talkbox.objective.talkbox.collect`) or an English description. |
| `optional` | `false` (`true` with `bonus`) | Not needed to finish the stage. |
| `bonus` | none | Actions granted at the turn-in when this optional objective is done. Writing `"optional": false` with a bonus is a warning (it would always be granted). |
| `group` | none | Key of a group in the same stage. Grouped objectives cannot be optional. |
| `waypoint` | none | See [Waypoints](#waypoints). |

| Type | Fields |
|---|---|
| `collect` | `item` (id or `#tag`), `consume` (take the items at the turn-in, also when an earlier stage asked for them; until the player has them all, the quest cannot be turned in) |
| `hand_in` | `item`, `npc` (filled by a dialogue `hand_in` node) |
| `kill` | `entity` (id or `#tag`) |
| `talk_to` | `npc` |
| `reach_node` | `dialogue`, `node` |
| `visit` | `dimension`, `structure`, `biome` or `position` (`{"x", "y", "z", "radius"}`) |
| `advancement` | `advancement` |
| `craft` | `item` |
| `interact_block` | `block`, optional `npc` |
| `condition` | `condition`, `sticky` (default `true`) |
| `custom` | `event` (an id, posted by `/talkbox event`, `TalkboxServerApi.postEvent`, or `postQuestEvent` from the API or KubeJS) |

### Optional objectives and groups

```json
"groups": [{ "key": "basket", "need": 1, "label": "Fill one basket" }],
"objectives": [
  { "key": "wheat", "type": "collect", "item": "wheat", "count": 6, "consume": true, "group": "basket" },
  { "key": "carrots", "type": "collect", "item": "carrot", "count": 4, "consume": true, "group": "basket" }
]
```

- A stage completes when every ungrouped required objective is done and every group has at least `need` members done. Lint errors: an unknown group, a duplicate group key, or a `need` larger than the group.
- Once a group is satisfied, its unfinished members are shown as skipped (`[-]`) and lose their waypoints.
- At the turn-in only the first `need` finished members of a group are handed in, so `consume` takes one basket, not both.
- Group `label` defaults to "Any N of:". Bonus objectives show "(bonus)" in the journal; other optional ones show "(optional)".

## Failure

A quest fails when its or the current stage's `fail_if` passes, when a time limit runs out, or through `talkbox:fail_quest`. Checks run about once a second and on every quest event, only while the quest is **active**: timers stop once it is ready to turn in. On failure the quest leaves the tracker, the client shows a "Quest Failed" toast with the reason ("Out of time", "Conditions failed"), the journal shows it as failed with the reason, and the stage's then the quest's `on_fail` actions run. The reason (`time_limit`, `condition`, `requested`) is stored and can be checked:

```json
{ "type": "talkbox:quest", "quest": "example:pip/delivery", "reason": "time_limit" }
```

### Time limits

`time_limit` is a tick count (game clock, as before), a duration string, or an object:

```json
"time_limit": "10m"
"time_limit": { "duration": "1h30m", "clock": "real" }
```

Durations combine a number and a unit: `t` ticks, `s`, `m`, `h`, `d`. On the **game clock** (the default) they convert at 20 ticks per second and `d` is one Minecraft day (24000 ticks); the timer only runs while the world runs, so it pauses when a singleplayer game is paused or the server is down. On the **real clock** they are wall-clock time (`d` is 24 hours) and keep running while the player is offline. When both the quest and the stage have a limit, the one that ends first wins; lint warns when a stage limit is not shorter than the quest's on the same clock.

The journal shows "Time left: 4:32" and the HUD tracker shows the countdown next to the title. The client counts down locally and the server re-sends timed quests every 10 seconds to correct drift.

### Abandoning

Open, abandonable quests show "[Abandon quest]" under their entry in the journal; it asks for a second click. Abandoning a first run forgets the quest (it can be started again). Abandoning a repeat run puts it back to its last turn-in, so the completion count and cooldown are kept. `on_abandon` runs afterwards. Commands: `/talkbox quest <player> <quest> abandon`; action `talkbox:abandon_quest`.

## Repeatable, daily and weekly quests

| Form | Meaning |
|---|---|
| `true` | Can be started again right after the turn-in. |
| `"daily"` / `"weekly"` | Once per game day / per seven game days. |
| a number or `"12h"` | Cooldown after the turn-in (ticks or a duration, game clock). |
| `{"cooldown": …, "clock": "real", "reset_hour": 4, "limit": 10}` | Object form. |

- **Default: the game clock.** A game day starts at sunrise (day time 0), and sleeping through the night counts as a new day, because Talkbox stores the overworld's day counter at the turn-in. Quest records saved before this was added fall back to 24000-tick blocks of world time.
- `"clock": "real"` makes `daily` reset every day at `reset_hour` (0–23, **UTC**, default 0) and `weekly` reset on Mondays at that hour. Durations on the real clock are wall-clock time. `reset_hour` without the real clock is a warning.
- `limit` caps the number of completions (0 = no limit).
- Every turn-in raises the completion count. It is a condition (`"min_completions": 3`, `"max_completions": 0` on `talkbox:quest`) and an expression function (`quest_completions("example:pip/daily_greens")`).
- The journal shows "Daily - completed 3 times" (or "3/10") and, while on cooldown, "Available again in 5h 12m".

## Waypoints

```json
"waypoint": "example:brom"
"waypoint": [12, 64, -8]
"waypoint": { "npc": "example:brom", "pos": [0, 70, 0], "dimension": "overworld", "label": "Brom" }
```

A string is an NPC, an array is a position, and the object form can have both: the nearest loaded, visible entity of that NPC is followed, and `pos` is the fallback while it is not loaded. `dimension` defaults to `minecraft`'s namespace; without it the point shows in any dimension. The label defaults to the objective's label. Lint warns about unknown NPCs.

The pack toggle `questWaypoints` in `config/talkbox/talkbox.json` (default `true`) stops the server from sending waypoints. Waypoints are sent for **tracked, active** quests, for objectives that are open, accepting progress (sequential order) and not in a satisfied group. The server recomputes them once a second (positions snap to the block centre) and only sends changes.

On the client:
- the HUD tracker prefixes the objective with an arrow relative to where the player is facing and the distance (`↗ 120m`), or `•` in another dimension;
- a world marker (a diamond and "label (distance)") is drawn through walls, clamped to 40 blocks from the camera for far targets and hidden within 2 blocks. Over an NPC that is loaded on the client (or a bound block) it follows that NPC and sits above its name, title, quest marker, bark bubble and emote; several waypoints on one NPC stack;
- map mods get the points (below).

### Map integrations

| Mod | Targets | How |
|---|---|---|
| JourneyMap | Fabric and NeoForge 1.21.1, 26.1, 26.2, 26.3 | A JourneyMap API v2 client plugin (`compat/journeymap`, Fabric entrypoint `journeymap`, NeoForge annotation scan) adds non-persistent waypoints under the mod id `talkbox` and replaces them on every update. 1.21.1 and 26.1 compile against their own API builds; 26.2 and 26.3 use the 26.2 API (no 26.3 API is published). |
| JourneyMap | Forge 1.20.1 | Not integrated: 1.20.1 only has the older API v1 (`journeymap.client.api`), a different plugin model. |
| Xaero's Minimap / World Map | none | Not integrated: Xaero publishes no API for third-party waypoints, and its internals change between versions. |

Other mods can receive the same list, and add their own waypoints, through the [Java API](../api.md#waypoints).

## Quest triggers and integrations

- Trigger event `quest` accepts `"state": "abandoned"`, `"reason"` (`time_limit`, `condition`, `requested`) and `"repeat"` (`true` only for repeat turn-ins, `false` only for the first), see [triggers.md](triggers.md).
- `TalkboxEventListener.questChanged` (KubeJS `TalkboxEvents.questChanged`) gains the kind `abandoned`.
- Ember's Questing: custom condition `talkbox:quest/<ns>/<path>` (turned in at least once), `…=<state>` (`active`, `completed`, `turned_in`, `failed`, `not_started`) and `…>=<n>` (completion count); custom task progress `talkbox:quest/<ns>/<path>/<kind>` for `started`, `turned_in`, `failed` and `abandoned`.
- FTB Quests and AntOS see Talkbox quests through flags set by `rewards`, `on_fail` and `on_abandon`; they have no Talkbox quest task type.

## Conditions, actions and functions

| Id | Fields |
|---|---|
| condition `talkbox:quest` | `quest`, `state` (one or a list), `stage`, `objective` + `min`, `min_completions`, `max_completions`, `reason` |
| condition `talkbox:quest_available` | `quest` |
| actions | `talkbox:start_quest`, `advance_quest`, `set_quest_stage`, `quest_progress`, `complete_quest`, `turn_in_quest`, `fail_quest`, `abandon_quest`, `reset_quest`, `choose_quest_reward` |
| functions | `quest(id)` (state name), `stage(id)`, `quest_completions(id)`, `quest_time_left(id)` (seconds, -1 without a running timer) |

## Saved state

Quest progress lives in the player file, section `quests`, now **schema 2**. New fields: `stage_started`, `started_real`, `stage_started_real`, `last_completed_real`, `last_completed_day`, `fail_reason`. Schema 1 files load unchanged (missing fields take defaults) and are written as schema 2 on the next save. A real-clock timer on a quest that was already running in an older save starts counting the first time it is checked.
