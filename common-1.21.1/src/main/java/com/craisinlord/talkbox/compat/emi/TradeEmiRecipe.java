package com.craisinlord.talkbox.compat.emi;

import com.craisinlord.talkbox.compat.trade.CatalogStacks;
import com.craisinlord.talkbox.compat.trade.TradeEntry;
import com.craisinlord.talkbox.core.trade.net.CatalogOffer;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

final class TradeEmiRecipe extends BasicEmiRecipe {
    private static final int WIDTH = 162;
    private static final int HEIGHT = 76;
    private static final int SLOT_TOP = 12;
    private static final int RESULT_LEFT = 86;
    private static final int RESULT_COLUMNS = 4;
    private static final int TEXT_TOP = 50;
    private static final int LINE_HEIGHT = 10;
    private static final int TITLE_COLOR = 0x404040;
    private static final int COST_COLOR = 0xA03030;
    private static final int RESULT_COLOR = 0x307030;
    private final TradeEntry entry;
    private final List<EmiIngredient> costSlots = new ArrayList<>();
    private final List<EmiStack> resultSlots = new ArrayList<>();

    TradeEmiRecipe(TradeEntry entry) {
        super(TalkboxEmiPlugin.TRADES, ResourceLocation.fromNamespaceAndPath("talkbox", entry.path()), WIDTH, HEIGHT);
        this.entry = entry;
        CatalogOffer offer = entry.offer();
        for (CostLine cost : offer.costs()) {
            if (!cost.isCurrency()) {
                List<EmiStack> stacks = new ArrayList<>();
                for (ItemStack stack : CatalogStacks.cost(cost)) {
                    stacks.add(EmiStack.of(stack));
                }
                EmiIngredient ingredient = EmiIngredient.of(stacks);
                costSlots.add(ingredient);
                inputs.add(ingredient);
            }
        }
        for (ResultLine result : offer.results()) {
            if (!result.isCurrency()) {
                ItemStack stack = CatalogStacks.result(result);
                EmiStack emi = stack.isEmpty() ? EmiStack.EMPTY : EmiStack.of(stack);
                resultSlots.add(emi);
                if (!emi.isEmpty()) {
                    outputs.add(emi);
                }
            }
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        Font font = Minecraft.getInstance().font;
        Component title = CatalogStacks.title(entry.table());
        widgets.addText(Component.literal(clip(font, title.getString(), WIDTH - 2)), 1, 1, TITLE_COLOR, false);
        List<Component> header = new ArrayList<>();
        header.add(title);
        CatalogOffer offer = entry.offer();
        if (offer.description() != null) {
            header.add(CatalogStacks.text(offer.description(), offer.descriptionKey()));
        }
        widgets.addTooltipText(header, 0, 0, WIDTH, SLOT_TOP - 2);
        for (int i = 0; i < costSlots.size(); i++) {
            widgets.addSlot(costSlots.get(i), 1 + i * 18, SLOT_TOP);
        }
        widgets.addTexture(EmiTexture.EMPTY_ARROW, 58, SLOT_TOP + 1);
        for (int i = 0; i < resultSlots.size(); i++) {
            widgets.addSlot(resultSlots.get(i), RESULT_LEFT + i % RESULT_COLUMNS * 18, SLOT_TOP + i / RESULT_COLUMNS * 18).recipeContext(this);
        }
        int costY = TEXT_TOP;
        int resultY = resultSlots.size() > RESULT_COLUMNS ? TEXT_TOP + 18 : TEXT_TOP;
        for (CostLine cost : offer.costs()) {
            if (cost.isCurrency() && costY <= HEIGHT - LINE_HEIGHT) {
                text(widgets, font, CatalogStacks.currencyCost(cost), 1, costY, RESULT_LEFT - 5, COST_COLOR);
                costY += LINE_HEIGHT;
            }
        }
        for (ResultLine result : offer.results()) {
            if (result.isCurrency() && resultY <= HEIGHT - LINE_HEIGHT) {
                text(widgets, font, CatalogStacks.currencyResult(result), RESULT_LEFT, resultY, WIDTH - RESULT_LEFT - 1, RESULT_COLOR);
                resultY += LINE_HEIGHT;
            }
        }
    }

    private static void text(WidgetHolder widgets, Font font, Component text, int x, int y, int width, int color) {
        widgets.addText(Component.literal(clip(font, text.getString(), width)), x, y, color, false);
        widgets.addTooltipText(List.of(text), x, y - 1, width, LINE_HEIGHT);
    }

    private static String clip(Font font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "...";
    }
}
