package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.ability.NpcAbilities;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

final class NpcPresenter implements ServerService {
    private static final long SEED = 0x5eedL;

    private final TalkboxServer server;
    private final Map<String, NpcHandle> known = new LinkedHashMap<>();
    private final Map<String, Applied> applied = new HashMap<>();
    private final Map<String, Source> sources = new HashMap<>();
    private final Map<TbId, Set<String>> byNpc = new HashMap<>();
    private final Map<String, Set<String>> byHandle = new HashMap<>();
    private final Map<Integer, Set<String>> buckets = new HashMap<>();
    private int bucketInterval;

    private record Source(NpcDefinition npc, NpcDefinition.Variant variant, boolean nameKnown) {
        boolean matches(NpcPresentation presentation) {
            return npc == presentation.npc() && variant == presentation.variant() && nameKnown == presentation.nameKnown();
        }
    }

    private record Applied(String variant, String name, String title, NpcDefinition.Appearance appearance, boolean invulnerable,
            boolean persistent) {
        boolean sameProtection(Applied other) {
            return other != null && invulnerable == other.invulnerable && persistent == other.persistent;
        }
    }

    NpcPresenter(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "NPC looks";
    }

    @Override
    public void contentReloaded(ContentSet content) {
        refreshAll(true);
    }

    @Override
    public void npcChanged(NpcChange change) {
        if (change.kind() == NpcChange.Kind.UNBOUND) {
            unbound(change.handle());
        }
        forgetHandle(change.handle());
        if (change.now() != null) {
            track(change.now());
        }
    }

    void track(NpcHandle handle) {
        String key = OnlinePlayer.key(handle);
        NpcHandle previous = known.put(key, handle);
        if (previous == null) {
            index(key, handle);
            refresh(handle, false);
        } else if (previous.networkId() != handle.networkId()) {
            if (handle.networkId() < 0) {
                known.put(key, previous);
            } else {
                refresh(handle, true);
            }
        }
    }

    void forget(NpcHandle handle) {
        String key = OnlinePlayer.key(handle);
        NpcHandle removed = known.remove(key);
        if (removed != null) {
            unindex(key, removed);
        }
        applied.remove(key);
        sources.remove(key);
    }

    private void index(String key, NpcHandle handle) {
        byNpc.computeIfAbsent(handle.npc(), npc -> new LinkedHashSet<>()).add(key);
        byHandle.computeIfAbsent(handle.handle(), text -> new LinkedHashSet<>()).add(key);
        if (bucketInterval > 0) {
            buckets.computeIfAbsent(bucket(key, bucketInterval), bucket -> new LinkedHashSet<>()).add(key);
        }
    }

    private void unindex(String key, NpcHandle handle) {
        remove(byNpc, handle.npc(), key);
        remove(byHandle, handle.handle(), key);
        if (bucketInterval > 0) {
            remove(buckets, bucket(key, bucketInterval), key);
        }
    }

    private static <K> void remove(Map<K, Set<String>> index, K group, String key) {
        Set<String> keys = index.get(group);
        if (keys != null && keys.remove(key) && keys.isEmpty()) {
            index.remove(group);
        }
    }

    private static int bucket(String key, int interval) {
        return Math.floorMod(key.hashCode(), interval);
    }

    private List<NpcHandle> handles(Set<String> keys) {
        if (keys == null) {
            return new ArrayList<>();
        }
        List<NpcHandle> found = new ArrayList<>(keys.size());
        for (String key : keys) {
            found.add(known.get(key));
        }
        return found;
    }

    void forgetHandle(String handleText) {
        for (NpcHandle handle : handles(byHandle.get(handleText))) {
            forget(handle);
        }
    }

    void unbound(String handleText) {
        for (NpcHandle handle : handles(byHandle.get(handleText))) {
            Applied last = applied.get(OnlinePlayer.key(handle));
            if (last != null) {
                server.platform().clearNpcPresentation(handle, last.name());
                server.platform().unprotectNpc(handle);
                server.platform().applyNpcAbilities(handle, NpcAbilities.NONE);
            }
        }
    }

    List<NpcHandle> known(TbId npc) {
        return handles(byNpc.get(npc));
    }

    boolean tracks(TbId npc) {
        return byNpc.containsKey(npc);
    }

    List<NpcHandle> known() {
        return List.copyOf(known.values());
    }

    void refreshDue(long tick, int interval) {
        if (interval != bucketInterval) {
            buckets.clear();
            bucketInterval = interval;
            if (interval > 0) {
                for (String key : known.keySet()) {
                    buckets.computeIfAbsent(bucket(key, interval), bucket -> new LinkedHashSet<>()).add(key);
                }
            }
        }
        List<NpcHandle> due = interval > 0 ? handles(buckets.get((int) Math.floorMod(-tick, (long) interval))) : new ArrayList<>();
        for (NpcHandle handle : due) {
            refresh(handle, false);
        }
    }

    void refreshAll(boolean force) {
        for (NpcHandle handle : new ArrayList<>(known.values())) {
            refresh(handle, force);
        }
    }

    void refresh(NpcHandle handle, boolean force) {
        String key = OnlinePlayer.key(handle);
        Optional<NpcDefinition> npc = server.content().content().npc(handle.npc());
        if (npc.isEmpty()) {
            applied.remove(key);
            sources.remove(key);
            return;
        }
        NpcPresentation presentation;
        try {
            presentation = NpcPresentation.of(npc.get(), server.worldContext(handle, new SplittableRandom(SEED)));
        } catch (RuntimeException e) {
            server.platform().log().debug("Talkbox could not resolve the presentation of " + handle.npc() + ": " + e);
            return;
        }
        Source source = sources.get(key);
        if (!force && source != null && source.matches(presentation) && applied.containsKey(key)) {
            return;
        }
        sources.put(key, new Source(presentation.npc(), presentation.variant(), presentation.nameKnown()));
        String title = presentation.title() == null ? null : json(presentation.title());
        Applied next = new Applied(presentation.variantKey().orElse(null), json(presentation.name()), title, presentation.appearance(),
                npc.get().behavior().invulnerable(), npc.get().behavior().persistent());
        if (!force && next.equals(applied.get(key))) {
            return;
        }
        Applied previous = applied.put(key, next);
        server.platform().applyNpcPresentation(handle, next.name(), next.title(), next.appearance());
        server.platform().applyNpcAbilities(handle, npc.get().abilities());
        if (force || !next.sameProtection(previous)) {
            server.platform().protectNpc(handle, next.invulnerable(), next.persistent());
        }
        if (previous == null || !previous.appearance().equipment().equals(next.appearance().equipment())) {
            server.npcViews().sharedEquipmentChanged(handle);
        }
    }

    static String json(TextSource source, int maxChars) {
        String json = json(source);
        if (json.length() <= maxChars) {
            return json;
        }
        return json(new TextSource.Literal(Texts.clip(Texts.plain(source), maxChars / 8)));
    }

    static String json(TextSource source) {
        JsonObject json = new JsonObject();
        if (source instanceof TextSource.Translated translated) {
            json.addProperty("translate", translated.key());
            if (translated.fallback() != null) {
                json.addProperty("fallback", translated.fallback());
            }
        } else {
            json.addProperty("text", Texts.plain(Objects.requireNonNullElse(source, TextSource.EMPTY)));
        }
        return json.toString();
    }
}
