package com.craisinlord.talkbox.core.permission;

import com.craisinlord.talkbox.core.config.PackConfig;
import java.util.Arrays;
import java.util.List;

public enum TalkboxPermission {
    COMMAND_RELOAD("command.reload", "Reload Talkbox content"),
    COMMAND_LINT("command.lint", "List problems in the loaded content"),
    COMMAND_INTEGRATIONS("command.integrations", "List the active mod integrations"),
    COMMAND_START("command.start", "Start a dialogue for players"),
    COMMAND_TEST("command.test", "Play an NPC's dialogue without the NPC"),
    COMMAND_SUMMON("command.summon", "Summon an NPC"),
    COMMAND_BIND("command.bind", "Bind an entity to an NPC"),
    COMMAND_UNBIND("command.unbind", "Unbind an entity from its NPC"),
    COMMAND_WAND("command.wand", "Get a Talkbox Wand"),
    COMMAND_MEMORY("command.memory", "View and reset what NPCs remember about players"),
    COMMAND_QUEST("command.quest", "View and change quest progress"),
    COMMAND_DEBUG("command.debug", "Toggle the debug overlay"),
    COMMAND_PREVIEW("command.preview", "Preview dialogue markup, gestures and emotes"),
    COMMAND_SEQUENCE("command.sequence", "Play a cutscene for players"),
    COMMAND_BARK("command.bark", "Make an NPC bark"),
    COMMAND_EVENT("command.event", "Fire a Talkbox event for players"),
    COMMAND_TRADES("command.trades", "Reset trade stock"),
    COMMAND_RESUME("command.resume", "View and clear saved conversation positions"),
    COMMAND_BEHAVIOR("command.behavior", "View and change NPC behavior"),
    COMMAND_RESPAWN("command.respawn", "List, bring back and cancel dead NPCs"),
    COMMAND_TRIGGERS("command.triggers", "List, fire and reset triggers"),
    COMMAND_REGIONS("command.regions", "List the regions and structure pieces players are in"),
    COMMAND_BATTLE("command.battle", "Start, stop and list battles"),
    COMMAND_BUILD("command.build", "Start and list structure builds"),
    COMMAND_RELATIONSHIP("command.relationship", "View and change relationships"),
    COMMAND_REPUTATION("command.reputation", "View and change faction reputation"),
    COMMAND_DEV("command.dev", "Control the content file watcher"),
    COMMAND_EXPORT("command.export", "Export scripts, graphs and statistics"),
    COMMAND_STATS("command.stats", "View dialogue statistics"),
    WAND("wand", "Use the Talkbox Wand on entities and blocks"),
    EDITOR("editor", "Edit dialogue texts in game"),
    EDITOR_POWERFUL("editor.powerful", "Change which commands, functions, items and rewards a dialogue has, in the editor"),
    EDITOR_TAKEOVER("editor.takeover", "Take over a file another player is editing"),
    NOTIFY_DEV("notify.dev", "See the content file watcher's reload messages"),
    NOTIFY_ORPHANS("notify.orphans", "See which NPCs lost their definition");

    public static final String NAMESPACE = "talkbox";
    public static final int OPERATOR_LEVEL = 2;
    public static final int EDITOR_LEVEL = 3;
    public static final int EDITOR_POWERFUL_LEVEL = 4;
    private static final String COMMAND_PREFIX = "command.";
    private static final List<TalkboxPermission> COMMANDS =
            Arrays.stream(values()).filter(permission -> permission.path.startsWith(COMMAND_PREFIX)).toList();

    private final String path;
    private final String description;

    TalkboxPermission(String path, String description) {
        this.path = path;
        this.description = description;
    }

    public static List<TalkboxPermission> commands() {
        return COMMANDS;
    }

    public String path() {
        return path;
    }

    public String node() {
        return NAMESPACE + "." + path;
    }

    public String description() {
        return description;
    }

    public int defaultLevel(PackConfig config) {
        return switch (this) {
            case WAND -> config.wandPermissionLevel();
            case EDITOR, EDITOR_TAKEOVER -> EDITOR_LEVEL;
            case EDITOR_POWERFUL -> EDITOR_POWERFUL_LEVEL;
            default -> OPERATOR_LEVEL;
        };
    }
}
