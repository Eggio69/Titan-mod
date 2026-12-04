package dev.eggio.titan;

import dev.eggio.titan.command.TitanCommands;
import dev.eggio.titan.config.TitanConfig;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TitanMod implements ModInitializer {
    public static final String MOD_ID = "titan_mod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        TitanConfig.load();
        TitanCommands.register();
        TitanServer.register();
        LOGGER.info("Titan Mod initialized: server-side Vivecraft pose and impact pipeline enabled.");
    }
}
