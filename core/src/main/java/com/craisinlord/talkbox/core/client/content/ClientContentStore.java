package com.craisinlord.talkbox.core.client.content;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.camera.CameraLibrary;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.emote.EmoteLibrary;
import com.craisinlord.talkbox.core.gesture.Gesture;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.gesture.GestureLibrary;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.core.npc.model.NpcModelParser;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.present.layout.FontExtents;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.style.SpeakerParser;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.style.ThemeResolver;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class ClientContentStore {
    public static final String SPEAKERS = "speakers";
    public static final String THEMES = "themes";
    public static final String FONTS = "fonts";
    public static final String CAMERAS = "cameras";
    public static final String GESTURES = "gestures";
    public static final String EMOTES = "emotes";
    public static final String ANIMATIONS = "animations";
    public static final String MODELS = "models";
    public static final TbId PLAYER_SPEAKER_ID = TbId.talkbox("player");
    public static final TbId FALLBACK_SPEAKER_ID = TbId.talkbox("narrator");

    private static final String THEME = "theme";
    private static final int MAX_REPORTED = 256;

    private final TbLog log;
    private final Set<String> reportedMissing = new HashSet<>();
    private Map<TbId, SpeakerDefinition> speakers = Map.of();
    private Map<TbId, ThemeDefinition> themes = Map.of();
    private Set<TbId> baseThemes = Set.of();
    private Map<TbId, FontExtents> fonts = Map.of();
    private CameraLibrary cameras = CameraLibrary.EMPTY;
    private GestureLibrary gestures = GestureLibrary.EMPTY;
    private EmoteLibrary emotes = EmoteLibrary.EMPTY;
    private Map<TbId, NpcModelDefinition> models = Map.of();
    private TbId themeOverride;
    private int version;

    public ClientContentStore(TbLog log) {
        this.log = Objects.requireNonNull(log, "log");
    }

    public ContentProblems reload(Map<String, Map<TbId, JsonObject>> byCategory) {
        Objects.requireNonNull(byCategory, "byCategory");
        fonts = FontExtentsReader.read(byCategory.getOrDefault(FONTS, Map.of()));
        ContentProblems problems = new ContentProblems();
        cameras = CameraLibrary.load(byCategory.getOrDefault(CAMERAS, Map.of()), problems);
        gestures = GestureLibrary.load(byCategory.getOrDefault(GESTURES, Map.of()), byCategory.getOrDefault(ANIMATIONS, Map.of()), problems);
        emotes = EmoteLibrary.load(byCategory.getOrDefault(EMOTES, Map.of()), problems);
        return reload(byCategory.getOrDefault(SPEAKERS, Map.of()), byCategory.getOrDefault(THEMES, Map.of()),
                byCategory.getOrDefault(MODELS, Map.of()), problems);
    }

    public ContentProblems reload(Map<TbId, JsonObject> speakerSources, Map<TbId, JsonObject> themeSources) {
        return reload(speakerSources, themeSources, Map.of(), new ContentProblems());
    }

    private ContentProblems reload(Map<TbId, JsonObject> speakerSources, Map<TbId, JsonObject> themeSources, Map<TbId, JsonObject> modelSources,
            ContentProblems problems) {
        Objects.requireNonNull(speakerSources, "speakerSources");
        Objects.requireNonNull(themeSources, "themeSources");
        Map<TbId, ThemeDefinition> loadedThemes = ThemeResolver.resolveAll(themeSources, problems);
        baseThemes = ThemeResolver.abstractIds(themeSources);
        Map<TbId, SpeakerDefinition> loadedSpeakers = new LinkedHashMap<>();
        for (Map.Entry<TbId, JsonObject> entry : speakerSources.entrySet()) {
            TbId id = entry.getKey();
            try {
                loadedSpeakers.put(id, SpeakerParser.parse(id, entry.getValue(), new ParseContext(id, "", problems)));
            } catch (ContentException e) {
                problems.error(id, e.location(), e.rawMessage());
            } catch (RuntimeException e) {
                problems.error(id, "", "Unreadable speaker: " + e.getMessage());
            }
        }
        speakers = Collections.unmodifiableMap(loadedSpeakers);
        themes = loadedThemes;
        models = models(modelSources, problems);
        version++;
        reportedMissing.clear();
        AddonErrors.resetClient();
        report(problems);
        log.info("Talkbox loaded " + speakers.size() + " speakers and " + themes.size() + " themes"
                + (models.isEmpty() ? "" : " and " + models.size() + " NPC models"));
        return problems;
    }

    private static Map<TbId, NpcModelDefinition> models(Map<TbId, JsonObject> sources, ContentProblems problems) {
        Map<TbId, NpcModelDefinition> loaded = new LinkedHashMap<>();
        sources.forEach((id, json) -> {
            if (!NpcModelParser.isDefinition(id)) {
                return;
            }
            try {
                loaded.put(id, NpcModelParser.parse(id, json, new ParseContext(id, "", problems)));
            } catch (ContentException e) {
                problems.error(id, e.location(), e.rawMessage());
            } catch (RuntimeException e) {
                problems.error(id, "", "Unreadable NPC model: " + e.getMessage());
            }
        });
        return Collections.unmodifiableMap(loaded);
    }

    public void clear() {
        speakers = Map.of();
        themes = Map.of();
        cameras = CameraLibrary.EMPTY;
        gestures = GestureLibrary.EMPTY;
        emotes = EmoteLibrary.EMPTY;
        models = Map.of();
        version++;
        reportedMissing.clear();
    }

    public CameraLibrary cameras() {
        return cameras;
    }

    public int version() {
        return version;
    }

    public int speakerCount() {
        return speakers.size();
    }

    public int themeCount() {
        return themes.size();
    }

    public GestureLibrary gestures() {
        return gestures;
    }

    public EmoteLibrary emotes() {
        return emotes;
    }

    public Optional<Gesture> gesture(String name) {
        Optional<Gesture> found = gestures.find(name);
        if (found.isEmpty() && models.isEmpty() && !GestureCatalog.isClear(name) && reportedMissing.size() < MAX_REPORTED && reportedMissing.add("gesture|" + name)) {
            log.warn("Unknown Talkbox gesture '" + name + "'; the standard NPC body does not move");
        }
        return found;
    }

    public Optional<EmoteCatalog.Style> emote(String name) {
        Optional<EmoteCatalog.Style> found = emotes.find(name);
        if (found.isEmpty() && !EmoteCatalog.isClear(name) && reportedMissing.size() < MAX_REPORTED && reportedMissing.add("emote|" + name)) {
            log.warn("Unknown Talkbox emote '" + name + "'; nothing is shown");
        }
        return found;
    }

    public FontExtents fontExtents(TbId font) {
        return font == null ? FontExtents.NONE : fonts.getOrDefault(font, FontExtents.NONE);
    }

    public Optional<SpeakerDefinition> findSpeaker(TbId id) {
        return id == null ? Optional.empty() : Optional.ofNullable(speakers.get(id));
    }

    public Optional<ThemeDefinition> findTheme(TbId id) {
        return id == null ? Optional.empty() : Optional.ofNullable(themes.get(id));
    }

    public Optional<NpcModelDefinition> findModel(TbId id) {
        return id == null ? Optional.empty() : Optional.ofNullable(models.get(id));
    }

    public int modelCount() {
        return models.size();
    }

    public SpeakerDefinition speaker(TbId id) {
        TbId key = id == null ? FALLBACK_SPEAKER_ID : id;
        SpeakerDefinition found = speakers.get(key);
        if (found != null) {
            return found;
        }
        if (!FALLBACK_SPEAKER_ID.equals(key)) {
            reportMissing(key, "speaker");
        }
        return fallbackSpeaker(key);
    }

    public void setThemeOverride(TbId theme) {
        if (!Objects.equals(themeOverride, theme)) {
            themeOverride = theme;
            version++;
        }
    }

    public TbId themeOverride() {
        return themeOverride;
    }

    public List<TbId> themeIds() {
        List<TbId> ids = new ArrayList<>(themes.keySet());
        ids.sort(Comparator.comparing(TbId::toString));
        return List.copyOf(ids);
    }

    public ThemeDefinition theme(TbId preferred, TbId fallback) {
        ThemeDefinition forced = themeOverride == null ? null : themes.get(themeOverride);
        return forced != null ? forced : authoredTheme(preferred, fallback);
    }

    public ThemeDefinition previewTheme(TbId override, TbId preferred, TbId fallback) {
        ThemeDefinition forced = override == null ? null : themes.get(override);
        return forced != null ? forced : authoredTheme(preferred, fallback);
    }

    public ThemeDefinition authoredTheme(TbId preferred, TbId fallback) {
        ThemeDefinition found = preferred == null ? null : themes.get(preferred);
        if (found != null) {
            return found;
        }
        if (preferred != null && !preferred.equals(ThemeDefinition.DEFAULT_ID)) {
            reportMissing(preferred, THEME);
        }
        ThemeDefinition secondary = fallback == null ? null : themes.get(fallback);
        return secondary != null ? secondary : ThemeDefinition.FALLBACK;
    }

    public static SpeakerDefinition fallbackSpeaker(TbId id) {
        String path = id.path();
        int slash = path.lastIndexOf('/');
        String name = slash >= 0 ? path.substring(slash + 1) : path;
        if (FALLBACK_SPEAKER_ID.equals(id)) {
            name = "";
        }
        return SpeakerDefinition.minimal(id, TextSource.literal(name));
    }

    private void reportMissing(TbId id, String kind) {
        if (reportedMissing.add(kind + "|" + id)) {
            log.warn((baseThemes.contains(id) && kind.equals(THEME) ? "Abstract Talkbox " : "Unknown Talkbox ") + kind + " '" + id + "'; using the built-in fallback");
        }
    }

    private void report(ContentProblems problems) {
        for (ContentProblems.Problem problem : problems.all()) {
            String message = "Talkbox client content: " + problem;
            if (problem.severity() == ContentProblems.Severity.ERROR) {
                log.error(message, null);
            } else if (problem.severity() == ContentProblems.Severity.WARNING) {
                log.warn(message);
            } else {
                log.info(message);
            }
        }
    }
}
