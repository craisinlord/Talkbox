# Player settings

Each player's Talkbox settings live in `<gameDir>/talkbox/client.json`, outside `config/`, so modpacks never ship them. The settings screen writes this file; the mod never writes the pack config (`config/talkbox/talkbox.json`).

## Opening the screen
- The "Settings" link in the journal header (journal key, default `J`).
- The `Open Talkbox Settings` key (unbound by default; Controls › Talkbox).
- The client command `/talkboxsettings`.
- The mod list: Mod Menu on Fabric, the Config button on NeoForge and Forge.
- With a controller (Controlify): Y / Triangle in the journal.

## Player tab
The top of the tab is a live preview: a dialogue box in the chosen theme and opacity that types a sample line at the chosen speed and size, with shaking and waving words, so "Disable shake and wave" can be checked at a glance. The sample line is the lang key `talkbox.settings.preview.sample` and may use markup.

| Option | `client.json` key | Values | Default |
|---|---|---|---|
| Text speed | `textSpeed` | `slow`, `normal`, `fast`, `instant` | `normal` |
| Auto-advance | `autoAdvance` | on/off | off |
| Auto-advance delay | `autoAdvanceDelayMillis` | 0–30 s in 0.25 s steps (only with auto-advance on) | 1.5 s |
| Text size | `textScale` | 0.5×–3× in 0.25 steps | 1× |
| Clean font | `cleanFont` | on/off | off |
| High contrast | `highContrast` | on/off | off |
| Theme | `theme` | `""` (as written by the pack) or a theme id | `""` |
| Box opacity | `boxOpacity` | 0–100 % in 5 % steps | 85 % |
| History length | `backlogSize` | 0 (off) to 1000 lines | 100 |
| Speech bubbles | `showBarks` | on/off | on |
| Quest, relationship and item toasts | `showToasts` | on/off | on |
| Disable shake and wave | `reduceMotion` | on/off | off |
| Disable camera motion | `disableCameraMotion` | on/off | off |
| Disable FOV change | `disableFovChange` | on/off | off |
| Voice volume | `voiceVolume` | 0–100 % | 100 % |
| Dialogue music volume | `musicVolume` | 0–100 % | 100 % |

- **Theme** forces one loaded theme on every dialogue box, the journal, the quest tracker, trades, cutscene subtitles and bark bubbles. If the chosen theme is not loaded (a resource pack was removed), Talkbox falls back to the authored theme. The list holds every theme the resource packs loaded. Click the value, or press Enter on it, to see them all: a click or the arrow keys try a theme on the spot, Enter or a second click keeps it, and Escape goes back to the one before. Left and right still step through them.
- **Auto-advance** counts its delay from the end of the line, plus a little reading time for each letter. On a line with a [voice clip](speakers.md#voice-clips) it also waits until the clip has ended and then for the delay.
- **Voice volume** covers voice blips and voice clips. The game's "Voice/Speech" slider applies on top of it.
- **High contrast** shows every place that uses a theme in the built-in `talkbox:high_contrast` theme: white and yellow on solid black. All dialogue, choice, bark, subtitle and trade text is brightened until it stands out at least 7:1 on black, whatever color the pack gave it, and so are speaker names. Cutscene subtitles and titles get a black background. Theme and box opacity cannot be changed while it is on and come back when it is off. A resource pack that replaces `talkbox:high_contrast` must keep it dark.
- **Toasts** off hides quest started/ready/completed/failed and relationship tier toasts and [item and pack toasts](toasts.md). The "Talkbox version mismatch" toast always shows.
- **Instant** text: if the server's `allowInstantText` is false, Instant plays as Fast and the screen says so under the option.
- Keys this version does not know are kept when the file is saved. Older files without `theme` or `showToasts` load with the defaults.

Controls: click a toggle to flip it; left-click a choice for the next value and right-click for the previous; click or drag a slider. Keyboard: arrows or WASD move and change, Enter or Space toggles, Backspace or Delete resets the selected option, Tab switches tabs. **Done** (or Esc) saves, **Cancel** throws the changes away, **Reset all** restores every default (saved on Done). Rebinding keys stays in the vanilla Controls screen.

## Server tab
Read-only. While connected it shows whether the server runs Talkbox (and its version), then the values the server sends to every client: instant text allowed, cutscenes skippable, pauses singleplayer, quest journal, voice blips, default theme and developer mode. They come from `config/talkbox/talkbox.json` on the server. Pack-only values (limits, wand permission level, the other feature toggles) are not sent to clients, so they are not shown; ops can read them with the server's config file. Outside a world the tab says to join one.

## Ending on damage
Off by default. With `"endOnDamage": true` under `server` in `config/talkbox/talkbox.json`, a conversation ends as soon as its player loses health or absorption hearts, whatever the cause. Changes apply when the server starts. Config files from before this option need the line added by hand.

A dialogue can decide for itself, whatever the server says: `"end_on_damage": true` always ends it on damage, `false` never does. Only the dialogue the conversation starts with counts.

```json
{ "format": 1, "end_on_damage": true, "entries": [], "nodes": {} }
```

- Hits that cost nothing do not count: blocked with a shield, creative mode, full resistance, snowballs.
- Damage a Talkbox action deals to its own player directly, such as `run_command` with `/damage`, does not count. Poison or fire started by an action does, once it hurts.
- A cutscene or trade in the conversation ends with it.
- It is an interruption: a [resumable](resume.md) dialogue goes on from there next time. Barks see the outcome `stopped`.
- While single-player is paused by the conversation, nothing can hurt the player. Waits for the world and cutscenes let it run.

## Editor
The `editor` block of `config/talkbox/talkbox.json` decides who may [edit texts in game](editor.md#who-may-use-it). By default that is only the owner of a single-player or LAN world. Config files from before this option work without the block.

## Feature toggles
Under `features` in `config/talkbox/talkbox.json` on the server; all but `teamRelationships` are on by default. Changes apply when the server starts.

| Toggle | Off means |
|---|---|
| `quests` | No quest can start or make progress, the journal and tracker are empty and there are no quest markers. Saved progress is kept, and conditions still see it. |
| `trades` | Trade nodes do not open and the conversation goes on after them. JEI and EMI list no trades. |
| `journal` | The journal screen does not open. Quests and the tracker still work. |
| `questMarkers` | No `!` and `?` over NPCs. |
| `cutscenes` | Sequences do not play. Their actions run at once, as if the player had skipped, and the conversation goes on. |
| `voiceBlips` | No voice blips in dialogue and barks. Voice clips still play. |
| `globalPacks` | `<game dir>/talkbox/packs` is not loaded. |
| `npcBehaviors` | See [behaviors](behaviors.md). |
| `triggers` | See [triggers](triggers.md). |
| `relationships` | See [relationships](relationships.md). |
| `teamRelationships` | Off by default. Each player has their own affinity and reputation. On, a party [shares them](relationships.md#sharing-with-a-team). |
| `questWaypoints` | No quest waypoints. |
| `devFileWatcher` | No file watcher in dev mode. |
| `itemToasts` | See [toasts](toasts.md). |
| `airshipLiftOff` | Integrated Villages' airships stay part of the world instead of becoming Aeronautics ships. See [ships](abilities.md#ships). |
