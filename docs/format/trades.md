# Trades

A **trade table** is a shop: a list of offers an NPC can show in a Talkbox-styled trade screen. Open one from any dialogue choice or `then` with the target `@trade:<id>`. When the player closes the screen, the dialogue continues where it left off.

- File location: `data/<namespace>/talkbox/trade/<path>.json`. The file id is the trade id, so `data/example/talkbox/trade/brom_smithing.json` is `example:brom_smithing`.
- Schema for editor autocomplete: [`schema/trade.schema.json`](../../schema/trade.schema.json).
- Working example: [`examples/talkbox-example/data/example/talkbox/trade/brom_smithing.json`](../../examples/talkbox-example/data/example/talkbox/trade/brom_smithing.json).

```json
{
  "format": 1,
  "title": "Brom's Smithy",
  "offers": [
    {
      "key": "iron_sword",
      "costs": [{ "item": "minecraft:emerald", "count": 2 }],
      "results": ["minecraft:iron_sword"],
      "price_modifiers": [{ "if": { "type": "talkbox:flag", "flag": "player.hammer_returned" }, "add": -1 }]
    },
    {
      "key": "sell_coal",
      "kind": "sell",
      "costs": [{ "tag": "minecraft:coals", "count": 16 }],
      "results": [{ "item": "minecraft:emerald" }]
    }
  ]
}
```

## Table fields

| Field | Required | Meaning |
|---|---|---|
| `format` | no (assumes `1`) | File format version. |
| `title` | no | Text at the top of the screen: a string (markup allowed) or `{"translate": ..., "fallback": ...}`. |
| `offers` | yes | Up to 64 offers, shown in this order. An empty list loads with a warning. |

## Offer fields

| Field | Required | Default | Meaning |
|---|---|---|---|
| `key` | yes | | Stable name, unique in the table (letters, digits, `_ - . /`, at most 128 characters). Stock is saved under it, so don't rename it once players have bought it. |
| `kind` | no | `buy` | `buy` or `sell`. Only a display hint: both kinds take the `costs` and give the `results`. A sell offer is simply one whose costs are the player's goods. |
| `costs` | yes | | 1 to 3 costs (see below). One cost may be written without the list. |
| `results` | no | | Up to 8 item stacks or currency amounts the player receives. |
| `actions` | no | | Actions run once per unit bought, after the results (for example `talkbox:set_flag`). |
| `description` | no | | Extra text shown for the selected offer. |
| `if` | no | always | Condition for the offer to be available. |
| `show_locked` | no | `false` | While `if` fails, show the offer greyed out instead of hiding it. |
| `locked_hint` | no | | Text shown on a locked offer, e.g. "Return Brom's hammer first." |
| `stock` | no | unlimited | How many units can be bought (see below). |
| `restock` | no | `never` | When stock refills (see below). |
| `price_modifiers` | no | | Price changes (see below). |

An offer needs `results` or `actions`; one with neither loads with a warning.

### Costs

| Form | Meaning |
|---|---|
| `"minecraft:emerald"` | One emerald. |
| `"#minecraft:coals"` | One item from the item tag. |
| `{"item": "emerald", "count": 3, "components": {...}}` | Exact item, 1 to 4096. `components` (1.20.5+) or SNBT (1.20.1) must match. |
| `{"tag": "minecraft:logs", "count": 8}` | Any items from the tag. |
| `{"currency": "mymod:gems", "amount": 25}` | A mod-provided currency. |
| `{"antcoins": 250}` | Short for `{"currency": "talkbox:antcoins", "amount": 250}`. Needs AntOS. |

Item ids default to the `minecraft` namespace. The same item listed twice is added together.

An offer that uses a currency no installed mod provides is **hidden** in game, and the loader warns `Unknown currency ...`. This is how Antcoin offers disappear when AntOS isn't installed.

### Results

Either item stacks (`"minecraft:iron_sword"` or `{"item": ..., "count": ..., "components": ...}`) or currency amounts in the same forms as costs. Tags are not allowed in results.

### Stock and restock

```json
"stock": 3
"stock": { "limit": 1, "scope": "global" }
"restock": "daily"
```

- `stock` as a number is a **per-player** limit. With `"scope": "global"` every player shares the same stock.
- `restock` decides when used stock comes back:
  - `never`: once it is gone, it stays gone.
  - `daily`: at each new Minecraft day (every 24000 ticks of game time).
  - `weekly`: every 7 Minecraft days.
  - a number: that many ticks after the first purchase since the last restock.
- `restock` without `stock` does nothing and loads with a warning.

Stock is saved per player in `<world>/talkbox/players/<uuid>.json` and, for global stock, in `<world>/talkbox/global.json` (section `trade_stock`). Changing an offer's limit keeps what players have already bought.

### Price modifiers

```json
"price_modifiers": [
  { "if": { "type": "talkbox:flag", "flag": "player.friend_of_brom" }, "multiplier": 0.8 },
  { "if": "player.rudeness >= 3", "add": 2 }
]
```

Each modifier whose `if` passes is applied in order to every cost amount (items and currency). Give exactly one of `multiplier` (greater than 0) or `add` (may be negative). The final amount is rounded to the nearest whole number (halves round up) and is never less than 1.

## In game

- The screen lists available offers with their effective price, whether the player can pay each cost, and the remaining stock. Hidden offers are never sent to the client.
- The player picks a quantity (up to 64, the remaining stock, and what they can afford).
- The server checks everything again on purchase: the condition, stock, that the player can pay, and that every result item exists with valid components. It then takes the costs, gives the results and runs the actions. If taking any cost fails halfway, everything already taken is given back. If the results can't be delivered, the payment and stock are given back too, unless the player already received an item from the purchase. Items taken through a tag can't be given back exactly; this rare case is logged, as is every failed delivery or refund.
- Result messages use translation keys `talkbox.trade.result.<reason>`, with `success`, `unknown_offer`, `invalid_quantity`, `locked`, `unavailable`, `out_of_stock`, `cannot_afford`, `payment_failed` and `not_open`.

## What the loader checks

- **Errors** (the table is skipped): missing `offers` or `costs`, fewer than 1 or more than 3 costs, counts outside 1..4096, duplicate offer keys, invalid keys or item ids, a tag used as a result, unknown `kind`, `scope` or `restock` values, a multiplier of 0 or less, a price modifier with both or neither of `multiplier` and `add`, a format newer than supported.
- **Warnings**: unknown fields, unknown currency ids, an offer that gives nothing, `show_locked` without `if`, `locked_hint` without `show_locked`, `restock` without `stock`, a sell offer that takes no items, an empty table.
- Item and tag ids can't be checked until the game is running; an unknown item simply never matches, and an offer that gives one is refused before payment.
