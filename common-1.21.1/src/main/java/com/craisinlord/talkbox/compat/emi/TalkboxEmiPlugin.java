package com.craisinlord.talkbox.compat.emi;

import com.craisinlord.talkbox.compat.trade.CatalogStacks;
import com.craisinlord.talkbox.compat.trade.TradeEntry;
import com.craisinlord.talkbox.core.trade.client.ClientTradeCatalog;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

@EmiEntrypoint
public final class TalkboxEmiPlugin implements EmiPlugin {
    static final EmiRecipeCategory TRADES = new TradeCategory();
    private static final String RELOAD_MANAGER = "dev.emi.emi.runtime.EmiReloadManager";
    private static boolean listening;

    @Override
    public void register(EmiRegistry registry) {
        listen();
        registry.addCategory(TRADES);
        for (TradeEntry entry : TradeEntry.all()) {
            registry.addRecipe(new TradeEmiRecipe(entry));
        }
    }

    private static synchronized void listen() {
        if (listening) {
            return;
        }
        ClientTradeCatalog catalog = TradeEntry.catalog();
        if (catalog != null) {
            catalog.addListener(() -> Minecraft.getInstance().execute(TalkboxEmiPlugin::reload));
            listening = true;
        }
    }

    private static void reload() {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        try {
            Class.forName(RELOAD_MANAGER).getMethod("reload").invoke(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("Talkbox").warn("Talkbox could not reload EMI after the trade catalog changed: " + e);
        }
    }

    private static final class TradeCategory extends EmiRecipeCategory {
        private TradeCategory() {
            super(ResourceLocation.fromNamespaceAndPath("talkbox", "trades"), EmiStack.of(Items.EMERALD));
        }

        @Override
        public Component getName() {
            return CatalogStacks.categoryName();
        }
    }
}
