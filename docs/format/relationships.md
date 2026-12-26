# Relationships

Every NPC has an **affinity** score with every player. Affinity moves through named **tiers** (Stranger, Friend, …), drives dialogue, trade prices and triggers, and can be raised with **gifts**. NPCs can belong to **factions**, whose **reputation** follows what you do for their members.

- Schemas: [`schema/relationship.schema.json`](../../schema/relationship.schema.json), [`schema/faction.schema.json`](../../schema/faction.schema.json); the NPC `relationship` block is in [`schema/npc.schema.json`](../../schema/npc.schema.json), the `gift` node in [`schema/dialogue.schema.json`](../../schema/dialogue.schema.json), tier prices in [`schema/trade.schema.json`](../../schema/trade.schema.json).
- Working example: [`examples/talkbox-example/`](../../examples/talkbox-example/) has a `relationship/villager.json` profile, a `faction/village.json`, Brom's gift tastes and gift node (`dialogue/brom/main.json`, choice "I brought you something."), a line only close friends see, tier prices on `trade/brom_smithing.json`, and an `affinity_tier` trigger in `trigger/chapter1.json` that starts `dialogue/brom/friend.json` the first time Brom becomes a friend.

The feature toggle `relationships` in `config/talkbox/talkbox.json` (default `true`) turns the whole system off: affinity conditions fail, actions do nothing, gift nodes go to `then`, and nothing is synced to clients.

## Profiles

A profile sets the range, tiers and gift rules. It lives at `data/<ns>/talkbox/relationship/<path>.json`.

```json
{
  "format": 1, "min": -100, "max": 100, "start": 0,
  "tiers": [
    { "id": "hostile", "name": "Hostile", "from": -100 },
    { "id": "unfriendly", "name": "Unfriendly", "from": -40 },
    { "id": "stranger", "name": "Stranger", "from": -10 },
    { "id": "acquaintance", "name": "Acquaintance", "from": 10 },
    { "id": "friend", "name": { "translate": "talkbox.tier.friend", "fallback": "Friend" }, "from": 30 },
    { "id": "close_friend", "name": "Close Friend", "from": 60 },
    { "id": "confidant", "name": "Confidant", "from": 90 }
  ],
  "gifts": { "per_day": 1, "per_week": 0, "values": { "loved": 8, "liked": 4, "neutral": 1, "disliked": -4, "hated": -8 } },
  "notify": "tier",
  "journal": true
}
```

| Field | Default | Meaning |
|---|---|---|
| `min`, `max` | `-100`, `100` | Range. Values are clamped to it. |
| `start` | `0` | Affinity before the player does anything. It is not stored: changing it changes every player who was never touched. |
| `tiers` | the list above | A value belongs to the last tier whose `from` it reaches; values below the first tier count as the first tier. Tier names follow the usual [text rules](translations.md). Those of the list above are the keys `talkbox.tier.<id>`. |
| `gifts.per_day`, `gifts.per_week` | `1`, `0` | Gifts per NPC per Minecraft day and per seven days. `0` means unlimited. |
| `gifts.values` | above | Affinity added per gift category. |
| `notify` | `tier` | `none`, `tier` (a toast when the tier changes) or `always` (a toast on every change). |
| `journal` | `true` | List NPCs with this profile on the journal's People page. |

The built-in profile `talkbox:default` is exactly the example above. A pack changes it for every NPC by shipping `data/talkbox/talkbox/relationship/default.json` (the later source wins).

## The NPC block

Every NPC has affinity, even without a block. The block is optional:

```json
"relationship": {
  "profile": "example:villager",
  "start": 5,
  "tiers": [ { "id": "wary", "from": -100 }, { "id": "warm", "from": 20 } ],
  "factions": ["example:millers", { "faction": "example:village", "weight": 0.5 }],
  "gifts": { "loved": ["minecraft:cake", "#minecraft:flowers"], "liked": ["minecraft:bread"],
             "disliked": ["minecraft:rotten_flesh"], "hated": ["#minecraft:fishes"],
             "refused": ["example:brom_hammer"], "values": { "loved": 10 }, "per_day": 2 },
  "journal": true
}
```

`start` and `tiers` replace the profile's for this NPC. `gifts.values`, `per_day` and `per_week` override single fields of the profile's gift rules. `factions` lists memberships, each with a `weight` (default `1`).

## Gifts

The `gift` dialogue node takes the item in the player's **main hand**. There is no prompt and no extra network message.

