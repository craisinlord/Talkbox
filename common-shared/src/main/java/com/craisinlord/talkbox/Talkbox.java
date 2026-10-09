package com.craisinlord.talkbox;

import com.craisinlord.talkbox.compat.McIntegrations;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.core.config.PackConfigLoader;
import com.craisinlord.talkbox.core.server.hooks.CoreServerHooks;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.LoaderPlatform;
import com.craisinlord.talkbox.mc.Slf4jTbLog;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.core.server.hooks.ServerHooks;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Talkbox {
    public static final String MOD_ID = "talkbox";
    public static final String MOD_NAME = "Talkbox";
    public static final String MOD_VERSION = TalkboxBuildVersion.VALUE;
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);
    public static final String CONFIG_FOLDER = "talkbox";
    public static final String CONFIG_FILE = "talkbox.json";

    private static TalkboxRuntime runtime;

    private Talkbox() {}

    public static synchronized void init(LoaderPlatform loader) {
        if (runtime != null) {
            return;
        }
        LOGGER.info("{} {} initializing on {}", MOD_NAME, MOD_VERSION, loader.loaderName());
        TbLog log = new Slf4jTbLog(LOGGER);
        Path configFile = loader.configDirectory().resolve(CONFIG_FOLDER).resolve(CONFIG_FILE);
        PackConfigLoader.Result config = PackConfigLoader.load(configFile);
        config.warnings().forEach(log::warn);
        TalkboxBootstrap.init();
        Integrations.GLOBAL.load(McIntegrations.SERVER, loader::isModLoaded, log);
        TalkboxRuntime created = new TalkboxRuntime(loader, log, config.config());
        created.installHooks(new CoreServerHooks(MOD_VERSION,
                (player, reason) -> created.platform().ifPresent(platform -> platform.disconnect(player, reason))));
        runtime = created;
    }

    public static void freeze() {
        if (!TalkboxBootstrap.isFrozen()) {
            TalkboxBootstrap.freeze();
            LOGGER.info("{} registries frozen", MOD_NAME);
        }
    }

    public static TalkboxRuntime runtime() {
        TalkboxRuntime current = runtime;
        if (current == null) {
            throw new IllegalStateException("Talkbox.init has not run yet");
        }
        return current;
    }

    public static boolean isInitialized() {
        return runtime != null;
    }

    public static void installHooks(ServerHooks hooks) {
        runtime().installHooks(hooks);
    }
}
