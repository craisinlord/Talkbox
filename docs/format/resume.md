# Resumable conversations

A dialogue with `"resumable": true` remembers where the player was when the conversation was interrupted, and the next time they talk to that NPC it goes on from there.

```json
"resumable": true,
"resume": {
  "from": "line",
  "mode": "auto",
  "expires": "3d",
  "bridge": { "id": "bridge", "text": "Where was I? Ah, yes." }
}
```

Working example: `dialogue/tobin/flood_tale.json` in the [example pack](../../examples/talkbox-example/), a story called from Tobin's shop menu.

| Field | Default | Meaning |
|---|---|---|
| `from` | `line` | Where to go on. `line`: the exact line or prompt. `choice`: the last choice menu that was shown. `checkpoint`: the last node from `checkpoints` that was entered. |
| `mode` | `auto` | `auto`: continue right away. `offer`: ask first, with the choices "continue" and "start over". |
| `expires` | never | Game time after which the point is forgotten: ticks, or a duration such as `30m`, `2h`, `3d` (Minecraft days). |
| `checkpoints` | none | Node names for `"from": "checkpoint"`. |
| `bridge` | none | A [line](../FORMAT.md#43-lines-and-text) said before the conversation goes on. Its id is `dialogue#@resume:bridge` (or its own `id`). |
| `bridge_node` | none | A node of this dialogue played before the conversation goes on, like a `call`: it continues when it ends, or at `@return`. |
| `prompt`, `continue`, `restart` | translated defaults | Texts of the offer. |

With `choice` and `checkpoint`, nothing is saved until a menu or checkpoint was reached. They go back in the conversation, so rewards between that place and the interruption can be earned again; put a flag on them. `checkpoint` enters the node again and runs its actions. `line` never repeats an action that already ran.

## What counts as an interruption

Saved: closing the screen, walking out of range, [taking damage](settings.md#ending-on-damage) where that ends conversations, the speaker disappearing, disconnecting, the server stopping, a content reload after which the conversation [cannot go on](authoring.md#what-a-reload-does-to-what-is-open), and being replaced by another conversation (a trigger with `"busy": "interrupt"`, another NPC, or talking to the same NPC again).

Not saved, and any old point is cleared: the conversation finishing, `talkbox:end`, and errors.

## What is remembered

Per player and NPC (one point per NPC, at most 128 per player; without an NPC, per dialogue): the dialogue, the node, the line or prompt, which of the node's, line's or choice's actions already ran, the `call` stack, and the `session` variables.

- The dialogue whose settings apply is the one the player was in, or else the nearest resumable dialogue that `call`ed it. A resumable story called from a plain menu returns to that menu when it ends.
- An unfinished `wait`, or waiting for an event or `walk_to`, counts as finished. A choice timer, text input or hand-in starts again. A trade or cutscene opened from a menu goes back to the menu; one reached through a `call` returns to the caller.
- Resuming does not count as a new talk for `talkbox:times_talked`. Starting over does.
- Points are stored in the player's file (section `resume`, with its own schema version), so they survive logouts and restarts.

## When it resumes

A conversation resumes when it starts without a named node, at the same NPC, with the dialogue the interrupted conversation started from (or the resumable dialogue itself), through anything but `/talkbox start` and API or `lead` starts, which always start fresh. Other dialogues of the NPC, such as its proximity greeting, neither resume nor clear the point.

Before resuming, Talkbox checks that the dialogue is still resumable, the point hasn't expired, and the saved dialogues and nodes still exist. Otherwise the point is dropped, the conversation starts normally, and the debug trace says why (`resume point dropped (npc example:tobin): node 'rain' of … no longer exists`). If only the line is gone, the node starts over.

Closing the offer, or leaving during the bridge, keeps the point as it was.

## Conditions, actions and commands

| | |
|---|---|
| `talkbox:has_resume_point` | Condition. The player has a usable point with `npc` (default: the conversation's NPC) and/or involving `dialogue`. Works in entries, choices, barks, markers and `visible_to`. |
| `talkbox:clear_resume` | Action. Forgets the point of `npc` (default: this NPC) and/or `dialogue`, or every point with `"all": true`. |
| `/talkbox resume <player> [list]` | Lists the player's points, their age and, if unusable, why. |
| `/talkbox resume <player> clear [id]` | Clears all points, or those of an NPC or dialogue id. |

`/talkbox memory <player> <npc> reset` also clears the NPC's point.

## Lint

Unknown nodes in `checkpoints` or `bridge_node` and markup mistakes in the texts are errors. Warnings: `resume` without `"resumable": true`, `"from": "checkpoint"` without `checkpoints` (or the reverse), and offer texts with `"mode": "auto"`.