```json
"gift": { "type": "gift", "count": 1,
  "on_loved": "g_love", "on_liked": "g_like", "on_neutral": "g_ok", "on_disliked": "g_bad", "on_hated": "g_bad",
  "on_refused": "g_refuse", "on_empty": "g_none", "on_limit": "g_limit", "then": "menu" }
```

A matching choice: `{ "text": "I brought you something.", "goto": "gift", "if": { "not": "talkbox:gifted_today" } }`.

How the node runs:

1. An empty hand goes to `on_empty`.
2. The item is categorized with the NPC's gift lists. An exact item id beats a tag; at the same specificity the order is refused, loved, hated, liked, disliked. Anything not listed is `neutral`.
3. `refused` goes to `on_refused` and takes nothing.
4. If the daily or weekly limit is reached, it goes to `on_limit` and takes nothing.
5. Otherwise `count` items are taken (fewer in hand goes to `on_empty`). In creative mode nothing is consumed.
6. The category's value is added to affinity (with faction spill), the gift is recorded, and the session variables `session.gift_item`, `session.gift_category` and `session.gift_amount` are set.
7. A missing `on_*` target falls back to `then`. Without an NPC (neither `npc` on the node nor a conversation NPC) the node goes to `then` and the debug trace shows a warning.

## Factions

A faction lives at `data/<ns>/talkbox/faction/<path>.json`:

```json
{ "format": 1, "name": "Millers' Guild", "description": "Keepers of the river mills.",
  "profile": "talkbox:default", "start": 0, "spill": 0.25,
  "relations": { "example:bandits": -0.5, "example:village": 0.25 }, "journal": true }
```

- **Spill:** changing an NPC's affinity by `d` (with spill on, the default) adds `d × spill × weight` to each faction the NPC belongs to.
- **Relations:** each reputation change `r` adds `r × factor` to every faction in `relations`, one hop only (no chains).
- Reputation never changes members' affinity.

The faction's profile gives its range and tiers.

## Conditions, actions and functions

