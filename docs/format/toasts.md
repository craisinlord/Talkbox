# Toasts

Talkbox shows [item toasts](#item-toasts) by itself, and a pack can show [a toast of its own](#a-toast-of-your-own).

## Item toasts

When Talkbox gives a player items, a toast names them: the title is "Item Received" (or "Items Received"), with the item's icon, name and count.

```json
"actions": [
  { "type": "talkbox:give_item", "item": "minecraft:bread", "count": 3 },
  { "type": "talkbox:give_loot", "loot_table": "mypack:gifts/pip", "toast": false }
]
```

| Source | Toast |
|---|---|
| `talkbox:give_item`, wherever the action is used (dialogues, triggers, quest rewards, chosen rewards and bonuses, …) | yes |
| `talkbox:give_loot` (and `give_loot_table`), naming what the table rolled | yes |
| Shop purchases and refunds | no, the shop screen already shows them |
| `talkbox:run_command`, `talkbox:run_function` | no, Talkbox does not know what they give |
| Experience and Antcoins | no, they are not items |

Items given in the same tick share one toast and equal items are added up, so a quest with four rewards shows one toast, not four. A toast with several items shows them one after the other. Up to five are named; with more, the last page says how many are left. Renamed items show their name.

### Turning it off

- **One action:** `"toast": false` on `talkbox:give_item`, `talkbox:give_loot` or `talkbox:give_loot_table` gives the items silently, for example when the next line says what the player got.
- **The whole pack:** the feature toggle `"itemToasts": false` under `features` in `config/talkbox/talkbox.json`.
- **The player:** the toast setting ([settings](settings.md)) hides quest, relationship and item toasts, and toasts from `talkbox:toast`.

The texts are the lang keys `talkbox.toast.item_received`, `talkbox.toast.items_received` and `talkbox.toast.items_more`.

Mods that add their own actions can show the same toast: `TalkboxActionContext.giveItem(item, count, toast)` in the [Java API](../api.md).

## A toast of your own

`talkbox:toast` shows one toast to the player the actions run for. It works everywhere actions do.

```json
{ "type": "talkbox:toast", "title": "The bell rings", "subtitle": "toast.mypack.come_to_the_square", "icon": "minecraft:bell" }
```

| Field | Default | Meaning |
|---|---|---|
| `title` | **required** | Text or a lang key. |
| `subtitle` | none | Text or a lang key, shown under the title. |
| `icon` | none | Item id (namespace defaults to `minecraft`), not a tag. Without it, the text starts at the left edge. An unknown item shows no icon. |

- A lang key is translated by the player's own client, so every player sees their language. A key the client does not know is shown as written.
- Both texts are plain: markup and placeholders are not read. Texts longer than 256 characters are cut, and the toast itself shows only as much as fits on one line.
- The player's toast setting ([settings](settings.md)) hides it. The `itemToasts` feature toggle does not, because it is not an item toast.
- Players whose client has not finished joining the server's Talkbox yet do not get it, and it is not shown later.
