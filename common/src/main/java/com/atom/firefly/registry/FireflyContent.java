package com.atom.firefly.registry;

import com.atom.firefly.world.FireflyEntity;
import com.atom.firefly.world.FireflyJarBlock;
import com.atom.firefly.world.FireflyJarItem;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EntityType;

import java.util.Objects;
import java.util.function.Supplier;

public final class FireflyContent {

    private static Supplier<EntityType<FireflyEntity>> fireflyEntity;
    private static Supplier<FireflyJarBlock> fireflyJarBlock;
    private static Supplier<FireflyJarItem> fireflyJarItem;
    private static Supplier<SimpleParticleType> fireflyParticle;

    private FireflyContent() {}

    public static void init(
            Supplier<EntityType<FireflyEntity>> entitySupplier,
            Supplier<FireflyJarBlock> jarBlockSupplier,
            Supplier<FireflyJarItem> jarItemSupplier,
            Supplier<SimpleParticleType> particleSupplier
    ) {
        fireflyEntity = Objects.requireNonNull(entitySupplier, "entitySupplier");
        fireflyJarBlock = Objects.requireNonNull(jarBlockSupplier, "jarBlockSupplier");
        fireflyJarItem = Objects.requireNonNull(jarItemSupplier, "jarItemSupplier");
        fireflyParticle = Objects.requireNonNull(particleSupplier, "particleSupplier");
    }

    public static EntityType<FireflyEntity> fireflyEntity() {
        return fireflyEntity.get();
    }

    public static FireflyJarBlock fireflyJarBlock() {
        return fireflyJarBlock.get();
    }

    public static FireflyJarItem fireflyJarItem() {
        return fireflyJarItem.get();
    }

    public static SimpleParticleType fireflyParticle() {
        return fireflyParticle.get();
    }
}