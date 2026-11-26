package com.atom.firefly.block;

import com.atom.firefly.Constants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.BiConsumer;

public class FireflyJarBlock extends LanternBlock {

    private static final Identifier FIREFLY_PARTICLE_ID = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "firefly");
    private static ParticleOptions cachedParticle = null;

    /**
     * Optional client-side hook invoked when a player Shift+Right-Clicks a jar to release fireflies.
     */
    public static BiConsumer<Level, BlockPos> onJarReleaseClient = null;

    protected static final VoxelShape STANDING_SHAPE = Shapes.or(
            box(4.0D, 0.0D, 4.0D, 12.0D, 10.0D, 12.0D),
            box(5.0D, 10.0D, 5.0D, 11.0D, 12.0D, 11.0D)
    );

    protected static final VoxelShape HANGING_SHAPE = Shapes.or(
            box(4.0D, 2.0D, 4.0D, 12.0D, 12.0D, 12.0D),
            box(5.0D, 12.0D, 5.0D, 11.0D, 14.0D, 11.0D),
            box(6.5D, 14.0D, 6.5D, 9.5D, 16.0D, 9.5D)
    );

    public FireflyJarBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    private static ParticleOptions getJarParticle() {
        if (cachedParticle == null) {
            ParticleType<?> customType = BuiltInRegistries.PARTICLE_TYPE.getOptional(FIREFLY_PARTICLE_ID).orElse(null);
            if (customType instanceof SimpleParticleType simpleParticle) {
                cachedParticle = simpleParticle;
            } else {
                cachedParticle = ParticleTypes.GLOW;
            }
        }
        return cachedParticle;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HANGING) ? HANGING_SHAPE : STANDING_SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!player.isShiftKeyDown()) {
            return super.useWithoutItem(state, level, pos, player, hitResult);
        }

        if (level.isClientSide()) {
            if (onJarReleaseClient != null) {
                onJarReleaseClient.accept(level, pos);
            }
            RandomSource random = level.getRandom();
            for (int i = 0; i < 10; i++) {
                double px = pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.4D;
                double py = pos.getY() + 0.4D + (random.nextDouble() - 0.5D) * 0.3D;
                double pz = pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.4D;
                level.addParticle(ParticleTypes.GLOW, px, py, pz, 0.0D, 0.03D, 0.0D);
            }
            return InteractionResult.SUCCESS;
        }

        level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.1F);
        if (!player.getAbilities().instabuild) {
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (!player.getInventory().add(bottle)) {
                popResource(level, pos, bottle);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double yCenter = state.getValue(HANGING) ? 0.48D : 0.32D;
        ParticleOptions particleToSpawn = getJarParticle();

        // Spawn 2 to 4 animated 2D firefly particles inside the glass jar
        int count = 2 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            double px = pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.24D;
            double py = pos.getY() + yCenter + (random.nextDouble() - 0.5D) * 0.16D;
            double pz = pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.24D;
            level.addAlwaysVisibleParticle(particleToSpawn, true, px, py, pz, 0.0D, 0.0D, 0.0D);
        }
    }
}
