# NPC behaviors

An NPC's `behavior` block decides what it does when nobody is talking to it: stand at home, wander, walk a patrol route, sit on a bench, sleep at night, and follow a daily schedule. Dialogue actions can also take control for a while: walk somewhere, follow the player, or lead the player to a place.

- Schema for editor autocomplete: [`schema/npc.schema.json`](../../schema/npc.schema.json) (`$defs/behavior`).
- Working example: Pip in [`examples/talkbox-example/data/example/talkbox/npc/pip.json`](../../examples/talkbox-example/data/example/talkbox/npc/pip.json) wanders, patrols in the morning, eats lunch at the well and sleeps at night. Brom's "Show me where you lost the hammer." choice in [`dialogue/brom/main.json`](../../examples/talkbox-example/data/example/talkbox/dialogue/brom/main.json) leads the player to the river.

Movement and poses use vanilla entity sync, so behaviors need no client change and no new network messages. The feature toggle `npcBehaviors` in `config/talkbox/talkbox.json` (default `true`) turns the whole system off.

## The behavior block

```json
"behavior": {
  "idle": "wander",
  "wander_radius": 6,
  "wander_speed": 0.6,
  "speed": 1.0,
  "home": [120, 64, -30],
  "home_radius": 12,
  "places": {
    "bed":     [118, 65, -34],
    "counter": { "pos": [124, 64, -28] },
    "bench":   { "pos": [110, 64, -25], "dimension": "minecraft:overworld" },
    "door":    { "relative_to": "home", "offset": [2, 0, 0] }
  },
  "idle_at": "home",
  "patrol": { "points": ["counter", [130, 64, -20], "bench"], "mode": "loop", "pause": [2, 5], "speed": 0.6 },
  "sleep_at_night": { "at": "bed", "from": 12500, "to": 23500 },
  "schedule": [
    { "id": "work",  "from": "08:00", "to": "17:00", "at": "counter", "idle": "stand", "pose": "lean", "days": [0, 1, 2, 3, 4] },
    { "id": "lunch", "from": 6000, "to": 7000, "at": "bench", "idle": "sit" },
    { "id": "rounds", "period": "dusk", "idle": "patrol" },
    { "id": "fest",  "from": "10:00", "to": "20:00", "at": [0, 64, 0], "idle": "wander", "wander_radius": 8,
      "if": { "type": "talkbox:flag", "flag": "global.festival" }, "priority": 10 }
  ]
}
```

The older fields (`invulnerable`, `persistent`, `freeze_ai_while_talking`, `look_at_player`, `interaction_range`, `proximity_*`) still live in the same block; see [FORMAT.md §3](../FORMAT.md).

| Field | Default | Meaning |
|---|---|---|
| `idle` | `"stand"` | `stand`, `wander`, `patrol`, `sit`, `sleep` or `vanilla`. An unknown value is a warning and falls back to `stand`. |
| `wander_radius` | `0` | How far `wander` strays from where it wanders. |
| `wander_speed` | `0.6` | Walk speed while wandering. |
| `speed` | `1.0` | Walk speed when travelling to a place. Speeds must be above 0 and at most 3. |
| `home` | `"spawn"` | `"spawn"` (where the entity is first seen), `[x, y, z]` or `{ "pos": [x, y, z], "dimension": id }`. |
| `home_radius` | `max(8, wander_radius + 4)` | The NPC walks home when it is farther away than this and nothing else is driving it. |
| `places` | none | Named points. `home`, `here` and `player` are reserved names. A place's dimension defaults to the NPC's. |
| `idle_at` | `"home"` | Where `stand`, `sit` and `sleep` happen when no schedule block is active. |
| `patrol` | none | `points` (at least 2 place names or coordinates), `mode` `loop` (default) or `ping_pong`, `pause` in seconds or `[min, max]`, `speed` (default 0.6). |
| `sleep_at_night` | none | `true` or `{ "at", "from", "to" }`. `at` defaults to the place `bed` if it exists, else home; the times default to 12500 and 23500. |
| `schedule` | none | Time-of-day blocks, below. |

### Activities

| Idle | What the NPC does |
|---|---|
| `stand` | Walks to `idle_at` and stays there. A schedule block can add a stand `pose` such as `lean`. |
| `wander` | Wanders inside `wander_radius` around its place with the vanilla stroll AI. |
| `patrol` | Walks the patrol points in order, pausing at each. An unreachable point is skipped. |
| `sit`, `sleep` | Walks to the place and sits or lies down. While it sleeps, players within 16 blocks see a `sleep` emote every 10 seconds. |
| `vanilla` | Talkbox does not move the NPC. On `talkbox:npc` it stands and looks around. |

### Places and positions

Everywhere a place is expected you can write:

