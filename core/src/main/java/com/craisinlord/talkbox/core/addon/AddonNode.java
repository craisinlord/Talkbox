package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.node.NodeContext;
import com.craisinlord.talkbox.core.api.node.NodeFields;
import com.craisinlord.talkbox.core.api.node.NodeResult;
import com.craisinlord.talkbox.core.api.node.NodeTypeParser;
import com.craisinlord.talkbox.core.api.node.TalkboxNode;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class AddonNode {
    public static final String IF_MISSING = "if_missing";

    private AddonNode() {}

    public static Node parse(String id, TbId type, NodeTypeParser parser, JsonObject json, ParseContext ctx) throws ContentException {
        Fields fields = new Fields(json, ctx);
        TalkboxNode logic;
        try {
            logic = AddonLogic.parsed(type, parser.parse(fields), ctx);
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.NODE, type, e);
            throw ctx.fail("The node type " + type + " of the mod '" + type.namespace() + "' could not read this node: " + e);
        }
        Target missing = fields.target(IF_MISSING);
        return new Node.Addon(id, type, logic, fields.links, missing);
    }

    public static Target ifMissing(JsonObject json, ParseContext ctx) throws ContentException {
        return new Fields(json, ctx).target(IF_MISSING);
    }

    public static NodeResult enter(Node.Addon node, ActionContext context, UUID conversation) {
        try {
            NodeResult result = node.logic().enter(new Context(node, context, conversation));
            if (result == null) {
                throw new IllegalStateException("enter returned null");
            }
            return result;
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.NODE, node.type(), e);
            return null;
        }
    }

    public static void cancelled(Node.Addon node, ActionContext context, UUID conversation) {
        try {
            node.logic().cancelled(new Context(node, context, conversation));
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.NODE, node.type(), e);
        }
    }

    private static final class Context extends AddonContext.Acting implements NodeContext {
        private final Node.Addon node;
        private final UUID conversation;

        private Context(Node.Addon node, ActionContext context, UUID conversation) {
            super(context);
            this.node = node;
            this.conversation = conversation;
        }

        @Override
        public UUID conversation() {
            return conversation;
        }

        @Override
        public String node() {
            return node.id();
        }

        @Override
        public Set<String> links() {
            return new LinkedHashSet<>(node.links().keySet());
        }
    }

    private static final class Fields implements NodeFields {
        private final JsonObject json;
        private final ParseContext ctx;
        private final Map<String, Optional<Target>> links = new LinkedHashMap<>();

        private Fields(JsonObject json, ParseContext ctx) {
            this.json = json;
            this.ctx = ctx;
        }

        @Override
        public JsonObject json() {
            return json.deepCopy();
        }

        @Override
        public ParseContext context() {
            return ctx;
        }

        @Override
        public void requireLink(String field) throws ContentException {
            if (!optionalLink(field)) {
                throw ctx.at(field).fail("Missing required field '" + field + "'");
            }
        }

        @Override
        public boolean optionalLink(String field) throws ContentException {
            if (IF_MISSING.equals(field)) {
                throw ctx.fail("'" + IF_MISSING + "' cannot be a link");
            }
            Target target = target(field);
            links.put(field, Optional.ofNullable(target));
            return target != null;
        }

        private Target target(String field) throws ContentException {
            JsonElement element = json.get(field);
            if (element == null || element.isJsonNull()) {
                return null;
            }
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                throw ctx.at(field).fail("Expected a target such as a node name or \"@end\"");
            }
            return ContentFields.parseTarget(element.getAsString(), ctx.at(field));
        }
    }
}
