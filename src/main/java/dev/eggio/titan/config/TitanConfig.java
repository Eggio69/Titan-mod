package dev.eggio.titan.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.eggio.titan.TitanMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent server configuration. Values are clamped before being used. */
public final class TitanConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Path.of("config", "titan-mod.json");
    private static TitanConfig INSTANCE;

    public boolean enabled = true;
    public int permissionLevel = 2;
    public double avatarScale = 3.0;
    public double headScale = 3.0;
    public double handScale = 1.35;
    public int blockRadius = 2;
    public double impactThreshold = 0.82;
    public double knockbackStrength = 2.4;
    public double verticalKnockback = 0.45;
    public String activeAbility = "cleave";
    public String gameMode = "normal";
    public int impactCooldownTicks = 12;
    public boolean breakBlocks = true;
    public boolean launchPlayers = true;
    public boolean protectBlockEntities = true;
    public boolean requireLineOfSight = false;

    private TitanConfig() {
    }

    public static TitanConfig get() {
        if (INSTANCE == null) {
            load();
        }
        return INSTANCE;
    }

    public static synchronized void load() {
        try {
            Files.createDirectories(FILE.getParent());
            if (Files.exists(FILE)) {
                TitanConfig loaded = GSON.fromJson(Files.readString(FILE), TitanConfig.class);
                INSTANCE = loaded == null ? new TitanConfig() : loaded;
            } else {
                INSTANCE = new TitanConfig();
            }
            INSTANCE.sanitize();
            save();
            TitanMod.LOGGER.info("Loaded Titan Mod configuration from {}", FILE);
        } catch (Exception exception) {
            INSTANCE = new TitanConfig();
            TitanMod.LOGGER.error("Could not load Titan Mod config; using defaults", exception);
        }
    }

    public static synchronized void save() {
        if (INSTANCE == null) return;
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(INSTANCE));
        } catch (IOException exception) {
            TitanMod.LOGGER.error("Could not save Titan Mod config", exception);
        }
    }

    public void sanitize() {
        permissionLevel = clamp(permissionLevel, 0, 4);
        avatarScale = clamp(avatarScale, 0.5, 8.0);
        headScale = clamp(headScale, 0.5, 8.0);
        handScale = clamp(handScale, 0.25, 4.0);
        blockRadius = clamp(blockRadius, 0, 8);
        impactThreshold = clamp(impactThreshold, 0.15, 4.0);
        knockbackStrength = clamp(knockbackStrength, 0.0, 8.0);
        verticalKnockback = clamp(verticalKnockback, 0.0, 3.0);
        impactCooldownTicks = clamp(impactCooldownTicks, 1, 200);
        if (!java.util.Set.of("shockwave", "pull", "burst", "slam", "repulse", "drill", "quake", "crush", "cleave", "dismantle", "spiderweb", "world_cut", "sniper", "hammer").contains(activeAbility)) activeAbility = "cleave";
        if (!java.util.Set.of("normal", "classic", "sukuna").contains(gameMode)) gameMode = "normal";
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }
}
