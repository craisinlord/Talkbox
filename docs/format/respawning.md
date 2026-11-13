# Respawning NPCs

By default an NPC cannot be hurt. With `"invulnerable": false` it can die, and death is permanent unless it has a `respawn` rule. It works for `talkbox:npc` and for bound mobs.

```json
"behavior": {
  "invulnerable": false,
  "respawn": { "delay": "5m", "at": "home", "if": { "not": "global.brom_gone" }, "max": 3 }
}
```

`"respawn": true` uses the defaults.

| Field | Default | Meaning |
|---|---|---|
| `delay` | `"1m"` | Seconds (`90`), a time (`"30s"`, `"5m"`, `"2h"`, `"1d"`, all real time while the server runs), or `"dawn"` for the next in-game morning. |
| `at` | `"home"` | Where it comes back: `home`, `death` (where it died; its normal behavior may then walk it home), a name from `places`, or coordinates. After falling into the void, `death` means home. |
| `if` | none | A condition checked without a player when it is due, so only `global.*` variables and world state work. While it fails, the NPC stays dead and is checked again every second. |
| `max` | no limit | How many times it can come back. |
| `drop_equipment` | `false` | `true` lets it drop its equipment as vanilla mobs may. Loot tables and experience always drop as usual. |

## What happens

- The NPC comes back as the same entity, at full health, without fire or effects. Bound mobs keep their variant, profession, trades and name.
- What players did with it is stored by NPC id and is never touched: memory, flags, quests and relationships. Its home and an idle set by `set_idle` stay too. A task such as following or walking somewhere ends.
- It waits until its place is loaded and has free space (up to three blocks higher). It also waits through server restarts.
- `/kill` removes it for good. Creative players and other damage follow the rule.
- If its NPC file is missing or its `respawn` is removed, it stays dead and waits. Adding the rule back lets it return.
- Unbinding an entity forgets its deaths.

## Stories

- Triggers `npc_died` (with `by_player`) and `npc_respawned`, see [Triggers](triggers.md).
- `{ "type": "talkbox:npc_alive", "npc": "example:brom" }` is false while the NPC is dead and true otherwise; without `npc` it means the NPC of the conversation. If several entities share one NPC id, it is true while another one is known. It is false after a permanent death too, until a new entity of that NPC is seen.

## Commands

| Command | Meaning |
|---|---|
| `/talkbox respawn` | Lists the NPCs waiting to come back and why. |
| `/talkbox respawn now <npc>` | Brings it back now, ignoring `delay`, `if` and `max`. If its place is not loaded, it returns as soon as it is. |
| `/talkbox respawn cancel <npc>` | Makes the death permanent. |

They need `talkbox.command.respawn` (operators by default).
