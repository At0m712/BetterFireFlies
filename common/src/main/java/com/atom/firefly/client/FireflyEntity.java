package com.atom.firefly.client;

import com.atom.firefly.config.FireflyConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class FireflyEntity extends Entity {

    private static final BlockState LIGHT_STATE = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 8);
    private static final BlockState AIR_STATE = Blocks.AIR.defaultBlockState();

    private static int activeClientCount = 0;

    private int age = 0;
    private int lifetime;
    private BlockPos homePos = null;
    private FireflyVariant variant = FireflyVariant.FOREST;
    private boolean variantInitialized = false;
    private boolean counted = false;

    private boolean hasLight = false;
    private int lastLightX;
    private int lastLightY;
    private int lastLightZ;

    private final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

    private double vx, vy, vz;
    private double targetX, targetY, targetZ;
    private int hoverTicks = 0;
    private final float wanderPhase;

    public FireflyEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.lifetime = 800 + level.getRandom().nextInt(600);
        this.wanderPhase = level.getRandom().nextFloat() * 100.0F;
        if (level.isClientSide()) {
            activeClientCount++;
            this.counted = true;
        }
    }

    public static int getActiveClientCount() {
        return activeClientCount;
    }

    public static void resetActiveClientCount() {
        activeClientCount = 0;
    }

    private void decrementActiveCount() {
        if (this.counted) {
            this.counted = false;
            if (activeClientCount > 0) {
                activeClientCount--;
            }
        }
    }

    public FireflyVariant getVariant() {
        return this.variant;
    }

    public void setVariant(FireflyVariant variant) {
        this.variant = variant;
        this.variantInitialized = true;
    }

    public float getWanderPhase() {
        return this.wanderPhase;
    }

    private void pickNewTarget() {
        if (this.homePos == null) return;

        // Roam around current position, anchored gently around home area
        double anchorX = (this.getX() + this.homePos.getX()) * 0.5D;
        double anchorZ = (this.getZ() + this.homePos.getZ()) * 0.5D;

        double fallbackX = 0.0D, fallbackY = 0.0D, fallbackZ = 0.0D;
        boolean hasFallback = false;

        for (int i = 0; i < 8; i++) {
            double proposedX = anchorX + (this.random.nextDouble() - 0.5D) * 12.0D;
            double proposedZ = anchorZ + (this.random.nextDouble() - 0.5D) * 12.0D;
            double scanStartY = Math.max(this.getY() + 2.0D, this.homePos.getY() + 2.0D);

            this.mutablePos.set(proposedX, scanStartY, proposedZ);
            boolean foundSurface = false;
            boolean foundFlower = false;

            for (int j = 0; j < 8; j++) {
                BlockState state = this.level().getBlockState(this.mutablePos);
                if (!state.isAir()) {
                    foundSurface = true;
                    foundFlower = state.is(BlockTags.FLOWERS);
                    break;
                }
                this.mutablePos.move(0, -1, 0);
            }

            if (foundSurface) {
                double surfaceY = this.mutablePos.getY() + 1.0D;
                // Flowers attract fireflies to hover closer above them
                double proposedY = foundFlower
                        ? surfaceY + 0.45D + (this.random.nextDouble() * 0.6D)
                        : surfaceY + 0.8D + (this.random.nextDouble() * 2.0D);

                this.mutablePos.set(proposedX, proposedY, proposedZ);
                BlockState targetState = this.level().getBlockState(this.mutablePos);

                if (targetState.isAir() && targetState.getFluidState().isEmpty()) {
                    if (foundFlower) {
                        this.targetX = proposedX;
                        this.targetY = proposedY;
                        this.targetZ = proposedZ;
                        this.hoverTicks = 60 + this.random.nextInt(60);
                        return;
                    }
                    if (!hasFallback) {
                        fallbackX = proposedX;
                        fallbackY = proposedY;
                        fallbackZ = proposedZ;
                        hasFallback = true;
                    }
                }
            }
        }

        if (hasFallback) {
            this.targetX = fallbackX;
            this.targetY = fallbackY;
            this.targetZ = fallbackZ;
            if (this.random.nextFloat() < 0.25F) {
                this.hoverTicks = 40 + this.random.nextInt(50);
            }
            return;
        }

        // Fallback: stay gently above current position or home
        this.targetX = this.getX() + (this.random.nextDouble() - 0.5D) * 4.0D;
        this.targetY = Math.max(this.getY(), this.homePos.getY() + 1.0D);
        this.targetZ = this.getZ() + (this.random.nextDouble() - 0.5D) * 4.0D;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.homePos == null) {
            this.homePos = this.blockPosition();
            if (!this.variantInitialized) {
                this.variant = FireflyVariant.fromBiome(this.level().getBiome(this.homePos));
                this.variantInitialized = true;
            }
            this.pickNewTarget();
        }

        this.age++;
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();

        if (this.age > this.lifetime) {
            this.clearDynamicLight();
            this.discard();
            return;
        }

        // Periodic environmental checks (every 40 ticks, staggered per entity)
        if (((this.age + this.getId()) % 40) == 0) {
            Player nearest = this.level().getNearestPlayer(this, 64.0D);
            if (nearest == null) {
                this.clearDynamicLight();
                this.discard();
                return;
            }

            // Fireflies naturally fade out faster when caught in surface rain
            this.mutablePos.set(this.getBlockX(), this.getBlockY(), this.getBlockZ());
            if (this.level().isRainingAt(this.mutablePos)) {
                this.lifetime = Math.min(this.lifetime, this.age + 40);
            }
        }

        // Gently flee from sprinting players nearby (checked every 4 ticks)
        if (((this.age + this.getId()) & 3) == 0) {
            Player closePlayer = this.level().getNearestPlayer(this, 4.0D);
            if (closePlayer != null && closePlayer.isSprinting()) {
                double awayX = this.getX() - closePlayer.getX();
                double awayZ = this.getZ() - closePlayer.getZ();
                double awayDistSq = awayX * awayX + awayZ * awayZ;
                if (awayDistSq > 0.001D) {
                    double inv = 0.06D / Math.sqrt(awayDistSq);
                    this.vx += awayX * inv;
                    this.vz += awayZ * inv;
                    this.vy += 0.025D;
                    this.hoverTicks = 0;
                }
            }
        }

        // Check if currently hovering in place
        if (this.hoverTicks > 0) {
            this.hoverTicks--;
            this.vx *= 0.85D;
            this.vy *= 0.85D;
            this.vz *= 0.85D;
            this.vy += Mth.sin(this.age * 0.12F + this.wanderPhase) * 0.003D;

            if (this.hoverTicks == 0) {
                this.pickNewTarget();
            }
        } else {
            // Travelling towards target with organic curving flight
            double dx = this.targetX - this.getX();
            double dy = this.targetY - this.getY();
            double dz = this.targetZ - this.getZ();
            double distSq = dx * dx + dy * dy + dz * dz;

            if (distSq < 0.64D || this.age % 120 == 0) {
                this.pickNewTarget();
            } else {
                double invDist = 1.0D / Math.sqrt(distSq);
                double cruiseSpeed = 0.035D;
                double accel = 0.06D;

                this.vx += (dx * invDist * cruiseSpeed - this.vx) * accel;
                this.vy += (dy * invDist * cruiseSpeed - this.vy) * accel;
                this.vz += (dz * invDist * cruiseSpeed - this.vz) * accel;

                float phase1 = this.age * 0.06F + this.wanderPhase;
                this.vx += Mth.cos(phase1) * 0.0025D;
                this.vz += Mth.sin(phase1) * 0.0025D;
                this.vy += Mth.sin(this.age * 0.10F + this.wanderPhase) * 0.0018D;
            }
        }

        // Obstacle avoidance & ground clearance (staggered every 2 ticks to halve chunk lookups)
        if (((this.age + this.getId()) & 1) == 0) {
            double lookAheadX = this.getX() + this.vx * 12.0D;
            double lookAheadY = this.getY() + this.vy * 12.0D;
            double lookAheadZ = this.getZ() + this.vz * 12.0D;
            this.mutablePos.set(lookAheadX, lookAheadY, lookAheadZ);
            BlockState stateAhead = this.level().getBlockState(this.mutablePos);
            if (!stateAhead.isAir() && !stateAhead.getCollisionShape(this.level(), this.mutablePos).isEmpty()) {
                this.vy += 0.025D;
                this.vx *= 0.65D;
                this.vz *= 0.65D;
            }

            if (this.isInWater()) {
                this.vy += 0.05D;
            } else {
                this.mutablePos.set(this.getX(), this.getY() - 0.7D, this.getZ());
                if (!this.level().getBlockState(this.mutablePos).isAir()) {
                    this.vy += 0.020D;
                }
            }
        }

        // Apply position
        this.setPos(this.getX() + this.vx, this.getY() + this.vy, this.getZ() + this.vz);

        // Smooth rotation
        double horizontalDistSq = this.vx * this.vx + this.vz * this.vz;
        if (horizontalDistSq > 0.00004D) {
            float targetYaw = (float) (Mth.atan2(this.vz, this.vx) * (180.0D / Math.PI)) + 90.0F;
            this.setYRot(Mth.approachDegrees(this.getYRot(), targetYaw, 8.0F));

            float horizontalSpeed = (float) Math.sqrt(horizontalDistSq);
            float targetPitch = (float) (-Mth.atan2(this.vy, horizontalSpeed) * (180.0D / Math.PI)) * 0.4F;
            targetPitch = Mth.clamp(targetPitch, -30.0F, 30.0F);
            this.setXRot(Mth.approachDegrees(this.getXRot(), targetPitch, 6.0F));
        }

        // Ambient dynamic light (staggered every 4 ticks to reduce light engine load)
        if (((this.age + this.getId()) & 3) == 0) {
            this.updateDynamicLight();
        }

        // Ambient glow particle effect
        if (FireflyConfig.get().enableParticles && this.level().isClientSide() && this.random.nextFloat() < 0.05F) {
            double px = this.getX() + (this.random.nextDouble() - 0.5D) * 0.1D;
            double py = this.getY() + (this.random.nextDouble() - 0.5D) * 0.1D + 0.1D;
            double pz = this.getZ() + (this.random.nextDouble() - 0.5D) * 0.1D;

            this.level().addParticle(
                    ParticleTypes.GLOW,
                    px, py, pz,
                    0.0D, 0.0D, 0.0D
            );
        }
    }

    private void updateDynamicLight() {
        if (!this.level().isClientSide() || !FireflyConfig.get().enableDynamicLight) {
            this.clearDynamicLight();
            return;
        }

        int bx = this.getBlockX();
        int by = this.getBlockY();
        int bz = this.getBlockZ();

        if (this.hasLight && bx == this.lastLightX && by == this.lastLightY && bz == this.lastLightZ) {
            return;
        }

        this.clearDynamicLight();

        this.mutablePos.set(bx, by, bz);
        // Skip placing light block if the spot is already well-lit (zero visual change, big FPS win near torches)
        if (this.level().getBrightness(LightLayer.BLOCK, this.mutablePos) >= 8) {
            return;
        }

        if (this.level().getBlockState(this.mutablePos).isAir()) {
            this.level().setBlock(this.mutablePos, LIGHT_STATE, Block.UPDATE_CLIENTS);
            this.lastLightX = bx;
            this.lastLightY = by;
            this.lastLightZ = bz;
            this.hasLight = true;
        }
    }

    private void clearDynamicLight() {
        if (this.hasLight) {
            this.mutablePos.set(this.lastLightX, this.lastLightY, this.lastLightZ);
            if (this.level().isClientSide() && this.level().getBlockState(this.mutablePos).is(Blocks.LIGHT)) {
                this.level().setBlock(this.mutablePos, AIR_STATE, Block.UPDATE_CLIENTS);
            }
            this.hasLight = false;
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.clearDynamicLight();
        this.decrementActiveCount();
        super.remove(reason);
    }

    @Override
    public void onClientRemoval() {
        this.clearDynamicLight();
        this.decrementActiveCount();
        super.onClientRemoval();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        return false;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
