package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.addon.AddonNode;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class NodeLinks {
    public enum Kind { GOTO, CALL }

    public record Link(String field, Target target, Kind kind) {
        public Link {
            Objects.requireNonNull(field, "field");
            Objects.requireNonNull(kind, "kind");
        }

        public boolean implicitEnd() {
            return target == null;
        }

        public boolean isCall() {
            return kind == Kind.CALL;
        }
    }

    private NodeLinks() {}

    public static List<Link> of(Node node) {
        List<Link> links = new ArrayList<>();
        if (node instanceof Node.Lines lines) {
            links.add(new Link("then", lines.then(), Kind.GOTO));
        } else if (node instanceof Node.Choices choices) {
            for (int i = 0; i < choices.choices().size(); i++) {
                links.add(new Link("choices[" + i + "].goto", choices.choices().get(i).target(), Kind.GOTO));
            }
            if (choices.onTimeout() != null) {
                links.add(new Link("on_timeout", choices.onTimeout(), Kind.GOTO));
            }
        } else if (node instanceof Node.BranchNode branch) {
            for (int i = 0; i < branch.branches().size(); i++) {
                links.add(new Link("branches[" + i + "].goto", branch.branches().get(i).target(), Kind.GOTO));
            }
            links.add(new Link("else", branch.otherwise(), Kind.GOTO));
        } else if (node instanceof Node.ActionNode action) {
            links.add(new Link("then", action.then(), Kind.GOTO));
        } else if (node instanceof Node.Call call) {
            links.add(new Link("dialogue", new Target.Dialogue(call.dialogue(), call.node()), Kind.CALL));
            links.add(new Link("then", call.then(), Kind.GOTO));
        } else if (node instanceof Node.HandIn handIn) {
            links.add(new Link("on_success", handIn.onSuccess(), Kind.GOTO));
            links.add(new Link("on_cancel", handIn.onCancel(), Kind.GOTO));
        } else if (node instanceof Node.Input input) {
            links.add(new Link("then", input.then(), Kind.GOTO));
            if (input.onInvalid() != null) {
                links.add(new Link("on_invalid", input.onInvalid(), Kind.GOTO));
            }
        } else if (node instanceof Node.Gift gift) {
            for (Map.Entry<GiftCategory, Target> entry : gift.on().entrySet()) {
                links.add(new Link("on_" + entry.getKey().id(), entry.getValue(), Kind.GOTO));
            }
            addIfSet(links, "on_refused", gift.onRefused());
            addIfSet(links, "on_empty", gift.onEmpty());
            addIfSet(links, "on_limit", gift.onLimit());
            links.add(new Link("then", gift.then(), Kind.GOTO));
        } else if (node instanceof Node.Addon addon) {
            addon.links().forEach((field, target) -> links.add(new Link(field, target.orElse(null), Kind.GOTO)));
            addIfSet(links, AddonNode.IF_MISSING, addon.ifMissing());
        } else if (node instanceof Node.Jump jump) {
            links.add(new Link("goto", jump.target(), Kind.GOTO));
        }
        return links;
    }

    private static void addIfSet(List<Link> links, String field, Target target) {
        if (target != null) {
            links.add(new Link(field, target, Kind.GOTO));
        }
    }

    public static boolean isInteractive(Node node) {
        return node instanceof Node.Choices || node instanceof Node.Input || node instanceof Node.HandIn
                || node instanceof Node.Addon;
    }
}
