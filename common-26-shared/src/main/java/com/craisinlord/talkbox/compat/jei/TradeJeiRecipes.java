package com.craisinlord.talkbox.compat.jei;

import com.craisinlord.talkbox.compat.trade.TradeEntry;
import com.craisinlord.talkbox.core.trade.client.ClientTradeCatalog;
import com.craisinlord.talkbox.core.trade.net.CatalogOffer;
import com.craisinlord.talkbox.core.trade.net.CatalogTable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import org.slf4j.LoggerFactory;

final class TradeJeiRecipes {
    static final IRecipeType<TradeRecipe> TRADES = IRecipeType.create("talkbox", "trades", TradeRecipe.class);
    private static final Map<RecipeKey, TradeRecipe> KNOWN = new HashMap<>();
    private static IJeiRuntime runtime;
    private static Set<TradeRecipe> shown = Set.of();
    private static long shownRevision = -1L;
    private static boolean listening;

    private TradeJeiRecipes() {}

    static final class TradeRecipe {
        private final TradeEntry entry;

        private TradeRecipe(TradeEntry entry) {
            this.entry = entry;
        }

        TradeEntry entry() {
            return entry;
        }
    }

    private record RecipeKey(CatalogTable header, CatalogOffer offer, int index) {
        static RecipeKey of(TradeEntry entry) {
            return new RecipeKey(entry.table().withOffers(List.of()), entry.offer(), entry.index());
        }
    }

    static void register(IRecipeRegistration registration) {
        listen();
        runtime = null;
        KNOWN.clear();
        Set<TradeRecipe> recipes = new LinkedHashSet<>();
        for (TradeEntry entry : snapshot()) {
            recipes.add(KNOWN.computeIfAbsent(RecipeKey.of(entry), key -> new TradeRecipe(entry)));
        }
        if (!recipes.isEmpty()) {
            registration.addRecipes(TRADES, new ArrayList<>(recipes));
        }
        shown = recipes;
    }

    static void runtimeAvailable(IJeiRuntime available) {
        listen();
        runtime = available;
        refresh();
    }

    static void runtimeUnavailable() {
        runtime = null;
        KNOWN.clear();
        shown = Set.of();
        shownRevision = -1L;
    }

    private static void listen() {
        if (listening) {
            return;
        }
        ClientTradeCatalog catalog = TradeEntry.catalog();
        if (catalog != null) {
            catalog.addListener(TradeJeiRecipes::refresh);
            listening = true;
        }
    }

    private static void refresh() {
        IJeiRuntime current = runtime;
        ClientTradeCatalog catalog = TradeEntry.catalog();
        if (current == null || catalog == null || catalog.revision() == shownRevision) {
            return;
        }
        try {
            Set<TradeRecipe> next = new LinkedHashSet<>();
            List<TradeRecipe> added = new ArrayList<>();
            List<TradeRecipe> revealed = new ArrayList<>();
            for (TradeEntry entry : snapshot()) {
                RecipeKey key = RecipeKey.of(entry);
                TradeRecipe recipe = KNOWN.get(key);
                if (recipe == null) {
                    recipe = new TradeRecipe(entry);
                    KNOWN.put(key, recipe);
                    added.add(recipe);
                } else if (!shown.contains(recipe) && !next.contains(recipe)) {
                    revealed.add(recipe);
                }
                next.add(recipe);
            }
            List<TradeRecipe> hidden = new ArrayList<>();
            for (TradeRecipe recipe : shown) {
                if (!next.contains(recipe)) {
                    hidden.add(recipe);
                }
            }
            IRecipeManager manager = current.getRecipeManager();
            if (!hidden.isEmpty()) {
                manager.hideRecipes(TRADES, hidden);
            }
            if (!revealed.isEmpty()) {
                manager.unhideRecipes(TRADES, revealed);
            }
            if (!added.isEmpty()) {
                manager.addRecipes(TRADES, added);
            }
            shown = next;
        } catch (RuntimeException e) {
            LoggerFactory.getLogger("Talkbox").error("Talkbox could not update JEI trade recipes", e);
        }
    }

    private static List<TradeEntry> snapshot() {
        ClientTradeCatalog catalog = TradeEntry.catalog();
        shownRevision = catalog == null ? -1L : catalog.revision();
        return TradeEntry.all();
    }
}
