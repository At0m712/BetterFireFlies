package com.atom.firefly.fabric;

import com.atom.firefly.client.FireflyJarParticle;
import com.atom.firefly.client.FireflyModel;
import com.atom.firefly.client.FireflyRenderer;
import com.atom.firefly.client.FireflySpawner;
import com.atom.firefly.config.FireflyConfig;
import com.atom.firefly.network.CatchFireflyPayload;
import com.atom.firefly.platform.Services;
import com.atom.firefly.world.FireflyEntity;
import com.atom.firefly.world.FireflyJarBlock;
import com.atom.firefly.world.FireflyVariant;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

public class FireflyFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(FireflyModel.LAYER_LOCATION, FireflyModel::createBodyLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FireflyFabric.FIREFLY, FireflyRenderer::new);
        ParticleProviderRegistry.getInstance().register(FireflyFabric.FIREFLY_PARTICLE, FireflyJarParticle.Provider::new);

        FireflyJarBlock.onJarReleaseClient = this::onJarRelease;

        ClientTickEvents.END_CLIENT_TICK.register(client ->
                FireflySpawner.trySpawn(client, FireflyFabric.FIREFLY)
        );

        UseEntityCallback.EVENT.register(this::onUseEntity);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                registerCommands(dispatcher)
        );
    }

    private void onJarRelease(Level level, BlockPos pos) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }

        RandomSource random = clientLevel.getRandom();
        FireflyVariant variant = FireflyVariant.fromBiome(clientLevel.getBiome(pos));
        int count = 3 + random.nextInt(3);

        for (int i = 0; i < count; i++) {
            double fx = pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.6D;
            double fy = pos.getY() + 0.6D + random.nextDouble() * 0.5D;
            double fz = pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.6D;
            FireflySpawner.spawnFirefly(clientLevel, FireflyFabric.FIREFLY, fx, fy, fz, variant);
        }
    }

    private InteractionResult onUseEntity(
            Player player,
            Level level,
            InteractionHand hand,
            Entity entity,
            EntityHitResult hitResult
    ) {
        if (!level.isClientSide() || !(entity instanceof FireflyEntity firefly)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.GLASS_BOTTLE)) {
            return InteractionResult.PASS;
        }

        if (player.getCooldowns().isOnCooldown(held)) {
            return InteractionResult.CONSUME;
        }

        // Graceful fallback when connected to a vanilla server without the mod installed.
        if (!ClientPlayNetworking.canSend(CatchFireflyPayload.TYPE)) {
            player.sendOverlayMessage(Component.translatable("chat.firefly.server_required"));
            return InteractionResult.CONSUME;
        }

        player.getCooldowns().addCooldown(held, 10);
        player.playSound(SoundEvents.BOTTLE_FILL, 1.0F, 1.0F);

        RandomSource random = level.getRandom();
        for (int i = 0; i < 8; i++) {
            double px = firefly.getX() + (random.nextDouble() - 0.5D) * 0.3D;
            double py = firefly.getY() + (random.nextDouble() - 0.5D) * 0.3D;
            double pz = firefly.getZ() + (random.nextDouble() - 0.5D) * 0.3D;
            level.addParticle(ParticleTypes.GLOW, px, py, pz, 0.0D, 0.0D, 0.0D);
        }

        firefly.discard();
        Services.PLATFORM.sendToServer(new CatchFireflyPayload(hand == InteractionHand.MAIN_HAND));
        return InteractionResult.SUCCESS;
    }

    private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("firefly")
                .then(ClientCommands.literal("light").executes(ctx -> {
                    FireflyConfig config = FireflyConfig.get();
                    config.enableDynamicLight = !config.enableDynamicLight;
                    FireflyConfig.save();
                    String status = config.enableDynamicLight ? "§aON" : "§cOFF";
                    ctx.getSource().sendFeedback(Component.literal("§e[FireFly] §fDynamic Light: " + status));
                    return 1;
                }))
                .then(ClientCommands.literal("particles").executes(ctx -> {
                    FireflyConfig config = FireflyConfig.get();
                    config.enableParticles = !config.enableParticles;
                    FireflyConfig.save();
                    String status = config.enableParticles ? "§aON" : "§cOFF";
                    ctx.getSource().sendFeedback(Component.literal("§e[FireFly] §fParticles: " + status));
                    return 1;
                }))
                .then(ClientCommands.literal("pulse")
                        .then(ClientCommands.argument("speed", FloatArgumentType.floatArg(0.0F, 5.0F))
                                .executes(ctx -> {
                                    float speed = FloatArgumentType.getFloat(ctx, "speed");
                                    FireflyConfig.get().pulseSpeed = speed;
                                    FireflyConfig.save();
                                    ctx.getSource().sendFeedback(Component.literal("§e[FireFly] §fPulse speed: §a" + speed));
                                    return 1;
                                })))
                .then(ClientCommands.literal("max")
                        .then(ClientCommands.argument("count", IntegerArgumentType.integer(1, 200))
                                .executes(ctx -> {
                                    int count = IntegerArgumentType.getInteger(ctx, "count");
                                    FireflyConfig.get().maxFireflies = count;
                                    FireflyConfig.save();
                                    ctx.getSource().sendFeedback(Component.literal("§e[FireFly] §fMax fireflies: §a" + count));
                                    return 1;
                                })))
        );
    }
}