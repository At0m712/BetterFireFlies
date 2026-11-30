package com.atom.firefly.client;

import com.atom.firefly.Constants;
import com.atom.firefly.FireflyNeoForge;
import com.atom.firefly.block.FireflyJarBlock;
import com.atom.firefly.network.CatchFireflyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class FireflyNeoForgeClient {

    @SuppressWarnings("deprecation")
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(FireflyNeoForge.FIREFLY_JAR_BLOCK.get(), RenderType.translucent());
            FireflyJarBlock.onJarReleaseClient = (level, pos) -> {
                if (level instanceof ClientLevel clientLevel) {
                    FireflyVariant variant = FireflyVariant.fromBiome(clientLevel.getBiome(pos));
                    int count = 3 + clientLevel.getRandom().nextInt(3);
                    for (int i = 0; i < count; i++) {
                        double fx = pos.getX() + 0.5D + (clientLevel.getRandom().nextDouble() - 0.5D) * 0.6D;
                        double fy = pos.getY() + 0.6D + clientLevel.getRandom().nextDouble() * 0.5D;
                        double fz = pos.getZ() + 0.5D + (clientLevel.getRandom().nextDouble() - 0.5D) * 0.6D;
                        FireflySpawner.spawnFirefly(clientLevel, FireflyNeoForge.FIREFLY_ENTITY.get(), fx, fy, fz, variant);
                    }
                }
            };
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FireflyNeoForge.FIREFLY_ENTITY.get(), FireflyRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FireflyModel.LAYER_LOCATION, FireflyModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(FireflyNeoForge.FIREFLY_PARTICLE.get(), FireflyJarParticle.Provider::new);
    }

    @EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static class ClientGameEvents {

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft client = Minecraft.getInstance();
            if (client.level != null && !client.isPaused()) {
                FireflySpawner.trySpawn(client, FireflyNeoForge.FIREFLY_ENTITY.get());
            }
        }

        @SubscribeEvent
        public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
            Level world = event.getLevel();
            if (world.isClientSide() && event.getTarget() instanceof FireflyEntity firefly) {
                Player player = event.getEntity();
                InteractionHand hand = event.getHand();
                ItemStack held = player.getItemInHand(hand);
                if (held.is(Items.GLASS_BOTTLE)) {
                    if (player.getCooldowns().isOnCooldown(held.getItem())) {
                        event.setCancellationResult(InteractionResult.CONSUME);
                        event.setCanceled(true);
                        return;
                    }
                    ClientPacketListener listener = Minecraft.getInstance().getConnection();
                    if (listener != null && listener.hasChannel(CatchFireflyPayload.TYPE)) {
                        player.getCooldowns().addCooldown(held.getItem(), 10);
                        player.playSound(SoundEvents.BOTTLE_FILL, 1.0F, 1.0F);
                        for (int i = 0; i < 8; i++) {
                            double px = firefly.getX() + (world.getRandom().nextDouble() - 0.5D) * 0.3D;
                            double py = firefly.getY() + (world.getRandom().nextDouble() - 0.5D) * 0.3D;
                            double pz = firefly.getZ() + (world.getRandom().nextDouble() - 0.5D) * 0.3D;
                            world.addParticle(ParticleTypes.GLOW, px, py, pz, 0.0D, 0.0D, 0.0D);
                        }
                        firefly.discard();
                        PacketDistributor.sendToServer(new CatchFireflyPayload(hand == InteractionHand.MAIN_HAND));
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    } else {
                        player.displayClientMessage(
                                Component.translatable("chat.firefly.server_required"),
                                true
                        );
                        event.setCancellationResult(InteractionResult.CONSUME);
                    }
                    event.setCanceled(true);
                }
            }
        }
    }
}
