# Mounts, pets, spells and curios

NPCs can ride, keep a pet, cast spells from Iron's Spells 'n Spellbooks and Ars Nouveau, swing Better Combat weapons, board Create contraptions, arrive by waystone and wear curios. Each piece that needs another mod switches on only when that mod is installed; `/talkbox integrations` lists which are active. Content that uses a missing mod still loads, with an info note, and the NPC simply goes without.

These work where the table's last column says. Elsewhere the fields load and do nothing.

| Mod | What it adds | Works on |
|---|---|---|
| none | `mount` and `pet` with any mob, the `npc_mount`, `npc_dismount`, `npc_fly` and `npc_circle` steps for mobs that fly on their own | NeoForge 1.21.1, Fabric 1.21.1, Forge 1.20.1, NeoForge and Fabric 26.1, 26.2, 26.3 |
| Ice and Fire | Dragons as mounts: they take off, fly a path, circle, land and breathe fire in battle | NeoForge 1.21.1, Fabric 1.21.1 (Ice and Fire CE 2.0 beta), Forge 1.20.1 (Ice and Fire CE 1.3), NeoForge 26.1 (Ice and Fire CE 2.2) |
| Iron's Spells 'n Spellbooks | `spell` entries in `combat.spells` and `npc_cast`; `talkbox:knows_spell`, `talkbox:learn_spell`, `talkbox:max_mana` | NeoForge 1.21.1, Forge 1.20.1 |
| Ars Nouveau | `glyphs` entries in `combat.spells` and `npc_cast`; `talkbox:knows_glyph`, `talkbox:unlock_glyph`, `talkbox:max_mana` | NeoForge 1.21.1, Forge 1.20.1 |
| Better Combat | Melee NPCs use the weapon's reach, combo, sweep angle and sounds | NeoForge 1.21.1, Fabric 1.21.1, Forge 1.20.1, NeoForge and Fabric 26.1, 26.2, 26.3 |
| Create | `npc_board`: sit on a contraption, train or seat block | NeoForge 1.21.1, Forge 1.20.1 |
| Create Aeronautics (Sable) | `npc_board` also finds seats on ships; NPCs fly ships with `npc_pilot`; homes and places on a ship move with it ([Ships](#ships)) | NeoForge 1.21.1 |
| Familiars | A familiar as `pet` takes the NPC as its owner, so it follows, defends and casts | NeoForge 1.21.1, Forge 1.20.1 |
| Waystones | The `waystone` arrival style and the `talkbox:waystone_activated` condition | NeoForge 1.21.1, Fabric 1.21.1, Forge 1.20.1, NeoForge and Fabric 26.1, 26.2, 26.3 |
| Curios | `curios` on an NPC, and the `talkbox:wears_curio` condition | NeoForge 1.21.1, Forge 1.20.1, NeoForge 26.1, 26.2, 26.3 |
| Accessories | The same as Curios, with Curios slot names mapped to Accessories slots | Fabric 1.21.1 |
| Sophisticated Backpacks (with Curios or Accessories) | `backpack` on an NPC | NeoForge 1.21.1, Fabric 1.21.1 (unofficial port), Forge 1.20.1, NeoForge 26.1, 26.2, 26.3 |
| Player Animation Lib | NPCs play Better Combat swing animations and Iron's Spells cast animations | NeoForge 1.21.1, Fabric 1.21.1, Forge 1.20.1 |
| Player Animation Library (Zigy) | NPCs play Better Combat swing and Combat Roll roll animations | NeoForge and Fabric 26.1, 26.2, 26.3 |
| Combat Roll | Fighting NPCs roll out of the way of some hits | NeoForge 1.21.1, Fabric 1.21.1, Forge 1.20.1, NeoForge and Fabric 26.1, 26.2, 26.3 |
| Fight Club | Melee NPCs spin, pierce, throw and block, chosen by weapon | NeoForge 1.21.1 |

## Mounts

```json
"mount": "minecraft:horse"
```

```json
"mount": { "entity": "iceandfire:fire_dragon", "nbt": "{Variant:2}", "invulnerable": true, "tame": true }
```

| Field | Default | Meaning |
|---|---|---|
| `entity` | | The mob to ride. Ids default to `minecraft`. |
| `nbt` | none | Extra data for the mob: an SNBT string or an object. |
| `invulnerable` | `true` | The mount cannot be hurt. |
| `tame` | `true` | Tameable mounts are tamed to the NPC; horses get a saddle. |

The NPC spawns its mount next to it and rides it. The mount belongs to that NPC: it is removed with the NPC, and a stand-in's or actor's mount is never saved. A mount left behind after a crash is cleaned up within a minute.

A flying rider that fights for a player flies in straight lines and does not look for a way around walls. If it is more than 24 blocks from both the player and its target and gets no closer for 5 seconds, it reappears beside the player, as long as there is room for its mount. Allies that do not follow the player are left where they are.

On the ground the NPC walks and the mount carries it. Horses and most mod mounts only take steering from players, so a ground mount follows the NPC's path instead.

A dragon is aged to at least 75 days so it can carry a rider, and stops aging. Its own goals are switched off while the NPC rides it, so it never wanders, sits or attacks on its own.

While the NPC fights, its mount spares whoever the NPC spares: the player it fights for, their other allies, and anything in `avoid`. A dragon's breath does not hit them or set them alight. With Ice and Fire, the breath of a dragon an NPC rides also leaves the ground alone: no fire, ice or scorched blocks.

A dragon in battle breathes for 3.5 seconds out of every 6. The flame takes 2 seconds to reach its target, then hits twice a second. With Ice and Fire, each dragon has its own hit timing: its flame does not use up the short protection a target gets after a hit, so it never cancels the player's blows or another dragon's.

## Pets

```json
"pet": { "entity": "minecraft:wolf", "distance": 3 }
```

| Field | Default | Meaning |
|---|---|---|
| `entity` | | The mob that follows. |
| `nbt` | none | Extra data, as for mounts. |
| `distance` | `3` | How close it stays, in blocks (at most 16). Beyond 24 blocks it teleports to the NPC. |
| `invulnerable` | `true` | The pet cannot be hurt. |

A pet follows its NPC, goes away with it when the NPC is away or hidden, and is removed with it. Tameable pets are tamed to the NPC. A familiar from the Familiars mod takes the NPC as its owner, so it fights alongside it and casts its own spells.

## Spells in battle

Add `spells` to a [combat block](battles.md#the-combat-block). An NPC with spells casts them whatever its `role`; a `caster` may have only spells and no `projectile`.

```json
"combat": {
  "role": "caster",
  "spells": [
    { "spell": "irons_spellbooks:fireball", "level": 3, "cooldown": "6s" },
    { "glyphs": ["touch", "heal"], "target": "ally", "health_below": 0.5, "cooldown": "10s" },
    { "spell": "irons_spellbooks:shield", "target": "self", "cooldown": "20s" }
  ]
}
```

| Field | Default | Meaning |
|---|---|---|
| `spell` | | An Iron's Spells id. Ids default to `irons_spellbooks`. |
| `glyphs` | | Ars Nouveau glyphs, form first: `["projectile", "harm", "amplify"]`. The `glyph_` prefix and the `ars_nouveau` namespace are added for you. |
| `level` | `1` | Spell level, 1 to 10. Iron's spells are kept within the spell's own range. |
| `cooldown` | `5s` | Time before this spell can be cast again. |
| `target` | `enemy` (`ally` for a heal) | `enemy`, `ally` or `self`. |
| `range` | the NPC's `range` | How far the target may be, at most 64. |
| `health_below` | `1` | Only cast when the target's health share is below this. Use it for heals. |

Each entry needs exactly one of `spell` and `glyphs`. The NPC tries its spells in order and casts the first one that is ready and has a target, at most once a second, then fights as usual until the next one is ready.

Spells use each mod's own casting, so they deal the mod's damage and effects, but they cost no mana. Iron's spells that charge up or channel resolve at once. With Player Animation Lib, the NPC plays the spell's cast animation (see [Animations](#animations)).

## Teaching magic

Mentor NPCs can check and grow what the player knows.

```json
{ "type": "talkbox:knows_glyph", "glyph": "amplify" }
{ "type": "talkbox:unlock_glyph", "glyph": "amplify" }
{ "type": "talkbox:knows_spell", "spell": "irons_spellbooks:eldritch_blast" }
{ "type": "talkbox:learn_spell", "spell": "eldritch_blast" }
{ "type": "talkbox:max_mana", "mod": "irons_spellbooks", "min": 200 }
```

| Type | Fields | Meaning |
|---|---|---|
| condition `talkbox:knows_glyph` | `glyph` | The player has unlocked this Ars Nouveau glyph. Glyph ids are written as in `glyphs`. |
| action `talkbox:unlock_glyph` | `glyph` | Unlocks the glyph for the player. |
| condition `talkbox:knows_spell` | `spell` | The player knows this Iron's spell. Spells that need no learning always pass. |
| action `talkbox:learn_spell` | `spell` | Teaches a spell that has to be learned, such as the eldritch ones. |
| condition `talkbox:max_mana` | `mod` (`irons_spellbooks` or `ars_nouveau`), comparison | Compares the player's maximum mana in that mod. |

## Better Combat

A melee NPC holding a weapon Better Combat knows uses its attack range, swings through its combo, hits up to four other hostile mobs inside the swing's angle, and plays its swing and impact sounds. Damage is still `attack_damage`, times the combo step's multiplier. Set `"better_combat": false` in the combat block to turn this off. With Player Animation Lib, the NPC plays the attack's swing animation.

### Villagers

An NPC that looks like a villager unfolds its arms when it has a target, holds its weapon and plays the same swings. It folds them again about 5 seconds after the fight. The arms use the sleeves already in the villager texture, so resource packs apply. Seen working on NeoForge 1.21.1. Fabric 1.21.1 compiles but has not been run, and Forge 1.20.1 has the same code but has not been run either. Baby villagers and other mobs keep their own model.

## Fight Club

With Fight Club installed, a melee NPC uses the moves of the weapon it holds. Any weapon Fight Club has a mapping for works, not just its own.

| Weapon | What the NPC does |
|---|---|
| Longsword | Spins when two or more enemies are close, at most every 5 seconds |
| Spear | Pierces enemies behind the one it hits |
| Dagger | Throws a copy at a target 4 to 14 blocks away, at most every 4 seconds. It keeps its own |
| Sword | Melee and guard NPCs block some hits from the front, at most every 2 seconds |

Damage is based on the NPC's `attack_damage`. A spin hits harder than that, in the same proportion as it does for a player. Turn all of it off with `"fight_club": false`.

Hits also set off the weapon's own on-hit effects and enchantments, with or without Fight Club. An NPC in a fight cannot hurt anyone on its own side, so area effects are safe around allies.

## Combat Roll

With Combat Roll, an NPC in a fight that is standing on the ground and not riding has a 30% chance to roll out of the way of a hit, at most once every 4 seconds. The roll cancels that hit, carries the NPC a few blocks away from the attacker, plays the roll sound and, with Player Animation Lib, the roll animation. Set `"combat_roll": false` in the combat block to turn this off.

## Sequence steps

| Type | Fields |
|---|---|
| `npc_mount` | `npc`, `mount` (as above; default: the NPC's own `mount`). Spawns the mount and puts the NPC on it. |
| `npc_dismount` | `npc`, `remove_mount` (default `false`). |
| `npc_fly` | `npc`, `to`, `speed` (multiplier, default `1`, at most `4`), `land` (default `false`), `wait` (default `true`), `timeout` (default `30`). The mount flies to `to`, and lands there with `land`. |
| `npc_circle` | `npc`, `around`, `radius` (default `12`, 2 to 128), `height` (above `around`, default `12`), `duration` (seconds, default `10`), `speed`. |
| `npc_cast` | `npc`, `spell` or `glyphs`, `level`, `target` (a [position](sequences.md#positions) or participant; default: the player's eyes), `cosmetic` (default `false`: only the sound and particles). |
| `npc_board` | `npc`, `near`, `radius` (default `6`, at most 32). Sits the NPC on the nearest free seat of a Create contraption, train, Aeronautics ship or seat block. |
| `npc_pilot` | `npc`, `to`, `ship`, `speed` (blocks per second, default `8`, at most 40), `assist` (0 to 1, default `1`), `altitude`, `land` (default `false`), `wait` (default `true`), `timeout` (default `60`). The NPC flies an Aeronautics ship. See [Ships](#ships). |

`npc_fly` and `npc_circle` need a mount that flies: a dragon, or a mob that flies on its own (a phantom, a bee, a mob with no gravity). A sequence that is skipped puts a flying NPC straight at `to` and lands it.

An actor can arrive mounted:

```json
"actors": {
  "rider": { "npc": "pack:rider", "at": { "relative_to": "player", "offset": [0, 20, -30] }, "mount": "iceandfire:fire_dragon" }
}
```

```json
{ "type": "npc_fly", "npc": "rider", "to": { "relative_to": "player", "offset": [0, 0, -6] }, "land": true, "speed": 1.5 },
{ "type": "npc_dismount", "npc": "rider" },
{ "type": "npc_cast", "npc": "rider", "spell": "irons_spellbooks:heal", "target": "player", "cosmetic": true }
```

An actor with `mount` comes as a stand-in, like an actor with a `pose`. `mount` and `seat` cannot be used together.

## Ships

With Create Aeronautics, NPCs can live on ships and fly them.

**Naming a ship.** Stand on the ship and run `/talkbox ship name <name>`. A name set with a nameplate works too. `/talkbox ship` tells you which ship you are on, its controls, and the exact spot you stand on, ready to paste:

```json
{ "ship": "caravan", "pos": [3.5, 1.0, -2.5] }
```

**Places on a ship.** Anywhere a place goes (`home`, `places`, patrol points, schedule `at`, `set_home`, walk and lead actions), `{ "ship": <name>, "pos": [x, y, z] }` is a spot on that ship, measured from its center block, so it turns and travels with the ship. While the ship is not loaded the place does not exist, as with an unloaded dimension.

An NPC whose `home` is `"spawn"` and that is first seen standing on a ship takes that spot on the ship as its home. `set_home` and `set_idle` on a ship do the same. A ship of NPCs is a village that can move: they wander, patrol, sit and sleep on deck wherever the ship is. Plain villagers keep their beds and job sites in world coordinates, so give the villagers of a moving village a Talkbox behavior.

An NPC that respawns at a home on a ship comes back on the ship. If the ship is not loaded, it comes back where it died.

An NPC that falls off a village ship is put back on its deck, like the villagers there. It lands on a floor wide enough to stand on, indoors or under the balloon when there is one. Each time it falls again within a minute, it is put back further in. The entity type tag `talkbox:ship_residents` lists who is.

**Flying.** `npc_pilot` makes an NPC fly the ship it is standing or sitting on, or the ship named in `ship`:

```json
{ "type": "npc_pilot", "npc": "captain", "to": [420, 70, -95], "speed": 10, "altitude": 140, "land": true }
```

- The NPC sits in the seat nearest the ship's steering wheel, if it is not seated already.
- `to` is where the bottom of the ship ends up. With `altitude`, the ship climbs to that height on legs longer than 24 blocks and comes down near the end.
- When other ships or the ground (a hill, a tower, loaded chunks only) rise in the way, the ship first rises straight up until it is above them, crosses over at that height and comes down near `to`. The leader checks once when it sets off; ships following it in a fleet keep checking.
- The NPC works the ship's own controls: every throttle lever goes up with the wanted speed, and the steering wheel turns toward the course. How the ship answers depends on how it is built.
- `assist` is how much Talkbox also pushes the ship itself: it holds altitude, keeps the deck level, turns the ship so whoever stands at its steering wheel faces the course, and brakes before the target. `1` (the default) arrives with any ship, even one with no propellers. `0` only works the controls, so a ship with no thrust goes nowhere.
- Without `land`, the ship keeps station at `to` until `npc_dismount` or another `npc_pilot`. With `land`, it sets down at `to` and the NPC lets go of the controls.
- `wait` holds the track until the ship arrives or `timeout` passes. Skipping the sequence puts the ship straight at `to`.
- `npc_dismount` lets go of the ship: throttles go to zero and the wheel is released.

**Voyages.** A captain's `behavior` can hold a `voyage`: a ship that runs a daily timetable between stops.

```json
"behavior": {
  "home": { "ship": "Gull", "pos": [0, 1, 2] },
  "voyage": {
    "ship": "Gull",
    "speed": 10,
    "altitude": 140,
    "stops": [
      { "id": "harbor", "at": [120, 64, -40], "from": "06:00", "to": "08:00" },
      { "id": "island", "at": [900, 66, 310], "from": "12:00", "to": "15:00" }
    ]
  }
}
```

| Field | Default | Meaning |
|---|---|---|
| `ship` | **required** | The ship's name. Give each voyage ship its own name. |
| `stops` | **required** | Two or more stops in the order the ship visits them. `at` is where the bottom of the ship rests, in plain coordinates (`{ "pos": [...], "dimension": ... }` works too). `from` and `to` are the docked window, as in schedule blocks. |
| `speed`, `assist`, `altitude`, `land` | 8, 1, none, false | As in `npc_pilot`, for every leg. With `land` the ship sets down at each stop, otherwise it hovers there. |

The windows may not overlap, and the time between one stop's `to` and the next stop's `from` is the leg, the last stop sailing back to the first. Loading warns when a leg is too long for `speed`.

- While no player is within 96 blocks of the ship, Talkbox keeps it where the timetable says it should be: it jumps along its leg with everyone standing on deck and holds still at stops. Voyage ships stay loaded for this, with the chunks around them.
- When a player is near, the captain, if it is aboard, takes the helm and flies to the next stop as with `npc_pilot`. A ship that runs late catches up once nobody is watching.
- When the ship docks or leaves, players within 64 blocks get the bark events `talkbox:voyage_arrived` and `talkbox:voyage_departed` (bark trigger `custom`), aimed at the captain when it is aboard.

```json
{ "type": "talkbox:voyage", "state": "docked", "stop": "island" }
{ "type": "talkbox:voyage", "npc": "pack:captain", "state": "sailing" }
```

`talkbox:voyage` reads the timetable of the NPC's voyage (`npc` defaults to the current NPC): `state` is `docked` or `sailing`, and `stop` is the stop it is docked at or sailing toward. It follows the clock, so it is true even while the ship is unloaded. Use it in dialogue (a ferry captain who only sells passage while docked) and in schedule `if` blocks.

**Ferries and hired pilots.** `talkbox:pilot_to` is the dialogue action for `npc_pilot`:

```json
{ "type": "talkbox:pilot_to", "to": "harbor", "ship": "Gull", "speed": 10, "land": true }
{ "type": "talkbox:pilot_to", "to": [420, 70, -95], "player_ship": true, "assist": 0 }
```

- `to` is any place: a name from the NPC's `places`, `home`, coordinates or a spot on a ship.
- Without `ship`, the NPC flies the ship it stands or sits on. `player_ship` makes it fly the ship the player stands on instead, which is how a player hires a pilot. With `assist` 0 the player's own build has to fly.
- `npc`, `speed`, `assist`, `altitude` and `land` work as in `npc_pilot`. Take the fare with the usual actions before it (`talkbox:take_item`, or `talkbox:take_currency` with AntOS).
- While an NPC flies a ship its behavior (wandering, schedule) waits, so it stays at the helm. When it lets go, it carries on.

When an NPC takes a ship's controls, players within 64 blocks get the bark event `talkbox:ship_departed`; when the ship reaches `to`, `talkbox:ship_arrived`. Both work for `npc_pilot`, `talkbox:pilot_to` and voyages, aimed at the pilot.

**Ship conditions.**

```json
{ "type": "talkbox:on_ship" }
{ "type": "talkbox:on_ship", "ship": "Gull", "who": "npc" }
{ "type": "talkbox:ship_near", "ship": "Gull", "radius": 24 }
{ "type": "talkbox:ship_near", "ship": "Gull", "at": [120, 64, -40] }
{ "type": "talkbox:ship_moving", "ship": "Gull", "speed": 2 }
```

| Condition | Fields | Passes when |
|---|---|---|
| `talkbox:on_ship` | `ship` (any), `who` (`player` or `npc`) | the player (or the conversation's NPC) stands or sits on that ship. Names match without case. |
| `talkbox:ship_near` | `ship`, `radius` (16), `at` (the player) | the ship's hull is within `radius` of the player, or its center within `radius` of the coordinates `at`. |
| `talkbox:ship_moving` | `ship`, `speed` (0.5), `dimension` (any) | the ship moves faster than `speed` blocks a second. |

All three are false while the ship is not loaded. A quest can use them as conditions, for example "be aboard the Gull" for a passage quest.

**Cutscenes on ships.** Anywhere a sequence takes a position (camera keys, actors' `at`, `look_at`, particles), `{ "relative_to": "ship", "ship": "Gull", "offset": [0, 6, -14] }` is a point in the ship's own frame: the offset turns with the ship. It is read when the step starts, so a camera key stays where the ship was. To follow a ship that is flying, anchor the camera to an actor aboard it, such as the pilot. Without `"ship"`, `"relative_to": "ship"` still means an actor named `ship`.

**Lift-off.** A ship built by a structure mod can become a real ship. Integrated Villages' airship village is the obvious one: its eight ships (cargo, cartographer, cleric, farmhouse, fletcher, leatherworker, library, mason) float about 100 blocks above the ground. Stand on one and run:

```
/talkbox ship assemble <name> [piece]
```

- Without `piece`, Talkbox takes the smallest jigsaw piece you stand in. With `piece`, it takes the nearest piece whose template matches, an id or a prefix ending in `*`, such as `integrated_villages:airship_village/ship/*`. You need to be inside the structure.
- Only the blocks of the piece's template that are still there go aboard. Blocks players placed or broke since are left as they are. Pieces of more than 100,000 blocks are refused.
- Talkbox NPCs inside the piece keep their homes: a home on the piece becomes the same spot on the ship. Plain villagers lose their beds and job sites and look for new ones, as when a bed is broken, so give them a Talkbox behavior.

The same in a sequence, at the player's position:

```json
{ "type": "ship_assemble", "ship": "Gull", "piece": "integrated_villages:airship_village/ship/airship_village_cargo" }
```

**Airship villages lift off by themselves.** With Integrated Villages installed, a whole airship village lifts off as one fleet when a player first comes within about 100 blocks of it and its chunks have finished generating. Each of its ships becomes a moored Aeronautics ship, together with the walkways and decorations that touch it and the villagers, guards, golems, cats and armor stands standing on it. The ship nearest the middle carries the village's name, such as `airship_village_-40_-40`; the others are named after their kind and the village's position, such as `fletcher_-40_-40`, with `_2`, `_3` for repeats. Rename one with `/talkbox ship name`. A village that once lifted off is not built again, even if it is broken up. Turn this off with the feature toggle `"airshipLiftOff": false` in `config/talkbox/talkbox.json`.

**Fleets.** The ships of a fleet fly as a squad. Fly any one of them and it leads: every other ship gets its own pilot and steers for its place beside the leader, the place it had when the leader set off. Each ship watches its own route: if another ship or the ground (a hill, a tower) is in its way, that ship alone climbs over it and then catches up, while the rest keep their places. That works with `npc_pilot`, `talkbox:pilot_to` and voyages alike, and ships of the same fleet don't count as obstacles to each other. The leader slows down while its squad is still catching up, and a flying squad keeps all its ships loaded, even far from players. When the leader stops, the others settle into their places and are moored again. Residents who walk off the edge of a ship are put back on its deck instead of falling.

**Moorings.** A ship made by `ship assemble` or an airship village is moored: it holds still where it was built, so a ship with no real lift does not fall. The airship village's balloons give none. While a Talkbox NPC flies it (`npc_pilot`, `talkbox:pilot_to`, a voyage), the mooring lets go, and the ship is held again wherever it stops. `/talkbox ship moor` and `/talkbox ship unmoor` set it for the ship you stand on, for example to fly a ship you fitted with propellers and balloons yourself. `/talkbox ship` says when a ship is moored.

Ships far from the world origin (beyond a few million blocks) move in whole-block steps, because Aeronautics' physics loses precision there.

## Waystones

Actors, battles and allies can arrive by waystone:

```json
"actors": { "courier": { "npc": "pack:courier", "at": { "relative_to": "player", "offset": [0, 0, -4] }, "arrive": "waystone", "leave": "waystone" } }
```

```json
"arrive": { "style": "waystone", "spread": 6 }
```

The NPC appears beside the nearest waystone (32 blocks for actors, 48 for battle allies) with the warp effect, then walks to its spot. With no waystone near, it appears at its spot with the same effect. An actor's `leave` (default: its `arrive`) is the effect it vanishes with.

```json
{ "type": "talkbox:waystone_activated" }
{ "type": "talkbox:waystone_activated", "min": 5 }
{ "type": "talkbox:waystone_activated", "name": "Harbor Town" }
```

`talkbox:waystone_activated` counts the waystones the player has activated, optionally only those with that `name` (case does not matter). Without a comparison it passes at one or more.

## Curios

```json
"curios": {
  "necklace": "artifacts:cross_necklace",
  "ring": ["minecraft:gold_nugget", { "item": "artifacts:onion_ring" }],
  "back": "pack:cloak"
}
```

Each key is a Curios slot (`head`, `necklace`, `back`, `body`, `belt`, `bracelet`, `hands`, `ring`, `charm`, `curio`); each value is an item, or a list for slots with room for more than one. Items render on the NPC the way they do on a player, when the item has a Curios renderer. At most 32.

```json
{ "type": "talkbox:wears_curio", "item": "artifacts:cross_necklace" }
{ "type": "talkbox:wears_curio", "item": "artifacts:onion_ring", "slot": "ring" }
```

`talkbox:wears_curio` passes when the player wears the item in any Curios slot, or in `slot`.

On Fabric 1.21.1 the same fields use Accessories. Curios slot names become their Accessories slots (`head` is `hat`, `body` is `cape`, `bracelet` is `wrist`, `hands` is `hand`, `curio` is `charm`; the rest keep their names), and Accessories' own slot names (`face`, `anklet`, `shoes` and the others) work as they are. Items render on the NPC when the item has an Accessories renderer.

## Backpacks

```json
"backpack": "sophisticatedbackpacks:gold_backpack"
```

A backpack on the NPC's back, drawn the way Sophisticated Backpacks draws it on players. It is an item like any other (`{ "item", "components" }` works) and fills the Curios `back` slot, so it needs Curios (Accessories on Fabric 1.21.1) and cannot be combined with a `back` entry in `curios`. The backpack is for show: it holds nothing.

## Animations

With Player Animation Lib on the client, an NPC swinging a Better Combat weapon plays that attack's animation from the weapon's combo, and an NPC casting an Iron's spell plays the spell's cast animation. Ars Nouveau casts use Iron's quick-cast animation when Iron's Spells is installed. Players without the library see the NPC attack without them. Animations replace the NPC's pose and gesture while they play.
