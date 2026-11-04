package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentLoader;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.source.CachingContentSource;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.load.source.MergedContent;
import com.craisinlord.talkbox.core.load.template.TemplateExpander;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class AuthoringPack {
    private final ContentSet content;
    private final Map<ContentKey, String> raw;
    private final Set<TbId> speakerFiles;
    private final AssetFiles.Found assets;
    private final Map<TbId, ModelFiles.Model> modelFiles;
    private final PackAssets langAssets;

    private AuthoringPack(ContentSet content, Map<ContentKey, String> raw, Set<TbId> speakerFiles, AssetFiles.Found assets,
            Map<TbId, ModelFiles.Model> modelFiles, PackAssets langAssets) {
        this.content = Objects.requireNonNull(content, "content");
        this.raw = Collections.unmodifiableMap(new TreeMap<>(raw == null ? Map.of() : raw));
        this.speakerFiles = speakerFiles == null ? null : Collections.unmodifiableSet(new TreeSet<>(speakerFiles));
        this.assets = Objects.requireNonNull(assets, "assets");
        this.modelFiles = modelFiles == null ? null : Collections.unmodifiableMap(new TreeMap<>(modelFiles));
        this.langAssets = Objects.requireNonNull(langAssets, "langAssets");
    }

    public static AuthoringPack of(ContentSet content, Map<ContentKey, String> raw, Set<TbId> speakerFiles) {
        return new AuthoringPack(content, raw, speakerFiles, AssetFiles.Found.NONE, null, PackAssets.empty());
    }

    public static AuthoringPack withAssets(ContentSet content, Map<ContentKey, String> raw, AssetFiles.Found assets) {
        return new AuthoringPack(content, raw, speakers(assets), assets, null, PackAssets.empty());
    }

    public AuthoringPack withModelFiles(Map<TbId, ModelFiles.Model> models) {
        return new AuthoringPack(content, raw, speakerFiles, assets, models, langAssets);
    }

    public AuthoringPack withLangAssets(PackAssets found) {
        return new AuthoringPack(content, raw, speakerFiles, assets, modelFiles, found);
    }

    public static AuthoringPack load(List<? extends ContentSource> sources, ContentLoader loader, Set<TbId> speakerFiles) {
        return load(sources, loader, speakerFiles, AssetFiles.Found.NONE);
    }

    public static AuthoringPack loadWithAssets(List<? extends ContentSource> sources, ContentLoader loader, AssetFiles.Found assets) {
        return load(sources, loader, speakers(assets), assets);
    }

    private static Set<TbId> speakers(AssetFiles.Found assets) {
        return assets.speakers().isEmpty() ? null : assets.speakers();
    }

    private static AuthoringPack load(List<? extends ContentSource> sources, ContentLoader loader, Set<TbId> speakerFiles, AssetFiles.Found assets) {
        List<ContentSource> cached = CachingContentSource.wrap(sources);
        ContentSet content = loader.load(cached);
        Map<ContentKey, String> raw = rawJson(cached);
        AuthoringLint.apply(raw, assets, content.problems());
        return new AuthoringPack(content, raw, speakerFiles, assets, null, PackAssets.empty());
    }

    public static Map<ContentKey, String> rawJson(List<? extends ContentSource> sources) {
        MergedContent merged = MergedContent.merge(sources, new ContentProblems());
        Map<ContentKey, String> raw = new TreeMap<>();
        for (String category : merged.categories()) {
            for (ContentFile file : merged.files(category).values()) {
                try {
                    raw.put(new ContentKey(category, file.id()), file.read());
                } catch (RuntimeException e) {
                    raw.remove(new ContentKey(category, file.id()));
                }
            }
        }
        return TemplateExpander.expandRaw(raw);
    }

    public ContentSet content() {
        return content;
    }

    public Map<ContentKey, String> raw() {
        return raw;
    }

    public PackAssets langAssets() {
        return langAssets;
    }

    LangKeys langKeys() {
        Map<ContentKey, String> all = new TreeMap<>(raw);
        all.putAll(langAssets.speakers());
        return LangKeys.scan(all);
    }

    public Optional<Set<TbId>> speakerFiles() {
        return Optional.ofNullable(speakerFiles);
    }

    public AssetFiles.Found assets() {
        return assets;
    }

    public Optional<Map<TbId, ModelFiles.Model>> modelFiles() {
        return Optional.ofNullable(modelFiles);
    }

    public Optional<String> speakerName(TbId speaker) {
        if (speaker == null) {
            return Optional.empty();
        }
        for (NpcDefinition npc : content.npcs()) {
            if (speaker.equals(npc.speaker())) {
                return Optional.of(Texts.raw(npc.name())).map(Texts::plain).filter(name -> !name.isEmpty());
            }
        }
        return Optional.empty();
    }
}