| Condition | Fields | Passes when |
|---|---|---|
| `talkbox:affinity` (alias `talkbox:relationship`) | `npc` (optional, defaults to the conversation's NPC), plus `min`, `max`, `equals`, `not_equals`, `greater_than`, `less_than` | The affinity matches. |
| `talkbox:affinity_tier` | `npc`, `tier`, `exact` (default `false`) | A single `tier` means "at least this tier"; `exact: true` means exactly it; a list of tiers means "one of these". |
| `talkbox:reputation` | `faction` (required), comparison fields | The reputation matches. |
| `talkbox:reputation_tier` | `faction`, `tier`, `exact` | As `affinity_tier`, for a faction. |
| `talkbox:gifted_today` | `npc` | A gift was given to the NPC today. |

| Action | Fields |
|---|---|
| `talkbox:add_affinity` | `npc`, `amount` (required), `spill` (default `true`), `notify` (`none`, `tier`, `always`, or `true`/`false`; defaults to the profile) |
| `talkbox:set_affinity` (alias `talkbox:set_relationship`) | `npc`, `value` |
| `talkbox:reset_affinity` | `npc`: back to `start` |
| `talkbox:add_reputation` | `faction`, `amount`, `spill` (one-hop relations, default `true`) |
| `talkbox:set_reputation` | `faction`, `value` |

Quest rewards use these actions directly.

Expression functions: `affinity()`, `affinity('ns:npc')`, `affinity_tier([npc])` (the tier id), `reputation('ns:faction')`, `reputation_tier('ns:faction')`, `gifted_today([npc])`. Example: `"if": "affinity() >= 30 && !gifted_today()"`.

## Sharing with a team

With `teamRelationships` on in `config/talkbox/talkbox.json` (default `false`), players in the same [party](integrations.md#teams-embers-claims) share affinity and faction reputation. Gift limits stay per player. Joining a party keeps the higher value for each NPC and faction, and leaving keeps a copy. A copy that has not changed since is not merged again when the player comes back to the same party. `affinity_tier` triggers and tier toasts reach every online member. Resetting one member's relationships resets the party's.

## Text

Point tags, filled in on the server like `[npc/]`:

| Tag | Shows |
|---|---|
| `[affinity/]`, `[affinity=example:brom/]` | The affinity, rounded. |
| `[affinity_tier/]`, `[affinity_tier=example:brom/]` | The tier name, in the player's language. |
| `[reputation=example:millers/]`, `[reputation_tier=example:millers/]` | The same for a faction. |

They work in dialogue lines, choices, prompts and barks.

## Trade prices

On a trade table, or on an offer (an offer's map replaces the table's):

```json
"affinity_prices": { "friend": 0.9, "close_friend": 0.85, "confidant": 0.75, "unfriendly": 1.25, "hostile": 1.5 },
"affinity_npc": "example:brom",
"reputation_prices": { "faction": "example:millers", "tiers": { "friend": 0.9, "hostile": 1.5 } }
```

Each entry becomes a price multiplier for that exact tier, applied after `price_modifiers`. They use the trade's conversation NPC unless `affinity_npc` is set; a standalone trade with no NPC gets no affinity multiplier.

## Triggers

The trigger event `affinity_tier` fires when a player's affinity with an NPC moves into another tier:

```json
{ "id": "brom_friend", "event": { "type": "affinity_tier", "npc": "example:brom", "tier": "friend", "direction": "up" },
  "once": true, "npc": "example:brom", "start": "@dialogue:example:brom/friend" }
```

`npc`, `tier` and `direction` (`up`, `down`, `any`) are all optional. See [Triggers](triggers.md).

## Journal and toasts

The journal has a **People** tab. An NPC appears there after the player first talks to it, or once its affinity differs from `start`; NPCs hidden by `visible_to` and NPCs or profiles with `"journal": false` are never listed. Each row shows the name and title, the tier and value, a bar with a tick at every tier boundary, and a heart when a gift was given today. Factions follow in their own section once the player has reputation with them or knows one of their members. Names respect `unknown_name`.

When the tier changes (or on every change, with `notify: always`), the client shows a themed toast titled "Relationship changed" with a line such as "Brom: Friend". Lang key: `talkbox.relationship.tier_changed`.

## Commands

| Command | Does |
|---|---|
| `/talkbox relationship <player>` | Lists the NPCs the player has affinity with. |
| `/talkbox relationship <player> <npc>` | Shows value, tier, next tier, profile and today's gifts. |
| `/talkbox relationship <player> <npc> set <n>`, `... add <n>` | Changes affinity (`add` spills to factions like the action). |
| `/talkbox relationship <player> <npc> reset` | Forgets the NPC's affinity and gift memory. |
| `/talkbox relationship <player> reset` | Forgets affinity with every NPC (factions are kept). For several players (`@a`) it needs `confirm` at the end. |
| `/talkbox reputation <player> [<faction>]`, `... <faction> set <n>`, `... add <n>`, `... reset` | The same for factions. |

`<player>` is an online player's name or a selector such as `@s`, `@p` or `@a`; with several players the command runs for each.

`/talkbox memory <player> <npc> reset` also resets that NPC's affinity (factions are untouched). A full `/talkbox memory <player> reset` clears everything. Resetting the memory of several players at once (`@a`) needs `confirm` at the end: `/talkbox memory @a reset confirm`.

## Storage, network and API

- State is stored in the player file, section `relationships` (schema 1): `{npcs: {id: {v, gd, gn, gw, gwn, lg, t}}, factions: {id: {v, t}}}`. Missing entries mean `start`. Entries for removed NPCs or factions are kept.
- The client gets the People page through `RelationshipSyncMessage` (clientbound id 23): a full list on join and reload, then changed rows at the end of each tick. The protocol version stays at 1 until release, so client and server must run the same Talkbox build.
- `TalkboxServerApi.affinity`, `addAffinity`, `reputation`, `addReputation`; `TalkboxListener.affinityChanged`, `reputationChanged` and `giftGiven`.

## Lint

| Problem | Severity |
|---|---|
| Unknown profile or faction reference | error |
| Duplicate tier ids | error |
| `min` ≥ `max`; `start` outside the range (profile, NPC or faction) | error |
| Bad item ids in gift lists | error |
| Faction relation to itself | error |
| Trade tier price ≤ 0 | error |
| Tiers not in ascending `from` order | warning (sorted automatically) |
| A tier `from` outside the range, or the first tier above `min` | warning |
| The same item in two gift categories | warning |
| Relation to an unknown faction | warning |
| `affinity_tier` / `reputation_tier` / price / trigger tier that the relevant profile does not define (the NPC's or faction's profile when named, otherwise every profile) | warning |
| `gift` node in a dialogue no NPC uses and without `npc` | warning |
| A faction no NPC belongs to | info |

Tier names in conditions are checked in dialogue entries, line and choice conditions, and branches.
