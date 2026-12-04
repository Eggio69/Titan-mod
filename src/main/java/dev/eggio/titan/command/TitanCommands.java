package dev.eggio.titan.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.eggio.titan.config.TitanConfig;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class TitanCommands {
    private TitanCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(literal("titan")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(literal("reload").executes(context -> {
                            TitanConfig.load();
                            context.getSource().sendFeedback(() ->
                                    net.minecraft.text.Text.literal("Titan Mod config reloaded."), false);
                            return 1;
                        }))
                        .then(literal("enable").then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.enabled = BoolArgumentType.getBool(context, "enabled");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            net.minecraft.text.Text.literal("Titan Mod enabled: " + config.enabled), true);
                                    return 1;
                                })))
                        .then(literal("scale").then(argument("value", DoubleArgumentType.doubleArg(0.5, 8.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.avatarScale = DoubleArgumentType.getDouble(context, "value");
                                    config.headScale = config.avatarScale;
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            net.minecraft.text.Text.literal("Titan scale: " + config.avatarScale), true);
                                    return 1;
                                })))
                        .then(literal("radius").then(argument("value", IntegerArgumentType.integer(0, 8))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.blockRadius = IntegerArgumentType.getInteger(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            net.minecraft.text.Text.literal("Impact radius: " + config.blockRadius), true);
                                    return 1;
                                })))
                        .then(literal("force").then(argument("value", DoubleArgumentType.doubleArg(0.0, 8.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.knockbackStrength = DoubleArgumentType.getDouble(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            net.minecraft.text.Text.literal("Impact force: " + config.knockbackStrength), true);
                                    return 1;
                                })))
                        .then(literal("threshold").then(argument("value", DoubleArgumentType.doubleArg(0.15, 4.0))
                                .executes(context -> {
                                    TitanConfig config = TitanConfig.get();
                                    config.impactThreshold = DoubleArgumentType.getDouble(context, "value");
                                    TitanConfig.save();
                                    context.getSource().sendFeedback(() ->
                                            net.minecraft.text.Text.literal("Hand impact threshold: " + config.impactThreshold), true);
                                    return 1;
                                }))
                        )));
    }
}
