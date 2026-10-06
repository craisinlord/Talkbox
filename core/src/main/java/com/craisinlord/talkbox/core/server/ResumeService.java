package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.runtime.resume.ResumeAccess;
import com.craisinlord.talkbox.core.runtime.resume.ResumeBook;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;
import com.craisinlord.talkbox.core.runtime.resume.ResumeRules;
import com.craisinlord.talkbox.core.runtime.resume.ResumeStore;
import com.craisinlord.talkbox.core.state.persist.TalkboxStorage;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

final class ResumeService {
    static final List<String> ACTIONS = List.of("list", "clear");

    private final TalkboxServer server;

    ResumeService(TalkboxServer server) {
        this.server = server;
    }

    ResumeStore store(UUID player) {
        return new ResumeStore() {
            @Override
            public Optional<ResumePoint> find(String key) {
                return state(player).flatMap(state -> state.sections().get(ResumeBook.SECTION).find(key));
            }

            @Override
            public void save(ResumePoint point) {
                state(player).ifPresent(state -> state.sections().update(ResumeBook.SECTION, book -> {
                    book.save(point);
                    return book;
                }));
                server.refreshMarkers(player);
            }

            @Override
            public boolean clear(String key) {
                return ResumeService.this.clear(state(player), point -> point.key().equals(key)) > 0;
            }
        };
    }

    ResumeAccess access(UUID player) {
        return new ResumeAccess() {
            @Override
            public boolean has(TbId npc, TbId dialogue) {
                return state(player).filter(state -> state.sections().get(ResumeBook.SECTION).points().stream()
                        .anyMatch(point -> point.matches(npc, dialogue) && problem(point).isEmpty())).isPresent();
            }

            @Override
            public int clear(TbId npc, TbId dialogue) {
                return ResumeService.this.clear(state(player), point -> point.matches(npc, dialogue));
            }
        };
    }

    List<String> command(UUID player, String action, TbId id) {
        String name = server.playerName(player);
        String verb = action == null ? "list" : action.toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>();
        if (verb.equals("clear")) {
            int[] removed = new int[1];
            server.storage().editPlayer(player, state -> removed[0] = clear(Optional.of(state), point -> id == null || about(point, id)));
            server.refreshMarkers(player);
            lines.add("Cleared " + removed[0] + " resume point(s) of " + name + (id == null ? "" : " for " + id));
            return lines;
        }
        if (!verb.equals("list")) {
            lines.add("Unknown resume action '" + action + "' (use " + String.join(", ", ACTIONS) + ")");
            return lines;
        }
        server.storage().editPlayer(player, state -> {
            List<ResumePoint> points = state.sections().get(ResumeBook.SECTION).points().stream()
                    .filter(point -> id == null || about(point, id)).toList();
            lines.add(name + " has " + points.size() + " resume point(s)" + (id == null ? "" : " for " + id));
            points.forEach(point -> lines.add("  " + describe(point)));
        });
        return lines;
    }

    int clearNpc(UUID player, TbId npc) {
        int[] removed = new int[1];
        server.storage().editPlayer(player, state -> removed[0] = clear(Optional.of(state), point -> npc.equals(point.npc())));
        return removed[0];
    }

    private static boolean about(ResumePoint point, TbId id) {
        return id.equals(point.npc()) || point.involves(id);
    }

    private String describe(ResumePoint point) {
        long age = Math.max(0, server.platform().gameTime() - point.savedAt());
        return point.key() + ": " + point.position().describe() + (point.calls().isEmpty() ? "" : ", " + point.calls().size() + " call(s) deep")
                + ", saved " + age / 20 + "s ago (" + point.reason() + ")" + problem(point).map(reason -> ", unusable: " + reason).orElse("");
    }

    private Optional<String> problem(ResumePoint point) {
        return ResumeRules.problem(point, server.content().content(), server.platform().gameTime());
    }

    private int clear(Optional<PlayerState> state, Predicate<ResumePoint> filter) {
        if (state.isEmpty() || state.get().sections().get(ResumeBook.SECTION).points().stream().noneMatch(filter)) {
            return 0;
        }
        int[] removed = new int[1];
        state.get().sections().update(ResumeBook.SECTION, book -> {
            removed[0] = book.clear(filter);
            return book;
        });
        server.refreshMarkers(state.get().playerId());
        return removed[0];
    }

    private Optional<PlayerState> state(UUID player) {
        TalkboxStorage storage = server.currentStorage();
        return storage == null ? Optional.empty() : storage.player(player);
    }
}
