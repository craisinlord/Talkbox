package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.load.DialogueLoader;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TemplateParser {
    public static final String EXTENDS = "extends";
    public static final String PARAMS = "params";
    public static final String DESCRIPTION = "description";
    private static final Set<String> META = Set.of(JsonFields.SCHEMA, FormatChain.FIELD, DESCRIPTION, PARAMS, EXTENDS);
    private static final List<String> PARAM_FIELDS = List.of("type", "default", "required", "description");

    private TemplateParser() {}

    public static TemplateDefinition parse(TbId id, JsonObject raw, ContentProblems problems) throws ContentException {
        ParseContext ctx = new ParseContext(id, "", problems);
        JsonObject json = DialogueLoader.INSTANCE.formats().upgrade(raw, ctx);
        TbId parent = JsonFields.optId(json, EXTENDS, ctx.defaultNamespace(), ctx);
        String description = JsonFields.optString(json, DESCRIPTION, "", ctx);
        Map<String, TemplateParam> params = params(json.get(PARAMS), ctx.at(PARAMS));
        JsonObject body = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (!META.contains(entry.getKey())) {
                body.add(entry.getKey(), entry.getValue());
            }
        }
        return new TemplateDefinition(id, parent, description, params, NamespaceFill.fill(body, id.namespace()).getAsJsonObject());
    }

    private static Map<String, TemplateParam> params(JsonElement json, ParseContext ctx) throws ContentException {
        Map<String, TemplateParam> params = new LinkedHashMap<>();
        if (json == null || json.isJsonNull()) {
            return params;
        }
        if (!json.isJsonObject()) {
            throw ctx.fail("\"params\" must be an object mapping parameter names to their declarations");
        }
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            ParseContext at = ctx.at(entry.getKey());
            if (!TemplateParam.isValidName(entry.getKey())) {
                throw at.fail("Invalid parameter name '" + entry.getKey() + "' (use lowercase letters, digits and _)");
            }
            params.put(entry.getKey(), param(entry.getKey(), entry.getValue(), at));
        }
        return params;
    }

    private static TemplateParam param(String name, JsonElement json, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(json)) {
            return new TemplateParam(name, type(json.getAsString(), ctx), null, true, "");
        }
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, PARAM_FIELDS);
        ParamType type = type(JsonFields.requireString(obj, "type", ctx), ctx.at("type"));
        JsonElement value = JsonFields.has(obj, "default") ? obj.get("default") : null;
        if (value != null && !type.accepts(value)) {
            throw ctx.at("default").fail("The default of '" + name + "' must be " + type.expected());
        }
        if (value != null && !ParamSubstitution.references(value).isEmpty()) {
            throw ctx.at("default").fail("A default cannot use other parameters");
        }
        boolean required = JsonFields.optBool(obj, "required", value == null, ctx);
        if (required && value != null) {
            ctx.at("default").warn("Parameter '" + name + "' is required, so its default is never used");
        }
        if (!required && value == null) {
            throw ctx.fail("Optional parameter '" + name + "' needs a \"default\"");
        }
        JsonElement filled = value == null ? null : type.qualify(value, ctx.defaultNamespace());
        return new TemplateParam(name, type, filled, required, JsonFields.optString(obj, "description", "", ctx));
    }

    private static ParamType type(String name, ParseContext ctx) throws ContentException {
        return ParamType.byName(name).orElseThrow(() -> ctx.fail("Unknown parameter type '" + name + "' (use "
                + String.join(", ", ParamType.names()) + ")"));
    }
}
