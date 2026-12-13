package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.ParseContext;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

@EventBusSubscriber(modid = Talkbox.MOD_ID)
public final class SmokeRegistration {
    private SmokeRegistration() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("smoke_environment"), new SmokeEnvironment());
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 40, 0, true, Rotation.NONE);
        event.registerTest(id("runtime_initialized"), testData -> new SmokeTestInstance(testData, SmokeRegistration::runtimeInitialized), data);
        event.registerTest(id("commands_registered"), testData -> new SmokeTestInstance(testData, SmokeRegistration::commandsRegistered), data);
        event.registerTest(id("npc_entity_registered"), testData -> new SmokeTestInstance(testData, SmokeRegistration::npcEntityRegistered), data);
    }

    private static void runtimeInitialized(GameTestHelper helper) {
        helper.assertTrue(Talkbox.isInitialized(), "Talkbox runtime was not initialized");
        helper.assertTrue(Talkbox.runtime().server().isPresent(), "Talkbox runtime is not attached to a server");
        helper.succeed();
    }

    private static void commandsRegistered(GameTestHelper helper) {
        var result = helper.getLevel().getServer().getCommands().parseBox()
                .parse("talkbox integrations", ParseContext.of(helper.getLevel().getServer().createCommandSourceStack()));
        helper.assertTrue(!result.isEmpty(), "Talkbox command tree could not parse the integrations command");
        helper.succeed();
    }

    private static void npcEntityRegistered(GameTestHelper helper) {
        var type = TalkboxObjects.npcEntityType();
        helper.assertTrue(type == BuiltInRegistries.ENTITY_TYPE.getValue(id("npc")), "Talkbox NPC entity registry entry was not bound");
        TalkboxNpcEntity npc = helper.spawn(type, 1.5f, 2.0f, 1.5f);
        helper.assertTrue(npc.getType() == type, "Talkbox NPC entity did not spawn with its registered type");
        helper.succeed();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Talkbox.MOD_ID, path);
    }

    private static final class SmokeEnvironment implements TestEnvironmentDefinition<Object> {
        @Override
        public Object setup(net.minecraft.server.level.ServerLevel level) {
            return this;
        }

        @Override
        public void teardown(net.minecraft.server.level.ServerLevel level, Object data) {}

        @Override
        public com.mojang.serialization.MapCodec<? extends TestEnvironmentDefinition<Object>> codec() {
            return com.mojang.serialization.MapCodec.unit(this);
        }
    }

    private static final class SmokeTestInstance extends GameTestInstance {
        private final Consumer<GameTestHelper> test;

        private SmokeTestInstance(TestData<Holder<TestEnvironmentDefinition<?>>> data, Consumer<GameTestHelper> test) {
            super(data);
            this.test = test;
        }

        @Override
        public void run(GameTestHelper helper) {
            test.accept(helper);
        }

        @Override
        public com.mojang.serialization.MapCodec<? extends GameTestInstance> codec() {
            return com.mojang.serialization.MapCodec.unit(this);
        }

        @Override
        protected net.minecraft.network.chat.MutableComponent typeDescription() {
            return net.minecraft.network.chat.Component.literal("Talkbox smoke test");
        }
    }
}
