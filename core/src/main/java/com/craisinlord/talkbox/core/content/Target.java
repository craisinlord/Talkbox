package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public sealed interface Target {
    Target END = new End();
    Target RETURN = new Return();

    record Node(String node) implements Target {
        public Node {
            Objects.requireNonNull(node, "node");
        }

        @Override
        public String toString() {
            return node;
        }
    }

    record Dialogue(TbId dialogue, String node) implements Target {
        public Dialogue {
            Objects.requireNonNull(dialogue, "dialogue");
        }

        @Override
        public String toString() {
            return "@dialogue:" + dialogue + (node == null ? "" : "#" + node);
        }
    }

    record Trade(TbId trade) implements Target {
        public Trade {
            Objects.requireNonNull(trade, "trade");
        }

        @Override
        public String toString() {
            return "@trade:" + trade;
        }
    }

    record Sequence(TbId sequence) implements Target {
        public Sequence {
            Objects.requireNonNull(sequence, "sequence");
        }

        @Override
        public String toString() {
            return "@sequence:" + sequence;
        }
    }

    record End() implements Target {
        @Override
        public String toString() {
            return "@end";
        }
    }

    record Return() implements Target {
        @Override
        public String toString() {
            return "@return";
        }
    }

    static Target parse(String text, String defaultNamespace) {
        String value = text.trim();
        if (value.equals("@end")) {
            return END;
        }
        if (value.equals("@return")) {
            return RETURN;
        }
        if (value.startsWith("@trade:")) {
            return new Trade(TbId.parse(value.substring("@trade:".length()), defaultNamespace));
        }
        if (value.startsWith("@sequence:")) {
            return new Sequence(TbId.parse(value.substring("@sequence:".length()), defaultNamespace));
        }
        if (value.startsWith("@dialogue:")) {
            String rest = value.substring("@dialogue:".length());
            int hash = rest.indexOf('#');
            if (hash >= 0) {
                return new Dialogue(TbId.parse(rest.substring(0, hash), defaultNamespace), rest.substring(hash + 1));
            }
            return new Dialogue(TbId.parse(rest, defaultNamespace), null);
        }
        if (value.startsWith("@")) {
            throw new IllegalArgumentException("Unknown target '" + value + "'");
        }
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Empty target");
        }
        return new Node(value);
    }
}
