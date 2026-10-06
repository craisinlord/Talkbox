package com.craisinlord.talkbox.core.client.input;

import com.craisinlord.talkbox.core.client.settings.Label;
import java.util.List;
import java.util.Objects;

public final class ControllerControls {
    public static final Label CONTINUE = Label.of("talkbox.controller.hint.continue", "Continue");
    public static final Label FAST_FORWARD = Label.of("talkbox.controller.hint.fast_forward", "Fast-forward");
    public static final Label HISTORY = Label.of("talkbox.controller.hint.history", "History");
    public static final Label LEAVE = Label.of("talkbox.controller.hint.leave", "Leave");
    public static final Label SELECT = Label.of("talkbox.controller.hint.select", "Select");
    public static final Label CHOOSE = Label.of("talkbox.controller.hint.choose", "Choose");
    public static final Label OFFER = Label.of("talkbox.controller.hint.offer", "Offer");
    public static final Label CANCEL = Label.of("talkbox.controller.hint.cancel", "Cancel");
    public static final Label SCROLL = Label.of("talkbox.controller.hint.scroll", "Scroll");
    public static final Label CLOSE = Label.of("talkbox.controller.hint.close", "Close");
    public static final Label TABS = Label.of("talkbox.controller.hint.tabs", "Switch tab");
    public static final Label TRACK = Label.of("talkbox.controller.hint.track", "Track quest");
    public static final Label SETTINGS = Label.of("talkbox.controller.hint.settings", "Settings");
    public static final Label CHANGE = Label.of("talkbox.controller.hint.change", "Change");
    public static final Label TOGGLE = Label.of("talkbox.controller.hint.toggle", "Toggle");
    public static final Label RESET = Label.of("talkbox.controller.hint.reset", "Reset");
    public static final Label DONE = Label.of("talkbox.controller.hint.done", "Done");
    public static final Label SKIP = Label.of("talkbox.controller.hint.skip", "Skip (hold)");

    public record Hint(List<ControllerAction> actions, Label label) {
        public Hint {
            actions = List.copyOf(actions);
            Objects.requireNonNull(label, "label");
            if (actions.isEmpty()) {
                throw new IllegalArgumentException("A hint needs at least one action");
            }
        }

        static Hint of(ControllerAction action, Label label) {
            return new Hint(List.of(action), label);
        }

        static Hint pair(ControllerAction first, ControllerAction second, Label label) {
            return new Hint(List.of(first, second), label);
        }
    }

    private ControllerControls() {}

    public static DialogueCommand route(ControlContext context, ControllerAction action, boolean pressed) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(action, "action");
        if (!pressed) {
            if (action != ControllerAction.SECONDARY) {
                return DialogueCommand.NONE;
            }
            return switch (context) {
                case DIALOGUE_LINES -> DialogueCommand.FAST_FORWARD_STOP;
                case CINEMATIC, DIALOGUE_HIDDEN -> DialogueCommand.SKIP_HOLD_STOP;
                default -> DialogueCommand.NONE;
            };
        }
        return switch (context) {
            case DIALOGUE_LINES -> switch (action) {
                case ADVANCE -> DialogueCommand.ADVANCE;
                case SECONDARY -> DialogueCommand.FAST_FORWARD_START;
                case BACKLOG -> DialogueCommand.TOGGLE_BACKLOG;
                case BACK -> DialogueCommand.CLOSE;
                default -> DialogueCommand.NONE;
            };
            case DIALOGUE_CHOICES -> switch (action) {
                case ADVANCE -> DialogueCommand.CHOOSE_SELECTED;
                case UP -> DialogueCommand.SELECT_PREVIOUS;
                case DOWN -> DialogueCommand.SELECT_NEXT;
                case BACKLOG -> DialogueCommand.TOGGLE_BACKLOG;
                case BACK -> DialogueCommand.CLOSE;
                default -> DialogueCommand.NONE;
            };
            case DIALOGUE_INPUT -> action == ControllerAction.BACK ? DialogueCommand.CLOSE : DialogueCommand.NONE;
            case DIALOGUE_HAND_IN -> switch (action) {
                case ADVANCE -> DialogueCommand.OFFER_HAND_IN;
                case BACK -> DialogueCommand.CANCEL_HAND_IN;
                default -> DialogueCommand.NONE;
            };
            case DIALOGUE_BACKLOG -> switch (action) {
                case UP -> DialogueCommand.SCROLL_BACKLOG_UP;
                case DOWN -> DialogueCommand.SCROLL_BACKLOG_DOWN;
                case BACKLOG, BACK -> DialogueCommand.TOGGLE_BACKLOG;
                default -> DialogueCommand.NONE;
            };
            case CINEMATIC, DIALOGUE_HIDDEN -> switch (action) {
                case ADVANCE -> DialogueCommand.ADVANCE;
                case SECONDARY -> DialogueCommand.SKIP_HOLD_START;
                default -> DialogueCommand.NONE;
            };
            default -> DialogueCommand.NONE;
        };
    }

    public static List<Hint> hints(ControlContext context) {
        Objects.requireNonNull(context, "context");
        return switch (context) {
            case DIALOGUE_LINES -> List.of(Hint.of(ControllerAction.ADVANCE, CONTINUE),
                    Hint.of(ControllerAction.SECONDARY, FAST_FORWARD), Hint.of(ControllerAction.BACKLOG, HISTORY),
                    Hint.of(ControllerAction.BACK, LEAVE));
            case DIALOGUE_CHOICES -> List.of(Hint.pair(ControllerAction.UP, ControllerAction.DOWN, SELECT),
                    Hint.of(ControllerAction.ADVANCE, CHOOSE), Hint.of(ControllerAction.BACKLOG, HISTORY),
                    Hint.of(ControllerAction.BACK, LEAVE));
            case DIALOGUE_INPUT -> List.of(Hint.of(ControllerAction.BACK, LEAVE));
            case DIALOGUE_HAND_IN -> List.of(Hint.of(ControllerAction.ADVANCE, OFFER), Hint.of(ControllerAction.BACK, CANCEL));
            case DIALOGUE_BACKLOG -> List.of(Hint.pair(ControllerAction.UP, ControllerAction.DOWN, SCROLL),
                    Hint.of(ControllerAction.BACK, CLOSE));
            case JOURNAL -> List.of(Hint.pair(ControllerAction.TAB_PREVIOUS, ControllerAction.TAB_NEXT, TABS),
                    Hint.pair(ControllerAction.UP, ControllerAction.DOWN, SELECT), Hint.of(ControllerAction.ADVANCE, TRACK),
                    Hint.of(ControllerAction.SECONDARY, SETTINGS), Hint.of(ControllerAction.BACK, CLOSE));
            case SETTINGS -> List.of(Hint.pair(ControllerAction.UP, ControllerAction.DOWN, SELECT),
                    Hint.pair(ControllerAction.LEFT, ControllerAction.RIGHT, CHANGE), Hint.of(ControllerAction.ADVANCE, TOGGLE),
                    Hint.of(ControllerAction.SECONDARY, RESET), Hint.of(ControllerAction.BACK, DONE));
            case CINEMATIC -> List.of(Hint.of(ControllerAction.ADVANCE, CONTINUE), Hint.of(ControllerAction.SECONDARY, SKIP));
            case DIALOGUE_HIDDEN -> List.of();
        };
    }
}
