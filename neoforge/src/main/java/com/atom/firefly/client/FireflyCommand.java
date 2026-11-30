package com.atom.firefly.client;

import com.atom.firefly.config.FireflyConfig;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

public class FireflyCommand {

    public static void register(RegisterClientCommandsEvent event) {

        event.getDispatcher().register(Commands.literal("fireflylight")
                .executes(context -> {
                    FireflyConfig config = FireflyConfig.get();
                    config.enableDynamicLight = !config.enableDynamicLight;
                    FireflyConfig.save();

                    String key = config.enableDynamicLight ? "command.firefly.light.enabled" : "command.firefly.light.disabled";
                    context.getSource().sendSystemMessage(
                            Component.literal("§e[FireFly] §f").append(Component.translatable(key))
                    );
                    return 1;
                })
        );

        event.getDispatcher().register(Commands.literal("fireflyparticles")
                .executes(context -> {
                    FireflyConfig config = FireflyConfig.get();
                    config.enableParticles = !config.enableParticles;
                    FireflyConfig.save();

                    String key = config.enableParticles ? "command.firefly.particles.enabled" : "command.firefly.particles.disabled";
                    context.getSource().sendSystemMessage(
                            Component.literal("§e[FireFly] §f").append(Component.translatable(key))
                    );
                    return 1;
                })
        );

        event.getDispatcher().register(Commands.literal("fireflypulse")
                .then(Commands.argument("speed", FloatArgumentType.floatArg(0.0F, 5.0F))
                        .executes(context -> {
                            float speed = FloatArgumentType.getFloat(context, "speed");
                            FireflyConfig config = FireflyConfig.get();
                            config.pulseSpeed = speed;
                            FireflyConfig.save();

                            context.getSource().sendSystemMessage(
                                    Component.literal("§e[FireFly] §f")
                                            .append(Component.translatable("command.firefly.pulse.set", String.format("%.1f", speed)))
                            );
                            return 1;
                        }))
        );

        event.getDispatcher().register(Commands.literal("fireflymax")
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 200))
                        .executes(context -> {
                            int count = IntegerArgumentType.getInteger(context, "count");
                            FireflyConfig config = FireflyConfig.get();
                            config.maxFireflies = count;
                            FireflyConfig.save();

                            context.getSource().sendSystemMessage(
                                    Component.literal("§e[FireFly] §f")
                                            .append(Component.translatable("command.firefly.max.set", count))
                            );
                            return 1;
                        }))
        );
    }
}
