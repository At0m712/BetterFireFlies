package com.atom.firefly.fabric.client;

import com.atom.firefly.config.FireflyConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

public class FireflyCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {

        dispatcher.register(ClientCommandManager.literal("fireflylight")
                .executes(context -> {
                    FireflyConfig config = FireflyConfig.get();
                    config.enableDynamicLight = !config.enableDynamicLight;
                    FireflyConfig.save();

                    String key = config.enableDynamicLight ? "command.firefly.light.enabled" : "command.firefly.light.disabled";
                    context.getSource().sendFeedback(
                            Component.literal("§e[FireFly] §f").append(Component.translatable(key))
                    );
                    return 1;
                })
        );

        dispatcher.register(ClientCommandManager.literal("fireflyparticles")
                .executes(context -> {
                    FireflyConfig config = FireflyConfig.get();
                    config.enableParticles = !config.enableParticles;
                    FireflyConfig.save();

                    String key = config.enableParticles ? "command.firefly.particles.enabled" : "command.firefly.particles.disabled";
                    context.getSource().sendFeedback(
                            Component.literal("§e[FireFly] §f").append(Component.translatable(key))
                    );
                    return 1;
                })
        );

        dispatcher.register(ClientCommandManager.literal("fireflypulse")
                .then(ClientCommandManager.argument("speed", FloatArgumentType.floatArg(0.0F, 5.0F))
                        .executes(context -> {
                            float speed = FloatArgumentType.getFloat(context, "speed");
                            FireflyConfig config = FireflyConfig.get();
                            config.pulseSpeed = speed;
                            FireflyConfig.save();

                            context.getSource().sendFeedback(
                                    Component.literal("§e[FireFly] §f")
                                            .append(Component.translatable("command.firefly.pulse.set", String.format("%.1f", speed)))
                            );
                            return 1;
                        }))
        );

        dispatcher.register(ClientCommandManager.literal("fireflymax")
                .then(ClientCommandManager.argument("count", IntegerArgumentType.integer(1, 200))
                        .executes(context -> {
                            int count = IntegerArgumentType.getInteger(context, "count");
                            FireflyConfig config = FireflyConfig.get();
                            config.maxFireflies = count;
                            FireflyConfig.save();

                            context.getSource().sendFeedback(
                                    Component.literal("§e[FireFly] §f")
                                            .append(Component.translatable("command.firefly.max.set", count))
                            );
                            return 1;
                        }))
        );
    }
}
