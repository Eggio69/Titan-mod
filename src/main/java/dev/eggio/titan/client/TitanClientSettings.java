package dev.eggio.titan.client;

/** Client-side preview settings. The server remains authoritative for world interactions. */
public final class TitanClientSettings {
    private static float avatarScale = 3.0F;
    private static String activeAbility = "shockwave";

    private TitanClientSettings() {}

    public static float getHeadScale() {
        return avatarScale;
    }

    public static float getHandScale() {
        return Math.max(0.25F, avatarScale * 0.45F);
    }

    public static void setAvatarScale(float value) {
        avatarScale = Math.max(0.5F, Math.min(8.0F, value));
    }

    public static String getActiveAbility() {
        return activeAbility;
    }

    public static void setActiveAbility(String value) {
        if (java.util.Set.of("shockwave", "pull", "burst", "slam").contains(value)) {
            activeAbility = value;
        }
    }
}