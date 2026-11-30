package com.atom.firefly.client;

import com.atom.firefly.Constants;
import com.atom.firefly.FireFly;
import com.atom.firefly.block.FireflyJarBlock;
import com.atom.firefly.network.CatchFireflyPacket;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class FireflyForgeClient {

    @SuppressWarnings("deprecation")
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(FireFly.FIREFLY_JAR_BLOCK.get(), RenderType.translucent());
            FireflyJarBlock.onJarReleaseClient = (level, pos) -> {
                if (level instanceof ClientLevel clientLevel) {
                    FireflyVariant variant = FireflyVariant.fromBiome(clientLevel.getBiome(pos));
                    int count = 3 + clientLevel.getRandom().nextInt(3);
                    for (int i = 0; i < count; i++) {
                        double fx = pos.getX() + 0.5D + (clientLevel.getRandom().nextDouble() - 0.5D) * 0.6D;
                        double fy = pos.getY() + 0.6D + clientLevel.getRandom().nextDouble() * 0.5D;
                        double fz = pos.getZ() + 0.5D + (clientLevel.getRandom().nextDouble() - 0.5D) * 0.6D;
                        FireflySpawner.spawnFirefly(clientLevel, FireFly.FIREFLY_ENTITY.get(), fx, fy, fz, variant);
                    }
                }
            };
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FireFly.FIREFLY_ENTITY.get(), FireflyRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FireflyModel.LAYER_LOCATION, FireflyModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(FireFly.FIREFLY_PARTICLE.get(), FireflyJarParticle.Provider::new);
    }

    @Mod.EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static class ClientForgeEvents {

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft client = Minecraft.getInstance();
            if (client.level != null && !client.isPaused()) {
                FireflySpawner.trySpawn(client, FireFly.FIREFLY_ENTITY.get());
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
                    if (listener != null && FireFly.NETWORK.isRemotePresent(listener.getConnection())) {
                        player.getCooldowns().addCooldown(held.getItem(), 10);
                        player.playSound(SoundEvents.BOTTLE_FILL, 1.0F, 1.0F);
                        for (int i = 0; i < 8; i++) {
                            double px = firefly.getX() + (world.getRandom().nextDouble() - 0.5D) * 0.3D;
                            double py = firefly.getY() + (world.getRandom().nextDouble() - 0.5D) * 0.3D;
                            double pz = firefly.getZ() + (world.getRandom().nextDouble() - 0.5D) * 0.3D;
                            world.addParticle(ParticleTypes.GLOW, px, py, pz, 0.0D, 0.0D, 0.0D);
                        }
                        firefly.discard();
                        FireFly.NETWORK.sendToServer(new CatchFireflyPacket(hand == InteractionHand.MAIN_HAND));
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
