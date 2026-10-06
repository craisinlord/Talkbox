package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.editor.locate.TextSlot;
import com.craisinlord.talkbox.core.editor.server.EditorLeases;
import com.craisinlord.talkbox.core.editor.server.EditorWork;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.EditorOpened;
import com.craisinlord.talkbox.core.net.message.EditorSave;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

final class EditorOpenedBuilder {
    static final int MAX_OPEN_CHARS = 200_000;
    private static final TbId NARRATOR = TbId.talkbox("narrator");

    record Entry(TextSlot slot, EditorWork.Found found, TbId speaker, String mood) {}

    private final TalkboxServer server;
    private final EditorService service;
    private final EditorLeases leases;

    EditorOpenedBuilder(TalkboxServer server, EditorService service, EditorLeases leases) {
        this.server = server;
        this.service = service;
        this.leases = leases;
    }

    List<Entry> entries(UUID player, DialogueDefinition dialogue, Node node, List<EditorWork.Found> located) {
        List<Entry> entries = new ArrayList<>();
        for (EditorWork.Found found : located) {
            TextSlot slot = found.located().slot();
            entries.add(new Entry(slot, found, speaker(player, dialogue, node, slot), mood(node, slot)));
        }
        return entries;
    }

    List<EditorOpened.Field> fields(UUID player, TbId dialogue, List<Entry> entries, Set<EditorWork.Spot> hidden, long now) {
        int[] room = {MAX_OPEN_CHARS};
        return entries.stream().map(entry -> field(player, dialogue, entry, hidden, now, room)).toList();
    }

    private EditorOpened.Field field(UUID player, TbId dialogue, Entry entry, Set<EditorWork.Spot> hidden, long now, int[] room) {
        List<EditorOpened.PlaceInfo> places = new ArrayList<>();
        for (EditorWork.Spot spot : entry.found().spots()) {
            EditorOpened.Access access = spot.access().copy() ? EditorOpened.Access.COPY
                    : spot.access().writable() ? EditorOpened.Access.WRITE : EditorOpened.Access.READ_ONLY;
            String note = spot.access().problem();
            if (access != EditorOpened.Access.READ_ONLY && !leases.acquire(spot.place().file(), player, now)) {
                access = EditorOpened.Access.LEASED;
                note = leases.holder(spot.place().file(), now).flatMap(server.platform()::playerName).orElse("");
            } else if (note.isEmpty() && service.copies().isStale(spot.place().file(), spot.place().source(), server.datapackJson())) {
                note = "The original of this copy has changed";
            }
            String text = spot.place().text();
            if (text.length() > EditorSave.MAX_TEXT_CHARS) {
                access = EditorOpened.Access.READ_ONLY;
                note = "The text is too long for this editor";
                text = "";
            } else if (text.length() > room[0]) {
                access = EditorOpened.Access.READ_ONLY;
                note = "This node has too much text to show at once";
                text = "";
            }
            room[0] -= text.length();
            hidden.remove(spot);
            if (access == EditorOpened.Access.READ_ONLY) {
                hidden.add(spot);
            }
            places.add(new EditorOpened.PlaceInfo(EditorOpened.PlaceKind.valueOf(spot.place().kind().name()), spot.place().file().toString(),
                    spot.place().source(), text, spot.place().parameter(), spot.place().uses(),
                    EditorOpened.Memory.valueOf(spot.place().memory().name()), access, note));
        }
        Localized name = speakerName(player, dialogue, entry.speaker());
        return new EditorOpened.Field(EditorOpened.FieldKind.valueOf(entry.slot().kind().name()), entry.slot().key(), entry.speaker(), name.text(),
                name.key(), entry.mood(), entry.found().located().translateKey(), entry.found().located().problem(), places);
    }

    private TbId speaker(UUID player, DialogueDefinition dialogue, Node node, TextSlot slot) {
        TbId explicit = null;
        if (node instanceof Node.Lines lines) {
            explicit = lines.lines().stream().filter(line -> line.key().equals(slot.key())).findFirst().map(line -> line.speaker()).orElse(null);
        } else if (node instanceof Node.Choices choices) {
            explicit = choices.promptSpeaker();
        }
        if (explicit != null) {
            return explicit;
        }
        if (dialogue != null && dialogue.defaultSpeaker() != null) {
            return dialogue.defaultSpeaker();
        }
        Optional<TbId> talking = server.sessions().manager().session(player).map(session -> session.participants().fallbackSpeaker());
        return talking.orElseGet(() -> dialogue == null ? NARRATOR
                : server.content().content().npcs().stream().filter(npc -> uses(npc, dialogue.id())).findFirst().map(ServerSessions::speakerOf).orElse(NARRATOR));
    }

    private Localized speakerName(UUID player, TbId dialogue, TbId speaker) {
        List<NpcDefinition> speaking = server.content().content().npcs().stream().filter(npc -> ServerSessions.speakerOf(npc).equals(speaker)).toList();
        if (speaking.isEmpty()) {
            return Localized.EMPTY;
        }
        NpcDefinition npc = speaking.stream().filter(found -> uses(found, dialogue)).findFirst().orElse(speaking.get(0));
        try {
            Localized name = NpcPresentation.of(npc, server.context(player, npc.id(), null, new HashMap<>(), new SplittableRandom(0L))).localizedName();
            return new Localized(Texts.clip(name.text(), NetLimits.MAX_NAME_CHARS), Texts.clipKey(name));
        } catch (RuntimeException e) {
            return Localized.EMPTY;
        }
    }

    private static boolean uses(NpcDefinition npc, TbId dialogue) {
        return dialogue.equals(npc.dialogue()) || npc.variants().stream().anyMatch(variant -> dialogue.equals(variant.dialogue()));
    }

    private static String mood(Node node, TextSlot slot) {
        return node instanceof Node.Lines lines
                ? lines.lines().stream().filter(line -> line.key().equals(slot.key())).findFirst().map(line -> line.mood()).orElse("") : "";
    }
}
