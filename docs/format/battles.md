# Allies and battles

NPCs can fight beside the player. An NPC gets a `combat` block that says how it fights. Two things put it to work:

- the `talkbox:ally` action: the NPC follows the player and fights whatever threatens them, until told to stop;
- a **battle** file: when it starts, allies arrive around the player, fight until the battle ends, then go home.

Combat only runs while an NPC is an ally, in a battle, or on the hostile side. NPCs look for targets twice a second, not every tick, and a battle never brings more than `max_allies` (at most 32, and 64 across the server).

Combat and battles run on every version: Forge 1.20.1, Fabric and NeoForge 1.21.1, and Fabric and NeoForge 26.1, 26.2 and 26.3.

## The combat block

```json
"combat": {
  "role": "ranged",
  "weapon": "minecraft:bow",
  "attack_damage": 6,
  "attack_speed": 1.2,
  "range": 24,
  "health": 60,
  "armor": 8,
  "targets": ["#minecraft:raiders", "minecraft:ender_dragon", "minecraft:end_crystal"],
  "avoid": ["minecraft:enderman"],
  "downed": { "at": 0.1, "recover_after": "20s" }
}
```

| Field | Default | Meaning |
|---|---|---|
| `role` | required | `melee` closes in and strikes. `ranged` keeps its distance and shoots its weapon's projectile. `caster` shoots its `projectile` or casts its `spells`. `guard` stays near the player and hits whatever attacks them. `support` stays back, throws healing potions at hurt allies and slowness at enemies. |
| `side` | `"player"` | `player` fights for the player. `hostile` attacks the player and player-side allies, and player-side allies attack it: named enemies who talk first and then fight. |
| `weapon` | bow for `ranged` | Item put in the main hand while fighting, if the hand is empty. A `ranged` NPC shoots arrows from a bow or crossbow and throws a trident. |
| `attack_damage` | `4` | Damage per hit or shot. Taken from here, not from the weapon, so balance stays in the file. |
| `attack_speed` | `1` | Attacks per second (at most 20). |
| `range` | by role | Blocks the NPC looks for targets in: melee 16, ranged 24, caster 24, guard 12, support 16. At most 64. |
| `health`, `armor` | `20`, `0` | Max health and armor while fighting. They go back to normal when the fighting ends. |
| `targets` | none | Entity ids and `#tags` this NPC attacks. It always also fights anything that attacks it, the player or another ally. |
| `avoid` | none | Never attacks these, even when they hit first. A battle's `enemies` and `boss` win over this for the length of the battle. |
| `downed` | none | Below this share of health the NPC kneels and stops fighting instead of dying. `true` uses `{ "at": 0.1, "recover_after": "20s" }`. It stands up after `recover_after` with half its health, or when the player uses it (right click). `recover_after: 0` waits for the player. `escape` makes it flee instead, see [Escaping](#escaping). |
| `projectile` | none | Casters only: the entity id to launch (`minecraft:small_fireball`, a mod's spell), or `{ "entity", "speed" (1.6), "damage", "cooldown" ("2s") }`. `damage` only works on arrow-like projectiles; others deal their own damage. |
| `spells` | none | Iron's Spells or Ars Nouveau spells it casts, with cooldowns and targets. See [Spells in battle](abilities.md#spells-in-battle). |
| `better_combat` | `true` | With Better Combat, melee uses the weapon's reach, combo and sweep. See [Better Combat](abilities.md#better-combat). |
| `combat_roll` | `true` | With Combat Roll, the NPC sometimes rolls out of the way of a hit. See [Combat Roll](abilities.md#combat-roll). |
| `fight_club` | `true` | With Fight Club, melee uses the weapon's special moves. See [Fight Club](abilities.md#fight-club). |
| `on_attack` | none | A name posted to KubeJS instead of the default attack, see [Your own attacks](#your-own-attacks). |

Durations are seconds, or strings like `"20s"`, `"2m"` and `"40t"` (ticks).

An NPC that can be hurt needs `"invulnerable": false` in its `behavior`. `downed` works with `can_die: false` too: the NPC goes down before it would stop at half a heart.

### Escaping

A villain who should get away when beaten escapes instead of kneeling:

```json
"downed": { "at": 0.2, "escape": { "effect": "smoke", "hide_until": { "type": "talkbox:flag", "flag": "player.spy_forgiven" }, "hide_for": "10m" } }
```

| Field | Default | Meaning |
|---|---|---|
| `effect` | `smoke` | `smoke` (smoke, a puff and a hiss), `portal` (portal particles and a teleport sound) or `none`. |
| `hide_until` | none | A condition, checked for the player who saw the escape. While it is false, the NPC stays hidden at home. |
| `hide_for` | `5m` without `hide_until`, else `0` | The NPC is hidden for at most this long. `0` with `hide_until` waits for the condition only. |

`"escape": true` uses smoke and five minutes. When the NPC drops below `at`, it plays the effect, is healed, stops fighting and goes home (travelling there if home is in another dimension), hidden like a character away in a battle. It never dies. Copies of it (battle stand-ins, spawned enemies, sequence actors) just vanish. Hiding is per NPC id, so every copy of the character stays out of sight, and it is saved across restarts. `recover_after` is not used.

The player who hurt it (or its ally leader, or the nearest player within 32 blocks) gets the custom events `talkbox:npc_escaped` and `<npc>/escaped`, and the NPC's bark set gets the bark event `talkbox:npc_escaped`. `{ "type": "talkbox:npc_escaped", "npc": "example:spy" }` counts the escapes the player saw (`at_least`, default 1).

## The talkbox:ally action

```json
{ "type": "talkbox:ally", "distance": 4, "speed": 1.1, "teleport_distance": 32, "duration": 0, "cross_dimensions": false }
```

The NPC follows the player like `talkbox:follow` and fights with its `combat` block. It ends with `talkbox:stop_moving`, after `duration` seconds (0 = until stopped), when the player is offline for a minute, or when a battle it fought in ends. Then it goes back to its schedule. With `"cross_dimensions": true` it follows the player through portals, and goes back to its home dimension when it ends.

If a battle starts while the NPC is at the player's side, it joins the battle's `enemies` and `boss`, and a battle that lists it as an `npc` ally sends no stand-in for it.

An NPC without a `combat` block still follows, but does not fight. The activity is `ally`: `{ "type": "talkbox:npc_activity", "activity": "ally" }`.

## Battle files

`data/<namespace>/talkbox/battle/<path>.json`

```json
{
  "format": 1,
  "start": { "type": "dimension_change", "to": "minecraft:the_end" },
  "if": "player.signed_villages >= 1",
  "where": { "dimension": "minecraft:the_end" },
  "arrive": { "style": "portal", "spread": 6, "delay_each": 0.4, "sequence": "@sequence:example:allies_arrive" },
  "allies": [
    { "npc": "example:ezra" },
    { "npc": "example:tiana", "if": "player.met_tiana" },
    { "template": "example:guild_hand", "count": "min(player.signed_villages, 6)", "role": "guard" },
    { "entity": "minecraft:iron_golem", "count": 2 }
  ],
  "max_allies": 16,
  "boss": ["minecraft:ender_dragon"],
  "end_when": "boss_dead",
  "enemies": ["minecraft:enderman"],
  "enemies_spawn": [ { "entity": "minecraft:enderman", "count": 4, "if": "player.hard_mode" } ],
  "on_win": "@dialogue:example:end/after",
  "on_player_death": "hold",
  "after": "return_home"
}
```

| Field | Default | Meaning |
|---|---|---|
| `start` | none | A trigger event, written like a trigger's `event` (see [Triggers](triggers.md)). Without it, start the battle with `talkbox:start_battle`. |
| `if` | none | Checked when the start event happens. |
| `where` | around the player | `dimension`: allies arrive once the player is there. `anchor`: `player` (default) or `pos` with `"pos": [x, y, z]`. `structure`: a structure id or `#tag`; allies arrive once the player stands inside one of its pieces, around where the player stands. `radius` (`64`, 8 to 256): how far from the anchor and the player the battle looks for its boss. |
| `arrive` | portal | `style`: `portal` (particles and a sound), `walk` (they come in from 16 blocks further out), `waystone` (beside the nearest waystone within 48 blocks, with the warp effect; needs Waystones) or `instant`. `spread`: blocks around the anchor. `delay_each`: seconds between arrivals. `sequence`: started when the first ally arrives. |
| `allies` | none | Who comes. Each entry has one of `npc` (the one real character), `template` (an NPC file spawned `count` times) or `entity` (any entity type, like a golem). `count` is a number or an expression, `max` caps it, `if` is a condition, and `role` overrides the NPC's role for this battle. |
| `max_allies` | `16` | At most this many allies, in list order. At most 32. |
| `boss` | none | Ids or `#tags` of the boss. Allies focus it, and `boss_dead` ends the battle when it is gone. |
| `end_when` | `boss_dead` with a boss, else `enemies_dead` | `boss_dead`, `enemies_dead` (every spawned enemy is dead) or `manual` (only `talkbox:end_battle`). |
| `time_limit` | none | The battle is lost when time runs out; a `manual` battle is won instead. |
| `on_start`, `on_win`, `on_lose` | none | `@dialogue:` or `@sequence:` started for the player. |
| `on_player_death` | `hold` | `hold`: allies keep fighting. `retreat`: the battle is lost. |
| `after` | `return_home` | Allies leave the way they came and the real characters are back home. |
| `enemies` | none | Entities every ally fights during this battle, even ones their own `avoid` lists. |
| `enemies_spawn` | none | Spawned on the hostile side when allies start to arrive, and removed when the battle ends. Each entry has `entity` or `npc` (an NPC file, spawned as a hostile copy), `count`, `max`, `if` and `spread` (12). |
| `boss_health_per_ally` | `0` | The boss gets this share of extra max health for each ally, once everyone has arrived. `0.25` with 8 allies triples it. |

A player is in at most one battle at a time, and each `npc` character joins one battle at a time.

### Stand-ins

A real character (`npc`) does not walk from its village. A stand-in, a copy of the NPC with its name, skin and combat block, arrives instead, and the NPC at home is hidden: invisible, still, and not talkable until the battle ends. Stand-ins are never saved. When the server restarts mid-battle, the battle resumes and the stand-ins arrive again. When the player leaves, the battle waits; after five minutes offline it is lost.

`template` and `entity` allies are spawned for the battle and removed after it.

### Where the battle looks

A battle with a boss checks every second whether the boss is still alive. It only looks at entities it spawned and within `where.radius` blocks of the anchor and of the player, never the whole dimension. A boss that wanders further than `radius` from both counts as gone, so raise `radius` for a boss that roams. The Ender Dragon is the exception: it is found through the End's dragon fight, wherever it flies.

### Structure battles

```json
"where": { "structure": "minecraft:pillager_outpost", "radius": 48 }
```

The battle starts as usual (its `start` event, `talkbox:start_battle` or the command), then waits until the player stands inside a piece of the structure. Standing in its bounding box between pieces does not count. Until then the player is in the battle but nobody has arrived, so give it a `time_limit`.

### The Ender Dragon

With `"boss": ["minecraft:ender_dragon"]`:

- `ranged` and `caster` allies shoot the End Crystals first, nearest first. A crystal they cannot hit after six shots (a caged one) is skipped.
- `melee` allies stay with the player while the dragon flies, and rush it when it perches on the fountain.
- Everyone steps out of dragon breath and out of the way of a charge.
- Nobody attacks what they `avoid`, unless the battle lists it in `enemies`.

## Conditions and actions

```json
{ "type": "talkbox:start_battle", "battle": "example:end_fight" }
{ "type": "talkbox:end_battle", "battle": "example:end_fight", "outcome": "won" }
{ "type": "talkbox:battle_active" }
{ "type": "talkbox:battle_active", "battle": "example:end_fight" }
{ "type": "talkbox:battle_started", "battle": "example:end_fight", "at_least": 1 }
{ "type": "talkbox:battle_won", "battle": "example:end_fight" }
{ "type": "talkbox:battle_lost", "battle": "example:end_fight" }
```

`talkbox:end_battle` without `battle` ends whatever battle the player is in; `outcome` is `won` (default) or `lost`.

### Turning hostile

```json
{ "type": "talkbox:set_side", "npc": "example:spy", "side": "hostile" }
{ "type": "talkbox:set_side", "npc": "example:spy", "side": "default" }
{ "type": "talkbox:npc_side", "npc": "example:spy", "side": "hostile" }
```

`talkbox:set_side` changes which side a character is on, for every copy of it, until another `set_side` changes it back. It is saved with the world. `side` is `hostile`, `player` or `default` (back to its `combat` block's side). `npc` defaults to the NPC the dialogue or sequence is about, so a dialogue line can end with the speaker turning on the player. A hostile NPC fights the player and player-side allies as soon as the player comes near; without a `combat` block it fights as a plain `melee` NPC. Battles leave out allies who are hostile. `talkbox:npc_side` checks the current side (`hostile` by default).

## Commands

| Command | What it does |
|---|---|
| `/talkbox battle start <battle> [player]` | Starts the battle for the player (yourself by default), as `talkbox:start_battle` would, ignoring its `if`. |
| `/talkbox battle stop <battle> [player]`, `/talkbox battle stop all [player]` | Ends the battle as lost, for one player or everyone. |
| `/talkbox battle list` | Lists running battles: battle, player, how many are on the field and still to come, and where (or that it waits for the player). |

They need `talkbox.command.battle` (op level 2), see [Permissions](permissions.md).

## Events

Battles post custom events for the player, which triggers and quests can listen to with `{ "type": "custom", "event": ... }`:

| Event | When |
|---|---|
| `talkbox:battle_started`, `<battle>/started` | The battle started. |
| `talkbox:battle_won`, `<battle>/won` | It was won. |
| `talkbox:battle_lost`, `<battle>/lost` | It was lost. |
| `talkbox:ally_downed`, `<battle>/ally_downed` | An ally went down. |
| `talkbox:npc_escaped`, `<npc>/escaped` | An NPC with `downed.escape` got away, see [Escaping](#escaping). |

Stand-ins get bark events, so their bark sets can react: `talkbox:battle_start` (when they arrive), `talkbox:ally_downed`, `talkbox:ally_revived`, `talkbox:boss_phase` (the dragon perches or takes off) and `talkbox:battle_won`.

## Your own attacks

With `"on_attack": "example:cannon"`, each attack posts the KubeJS server event `TalkboxEvents.npcAttack`. When a script calls `event.handle()`, the script's attack replaces the default one; otherwise the NPC attacks as usual.

```js
TalkboxEvents.npcAttack(event => {
  if (event.event != 'example:cannon') return
  event.target.attack(10)
  event.handle()
})
```

The event has `event`, `npc`, `attacker` (the NPC entity), `target`, `targetType`, `role`, `side`, `leader` (the player, or null) and `battle`. Mods can listen through the Talkbox API instead: `TalkboxListener.npcAttack`.

## Lint

| Problem | Severity |
|---|---|
| Unknown `role`, `side`, `end_when`, `on_player_death`, `after` or arrival style; a caster without `projectile`, `spells` or `on_attack` | error |
| `end_when: boss_dead` without a `boss`; `anchor: pos` without `pos`; `structure` with `anchor: pos`; `radius` outside 8 to 256 | error |
| Unknown escape `effect` | error |
| An ally or enemy entry without exactly one of `npc`, `template`, `entity`; `entity: talkbox:npc` | error |
| Unknown NPC in `allies` or `enemies_spawn`; the same `npc` twice | error |
| Unknown dialogue or sequence in `on_start`, `on_win`, `on_lose`, `arrive.sequence` | error |
| An ally without a `combat` block, or one on the hostile side | warning |
| `enemies_dead` without `enemies_spawn` (it would end at once); no allies and no enemies | warning |
| `count` on an `npc` ally; `role` on an `entity` ally; `if` without `start`; `boss_health_per_ally` without a boss | warning |
| `projectile` on a non-caster; a `ranged` weapon that is not a bow, crossbow or trident; an entry in both `targets` and `avoid` | warning |
| A hostile NPC that is invulnerable | warning |
| `manual` without `time_limit`; no `start`; `pos` without `dimension`; more fixed allies than `max_allies`; an ally whose `avoid` the battle overrides | info |
| `downed` on an invulnerable NPC or one with `can_die: false` | info |
| `where.structure` without `time_limit`; `recover_after` with `escape`; `escape` with `hide_for: 0` and no `hide_until` | info |
