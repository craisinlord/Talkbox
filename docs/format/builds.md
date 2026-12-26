# Builds

The `talkbox:build` action puts up a building from a structure file, block by block, while the world goes on. Use it to repair a ruin, refill a fountain or add a house as a story moves on.

A build belongs to the world, not to a player or a cutscene. Skipping the cutscene that started it, dying or leaving does not stop it. It is saved in `world.json`, waits while its chunks are not loaded, and goes on after a restart.

Builds run on Minecraft 1.20.1 and 1.21.1. On the 26.x versions the action only logs a warning.

```json
{
  "type": "talkbox:build",
  "id": "example:fountain",
  "structure": "example:village/fountain_full",
  "replaces": "example:village/fountain_dry",
  "piece": "example:village/fountain_dry",
  "flag": "village.water"
}
```

| Field | Default | Meaning |
|---|---|---|
| `structure` | required | The structure file to build: `data/<namespace>/structure/<path>.nbt` (`structures` on 1.20.1). |
| `piece` | | Build where this jigsaw piece stands, turned the way it generated: a template id, or a prefix ending in `*`. See [Which village](#which-village). |
| `at` | | Build at `[x, y, z]`, as `/place template` would. Give exactly one of `piece`, `at` and `find`. |
| `find` | | Look for a free place, see [Finding a place](#finding-a-place). `true` or an object. |
| `ignore_claims` | `false` | Build on claimed land too, see [Land claims](#land-claims). |
| `rotation` | `0` | With `at`: `0`, `90`, `180` or `270`. |
| `dimension` | the player's | With `at`. |
| `replaces` | none | The structure file that stands there now. Only the blocks that differ between the two files change. |
| `id` | `structure` | Names the build. The same id is built only once at a place. |
| `village` | [see below](#which-village) | With `piece`: a village structure id, such as `integrated_villages:oasis_village`. |
| `stages` | one | Builds in parts, see [Stages and materials](#stages-and-materials). |
| `needs` | none | Without `stages`: items to bring before it starts. |
| `workers` | none | Villagers or NPCs who help, see [Workers](#workers). |
| `residents` | none | Who moves in when it is done, see [Residents](#residents). |
| `speed` | `40` | Blocks a second. |
| `effects` | `true` | Sounds and particles while it goes up. |
| `entities` | `true` without `replaces`, else `false` | Spawn the file's entities when the build is done. An entity with a tag can become an NPC with [`auto_bind`](../FORMAT.md#3-npc-files). |
| `flag` | none | A `village` or `global` variable set to `true` when the build is done. Without either prefix it means `village.` |

## Finding a place

```json
{ "type": "talkbox:build", "id": "example:smithy", "structure": "example:village/smithy", "find": { "radius": 32, "front": "south" } }
```

With `find`, Talkbox looks for the free place closest to the middle of the [village](#which-village), or to the player if there is no village. `"find": true` uses the defaults. It cannot be combined with `replaces`.

| Field | Default | Meaning |
|---|---|---|
| `radius` | `32` | How far outside the village's edge to look, up to 96 blocks. |
| `slope` | `2` | How many blocks the ground may rise or fall from the middle height, up to 8. Flatter places are tried first. Dips are filled with a foundation. |
| `gap` | `2` | Free blocks to keep around the building, up to 8. |
| `sink` | `1` | How many of the file's lowest layers go into the ground, up to 16. `1` puts the file's floor level with the grass. |
| `front` | none | The side of the structure file with the door: `north`, `east`, `south` or `west`. The building is turned so that side faces the middle of the village. |

A free place is natural ground (dirt, sand, stone and the like) with only plants on it. Water, trees, paths, anything a player placed on the ground, village pieces, other structures, other builds and claimed chunks are all avoided. Only loaded chunks are looked at.

The search is spread over several ticks. The place is saved, so the same `id` is never built twice in one village. If nothing fits, the build is `blocked` and tries again every 30 seconds; the server log and `/talkbox build list` say so.

## Which village

Every generated structure in the `#minecraft:village` tag is a village of its own. A `village.` variable is kept once per village and shared by everyone, so restoring one oasis leaves the others dry. Add a structure to that tag to make it count.

Conditions, actions and builds use the first of these that exists:

1. The village where the player accepted the quest, inside that quest's own objectives, rewards and actions.
2. The village the NPC stands in.
3. The village the player is in.
4. The last village the player visited.

So a quest can end anywhere and still build in the village it came from. If that area is not loaded, the build waits until someone goes there. `village` skips the list and takes the last village of that kind the player visited. A `piece` that is not found in the village is looked for in the structure around the player.

Without any village, a `village.` variable cannot be set and reads as never set.

## Stages and materials

```json
{
  "type": "talkbox:build",
  "id": "example:smithy",
  "structure": "example:village/smithy",
  "piece": "example:village/smithy_ruin",
  "stages": [
    { "key": "walls", "percent": 60, "needs": [{ "item": "#minecraft:planks", "count": 32 }] },
    { "key": "roof", "needs": [{ "item": "minecraft:brick", "count": 16 }] }
  ]
}
```

All stages come from the one structure file. `percent` is how much of the building stands after the stage; without it the stages are of equal size and the last one always ends at 100. A stage with `needs` waits until everything was brought. Items may be brought in parts and by different players.

`talkbox:supply_build` takes what the current stage still needs from the player, and never more:

```json
{ "type": "talkbox:supply_build", "id": "example:smithy" }
```

It sets `session.build_taken` and `session.build_missing` to the number of items, for the NPC's answer.

## How far along is it?

```json
{ "type": "talkbox:build", "id": "example:smithy", "state": "needs_items" }
```

| Field | Passes when |
|---|---|
| `state` | the build is `not_started`, `needs_items`, `building`, `blocked` (no free place, or the land is claimed) or `done`. The default when nothing else is given is `done`. |
| `stage` | this is the current stage |
| `stage_done` | this stage is finished |
| comparison | the percentage matches, such as `"min": 50` |
| `village` | as above |

In expressions: `build_state(id)`, `build_percent(id)`, `build_stage(id)` and `build_missing(id)`.

## Workers

`"workers": 2` lets the two nearest free villagers help: they walk to the side, pick up the next block, carry it over and swing at it. For NPCs, name them:

```json
"workers": { "npcs": ["example:mason", "example:carpenter"], "count": 2, "radius": 48 }
```

At most 8 work at once, and `radius` goes up to 96 blocks. They are for show: the building goes up at `speed` even if nobody is near or they cannot get there. They stop while someone talks or trades with them, and what they hold is never a real item. Vanilla villagers have no arms to swing, so only what they carry shows; NPCs with a player model do swing. They do not help with a reset.

## Residents

```json
"residents": [
  { "npc": "example:smith", "at": [3, 1, 4], "yaw": 180 },
  { "profession": "minecraft:farmer", "at": [5, 1, 4] }
]
```

| Field | Default | Meaning |
|---|---|---|
| `at` | required | Where, counted from the corner of the structure file, before it is turned. |
| `yaw` | `0` | Facing, turned with the building. |
| `entity` | `minecraft:villager` | What moves in. |
| `npc` | none | The NPC it becomes. The spot becomes its home. |
| `profession` | none | For a villager. The job stays even without a work station; the trades are the profession's own. |

## Order

Space is cleared from the top down, then blocks go up layer by layer, and water and lava come last, from the top down. Blocks that are already right cost no time.

## What is never replaced

- **Players' blocks, with `replaces`.** A block is only changed if it is still what the old file put there, or air, or something like grass or water.
- **Chests and other containers.**
- **Without `replaces`**, any block that stores data, such as a sign or a machine. Other blocks in the way are replaced: Talkbox cannot tell a player's wall from the landscape.
- **Unbreakable blocks**, such as bedrock.

The server log says how many blocks were left alone.

## Land claims

With Ember's Claims or Ember's Teams and Claims installed, a build changes nothing on land that belongs to someone else:

- `find` skips every claimed chunk, also the player's own.
- With `piece` and `at`, the player who started the build must be in the team that owns the land, or be trusted by it. Otherwise the build waits as `blocked` and goes on when the claim is gone. A claim made halfway through stops it too.
- Server claims do not stop builds.
- `"ignore_claims": true` builds anyway. Use it when a claim must not hold up the story.
- `/talkbox build here` and `piece` ignore claims, and so does a reset.

With `piece`, both files must have the same size and layout as the piece, since the new one is put at the same corner.

## Cutscenes

Start the build with `run_actions` and point the camera at the piece. Keep the default `"on_skip": "run"`, so skipping still builds it. When it is done, every player within 128 blocks gets the build's `id` as an event (and `<id>/<stage key>` after each stage), for a `wait` step or a [`custom` trigger](triggers.md#events):

```json
{ "type": "wait", "until": "example:fountain", "timeout": 20 }
```

If the area was not loaded when the last block was placed, the event reaches nobody. Use `flag` for anything the story depends on.

The camera can point at the building itself: a scene's `piece` may be the build's `id`. With `find`, the place is not known until the search ends, so start the scene from the event `<id>/placed`, which is sent at that moment.

## Commands

| Command | Does |
|---|---|
| `/talkbox build list` | Lists every build with its place, village, progress and missing items. |
| `/talkbox build reset <id>` | Takes the nearest build with that id down again and clears its flag. |
| `/talkbox build supply <id>` | Counts the items for the current stage as brought. |
| `/talkbox build here <structure> [rotation]` | Builds with its corner where you stand. |
| `/talkbox build find <structure>` | Looks for a free place near you, or in the village you are in, and builds there. |
| `/talkbox build piece <piece> <structure> [replaces]` | Builds in place of a piece of the structure you are in. |

`here` and `piece` build again even if the build was done before. They need `talkbox.command.build` (op level 2), see [Permissions](permissions.md).

A reset puts the `replaces` file back. Without `replaces`, Talkbox saves what stood there before the first block goes up and puts that back, without what was in chests. Blocks players changed since stay, so do containers whose items they changed or chests they opened and left items in, and entities that came with the build leave if they are loaded.

## Mistakes

After every load the server log lists builds that cannot work: a missing structure file, one with another size than what it replaces, or an unknown item, entity, profession or NPC. `/talkbox lint` lists them too. A `piece` ending in `*` is not checked for size.
