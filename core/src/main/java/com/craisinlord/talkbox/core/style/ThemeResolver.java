package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class ThemeResolver {
    private final Map<TbId, JsonObject> sources;
    private final ContentProblems problems;
    private final ParsedTheme root;
    private final Map<TbId, ParsedTheme> resolved = new HashMap<>();
    private final Map<TbId, ContentException> failures = new HashMap<>();

    public ThemeResolver(Map<TbId, JsonObject> sources, ContentProblems problems) {
        this(sources, problems, ThemeDefinition.FALLBACK);
    }

    public ThemeResolver(Map<TbId, JsonObject> sources, ContentProblems problems, ThemeDefinition root) {
        this.sources = new LinkedHashMap<>(Objects.requireNonNull(sources, "sources"));
        this.problems = problems == null ? new ContentProblems() : problems;
        this.root = ParsedTheme.of(Objects.requireNonNull(root, "root"));
    }

    public static Map<TbId, ThemeDefinition> resolveAll(Map<TbId, JsonObject> sources, ContentProblems problems) {
        return new ThemeResolver(sources, problems).resolveAll();
    }

    public static Set<TbId> abstractIds(Map<TbId, JsonObject> sources) {
        Set<TbId> ids = new HashSet<>();
        sources.forEach((id, json) -> {
            JsonElement value = json.get(ThemeParser.ABSTRACT);
            if (value != null && value.isJsonPrimitive() && value.getAsBoolean()) {
                ids.add(id);
            }
        });
        return ids;
    }

    public Map<TbId, ThemeDefinition> resolveAll() {
        Map<TbId, ThemeDefinition> result = new LinkedHashMap<>();
        for (TbId id : sources.keySet()) {
            try {
                ParsedTheme theme = resolve(id, new LinkedHashSet<>());
                if (!theme.isAbstract()) {
                    result.put(id, theme.definition());
                }
            } catch (ContentException e) {
                problems.error(id, e.location(), e.getMessage());
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public ThemeDefinition resolve(TbId id) throws ContentException {
        ParsedTheme theme = resolve(id, new LinkedHashSet<>());
        if (theme.isAbstract()) {
            throw new ContentException(id.toString(), "Theme '" + id + "' is abstract, so it can only be the parent of other themes");
        }
        return theme.definition();
    }

    private ParsedTheme resolve(TbId id, LinkedHashSet<TbId> chain) throws ContentException {
        ParsedTheme cached = resolved.get(id);
        if (cached != null) {
            return cached;
        }
        ContentException failure = failures.get(id);
        if (failure != null) {
            throw failure;
        }
        JsonObject json = sources.get(id);
        if (json == null) {
            throw new ContentException(id.toString(), "Unknown theme '" + id + "'");
        }
        ParseContext ctx = new ParseContext(id, "", problems);
        if (!chain.add(id)) {
            throw new CycleException(ctx.at(ThemeParser.PARENT), describeCycle(chain, id));
        }
        try {
            ParsedTheme theme = ThemeParser.parse(id, json, ctx, baseFor(id, json, ctx, chain));
            resolved.put(id, theme);
            return theme;
        } catch (ContentException e) {
            failures.put(id, e);
            throw e;
        } catch (RuntimeException e) {
            ContentException unreadable = new ContentException(id.toString(), "Unreadable theme: " + e.getMessage(), e);
            failures.put(id, unreadable);
            throw unreadable;
        } finally {
            chain.remove(id);
        }
    }

    private ParsedTheme baseFor(TbId id, JsonObject json, ParseContext ctx, LinkedHashSet<TbId> chain)
            throws ContentException {
        TbId parent = ThemeParser.parentOf(json, ctx);
        if (parent == null) {
            return root;
        }
        ParseContext parentCtx = ctx.at(ThemeParser.PARENT);
        if (parent.equals(id) || chain.contains(parent)) {
            throw new CycleException(parentCtx, describeCycle(chain, parent));
        }
        if (!sources.containsKey(parent)) {
            throw parentCtx.fail("Unknown parent theme '" + parent + "'");
        }
        try {
            return resolve(parent, chain);
        } catch (CycleException e) {
            throw new CycleException(parentCtx, e.cycle);
        } catch (ContentException e) {
            throw parentCtx.fail("Parent theme '" + parent + "' could not be loaded");
        }
    }

    private static String describeCycle(LinkedHashSet<TbId> chain, TbId repeated) {
        List<String> names = new ArrayList<>();
        boolean inCycle = false;
        for (TbId member : chain) {
            inCycle |= member.equals(repeated);
            if (inCycle) {
                names.add(member.toString());
            }
        }
        names.add(repeated.toString());
        return String.join(" -> ", names);
    }

    private static final class CycleException extends ContentException {
        private final String cycle;

        CycleException(ParseContext ctx, String cycle) {
            super(ctx.describe(), "Theme inheritance cycle: " + cycle);
            this.cycle = cycle;
        }
    }
}
