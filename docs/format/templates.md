# Dialogue templates

A template is a dialogue with holes in it. NPCs and dialogue files fill the holes with **parameters**, and each use becomes a normal dialogue of its own.

```
data/<namespace>/talkbox/template/<path>.json
```

Schema: [`schema/template.schema.json`](../../schema/template.schema.json). Working example: `template/shopkeeper.json` in the [example pack](../../examples/talkbox-example/), used by Mira (inline) and Tobin (a dialogue file that overrides the menu).

## Writing a template

```json
{
  "format": 1,
  "description": "A shopkeeper with a greeting, a trade menu and the village rumors.",
  "params": {
    "keeper": "id",
    "shop": { "type": "id", "description": "Trade table behind the wares choice." },
    "welcome": "text",
    "price": { "type": "number", "default": 5 },
    "gossips": { "type": "boolean", "default": true },
    "rumors": { "type": "dialogue", "default": "shared/rumors" }
  },
  "speaker": "{param.keeper}",
  "entries": [{ "id": "start", "goto": "welcome" }],
  "nodes": {
    "welcome": { "lines": [{ "id": "welcome", "text": "{param.welcome}" }], "then": "menu" },
    "menu": {
      "type": "choice",
      "choices": [
        { "id": "wares", "text": "Show me your wares.", "goto": "@trade:{param.shop}" },
        { "id": "tip", "text": "Keep {param.price} coins.", "if": "player.coins >= {param.price}", "goto": "@end" },
        { "id": "rumors", "text": "Heard any rumors?", "if": "{param.gossips}", "goto": "gossip" }
      ]
    },
    "gossip": { "type": "call", "dialogue": "{param.rumors}", "then": "menu" }
  }
}
```

Everything except `description`, `params` and `extends` is an ordinary [dialogue](../FORMAT.md#4-dialogue-files).

| Field | Meaning |
|---|---|
| `params` | Declared parameters by name (lowercase letters, digits and `_`). A plain type name is short for a required parameter of that type. |
| `extends` | Another template this one is based on (see below). |
| `description` | For authors; never shown in game. |

A parameter declaration:

| Field | Default | Meaning |
|---|---|---|
| `type` | **required** | See the next table. |
| `default` | none | Used when an instance leaves the parameter out. |
| `required` | `true` without a default | An optional parameter must have a default. |
| `description` | none | For authors. |

| Type | Accepts |
|---|---|
| `string` | Any string (flag names, moods, parts of ids, …). |
| `number` | A number. |
| `boolean` | `true` or `false`. |
| `id` | An id. Without a namespace it means the namespace of the file that wrote the value (the template for a default, otherwise the NPC or dialogue file). |
| `text` (or `markup`) | Text with markup, or `{"translate": ..., "fallback": ...}`. |
| `item` | An item id, a `#tag`, or `{"item" or "tag": ...}`. Without a namespace it means `minecraft`. The object form only fits fields that take one (`hand_in`, equipment); `give_item` wants an id. |
| `dialogue` | A dialogue id, optionally with `#node`. The dialogue (and node) must exist. Namespaces work as for `id`. |

## Using parameters

Write `{param.name}` in **any string value** of the template: text, conditions and expressions, action arguments, ids, targets.

- When the string is exactly `"{param.name}"`, the whole value is replaced and keeps its type: a number stays a number (`"count": "{param.price}"`), a boolean becomes a condition (`"if": "{param.gossips}"`), and a translation or item object is inserted as an object. Text fields need a string, so write a number as part of a sentence.
- Inside a longer string the value is inserted as plain characters (`5`, `true`, `example:brom_smithing`). Objects can't be part of a longer string; that is an error.
- In expressions a string is inserted as it is, so quote it yourself if the expression needs a string.
- Field names and node names are not replaced. Parameter values and defaults can't use other parameters.

Ids written in the template itself (`speaker`, `dialogue`, `theme`, `npc`, `quest`, `trade`, `sequence`, `voice`, `faction`, `function`, and `@dialogue:`, `@trade:`, `@sequence:` targets) belong to the **template's** namespace, even when an NPC of another namespace uses it. In other places, such as names inside an expression, write the full id.

Shared sub-dialogues work as usual: a template can `call` a fixed dialogue, or take it as a `dialogue` parameter.

## Using a template

**Inline in an NPC** (or in one of its `variants`):

```json
"dialogue": {
  "template": "example:shopkeeper",
  "params": { "keeper": "example:mira", "shop": "example:mira_bakery", "welcome": "A new face! [wave]Welcome[/wave]." }
}
```

The built dialogue's id is `<npc>/<template path>`, here `example:mira/shopkeeper` (`<npc>/<variant id>/<template path>` in a variant). Set `"id"` to choose another; a taken id is an error. Give variants an `id`, because without one their position becomes part of the dialogue id.

**As a dialogue file:**

```json
{
  "format": 1,
  "extends": "example:shopkeeper",
  "params": { "keeper": "example:tobin", "shop": "example:tobin_fletching", "welcome": "Mind the shavings." },
  "nodes": {
    "gossip": null,
    "menu": { "type": "choice", "choices": [{ "id": "wares", "text": "{param.welcome}", "goto": "@trade:{param.shop}" }] }
  }
}
```

The dialogue keeps its own file id. Both forms can override the template: each node in `nodes` replaces the template's node of that name or adds a new one, `null` removes one, and any other field (`entries`, `speaker`, `theme`, `resumable`, …) replaces the template's. Overrides may use the template's parameters.

**A template extending a template** merges the same way, and its `params` add to or redeclare the parent's (for example to give a required parameter a default).

## What happens at load

Templates are expanded **when content loads**: every instance becomes a concrete dialogue before parsing. So each instance has its own stable line and choice ids (`example:mira/shopkeeper#menu:wares`), and translations, voice clips, seen lines, choice memory, quests, lint, exports and stats treat it like a hand-written dialogue. There is no parameter lookup while a conversation runs, and the template itself can't be started.

Renaming an NPC, variant or template changes inline ids and therefore what players have seen. Set `"id"` if that matters.

## Lint

| Check | Severity |
|---|---|
| Unknown template in `template` or `extends` | error on the file using it |
| Missing required parameter, unknown parameter, wrong type | error on the file using it |
| `{param.x}` that the template doesn't declare (in the template or in overrides), or in a field or node name | error |
| Templates that extend each other in a cycle | error on every template in the cycle |
| Invalid declaration (unknown type, bad name, default of the wrong type, optional without default) | error on the template |
| `dialogue` parameter naming a dialogue or node that doesn't exist | error on the built dialogue |
| Inline instance id already taken | error on the NPC |
| Declared parameter that is never used; a default on a `required` parameter | warning on the template |
| Template nobody uses | info |

A template with errors can't be used, so its instances get an error too. Problems inside a built dialogue are reported under the built dialogue's id, and an info message on the owning NPC or dialogue names the template.
