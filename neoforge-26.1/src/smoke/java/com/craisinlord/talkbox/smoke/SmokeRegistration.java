package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.Talkbox;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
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
        register(event, "ridden_dragons_spare_the_ground", DragonGameTests::riddenDragonsSpareTheGround);
        register(event, "ridden_dragons_hit_in_their_own_rhythm", DragonGameTests::riddenDragonsHitInTheirOwnRhythm);
    }

    private static void register(RegisterGameTestsEvent event, String name, Consumer<GameTestHelper> test) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id(name), new SmokeEnvironment());
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 200, 0, true, Rotation.NONE);
        event.registerTest(id(name), testData -> new SmokeTestInstance(testData, test), data);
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
