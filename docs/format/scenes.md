# Scenes with several characters

A conversation can have more than one NPC in it, and the player can have lines of their own.

- Working example: the `apprentice` node of [`brom/main.json`](../../examples/talkbox-example/data/example/talkbox/dialogue/brom/main.json).

## Cast

List the other NPCs in the dialogue file:

```json
{
  "format": 1,
  "speaker": "example:brom",
  "cast": ["example:pip"],
  "entries": [{ "goto": "chat" }],
  "nodes": {
    "chat": {
      "lines": [
        { "id": "brom", "text": "That's Pip." },
        { "id": "pip", "speaker": "example:pip", "text": "I [i]heard[/i] that!" },
        { "id": "you", "speaker": "talkbox:player", "text": "Don't mind him, Pip." }
      ]
    }
  }
}
```

`cast` holds NPC ids (at most 8). The NPC the player talked to is always part of the scene and does not need to be listed.

- For each cast NPC, Talkbox takes the **nearest one the player can see**, within the 48 blocks it already watches around each player. NPCs hidden by `visible_to` are not taken.
- A line belongs to a cast NPC when its `speaker` is that NPC's speaker (the NPC's `speaker` field, or its id).
- If a cast NPC is not around, its lines are still shown, but the camera stays where it is. It joins as soon as it is close enough and the next line or prompt comes up.
- A dialogue reached with `@dialogue:…` or `call` adds its own `cast`. Everyone stays until the conversation ends.
- A dialogue started without an NPC (by a trigger, a command or a script) can have a cast too.

While the scene runs, each cast NPC:

- stops walking and wandering, like the NPC being talked to (unless `freeze_ai_while_talking` is off),
- stops showing a bark bubble to that player,
- gets the **camera** when it says a line or asks a prompt. Lines by the player, the narrator or a speaker who is not in the scene leave the camera alone. `[camera=none/]` turns these moves off for the rest of the conversation, a later `[camera=…/]` turns them on again ([presets](camera.md)), and players can switch camera motion off in their settings,
- **faces the action** while the world is paused (single-player): everyone looks at whoever is speaking, and the speaker looks at the player. When the player or the narrator speaks, everyone looks at the player. In a running world (multiplayer) NPCs look at the player. NPCs with `look_at_player: false` do not turn.

A cast NPC does not count as talked to: it gives no quest `talk` progress, no relationship change and no memory. Talkbox's range check only looks at the main NPC.

Sequences started from the conversation use the same cast NPCs for their `participants`.

## Player lines

Use the speaker `talkbox:player`. The name plate shows the player's name, and the portrait is the front of their skin's head, with the hat layer.

A pack can restyle the player with its own `assets/talkbox/talkbox/speakers/player.json`: a name color, font, voice, theme, another portrait, or a `display_name` such as `"You"`.

## Portraits

| `portraits` value | Shows |
|---|---|
| a texture, or moods with textures | The picture. A picture for the mood (or `neutral`) always wins. |
| `"live": true` | The speaker's entity in 3D. |
| `"face": true` | The front of the speaker's skin. Works for the player and for `talkbox:npc`; a disguised NPC or any other mob is shown in 3D instead. |

Live and face portraits show the character who is speaking. In a conversation with a cast, a speaker who is not there has none.
