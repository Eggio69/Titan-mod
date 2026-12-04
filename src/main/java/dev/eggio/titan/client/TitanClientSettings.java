package dev.eggio.titan.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Persistent client-side preview, tutorial and ability settings. */
public final class TitanClientSettings {
    private static float avatarScale = 3.0F;
    private static String activeAbility = "cleave";
    private static String gameMode = "normal";
    private static boolean hintsEnabled = true;
    private static boolean tutorialCompleted;
    private static boolean playerHighlights;
    private static boolean sniperScope;
    private static String shieldMode = "off";
    private static int menuScalePercent = 100;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("titan-client.properties");

    private TitanClientSettings() {}

    public static void load() {
        Properties p = new Properties();
        if (Files.exists(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                p.load(in);
                avatarScale = clamp(Float.parseFloat(p.getProperty("avatarScale", "3.0")));
                setActiveAbility(p.getProperty("activeAbility", "cleave"));
                setGameMode("normal");
                hintsEnabled = Boolean.parseBoolean(p.getProperty("hintsEnabled", "true"));
                tutorialCompleted = Boolean.parseBoolean(p.getProperty("tutorialCompleted", "false"));
                playerHighlights = Boolean.parseBoolean(p.getProperty("playerHighlights", "false"));
                sniperScope = Boolean.parseBoolean(p.getProperty("sniperScope", "false"));
                setShieldMode(p.getProperty("shieldMode", "off"));
                setMenuScalePercent(Integer.parseInt(p.getProperty("menuScalePercent", "100")));
            } catch (Exception ignored) {
                avatarScale = 3.0F;
                activeAbility = "shockwave";
                hintsEnabled = true;
                tutorialCompleted = false;
            }
        }
    }

    private static void save() {
        Properties p = new Properties();
        p.setProperty("avatarScale", Float.toString(avatarScale));
        p.setProperty("activeAbility", activeAbility);
        p.setProperty("gameMode", gameMode);
        p.setProperty("hintsEnabled", Boolean.toString(hintsEnabled));
        p.setProperty("tutorialCompleted", Boolean.toString(tutorialCompleted));
        p.setProperty("playerHighlights", Boolean.toString(playerHighlights));
        p.setProperty("sniperScope", Boolean.toString(sniperScope));
        p.setProperty("shieldMode", shieldMode);
        p.setProperty("menuScalePercent", Integer.toString(menuScalePercent));
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "Titan client settings");
            }
        } catch (Exception ignored) {
            // Keep the current session usable if the config directory is read-only.
        }
    }

    private static float clamp(float value) {
        return Math.max(0.5F, Math.min(8.0F, value));
    }

    public static float getHeadScale() { return avatarScale; }
    public static float getHandScale() { return Math.max(0.25F, avatarScale * 0.45F); }
    public static void setAvatarScale(float value) {
        avatarScale = clamp(value);
        save();
    }

    public static String getActiveAbility() { return activeAbility; }
    public static String getGameMode() { return gameMode; }
    public static void setGameMode(String value) { if (java.util.Set.of("normal", "classic", "sukuna").contains(value)) { gameMode = value; save(); } }
    public static void setActiveAbility(String value) {
        if (java.util.Set.of("shockwave", "pull", "burst", "slam", "repulse", "drill", "quake", "crush", "cleave", "dismantle", "spiderweb", "world_cut", "sniper", "hammer").contains(value)) {
            activeAbility = value;
            save();
        }
    }

    public static boolean arePlayerHighlightsEnabled() { return playerHighlights; }
    public static void setPlayerHighlightsEnabled(boolean value) { playerHighlights = value; save(); }
    public static boolean isSniperScopeEnabled() { return sniperScope; }
    public static void setSniperScopeEnabled(boolean value) { sniperScope = value; save(); }

    public static String getShieldMode() { return shieldMode; }
    public static void setShieldMode(String value) {
        if (java.util.Set.of("off", "all", "mace").contains(value)) {
            shieldMode = value;
            save();
        }
    }

    public static int getMenuScalePercent() { return menuScalePercent; }
    public static void setMenuScalePercent(int value) {
        menuScalePercent = Math.max(70, Math.min(140, (value / 10) * 10));
        save();
    }

    public static boolean areHintsEnabled() { return hintsEnabled; }
    public static void setHintsEnabled(boolean value) {
        hintsEnabled = value;
        if (!value) tutorialCompleted = true;
        save();
    }

    public static boolean isTutorialCompleted() { return tutorialCompleted; }
    public static void setTutorialCompleted(boolean value) {
        tutorialCompleted = value;
        save();
    }
}