- a place name from `places`, or `"home"`;
- `[x, y, z]` or `{ "pos": [x, y, z], "dimension": "minecraft:the_nether" }`;
- `{ "relative_to": "home" | <place>, "offset": [x, y, z] }`;
- `{ "ship": <name>, "pos": [x, y, z] }`, a spot on a Create Aeronautics ship that moves with the ship. See [Ships](abilities.md#ships).

Dialogue actions also accept `"here"` (where the NPC stands now), `"player"`, and `relative_to` `"player"` or `"npc"`. Relative places are handy in packs that do not know the world's coordinates: Pip's places are offsets from wherever Pip was first seen.

### Schedules

Each block picks a place and an activity for a stretch of the day.

| Field | Default | Meaning |
|---|---|---|
| `id` | position | Name used by the `talkbox:schedule` condition. Ids must be unique. |
| `from`, `to` | **required** (or `period`) | Day ticks 0 to 23999 (as in `talkbox:time`) or `"HH:MM"`. `06:00` is tick 0, `12:00` is 6000, `18:00` is 12000. Windows may wrap past midnight. |
| `period` | none | `dawn`, `day`, `dusk` or `night`, the same windows as `talkbox:time`. |
| `at` | `"home"` | Where the block happens. |
| `idle` | the NPC's `idle` | Activity during the block. |
| `wander_radius`, `patrol`, `pose` | the NPC's | Per-block activity settings. `pose` is a stand pose. |
| `if` | always | Condition, checked with the NPC's world: global variables, time, weather, dimension and biome work; player variables do not. |
| `priority` | `0` | Higher wins. |
| `days` | every day | List of `day % 7` values (0 to 6). |

Among the blocks whose time and days match and whose `if` passes, the highest priority wins, then the earliest listed. When none matches, the NPC uses its `idle` at `idle_at`. `sleep_at_night` becomes a block with id `sleep` and priority -1, so any explicit block wins over it.

## Which mobs get what

- **`talkbox:npc`** gets everything: sit and sleep poses, the wander goal with its own speed, stand poses from schedule blocks, and standing still while talking. A disguised NPC (`appearance.entity_type`) moves the same way, but its disguise has no poses.
- **Bound vanilla mobs** (any mob bound with the wand, `/talkbox bind` or `auto_bind`) are steered best-effort, every tick: directives, schedule travel, patrol, walking home, `stand` (navigation stopped). `wander` restricts the mob to its area and lets its own stroll AI wander. `sit` and `sleep` mean "stay at the place".
- On vanilla mobs `idle` only applies when it is written in the file, so existing bound villagers keep doing their own thing unless you ask otherwise. A `schedule` always applies.
- Villagers are steered through their walk-target memory. Their own schedule (work, meeting, sleep) can still pull them away now and then.

Behaviors run for NPCs within about 48 blocks of a player and for NPCs with an active directive while their chunk is loaded. When an NPC comes back into view far (over 24 blocks) from where its plan wants it and no player is within 16 blocks, it is moved there at once. An NPC that is stuck (3 failed paths, or 30 seconds without getting closer) is also moved, but only while no player is within 16 blocks; otherwise it keeps trying.

Homes set by `set_home` or `/talkbox behavior <entity> sethome`, idle overrides and running directives are saved in the world (`world.json`, section `npc_behavior`) and survive restarts.

## Dialogue actions

Every action takes an optional `"npc"` (an NPC id). Without it, the action moves the conversation's NPC; with it, the nearest loaded and visible entity of that NPC near the player. Durations are in seconds.

```json
{ "type": "talkbox:walk_to", "to": "counter", "speed": 1.0, "wait": false, "timeout": 30, "then": "stay" }
{ "type": "talkbox:follow", "distance": 3, "speed": 1.1, "teleport_distance": 24, "duration": 0 }
{ "type": "talkbox:ally", "distance": 4, "speed": 1.1, "teleport_distance": 32, "duration": 0, "cross_dimensions": false }
{ "type": "talkbox:lead", "to": "mill_door", "via": ["bridge"], "speed": 0.9,
  "wait_distance": 8, "resume_distance": 4, "arrive_distance": 3, "give_up": 300,
  "on_arrive": { "start": "@dialogue:example:pip/at_mill", "actions": [ { "type": "talkbox:set_flag", "flag": "player.escorted_pip" } ] },
  "on_give_up": { "actions": [] }, "then": "stay" }
{ "type": "talkbox:stop_moving", "then": "resume" }
{ "type": "talkbox:go_home" }
{ "type": "talkbox:set_home", "to": "here" }
{ "type": "talkbox:set_idle", "idle": "sit", "at": "bench", "duration": 600 }
```

| Action | What it does |
|---|---|
| `talkbox:walk_to` | Walks to `to`. With `"wait": true` the conversation pauses until the NPC arrives (in single player the world runs meanwhile) (or `timeout` passes; 0 waits forever), and the conversation is not closed for distance while it walks. Without `wait`, the conversation goes on and the NPC walks while the player talks. It is the only directive that runs while a conversation is open. |
| `talkbox:follow` | Follows the player at `distance`. It teleports behind the player when farther than `teleport_distance`, pauses while the player is in another dimension, and stops after `duration` (0 = until stopped) or after the player has been offline for 60 seconds. |
| `talkbox:ally` | Follows the player like `follow` and fights beside them with the NPC's `combat` block. With `cross_dimensions` it follows through portals and returns to its home dimension when it ends. See [Allies and battles](battles.md). |
| `talkbox:lead` | Walks through `via` to `to`. If the player falls behind by more than `wait_distance` it stops, turns and waits until the player is within `resume_distance`. It arrives when it is within `arrive_distance` of the destination and the player is within `wait_distance`. Then `on_arrive` runs: its `actions` run for the player, and its `start` (`@dialogue:` or `@sequence:`) is queued and starts as soon as the player is free. After `give_up` seconds (0 = never) it stops and runs `on_give_up`. |
| `talkbox:stop_moving` | Ends the current directive. `talkbox:stop_following` is the same action. |
| `talkbox:go_home` | Walks home and stays there until the next schedule block. |
| `talkbox:set_home` | Sets this entity's home (default `"here"`). It is saved and wins over the file's `home`. |
| `talkbox:set_idle` | Overrides the idle activity: `idle` (an activity, or `default` to clear the override), `at` (default `idle_at`), `duration` (0 = until cleared). |

`then` decides what happens after `walk_to`, `lead` and `stop_moving`:

| `then` | Meaning |
|---|---|
| `stay` | Default for `walk_to` and `lead`. Stay at the destination until the schedule moves on to another block, or `go_home`. |
| `resume` | Default for `stop_moving`. Go back to the schedule or idle. |
| `home` | Walk home. |

A new directive replaces the previous one. While a conversation is open the NPC pauses (unless `freeze_ai_while_talking` is `false`), except for `walk_to`.

### Bark events

Directives post custom bark events to the NPC, so a bark set can react with `{ "type": "custom", "event": "talkbox:lead_waiting" }`:

| Event | When |
|---|---|
| `talkbox:lead_waiting` | A lead stops to wait for the player (once per wait). "Keep up!" |
| `talkbox:lead_arrived` | A lead arrives. |
| `talkbox:npc_arrived` | A `walk_to` arrives. |
| `talkbox:follow_lost` | The followed player (of a `follow` or `ally`) went to another dimension or offline. |

## Conditions and expressions

```json
{ "type": "talkbox:npc_activity", "activity": "follow" }
{ "type": "talkbox:npc_activity", "activity": "sleep", "npc": "example:pip" }
{ "type": "talkbox:npc_alive", "npc": "example:pip" }
{ "type": "talkbox:schedule", "block": "work" }
{ "type": "talkbox:voyage", "state": "docked" }
```

Activities are `walk`, `follow`, `ally`, `lead`, `stand`, `wander`, `patrol`, `sit`, `sleep` and `home` (walking home). `follow`, `ally` and `lead` only pass for the player being followed or led. Expressions get `npc_activity()` and `schedule_block()` (empty when no block is active), for example `"npc_activity() == 'sleep'"`.

## Commands

| Command | What it does |
|---|---|
| `/talkbox behavior <entity>` or `... status` | Activity, schedule block, home, directive and override of a bound NPC. |
| `/talkbox behavior <entity> stop` | Ends the directive and keeps the NPC where it is until the next schedule block. |
| `/talkbox behavior <entity> home` | Sends the NPC home. |
| `/talkbox behavior <entity> sethome` | Makes the NPC's current position its home (saved). |

## Lint

| Problem | Severity |
|---|---|
| Unknown place in `at`, `idle_at`, `patrol.points`, `sleep_at_night.at` or a `relative_to`; places that refer to each other in a loop | error |
| `idle: patrol` without `patrol`, or a patrol with fewer than 2 points | error |
| Speeds at or below 0 or above 3; negative radius or pause | error |
| Bad `HH:MM`; `from` equal to `to` | error |
| Duplicate schedule block ids | error |
| Unknown `idle` value | warning (falls back to `stand`) |
| `wander` with radius 0 | warning |
| A block that can never be active (an unconditional block that wins covers its hours on the same days) | warning |
| `sit`, `sleep` or `pose` on an NPC with a disguise, or one whose `auto_bind.entity_type` is not `talkbox:npc` (the `sleep_at_night` shorthand is exempt: there it means "go to bed") | warning |
| `pose` on a block whose idle is not `stand` | warning |
| Gaps in the schedule | info |
| `sleep_at_night` together with `idle: sleep` | info |

Errors in values (speeds, times, patrol points) skip the NPC file like other parse errors; reference problems (unknown places, duplicate ids) are reported but the NPC still loads.
