# Advancement criteria

Talkbox adds four criteria that any datapack advancement can use. Quest mods and other packs that read advancements then understand Talkbox progress without an integration of their own.

| Criterion | Granted when |
|---|---|
| `talkbox:talked_to` | a conversation with an NPC starts |
| `talkbox:node_reached` | a conversation enters a node |
| `talkbox:quest_completed` | a quest is turned in (or turns itself in with `auto_complete`) |
| `talkbox:flag_set` | a variable changes to the wanted value |

```json
{
  "parent": "minecraft:adventure/root",
  "display": {
    "icon": { "id": "minecraft:anvil" },
    "title": "Gruff Welcome",
    "description": "Talk to Brom the smith"
  },
  "criteria": {
    "talked": {
      "trigger": "talkbox:talked_to",
      "conditions": { "npc": "example:brom" }
    }
  }
}
```

Advancements are vanilla files. They go in `data/<namespace>/advancement/` (`advancements/` on 1.20.1, where the icon is written `{ "item": "minecraft:anvil" }`) of a **real datapack**. Files in the global pack folder `<game dir>/talkbox/packs/` are read by Talkbox only, so Minecraft does not see advancements there. The [example pack](../../examples/talkbox-example/data/example/) ships both folders.

## Conditions

Every condition is optional unless marked. Without conditions a criterion is granted by anything of its kind. Ids must include their namespace (`example:brom`, not `brom`).

### `talkbox:talked_to`

| Field | Meaning |
|---|---|
| `npc` | The NPC talked to. |
| `dialogue` | The dialogue the conversation started with. |

Counts the NPC the conversation belongs to: the one clicked, the one that came up to the player, or the one a trigger names. `/talkbox start` starts a dialogue without an NPC, and other members of a scene's `cast` do not count.

### `talkbox:node_reached`

| Field | Meaning |
|---|---|
| `dialogue` | The dialogue the node is in. |
| `node` | The node's name. |
| `npc` | The NPC the conversation belongs to. Never matches a conversation without an NPC. |

### `talkbox:quest_completed`

| Field | Meaning |
|---|---|
| `quest` | The quest. |

A repeatable quest counts every time it is turned in. A quest that is ready but not turned in yet does not count.

### `talkbox:flag_set`

| Field | Meaning |
|---|---|
| `flag` | **Required.** The variable, written as in conditions: `met_brom` or `player.met_brom`, `village.water`, `global.chapter`, `npc.trusts`. `session.*` variables are not allowed. |
| `value` | The value it must change to: `true`, `false`, a number or a string. Without it, any value that counts as on (not `false`, `0`, `"0"`, `"false"` or empty). A removed variable counts as `0` and `false`. |
| `npc` | Only for `npc.*` variables: the NPC the variable belongs to. |

Granted when the value **changes**, whoever changes it: an action, a quest reward, KubeJS or another mod. A `global.*` variable counts for every player who is online at that moment, a `village.*` variable for the players in that village.

### `player`

Every criterion also takes the usual vanilla `player` predicate, in the format of the Minecraft version the pack is for:

```json
"conditions": { "npc": "example:brom", "player": { "location": { "dimension": "minecraft:the_nether" } } }
```

## Things to know

- **Nothing is granted afterwards.** A player who talked to Brom before the advancement existed has to talk to him again, and a player who was offline when a `global.*` variable changed does not get it on joining. For those cases use the vanilla `minecraft:tick` criterion with a predicate, or set a player variable from a join [trigger](triggers.md).
- **Granting happens at the end of the tick**, so a reward function that starts another conversation never cuts into the line that caused it. It also works while a single-player conversation pauses the world.
- **Mistakes are errors.** An unknown condition or an id without a namespace makes Minecraft reject the advancement and write the reason to the log on `/reload`. Whether the NPC, dialogue or quest exists is not checked.
- The other direction exists too: the conditions `talkbox:advancement`, the action `talkbox:grant_advancement`, advancement [triggers](triggers.md) and quest objectives read and grant advancements.
