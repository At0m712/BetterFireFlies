package com.atom.firefly.client;

import com.atom.firefly.config.FireflyConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public class FireflySpawner {

    private static int clientEntityIdCounter = -10000;
    private static ClientLevel lastLevel = null;
    private static final BlockPos.MutableBlockPos SHARED_POS = new BlockPos.MutableBlockPos();

    public static void trySpawn(Minecraft client, EntityType<FireflyEntity> entityType) {
        ClientLevel level = client.level;
        if (level == null || client.player == null || client.isPaused()) return;

        // Reset O(1) active counter when switching worlds/dimensions
        if (level != lastLevel) {
            lastLevel = level;
            FireflyEntity.resetActiveClientCount();
        }

        FireflyConfig config = FireflyConfig.get();
        if (level.getRandom().nextInt(Math.max(1, config.spawnChance)) != 0) return;

        // O(1) leak-free entity counting (no AABB / chunk section scan)
        int currentCount = FireflyEntity.getActiveClientCount();
        if (currentCount >= config.maxFireflies) return;

        SHARED_POS.set(
                client.player.getX() + (level.getRandom().nextDouble() - 0.5D) * 64.0D,
                client.player.getY() + 6.0D,
                client.player.getZ() + (level.getRandom().nextDouble() - 0.5D) * 64.0D
        );

        // Find ground level below proposed spawn pos
        boolean foundGround = false;
        for (int i = 0; i < 24; i++) {
            if (!level.getBlockState(SHARED_POS).isAir()) {
                foundGround = true;
                break;
            }
            SHARED_POS.move(0, -1, 0);
        }

        if (!foundGround) return;
        SHARED_POS.move(0, 1, 0);

        boolean isDarkCave = level.getBrightness(LightLayer.SKY, SHARED_POS) == 0 && level.getBrightness(LightLayer.BLOCK, SHARED_POS) < 4;
        long timeOfDay = level.getOverworldClockTime() % 24000L;
        boolean isNight = timeOfDay >= 13000L && timeOfDay < 23000L;
        boolean isRainingHere = level.isRainingAt(SHARED_POS);

        // Caves can spawn anytime; surface biomes spawn only at night when it isn't raining
        if (!isDarkCave && (!isNight || isRainingHere)) return;

        // Single getBiome call per cluster (instead of once per firefly + once in tick)
        Holder<Biome> biome = level.getBiome(SHARED_POS);
        if (!isDarkCave) {
            boolean isAllowed = biome.is(BiomeTags.IS_FOREST)
                    || biome.is(BiomeTags.IS_JUNGLE)
                    || biome.is(Biomes.SWAMP)
                    || biome.is(Biomes.MANGROVE_SWAMP)
                    || biome.is(Biomes.LUSH_CAVES)
                    || biome.is(Biomes.CHERRY_GROVE);
            if (!isAllowed) return;
        }

        FireflyVariant clusterVariant = FireflyVariant.fromBiome(biome);
        int remaining = config.maxFireflies - currentCount;
        int clusterSize = Math.min(remaining, 2 + level.getRandom().nextInt(4));
        int baseX = SHARED_POS.getX();
        int baseY = SHARED_POS.getY();
        int baseZ = SHARED_POS.getZ();

        for (int i = 0; i < clusterSize; i++) {
            double finalX = baseX + (level.getRandom().nextDouble() - 0.5D) * 6.0D;
            double finalY = baseY + 0.5D + level.getRandom().nextDouble() * 2.0D;
            double finalZ = baseZ + (level.getRandom().nextDouble() - 0.5D) * 6.0D;

            SHARED_POS.set(finalX, finalY, finalZ);

            if (level.getBlockState(SHARED_POS).isAir()) {
                spawnFirefly(level, entityType, finalX, finalY, finalZ, clusterVariant);
            }
        }
    }

    public static void spawnFirefly(ClientLevel level, EntityType<FireflyEntity> entityType,
                                    double x, double y, double z, FireflyVariant variant) {
        FireflyEntity firefly = new FireflyEntity(entityType, level);
        firefly.setPos(x, y, z);
        if (clientEntityIdCounter < -1000000000) {
            clientEntityIdCounter = -10000;
        }
        firefly.setId(clientEntityIdCounter--);
        firefly.setVariant(variant);
        level.addEntity(firefly);
    }
}
