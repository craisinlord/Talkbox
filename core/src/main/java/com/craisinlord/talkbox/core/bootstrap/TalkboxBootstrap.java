package com.craisinlord.talkbox.core.bootstrap;

import com.craisinlord.talkbox.core.battle.load.BattleCategoryLoader;
import com.craisinlord.talkbox.core.battle.logic.BattleLogic;
import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.bark.load.BarkCategoryLoader;
import com.craisinlord.talkbox.core.behavior.logic.BehaviorLogic;
import com.craisinlord.talkbox.core.construct.logic.BuildLogic;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.integration.IntegrationLogic;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.CategoryLoaders;
import com.craisinlord.talkbox.core.load.ContentLoader;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.craisinlord.talkbox.core.load.lint.ContentLinter;
import com.craisinlord.talkbox.core.load.lint.LintLimits;
import com.craisinlord.talkbox.core.logic.builtin.BuiltinLogic;
import com.craisinlord.talkbox.core.markup.MarkupTags;
import com.craisinlord.talkbox.core.quest.logic.QuestLogic;
import com.craisinlord.talkbox.core.quest.objective.QuestObjectives;
import com.craisinlord.talkbox.core.relationship.load.FactionCategoryLoader;
import com.craisinlord.talkbox.core.relationship.load.RelationshipCategoryLoader;
import com.craisinlord.talkbox.core.relationship.logic.RelationshipLogic;
import com.craisinlord.talkbox.core.sequence.SequenceCategoryLoader;
import com.craisinlord.talkbox.core.trade.TradeCategoryLoader;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import com.craisinlord.talkbox.core.trigger.load.TriggerCategoryLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class TalkboxBootstrap {
    static final List<CategoryLoader<?>> CATEGORY_LOADERS = List.of(QuestCategoryLoader.INSTANCE, TradeCategoryLoader.INSTANCE,
            SequenceCategoryLoader.INSTANCE, BarkCategoryLoader.INSTANCE, TriggerCategoryLoader.INSTANCE, RelationshipCategoryLoader.INSTANCE,
            FactionCategoryLoader.INSTANCE, BattleCategoryLoader.INSTANCE);
    private static boolean initialized;
    private static boolean frozen;
    private static LoadMemo contentMemo = LoadMemo.NONE;

    private TalkboxBootstrap() {}

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        if (!TalkboxRegistries.CONDITIONS.isFrozen() && !TalkboxRegistries.ACTIONS.isFrozen()) {
            BuiltinLogic.registerAll();
            IntegrationLogic.registerAll();
            BehaviorLogic.registerAll();
            RelationshipLogic.registerAll();
            BattleLogic.registerAll();
            BuildLogic.registerAll();
        }
        if (!QuestObjectives.TYPES.isFrozen() && !TalkboxRegistries.CONDITIONS.isFrozen() && !TalkboxRegistries.ACTIONS.isFrozen()) {
            QuestLogic.registerAll();
        }
        if (!CategoryLoaders.GLOBAL.isFrozen()) {
            CATEGORY_LOADERS.forEach(CategoryLoaders.GLOBAL::registerIfMissing);
        }
        initialized = true;
    }

    public static synchronized void freeze() {
        init();
        if (frozen) {
            return;
        }
        TalkboxRegistries.freezeAll();
        AddonTypes.freeze();
        QuestObjectives.TYPES.freeze();
        CategoryLoaders.GLOBAL.freeze();
        CurrencyRegistry.GLOBAL.freeze();
        frozen = true;
        contentMemo = new LoadMemo();
    }

    public static synchronized boolean isInitialized() {
        return initialized;
    }

    public static synchronized boolean isFrozen() {
        return frozen;
    }

    public static synchronized LoadMemo contentMemo() {
        return contentMemo;
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static Runnable snapshot() {
            synchronized (TalkboxBootstrap.class) {
                boolean savedInitialized = initialized;
                boolean savedFrozen = frozen;
                List<Registry.Snapshot<?>> registries = new ArrayList<>(List.of(
                        Registry.TestAccess.snapshot(TalkboxRegistries.CONDITIONS),
                        Registry.TestAccess.snapshot(TalkboxRegistries.ACTIONS),
                        Registry.TestAccess.snapshot(QuestObjectives.TYPES)));
                for (Registry<?> registry : AddonTypes.all()) {
                    registries.add(Registry.TestAccess.snapshot(registry));
                }
                Runnable tags = MarkupTags.TestAccess.snapshot();
                Runnable loaders = CategoryLoaders.TestAccess.snapshot(CategoryLoaders.GLOBAL);
                Runnable currencies = CurrencyRegistry.TestAccess.snapshot(CurrencyRegistry.GLOBAL);
                return () -> {
                    synchronized (TalkboxBootstrap.class) {
                        registries.forEach(Registry.Snapshot::restore);
                        loaders.run();
                        currencies.run();
                        tags.run();
                        initialized = savedInitialized;
                        frozen = savedFrozen;
                        contentMemo = savedFrozen ? new LoadMemo() : LoadMemo.NONE;
                    }
                };
            }
        }
    }

    public static LintLimits lintLimits(PackConfig config) {
        Objects.requireNonNull(config, "config");
        PackConfig.Limits limits = config.limits();
        return new LintLimits(
                Math.max(1, limits.maxNodesPerDialogue()),
                LintLimits.DEFAULT.maxLinesPerNode(),
                Math.max(1, limits.maxChoices()));
    }

    public static ContentLinter linter(LintLimits limits) {
        return ContentLinter.builder()
                .textValidator(MarkupTextValidator.STRICT)
                .limits(Objects.requireNonNull(limits, "limits"))
                .build();
    }

    public static ContentLoader contentLoader(LintLimits limits) {
        init();
        return ContentLoader.builder()
                .categories(CategoryLoaders.GLOBAL)
                .linter(linter(limits))
                .build();
    }

    public static ContentLoader contentLoader(PackConfig config) {
        return contentLoader(lintLimits(config));
    }
}
