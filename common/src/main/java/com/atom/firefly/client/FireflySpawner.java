package com.atom.firefly.client;

import com.atom.firefly.config.FireflyConfig;
import com.atom.firefly.world.FireflyEntity;
import com.atom.firefly.world.FireflyVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public final class FireflySpawner {

    // Negative IDs prevent collisions with server-assigned entity IDs.
    private static final int INITIAL_CLIENT_ENTITY_ID = -10_000;
    private static final int MIN_CLIENT_ENTITY_ID = -1_000_000_000;

    private static final BlockPos.MutableBlockPos SHARED_POS = new BlockPos.MutableBlockPos();

    private static int clientEntityIdCounter = INITIAL_CLIENT_ENTITY_ID;
    private static ClientLevel lastLevel = null;

    private FireflySpawner() {}

    public static void trySpawn(Minecraft client, EntityType<FireflyEntity> entityType) {
        ClientLevel level = client.level;
        if (level == null || client.player == null || client.isPaused()) {
            return;
        }

        if (level != lastLevel) {
            lastLevel = level;
            FireflyEntity.resetActiveClientCount();
        }

        FireflyConfig config = FireflyConfig.get();
        if (!config.enableSpawning) {
            return;
        }

        RandomSource random = level.getRandom();
        if (random.nextInt(Math.max(1, config.spawnChance)) != 0) {
            return;
        }

        int currentCount = FireflyEntity.getActiveClientCount();
        if (currentCount >= config.maxFireflies) {
            return;
        }

        SHARED_POS.set(
                client.player.getX() + (random.nextDouble() - 0.5D) * 64.0D,
                client.player.getY() + 6.0D,
                client.player.getZ() + (random.nextDouble() - 0.5D) * 64.0D
        );

        boolean foundGround = false;
        for (int i = 0; i < 24; i++) {
            if (!level.getBlockState(SHARED_POS).isAir()) {
                foundGround = true;
                break;
            }
            SHARED_POS.move(0, -1, 0);
        }

        if (!foundGround) {
            return;
        }
        SHARED_POS.move(0, 1, 0);

        // Caves bypass day/rain checks, so ground position must be resolved before testing sky light.
        boolean isDarkCave = level.getBrightness(LightLayer.SKY, SHARED_POS) == 0
                && level.getBrightness(LightLayer.BLOCK, SHARED_POS) < 4;

        if (!isDarkCave) {
            long timeOfDay = level.getOverworldClockTime() % 24000L;
            boolean isNight = timeOfDay >= 13000L && timeOfDay < 23000L;
            if (!isNight || level.isRainingAt(SHARED_POS)) {
                return;
            }
        }

        // Single biome lookup shared across the entire spawned cluster.
        Holder<Biome> biome = level.getBiome(SHARED_POS);
        if (!isDarkCave && !isAllowedSurfaceBiome(biome)) {
            return;
        }

        FireflyVariant clusterVariant = FireflyVariant.fromBiome(biome);
        int remaining = config.maxFireflies - currentCount;
        int clusterSize = Math.min(remaining, 2 + random.nextInt(4));
        int baseX = SHARED_POS.getX();
        int baseY = SHARED_POS.getY();
        int baseZ = SHARED_POS.getZ();

        for (int i = 0; i < clusterSize; i++) {
            double finalX = baseX + (random.nextDouble() - 0.5D) * 6.0D;
            double finalY = baseY + 0.5D + random.nextDouble() * 2.0D;
            double finalZ = baseZ + (random.nextDouble() - 0.5D) * 6.0D;

            SHARED_POS.set(finalX, finalY, finalZ);
            if (level.getBlockState(SHARED_POS).isAir()) {
                spawnFirefly(level, entityType, finalX, finalY, finalZ, clusterVariant);
            }
        }
    }

    private static boolean isAllowedSurfaceBiome(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_FOREST)
                || biome.is(BiomeTags.IS_JUNGLE)
                || biome.is(Biomes.SWAMP)
                || biome.is(Biomes.MANGROVE_SWAMP)
                || biome.is(Biomes.LUSH_CAVES)
                || biome.is(Biomes.CHERRY_GROVE);
    }

    public static void spawnFirefly(
            ClientLevel level,
            EntityType<FireflyEntity> entityType,
            double x, double y, double z,
            FireflyVariant variant
    ) {
        FireflyEntity firefly = new FireflyEntity(entityType, level);
        firefly.setPos(x, y, z);
        if (clientEntityIdCounter < MIN_CLIENT_ENTITY_ID) {
            clientEntityIdCounter = INITIAL_CLIENT_ENTITY_ID;
        }
        firefly.setId(clientEntityIdCounter--);
        firefly.setVariant(variant);
        level.addEntity(firefly);
    }
}