package dev.eggio.titan;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TitanMod implements ModInitializer {
    public static final String MOD_ID = "titan_mod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Titan Mod initialized. Vivecraft integration is being prepared.");
    }
}
