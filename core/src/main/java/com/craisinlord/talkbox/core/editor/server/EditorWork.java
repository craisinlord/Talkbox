package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.editor.json.JsonEditException;
import com.craisinlord.talkbox.core.editor.json.JsonSplicer;
import com.craisinlord.talkbox.core.editor.locate.ContentLocator;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.editor.locate.Located;
import com.craisinlord.talkbox.core.editor.locate.Place;
import com.craisinlord.talkbox.core.editor.locate.TextSlot;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class EditorWork {
    public record Spot(Place place, EditorSources.Access access) {}

    public record Found(Located located, List<Spot> spots) {
        public Found {
            spots = List.copyOf(spots);
        }
    }

    public record Opened(ContentLocator locator, List<Found> found) {
        public ContentSnapshot snapshot() {
            return locator.snapshot();
        }
    }

    private record Read(String source, ContentKey file) {}

    public record Prepared(EditorFiles.Target target, boolean datapack, String original, String before, String after, String revision,
            EditorValidator.Verdict verdict, String problem, boolean conflict) {
        static Prepared failed(String problem, boolean conflict) {
            return new Prepared(null, false, null, null, null, null, null, problem, conflict);
        }

        public boolean ready() {
            return verdict != null;
        }
    }

    private EditorWork() {}

    public static Opened open(ContentLocator locator, EditorSources sources, List<TextSlot> slots) {
        Map<Read, EditorSources.Access> known = new HashMap<>();
        List<Found> found = new ArrayList<>();
        for (TextSlot slot : slots) {
            Located located = locator.locate(slot);
            List<Spot> spots = new ArrayList<>();
            for (Place place : located.places()) {
                spots.add(new Spot(place, known.computeIfAbsent(new Read(place.source(), place.file()),
                        read -> access(locator.snapshot(), sources, place))));
            }
            found.add(new Found(located, spots));
        }
        return new Opened(locator, found);
    }

    private static EditorSources.Access access(ContentSnapshot snapshot, EditorSources sources, Place place) {
        Optional<ContentFile> file = snapshot.file(place.file());
        return file.isEmpty() ? new EditorSources.Access(null, false, false, "The file is gone") : sources.access(place.source(), place.file(), file.get().read());
    }

    public static Prepared prepare(ContentLocator locator, EditorSources sources, EditorValidator validator, TextSlot slot, Spot spot, String text) {
        ContentSnapshot snapshot = locator.snapshot();
        Place known = spot.place();
        Optional<Place> found = locator.locate(slot).places().stream()
                .filter(place -> place.kind() == known.kind() && place.file().equals(known.file()) && place.source().equals(known.source())
                        && place.parameter().equals(known.parameter())).findFirst();
        if (found.isEmpty() || !found.get().text().equals(known.text())) {
            return Prepared.failed("The text was changed on disk", true);
        }
        Place place = found.get();
        String original = snapshot.file(place.file()).map(ContentFile::read).orElse("");
        EditorSources.Access access = access(snapshot, sources, place);
        if (!access.writable() || access.copy() != spot.access().copy()) {
            return Prepared.failed(access.problem().isEmpty() ? "The file can no longer be written" : access.problem(), true);
        }
        try {
            String changed = JsonSplicer.apply(original, place.edits().to(text)).text();
            boolean tags = !PowerfulContent.parametersInTags(place.text()).equals(PowerfulContent.parametersInTags(text));
            EditorValidator.Verdict verdict = validator.check(snapshot, access.target().source(), place.file(), changed).withPowerful(tags);
            if (!expected(snapshot, slot, place).containsAll(verdict.changed())) {
                return Prepared.failed("The change would also change other content, so it was not made", false);
            }
            String revision = access.copy() ? EditorFiles.ABSENT : EditorFiles.revision(original);
            return new Prepared(access.target(), access.datapack(), original, access.copy() ? null : original, changed, revision, verdict, "", false);
        } catch (JsonEditException | EditorFileException e) {
            return Prepared.failed(e.getMessage(), false);
        }
    }

    private static Set<ContentKey> expected(ContentSnapshot snapshot, TextSlot slot, Place place) {
        if (place.kind() != Place.Kind.TEMPLATE) {
            return Set.of(ContentKey.dialogue(slot.dialogue()));
        }
        return snapshot.content().templates().instances().keySet().stream().map(ContentKey::dialogue).collect(Collectors.toSet());
    }
}
