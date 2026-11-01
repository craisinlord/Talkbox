package com.craisinlord.talkbox.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

@JeiPlugin
public final class TalkboxJeiPlugin implements IModPlugin {
    private static final Identifier UID = Identifier.fromNamespaceAndPath("talkbox", "jei");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new TradeRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        TradeJeiRecipes.register(registration);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        TradeJeiRecipes.runtimeAvailable(runtime);
    }

    @Override
    public void onRuntimeUnavailable() {
        TradeJeiRecipes.runtimeUnavailable();
    }
}
