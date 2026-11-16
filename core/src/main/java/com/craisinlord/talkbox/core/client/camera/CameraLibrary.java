package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CameraLibrary {
    public static final CameraLibrary EMPTY = new CameraLibrary(Map.of());

    private final Map<TbId, CameraStyle> styles;

    private CameraLibrary(Map<TbId, CameraStyle> styles) {
        this.styles = Collections.unmodifiableMap(styles);
    }

    public static CameraLibrary load(Map<TbId, JsonObject> sources, ContentProblems problems) {
        return sources.isEmpty() ? EMPTY : new Loader(sources, problems).load();
    }

    public Set<TbId> ids() {
        return styles.keySet();
    }

    public CameraStyle resolve(TbId id) {
        CameraStyle builtIn = CameraPresets.builtIn(id);
        if (builtIn != null) {
            return builtIn;
        }
        CameraStyle loaded = styles.get(id);
        return loaded == null ? CameraStyle.view(id) : loaded;
    }

    private static final class Loader {
        private final Map<TbId, JsonObject> sources;
        private final ContentProblems problems;
        private final Map<TbId, CameraStyle> loaded = new LinkedHashMap<>();
        private final Set<TbId> failed = new HashSet<>();
        private final List<TbId> chain = new ArrayList<>();

        Loader(Map<TbId, JsonObject> sources, ContentProblems problems) {
            this.sources = sources;
            this.problems = problems;
        }

        CameraLibrary load() {
            sources.keySet().forEach(this::style);
            return new CameraLibrary(loaded);
        }

        private CameraStyle style(TbId id) {
            if (loaded.containsKey(id) || failed.contains(id)) {
                return loaded.get(id);
            }
            chain.add(id);
            try {
                CameraStyle style = CameraStyleParser.parse(id, sources.get(id), new ParseContext(id, "", problems), this::base);
                loaded.put(id, style);
                return style;
            } catch (ContentException e) {
                problems.error(id, e.location(), e.rawMessage());
            } catch (RuntimeException e) {
                problems.error(id, "", "Unreadable camera preset: " + e.getMessage());
            } finally {
                chain.remove(chain.size() - 1);
            }
            failed.add(id);
            return null;
        }

        private CameraStyle base(TbId base, ParseContext ctx) throws ContentException {
            CameraStyle builtIn = CameraPresets.builtIn(base);
            if (builtIn != null) {
                return builtIn;
            }
            if (CameraPresets.NONE.equals(base)) {
                throw ctx.fail("'" + base + "' cannot be a base");
            }
            if (chain.contains(base)) {
                throw ctx.fail("Camera presets build on each other in a circle: '" + base + "'");
            }
            if (!sources.containsKey(base)) {
                if (AddonTypes.CAMERA_PRESETS.contains(base)) {
                    return CameraStyle.view(base);
                }
                throw ctx.fail("Unknown camera preset '" + base + "'");
            }
            CameraStyle style = style(base);
            if (style == null) {
                throw ctx.fail("Camera preset '" + base + "' could not be loaded");
            }
            return style;
        }
    }
}
