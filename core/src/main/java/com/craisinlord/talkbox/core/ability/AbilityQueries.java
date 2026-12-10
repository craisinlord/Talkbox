package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.UUID;

public final class AbilityQueries {
    public static final AbilityQueries GLOBAL = new AbilityQueries();

    public interface Waystones {
        int activated(UUID player, String name);
    }

    public interface Curios {
        boolean wears(UUID player, TbId item, String slot);
    }

    public interface Books {
        boolean open(UUID player, TbId book, TbId entry, int page);
    }

    public interface Magic {
        boolean knows(UUID player, TbId id);

        boolean teach(UUID player, TbId id);

        double maxMana(UUID player);
    }

    public interface WorldTiers {
        int tier(UUID player);
    }

    private volatile Waystones waystones;
    private volatile Magic glyphs;
    private volatile Magic spells;
    private volatile WorldTiers worldTiers;
    private volatile Books books;
    private volatile Curios curios;

    public void waystones(Waystones replacement) {
        waystones = Objects.requireNonNull(replacement, "waystones");
    }

    public void curios(Curios replacement) {
        curios = Objects.requireNonNull(replacement, "curios");
    }

    public void books(Books replacement) {
        books = Objects.requireNonNull(replacement, "books");
    }

    public void glyphs(Magic replacement) {
        glyphs = Objects.requireNonNull(replacement, "glyphs");
    }

    public void spells(Magic replacement) {
        spells = Objects.requireNonNull(replacement, "spells");
    }

    public void worldTiers(WorldTiers replacement) {
        worldTiers = Objects.requireNonNull(replacement, "worldTiers");
    }

    public Magic magic(MagicSystem system) {
        return system == MagicSystem.ARS ? glyphs : spells;
    }

    public boolean knows(MagicSystem system, UUID player, TbId id) {
        Magic current = magic(system);
        if (current == null || player == null) {
            return false;
        }
        try {
            return current.knows(player, id);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public boolean teach(MagicSystem system, UUID player, TbId id) {
        Magic current = magic(system);
        if (current == null || player == null) {
            return false;
        }
        try {
            return current.teach(player, id);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public double maxMana(MagicSystem system, UUID player) {
        Magic current = magic(system);
        if (current == null || player == null) {
            return 0;
        }
        try {
            double mana = current.maxMana(player);
            return Double.isFinite(mana) ? mana : 0;
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    public int worldTier(UUID player) {
        WorldTiers current = worldTiers;
        if (current == null || player == null) {
            return 0;
        }
        try {
            return current.tier(player);
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    public boolean openBook(UUID player, TbId book, TbId entry, int page) {
        Books current = books;
        if (current == null || player == null) {
            return false;
        }
        try {
            return current.open(player, book, entry, page);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public int activatedWaystones(UUID player, String name) {
        Waystones current = waystones;
        if (current == null || player == null) {
            return 0;
        }
        try {
            return current.activated(player, name);
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    public boolean wearsCurio(UUID player, TbId item, String slot) {
        Curios current = curios;
        if (current == null || player == null) {
            return false;
        }
        try {
            return current.wears(player, item, slot);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public void clear() {
        waystones = null;
        curios = null;
        books = null;
        glyphs = null;
        spells = null;
        worldTiers = null;
    }
}
