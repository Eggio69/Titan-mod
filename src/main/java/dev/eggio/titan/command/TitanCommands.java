package dev.eggio.titan.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.eggio.titan.config.TitanConfig;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.text.Text;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class TitanCommands {
    private TitanCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(literal("titan")
                        .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.fromLevel(2))))
                        .then(literal("mode").then(argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((context, builder) -> net.minecraft.command.CommandSource.suggestMatching(java.util.List.of("normal", "classic", "sukuna"), builder))
                                .executes(context -> {
                                    String mode = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "name");
                                    if (!java.util.Set.of("normal", "classic", "sukuna").contains(mode)) return 0;
                                    dev.eggio.titan.impact.HandImpactEngine.setMode(context.getSource().getPlayerOrThrow(), mode);
                                    context.getSource().sendFeedback(() -> Text.literal("Titan game mode: " + mode), true);
                                    return 1;
                                })))
                        .then(literal("shield").then(argument("mode", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((context, builder) -> net.minecraft.command.CommandSource.suggestMatching(java.util.List.of("off", "all", "mace"), builder))
                                .executes(context -> {
                                    String mode = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "mode");
                                    if (!java.util.Set.of("off", "all", "mace").contains(mode)) return 0;
                                    var player = context.getSource().getPlayerOrThrow();
                                    dev.eggio.titan.impact.HandImpactEngine.setShieldMode(player, mode);
                                    context.getSource().sendFeedback(() -> Text.literal("Titan shield: " + mode), true);
                                    return 1;
                                })))
                        .then(literal("flight").then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    var player = context.getSource().getPlayerOrThrow();
                                    boolean enabled = BoolArgumentType.getBool(context, "enabled");
                                    var abilities = player.getAbilities();
                                    abilities.allowFlying = enabled;
                                    abilities.flying = enabled;
                                    player.sendAbilitiesUpdate();
                                    context.getSource().sendFeedback(() -> Text.literal("Titan flight: " + enabled), true);
                                    return 1;
                                })))
                        .then(literal("trigger").then(argument("hand", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .then(argument("pressed", BoolArgumentType.bool()).executes(context -> {
                                    String hand = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "hand");
                                    if (!java.util.Set.of("left", "right").contains(hand)) return 0;
                                    dev.eggio.titan.impact.HandImpactEngine.setTrigger(context.getSource().getPlayerOrThrow(),
                                            hand.equals("left"), BoolArgumentType.getBool(context, "pressed"));
                                    return 1;
                                }))))
                        .then(literal("reload").executes(context -> {
                            TitanConfig.load();
                            context.getSource().sendFeedback(() ->
                                    Text.literal("Titan Mod config reloaded."), false);
                            return 1;
                        }))
                        .then(literal("enable").then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.enabled = BoolArgumentType.getBool(context, "enabled");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Titan Mod enabled: " + config.enabled), true);
                                    return 1;
                                })))
                        .then(literal("scale").then(argument("value", DoubleArgumentType.doubleArg(0.5, 8.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.avatarScale = DoubleArgumentType.getDouble(context, "value");
                                    config.headScale = config.avatarScale;
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Titan scale: " + config.avatarScale), true);
                                    return 1;
                                })))
                        .then(literal("headscale").then(argument("value", DoubleArgumentType.doubleArg(0.5, 8.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.headScale = DoubleArgumentType.getDouble(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Titan head scale: " + config.headScale), true);
                                    return 1;
                                })))
                        .then(literal("handscale").then(argument("value", DoubleArgumentType.doubleArg(0.25, 4.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.handScale = DoubleArgumentType.getDouble(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Titan hand scale: " + config.handScale), true);
                                    return 1;
                                })))
                        .then(literal("ability").then(argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((context, builder) -> net.minecraft.command.CommandSource.suggestMatching(
                                        java.util.List.of("shockwave", "pull", "burst", "slam", "repulse", "drill", "quake", "crush", "cleave", "dismantle", "spiderweb", "world_cut", "sniper", "hammer"), builder))
                                .executes(context -> {
                                    String ability = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "name");
                                    if (!java.util.Set.of("shockwave", "pull", "burst", "slam", "repulse", "drill", "quake", "crush", "cleave", "dismantle", "spiderweb", "world_cut", "sniper", "hammer").contains(ability)) {
                                        context.getSource().sendError(Text.literal("Abilities: shockwave, pull, burst, slam, repulse, drill, quake, crush, cleave, dismantle, spiderweb, world_cut, sniper, hammer"));
                                        return 0;
                                    }
                                    dev.eggio.titan.impact.HandImpactEngine.setAbility(context.getSource().getPlayerOrThrow(), ability);
                                    context.getSource().sendFeedback(() -> Text.literal("Titan ability: " + ability), true);
                                    return 1;
                                })))
                        .then(literal("radius").then(argument("value", IntegerArgumentType.integer(0, 8))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.blockRadius = IntegerArgumentType.getInteger(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Impact radius: " + config.blockRadius), true);
                                    return 1;
                                })))
                        .then(literal("force").then(argument("value", DoubleArgumentType.doubleArg(0.0, 8.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.knockbackStrength = DoubleArgumentType.getDouble(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Impact force: " + config.knockbackStrength), true);
                                    return 1;
                                })))
                        .then(literal("threshold").then(argument("value", DoubleArgumentType.doubleArg(0.15, 4.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.impactThreshold = DoubleArgumentType.getDouble(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Hand impact threshold: " + config.impactThreshold), true);
                                    return 1;
                                })))
                        .then(literal("breakblocks").then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.breakBlocks = BoolArgumentType.getBool(context, "enabled");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Titan block breaking: " + config.breakBlocks), true);
                                    return 1;
                                })))
                        .then(literal("launchplayers").then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.launchPlayers = BoolArgumentType.getBool(context, "enabled");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Titan player knockback: " + config.launchPlayers), true);
                                    return 1;
                                })))
                        .then(literal("protectblockentities").then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.protectBlockEntities = BoolArgumentType.getBool(context, "enabled");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            Text.literal("Protect block entities: " + config.protectBlockEntities), true);
                                    return 1;
                                })))
                ));
    }
}
