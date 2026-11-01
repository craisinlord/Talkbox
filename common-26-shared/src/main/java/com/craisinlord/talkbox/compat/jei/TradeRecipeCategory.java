package com.craisinlord.talkbox.compat.jei;

import com.craisinlord.talkbox.compat.trade.CatalogStacks;
import com.craisinlord.talkbox.compat.trade.TradeEntry;
import com.craisinlord.talkbox.core.trade.net.CatalogOffer;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class TradeRecipeCategory implements IRecipeCategory<TradeJeiRecipes.TradeRecipe> {
    static final int WIDTH = 162;
    static final int HEIGHT = 76;
    static final int SLOT_TOP = 14;
    static final int COST_LEFT = 1;
    static final int ARROW_LEFT = 58;
    static final int RESULT_LEFT = 86;
    static final int RESULT_COLUMNS = 4;
    static final int TEXT_TOP = 52;
    static final int LINE_HEIGHT = 10;
    static final int TITLE_COLOR = 0xFF404040;
    static final int COST_COLOR = 0xFFA03030;
    static final int RESULT_COLOR = 0xFF307030;
    private final IDrawable icon;
    private final IDrawableStatic arrow;
    private final IDrawableStatic slot;

    TradeRecipeCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemStack(new ItemStack(Items.EMERALD));
        this.arrow = helper.getRecipeArrow();
        this.slot = helper.getSlotDrawable();
    }

    @Override
    public IRecipeType<TradeJeiRecipes.TradeRecipe> getRecipeType() {
        return TradeJeiRecipes.TRADES;
    }

    @Override
    public Component getTitle() {
        return CatalogStacks.categoryName();
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, TradeJeiRecipes.TradeRecipe recipe, IFocusGroup focuses) {
        CatalogOffer offer = recipe.entry().offer();
        int costs = 0;
        for (CostLine cost : offer.costs()) {
            List<ItemStack> stacks = CatalogStacks.cost(cost);
            if (!cost.isCurrency()) {
                builder.addSlot(RecipeIngredientRole.INPUT, COST_LEFT + costs * 18 + 1, SLOT_TOP + 1)
                        .addItemStacks(stacks);
                costs++;
            }
        }
        int results = 0;
        for (ResultLine result : offer.results()) {
            ItemStack stack = CatalogStacks.result(result);
            if (!result.isCurrency()) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, RESULT_LEFT + results % RESULT_COLUMNS * 18 + 1,
                                SLOT_TOP + results / RESULT_COLUMNS * 18 + 1)
                        .addItemStacks(stack.isEmpty() ? List.of() : List.of(stack));
                results++;
            }
        }
    }

    @Override
    public void draw(TradeJeiRecipes.TradeRecipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        graphics.text(font, clip(font, CatalogStacks.title(recipe.entry().table()).getString(), WIDTH - 2), 1, 2, TITLE_COLOR, false);
        arrow.draw(graphics, ARROW_LEFT, SLOT_TOP + 1);
        CatalogOffer offer = recipe.entry().offer();
        int costs = (int) offer.costs().stream().filter(cost -> !cost.isCurrency()).count();
        for (int i = 0; i < costs; i++) {
            slot.draw(graphics, COST_LEFT + i * 18, SLOT_TOP);
        }
        int results = (int) offer.results().stream().filter(result -> !result.isCurrency()).count();
        for (int i = 0; i < results; i++) {
            slot.draw(graphics, RESULT_LEFT + i % RESULT_COLUMNS * 18, SLOT_TOP + i / RESULT_COLUMNS * 18);
        }
        List<Line> lines = lines(recipe.entry().offer());
        for (Line line : lines) {
            graphics.text(font, clip(font, line.text().getString(), line.width()), line.x(), line.y(), line.color(), false);
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, TradeJeiRecipes.TradeRecipe recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
        TradeEntry entry = recipe.entry();
        if (mouseY >= 0 && mouseY < SLOT_TOP - 2) {
            tooltip.add(CatalogStacks.title(entry.table()));
            CatalogOffer offer = entry.offer();
            if (offer.description() != null) {
                tooltip.add(CatalogStacks.text(offer.description(), offer.descriptionKey()));
            }
            return;
        }
        for (Line line : lines(entry.offer())) {
            if (mouseX >= line.x() && mouseX < line.x() + line.width() && mouseY >= line.y() - 1 && mouseY < line.y() + LINE_HEIGHT - 1) {
                tooltip.add(line.text());
                return;
            }
        }
    }

    static List<Line> lines(CatalogOffer offer) {
        List<Line> lines = new ArrayList<>();
        int costY = TEXT_TOP;
        int resultY = TEXT_TOP;
        if (offer.results().stream().filter(r -> !r.isCurrency()).count() > RESULT_COLUMNS) {
            resultY += 18;
        }
        for (CostLine cost : offer.costs()) {
            if (cost.isCurrency() && costY <= HEIGHT - LINE_HEIGHT) {
                lines.add(new Line(CatalogStacks.currencyCost(cost), COST_LEFT, costY, RESULT_LEFT - COST_LEFT - 4, COST_COLOR));
                costY += LINE_HEIGHT;
            }
        }
        for (ResultLine result : offer.results()) {
            if (result.isCurrency() && resultY <= HEIGHT - LINE_HEIGHT) {
                lines.add(new Line(CatalogStacks.currencyResult(result), RESULT_LEFT, resultY, WIDTH - RESULT_LEFT - 1, RESULT_COLOR));
                resultY += LINE_HEIGHT;
            }
        }
        return lines;
    }

    static String clip(Font font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "...";
    }

    record Line(Component text, int x, int y, int width, int color) {}
}
