# Java API for other mods

Other mods can add their own conditions, actions, quest objectives, dialogue node types, trigger events, bark triggers, sequence steps, text tags, text effects, camera presets, currencies and quest systems, show and read waypoints, listen to what happens, and read or change a player's Talkbox state.

**The API is the package `com.craisinlord.talkbox.core.api` and its subpackages. Everything else is internal.** It contains no Minecraft classes: players are `UUID`s and ids are `TbId`s, so one addon class file works on all supported Minecraft versions and loaders (Java 17). JSON is read with Gson, which Minecraft ships.

## License

Talkbox is All Rights Reserved. The full text is [`LICENSE_talkbox.txt`](../packaging/resources/LICENSE_talkbox.txt).

## Compatibility promise

Everything in `com.craisinlord.talkbox.core.api` follows semantic versioning of the **API version** (`ApiVersion`, 1.0 with Talkbox's first public release). Within one major version nothing public is removed, renamed or changes its meaning, and new methods on interfaces you implement always have a default. Something to be removed is marked deprecated for at least one minor version first. The promise covers all supported Minecraft versions and loaders.

Interfaces that only Talkbox implements (`TalkboxRegistrar`, the contexts, the events and `ObjectiveEvent`, `NodeFields`, `SequenceStepFields`, `TalkboxWaypoint`, `GestureFigure`, `TextGlyph`, `GlyphStyle`) may gain methods in a minor version. Do not implement them.

Not covered: any other package, mixins, network bytes, save file layout, log texts and the exact look of built-in effects.

## Getting started

Compile against the Talkbox jar of your target (there is no separate API artifact yet), do not bundle it, and write a plugin:

```java
public final class MyTalkboxPlugin implements TalkboxPlugin {
    @Override public String modId() { return "mymod"; }
    @Override public void register(TalkboxRegistrar talkbox) {
        talkbox.condition(TbId.of("mymod", "is_raining_cats"), (json, parse) -> context -> Weather.cats(context.player()));
        talkbox.node(TbId.of("mymod", "minigame"), MinigameNode::parse);
        talkbox.textEffect(TbId.of("mymod", "sparkle"), SparkleEffect::create);
    }
}
```

Call `TalkboxPlugins.add(new MyTalkboxPlugin())` from your mod's constructor (Forge, NeoForge) or `onInitialize` (Fabric), **on both the client and the server**. If Talkbox is optional, do it in a class you only touch after checking that the mod `talkbox` is installed. The order of the mods does not matter.

- Ids must use your own mod id as namespace. Text tag and effect ids use only letters, digits, `_` and `-` after the first letter, because they are written as tags.
- A duplicate id, a foreign namespace or an invalid id throws.
- Registration closes when loading finishes (Forge and NeoForge: load complete; Fabric: client started, or server starting). `TalkboxPlugins.isOpen()` tells; a late call throws.

## Conditions, actions, objectives

| Register | You return | Used in content as |
|---|---|---|
| `condition` | `TalkboxCondition` | `{ "type": "mymod:x", … }` or just `"mymod:x"` |
| `action` | `TalkboxAction`, which returns an `ActionOutcome`: done, wait some ticks, or end the conversation | the same |
| `objective` | `TalkboxObjective`, which gets every `ObjectiveEvent` and returns the new progress | the objective's `type` |

The parser gets the JSON object and a `ParseContext`. Read fields with `JsonFields`, and throw `parse.fail("…")` or call `parse.warn("…")` for problems; the message then names the file and place.

`TalkboxContext` gives the player, NPC, dialogue, variables, quest states, item counts, affinity and reputation (empty when relationships are off), the dimension and the time. `TalkboxActionContext` adds changing variables, giving and taking items, sounds, commands and starting quests. Do not keep a context after the call.

An `ObjectiveEvent` works out its tags only when you ask for them. Structures around a moving player are tags of `MOVED`, so check the kind first.

To let authors nest logic in your JSON, use `TalkboxLogic.parseCondition(json, parse)` and `TalkboxLogic.parseActions(json, parse)`. They read everything the built-in fields read and name the place of a mistake. Nested actions run to the end at once; waits inside them are skipped.

## Node types

```java
static TalkboxNode parse(NodeFields fields) throws ContentException {
    fields.requireLink("on_win");
    fields.optionalLink("on_lose");
    return context -> {
        openMyScreen(context.player());
        return NodeResult.awaitAnswer();
    };
}
```

```json
"game": { "type": "mymod:minigame", "on_win": "cheer", "on_lose": "shrug", "if_missing": "plain" }
```

- Every field that leads somewhere is declared as a link. Lint, graph export and stats then treat it like a built-in one. An optional link that is not set ends the path, like a missing `then`.
- `enter` runs when a conversation reaches the node and returns a `NodeResult`: `go(link)`, `waitTicks(ticks, link)`, `awaitAnswer()` (with an optional timeout and timeout link) or `end()`.
- While waiting, show whatever you like with your own screen and your own network messages. Then call `TalkboxServerApi.answerNode(player, "on_win")` on the server thread. It returns false when nothing is waiting or the link was not declared. It cannot be called from inside `enter`.
- The dialogue screen comes back by itself when the next line or choice arrives and your screen is closed. While a node waits, Talkbox lets a paused single-player world run; your own screen decides with `isPauseScreen` whether it pauses.
- `cancelled` is called when the conversation ends while the node waits (the player left, walked away, or content was reloaded and the conversation could not go on).
- A resumable conversation enters the node again.
- Nodes cannot draw inside the dialogue box.
- `"if_missing"` (read by Talkbox) is where the node goes when your mod is not installed. Without it, the dialogue does not load then.

## Trigger events

```java
talkbox.trigger(TbId.of("mymod", "boss_defeated"), (json, parse) -> {
    TbId boss = JsonFields.requireId(json, "boss", "mymod", parse);
    return payload -> boss.equals(payload);
});
```

```json
{ "id": "queen", "event": { "type": "mymod:boss_defeated", "boss": "mymod:queen" }, "once": true, "start": "@dialogue:mypack:victory" }
```

Fire it with `TalkboxServerApi.fireTrigger(player, id, payload)`. Everything else on a [trigger](format/triggers.md) works as usual. For an event without data, the built-in `custom` event and `TalkboxServerApi.postEvent` are enough.

## Bark triggers

```java
talkbox.barkTrigger(TbId.of("mymod", "boss_defeated"), (json, parse) -> {
    TbId boss = JsonFields.requireId(json, "boss", "mymod", parse);
    return payload -> boss.equals(payload);
});
```

```json
{ "id": "cheer", "trigger": { "type": "mymod:boss_defeated", "boss": "mymod:queen", "radius": 12 }, "lines": ["You did it!"] }
```

It uses the same parser and matcher as a trigger event, but is registered on its own: an id can be both. `radius` (default 16) is read by Talkbox and not part of your JSON.

- `TalkboxServerApi.fireBark(player, id, payload)` goes to the nearest NPC that has a matching [bark](format/barks.md). `fireNpcBark(player, npc, id, payload)` only looks at NPCs with that id. Both return whether a bark was shown; cooldowns, limits, conditions and the NPC's rate limit apply as usual.
- `TalkboxServerApi.postBarkEvent(player, event)` fires the built-in `custom` trigger.
- The listener method `barkShown` names the player, NPC, bark set, bark and everyone who sees it.

## Sequence steps

```java
talkbox.sequenceStep(TbId.of("mymod", "meteor"), fields -> {
    fields.requirePosition("target");
    fields.optionalParticipant("npc");
    double size = JsonFields.optDouble(fields.json(), "size", 1, fields.context());
    return context -> Meteors.drop(context.player(), context.position("target").orElseThrow(), size);
});
```

```json
{ "type": "mymod:meteor", "at": 2, "target": { "relative_to": "brom", "offset": [0, 0, 8] }, "size": 3, "if_missing": "skip" }
```

- Fields that name a participant or a position are declared, like the links of a node. Lint then checks the participant names. In the step, `context.participant("npc")` gives the NPC's id, `participantEntity("npc")` its entity and `position("target")` the place at that moment. They are empty when the field was not set or the NPC is not there.
- `at`, `async`, `timeout` and `if_missing` are read by Talkbox and not part of your JSON.
- Everything runs on the server thread. To draw something, send your own messages to your own client code.

| Method | When it is called |
|---|---|
| `start` | The step's time has come. |
| `durationSeconds` | Once, when the file is read: how long the step lasts (default 0). Not used when the step waits. |
| `waits` | Once, when the file is read. True pauses the track until the step is finished or its `timeout` is over. |
| `tick` | Every tick while the step lasts or waits. |
| `isFinished` | At least once per tick while the step waits. |
| `skipped` | The player skipped (or cutscenes are turned off), and the step was running or had not started. Leave the world as if it had played. |
| `cancelled` | The step was running and the sequence was cancelled or failed, or waiting timed out. Clean up. |

`TalkboxServerApi`: `startSequence(player, id)` plays a sequence on its own. It returns false when there is no such sequence, the player is not ready, or a conversation is playing one. `finishSequence(player)` ends the running one as if the player had skipped it, even when players may not, and a conversation goes on. `currentSequence(player)` tells what is playing, and `postSequenceEvent(player, event)` ends a `wait` with that `until`. The listener methods are `sequenceStarted` and `sequenceEnded`.

## Waypoints

**Showing your own (server):** `TalkboxServerApi.showWaypoint(player, id, label, dimension, x, y, z)` or `showNpcWaypoint(player, id, label, npc)`, and `hideWaypoint(player, id)`. The same id again moves it. Use your mod id as namespace. The player sees them in the world and on map mods like quest waypoints. They end when the player leaves; show them again after joining (`whenLoaded`). A player has at most 32 waypoints, quests first, and none when the pack has turned off `questWaypoints`. An NPC's waypoint appears once the NPC is known and visible to the player.

**Reading them (client):**

```java
talkbox.waypointSink(TbId.of("mymod", "map"), waypoints -> MyMap.show(waypoints));
```

The sink gets the whole list whenever it changes, and an empty one when the player disconnects: quest waypoints (`isQuest()`, with the quest as `id()` and the `objective()`) and those of mods. Register it on both sides as usual; a server never calls it.

## Text tags and effects

- `textTag` makes `[mymod:rank/]` a tag that the server replaces with text for that player.
- `textEffect` makes `[mymod:sparkle=2]…[/mymod:sparkle]` change how characters are drawn. The parser gets the tag's `TagValues`; throw an `IllegalArgumentException` for wrong ones and lint shows your message. The effect gets each `TextGlyph` every frame (index, length, time, a stable seed) and changes the `GlyphStyle`: `move`, `scale`, `opacity`, `color`. Effects stack, and work with the built-in tags.

Talkbox applies the player's accessibility settings afterwards: with reduced motion, time stands still at 0 and nothing moves, scales or fades. Do not allocate in `apply`; it runs for every character of every frame. An effect cannot change the layout.

## Camera presets

```java
talkbox.cameraPreset(TbId.of("mymod", "close"), shot -> new CameraView(shot.yawToTarget(), shot.pitchToTarget(), shot.fov() * 0.6f));
```

Use it with `[camera=mymod:close/]` in a line or `"camera": "mymod:close"` on a dialogue. A preset turns and zooms the player's own view; Talkbox eases into it, keeps pitch and field of view in range, and enforces "disable camera motion" and "disable FOV change". Of the tag's [options](format/camera.md#options), only `zoom` and `roll` work on it. A [JSON preset](format/camera.md#your-own-presets) can use it as its `base`.

Built in: `talkbox:default`, `face`, `extreme_close`, `player_face`, `over_shoulder`, `reverse`, `two_shot`, `wide`, `low_angle`, `high_angle` and `none` ([Conversation camera](format/camera.md)). Only built-in and JSON presets move the camera away from the player's eyes. A Java preset used as a [shot](format/sequences.md#shots) in a cutscene is replaced by `over_shoulder`.

## Gestures and emotes

```java
talkbox.gesture(TbId.of("mymod", "victory"), TalkboxGesture.of(1.5f, (seconds, figure) -> {
    figure.rightArm(-170f, 0f, 0f);
    figure.move(0f, 3f * Math.min(1f, seconds), 0f);
}).withFades(0.1f, 0.4f));
talkbox.emote(TbId.of("mymod", "trophy"), TalkboxEmote.texture(TbId.of("mymod", "textures/trophy.png")).size(16f, 16f).seconds(3f));
```

Use them with `[gesture=mymod:victory/]` and `[emote=mymod:trophy/]`. The motion is called every frame the NPC is drawn, with the seconds since the gesture began; when an author sets a longer duration, the time goes on past the gesture's own length. `GestureFigure` takes degrees and pixels, with the meaning of the [gesture file parts](format/gestures.md#your-own-gestures). Talkbox blends in and out. Do not keep the figure. A file of a resource pack with the same id replaces them.

## Currencies and quest systems

`currency` adds a currency for trades and the currency conditions and actions. `questSystem` adds a system for `talkbox:external_quest`; its id has no namespace (for example `"mymod"`).

## Events and state

- `registrar.listener(…)` or `TalkboxListeners.add(…)`: conversations started and ended, nodes, lines, choices, quests, variables, items received, triggers, affinity, reputation, gifts, barks and sequences. All on the server thread. Every method gets one event object. Listeners run after the change that caused them is finished, in the order the changes happened, still in the same tick.
- `TalkboxServerApi`: variables and flags, starting dialogues, quest state and events, affinity and reputation, markers, waypoints, barks, sequences, answering nodes and firing triggers. Methods return empty or false when no server runs or the player has no loaded state.
- `TalkboxServerApi.whenLoaded(player, task)` runs the task now, or as soon as the state of a player who is joining has loaded. It returns false when the player is not online. Use it for things that happen during login, such as rewards.

`variableChanged` has no player for a `global.*` variable changed by the world, and names the NPC for `npc.*` variables. Changing variables inside it calls it again afterwards. A chain of more than 16 changes is cut off with a warning.

## When something goes wrong

| Case | What happens |
|---|---|
| Unknown node, condition, action, objective, trigger, bark trigger or step type in content | An error with file and place; that file is skipped. Saved progress is not touched. |
| Unknown effect or tag | Lint error; otherwise the tag is shown as plain text. |
| Unknown camera preset | The default camera, logged once by the client. A lint warning if its namespace is `talkbox` or one of a mod that adds presets; others may be JSON presets, which lint cannot see. |
| Your parser throws something else than `ContentException` | For nodes, triggers, bark triggers and steps an error for that file; the log names your mod. |
| Your node throws in `enter` | The conversation ends with an error. |
| Your condition or action throws | The condition counts as not passed; the action ends the conversation. Logged once until content is reloaded, with your mod's name. |
| Your effect, preset or gesture throws | Switched off until resources are reloaded, logged once. |
| Your step throws | It counts as finished and the sequence goes on. Logged once until content is reloaded. |
| Your waypoint sink throws | Logged once until resources are reloaded; it still gets the next update. |
| Your trigger or bark matcher, objective, tag or currency throws | No match, no progress, empty text, refused. Logged once until content is reloaded. |

A client without your mod sees the text with your effect tags as written and gets the default camera; it is not disconnected. The offline authoring tool does not load mods, so it reports their types as unknown.

## Threads and network

Effects, presets, gestures and waypoint sinks run on the client's render thread, everything else on the server thread. Call `TalkboxServerApi` on the server thread; on any other thread it throws (only `isRunning` may be called anywhere). The API adds no Talkbox network messages.
