package dev.eggio.titan.client;

import net.fabricmc.api.ClientModInitializer;
import dev.eggio.titan.TitanMod;

public final class TitanModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        TitanMod.LOGGER.info("Titan Mod client initialized.");
    }
}
