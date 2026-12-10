package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.node.TalkboxNode;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemTake;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public sealed interface Node {
    String id();

    enum LineMode { ALL, CYCLE, SHUFFLE, RANDOM, ONCE_THEN_LAST }

    record Branch(Condition condition, Target target) {
        public Branch {
            Objects.requireNonNull(condition, "condition");
            Objects.requireNonNull(target, "target");
        }
    }

    record Lines(String id, List<Line> lines, LineMode mode, List<Action> actions, Target then) implements Node {
        public Lines {
            Objects.requireNonNull(id, "id");
            lines = List.copyOf(lines);
            mode = mode == null ? LineMode.ALL : mode;
            actions = actions == null ? List.of() : List.copyOf(actions);
        }
    }

    record Choices(String id, TextSource prompt, TbId promptSpeaker, List<Choice> choices, int timeoutTicks, Target onTimeout, List<Action> actions)
            implements Node {
        public Choices {
            Objects.requireNonNull(id, "id");
            choices = List.copyOf(choices);
            actions = actions == null ? List.of() : List.copyOf(actions);
        }
    }

    record BranchNode(String id, List<Branch> branches, Target otherwise) implements Node {
        public BranchNode {
            Objects.requireNonNull(id, "id");
            branches = List.copyOf(branches);
        }
    }

    record ActionNode(String id, List<Action> actions, Target then) implements Node {
        public ActionNode {
            Objects.requireNonNull(id, "id");
            actions = List.copyOf(actions);
        }
    }

    record Call(String id, TbId dialogue, String node, Target then) implements Node {
        public Call {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(dialogue, "dialogue");
        }
    }

    record HandIn(String id, TextSource prompt, List<ItemTake> items, boolean consume, Target onSuccess, Target onCancel) implements Node {
        public HandIn {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(onSuccess, "onSuccess");
            items = List.copyOf(Objects.requireNonNull(items, "items"));
            if (items.isEmpty()) {
                throw new IllegalArgumentException("items must not be empty");
            }
        }

        public HandIn(String id, TextSource prompt, ItemMatcher item, int count, boolean consume, Target onSuccess, Target onCancel) {
            this(id, prompt, List.of(new ItemTake(Objects.requireNonNull(item, "item"), Math.max(1, count))), consume, onSuccess, onCancel);
        }

        public int totalCount() {
            long total = 0;
            for (ItemTake take : items) {
                total += take.count();
            }
            return (int) Math.min(Integer.MAX_VALUE, total);
        }

        public String describeItems() {
            return items.stream().map(take -> take.count() + " × " + take.matcher()).collect(Collectors.joining(", "));
        }
    }

    record Input(String id, TextSource prompt, String variable, int maxLength, Condition validation, Target then, Target onInvalid) implements Node {
        public Input {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(variable, "variable");
            maxLength = maxLength <= 0 ? 32 : maxLength;
        }
    }

    record Gift(String id, TbId npc, int count, Map<GiftCategory, Target> on, Target onRefused, Target onEmpty, Target onLimit, Target then)
            implements Node {
        public Gift {
            Objects.requireNonNull(id, "id");
            count = Math.max(1, count);
            EnumMap<GiftCategory, Target> copy = new EnumMap<>(GiftCategory.class);
            if (on != null) {
                on.forEach((category, target) -> {
                    if (target != null && category != GiftCategory.REFUSED) {
                        copy.put(category, target);
                    }
                });
            }
            on = Collections.unmodifiableMap(copy);
        }

        public Target forCategory(GiftCategory category) {
            Target target = category == null ? null : on.get(category);
            return target == null ? then : target;
        }

        public Target orThen(Target target) {
            return target == null ? then : target;
        }
    }

    record Addon(String id, TbId type, TalkboxNode logic, Map<String, Optional<Target>> links, Target ifMissing) implements Node {
        public Addon {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(logic, "logic");
            links = Collections.unmodifiableMap(new LinkedHashMap<>(links));
        }
    }

    record Jump(String id, Target target) implements Node {
        public Jump {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(target, "target");
        }
    }
}
