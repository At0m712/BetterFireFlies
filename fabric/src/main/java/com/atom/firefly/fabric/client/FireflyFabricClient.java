package com.atom.firefly.fabric.client;

import com.atom.firefly.block.FireflyJarBlock;
import com.atom.firefly.client.FireflyEntity;
import com.atom.firefly.client.FireflyModel;
import com.atom.firefly.client.FireflyRenderer;
import com.atom.firefly.client.FireflySpawner;
import com.atom.firefly.client.FireflyVariant;
import com.atom.firefly.fabric.FireflyFabric;
import com.atom.firefly.fabric.network.CatchFireflyPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class FireflyFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // 1. Enregistrement du modele de la luciole
        EntityModelLayerRegistry.registerModelLayer(FireflyModel.LAYER_LOCATION, FireflyModel::createBodyLayer);

        // 2. Rendu de l'entite luciole
        EntityRendererRegistry.register(FireflyFabric.FIREFLY_ENTITY, FireflyRenderer::new);

        // 3. Liberation de lucioles depuis un bocal pose (Shift + Clic droit)
        FireflyJarBlock.onJarReleaseClient = (level, pos) -> {
            if (level instanceof ClientLevel clientLevel) {
                FireflyVariant variant = FireflyVariant.fromBiome(clientLevel.getBiome(pos));
                int count = 3 + clientLevel.getRandom().nextInt(3);
                for (int i = 0; i < count; i++) {
                    double fx = pos.getX() + 0.5D + (clientLevel.getRandom().nextDouble() - 0.5D) * 0.6D;
                    double fy = pos.getY() + 0.6D + clientLevel.getRandom().nextDouble() * 0.5D;
                    double fz = pos.getZ() + 0.5D + (clientLevel.getRandom().nextDouble() - 0.5D) * 0.6D;
                    FireflySpawner.spawnFirefly(clientLevel, FireflyFabric.FIREFLY_ENTITY, fx, fy, fz, variant);
                }
            }
        };

        // 4. Apparition naturelle des lucioles
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null && !client.isPaused()) {
                FireflySpawner.trySpawn(client, FireflyFabric.FIREFLY_ENTITY);
            }
        });

        // 5. Enregistrement de la particule 2D de luciole dans le bocal
        ParticleFactoryRegistry.getInstance().register(FireflyFabric.FIREFLY_PARTICLE, FireflyJarParticle.Provider::new);

        // 6. Couche de rendu translucide pour le verre du bocal
        BlockRenderLayerMap.INSTANCE.putBlock(FireflyFabric.FIREFLY_JAR_BLOCK, RenderType.translucent());

        // 7. Capture de la luciole avec fiole (Support hybride Graceful Fallback)
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() && entity instanceof FireflyEntity firefly) {
                ItemStack held = player.getItemInHand(hand);
                if (held.is(Items.GLASS_BOTTLE)) {
                    if (player.getCooldowns().isOnCooldown(held.getItem())) {
                        return InteractionResult.CONSUME;
                    }
                    if (ClientPlayNetworking.canSend(CatchFireflyPayload.TYPE)) {
                        player.getCooldowns().addCooldown(held.getItem(), 10);
                        player.playSound(SoundEvents.BOTTLE_FILL, 1.0F, 1.0F);
                        for (int i = 0; i < 8; i++) {
                            double px = firefly.getX() + (world.random.nextDouble() - 0.5D) * 0.3D;
                            double py = firefly.getY() + (world.random.nextDouble() - 0.5D) * 0.3D;
                            double pz = firefly.getZ() + (world.random.nextDouble() - 0.5D) * 0.3D;
                            world.addParticle(ParticleTypes.GLOW, px, py, pz, 0.0D, 0.0D, 0.0D);
                        }
                        firefly.discard();
                        ClientPlayNetworking.send(new CatchFireflyPayload(hand == InteractionHand.MAIN_HAND));
                        return InteractionResult.SUCCESS;
                    } else {
                        player.displayClientMessage(
                                net.minecraft.network.chat.Component.translatable("chat.firefly.server_required"),
                                true
                        );
                        return InteractionResult.CONSUME;
                    }
                }
            }
            return InteractionResult.PASS;
        });

        // 8. Commandes client (/fireflylight, /fireflyparticles, /fireflypulse, /fireflymax)
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            FireflyCommand.register(dispatcher);
        });
    }
}
