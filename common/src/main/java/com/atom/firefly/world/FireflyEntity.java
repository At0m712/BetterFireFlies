package com.atom.firefly.world;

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
import net.minecraft.world.phys.Vec3;

public class FireflyEntity extends Entity {

    // Skip neighbor shape updates when toggling client-only light blocks to avoid chunk rebuild spikes.
    private static final int CLIENT_LIGHT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int LIGHT_MOVE_THRESHOLD_SQ = 4;
    private static final double LIGHT_MAX_DISTANCE = 28.0D;
    private static final double LIGHT_ALWAYS_VISIBLE_DIST_SQ = 16.0D;
    // cos(~69.5 deg) -> ~140 deg cone to cover high FOV settings without edge pop-in.
    private static final double LIGHT_FOV_DOT_THRESHOLD = 0.35D;

    private static final BlockState AIR_STATE = Blocks.AIR.defaultBlockState();
    private static final BlockState[] LIGHT_STATES = new BlockState[16];

    static {
        for (int i = 0; i < LIGHT_STATES.length; i++) {
            LIGHT_STATES[i] = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, i);
        }
    }

    // Tracked in O(1) on the client to avoid expensive AABB/chunk scans in FireflySpawner.
    private static int activeClientCount = 0;

    private final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
    private final float wanderPhase;

    private int age = 0;
    private int lifetime;
    private int hoverTicks = 0;

    private BlockPos homePos = null;
    private FireflyVariant variant = FireflyVariant.FOREST;
    private boolean variantInitialized = false;
    private boolean counted = false;

    private boolean hasLight = false;
    private int lastLightX;
    private int lastLightY;
    private int lastLightZ;

    private double vx, vy, vz;
    private double targetX, targetY, targetZ;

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

    @Override
    public void tick() {
        super.tick();
        Level level = this.level();

        if (this.homePos == null) {
            this.homePos = this.blockPosition();
            if (!this.variantInitialized) {
                this.variant = FireflyVariant.fromBiome(level.getBiome(this.homePos));
                this.variantInitialized = true;
            }
            this.pickNewTarget(level);
        }

        this.age++;
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();

        if (this.age > this.lifetime) {
            this.clearDynamicLight();
            this.discard();
            return;
        }

        int staggeredTick = this.age + this.getId();

        // Staggered per entity ID to prevent frame spikes when a cluster spawns simultaneously.
        if (staggeredTick % 40 == 0 && !this.checkEnvironment(level)) {
            return;
        }

        if ((staggeredTick & 3) == 0) {
            this.fleeSprintingPlayers(level);
        }

        this.updateFlight(level);

        if ((staggeredTick & 1) == 0) {
            this.avoidObstacles(level);
        }

        this.setPos(this.getX() + this.vx, this.getY() + this.vy, this.getZ() + this.vz);
        this.updateRotation();

        FireflyConfig config = FireflyConfig.get();

        if (staggeredTick % 10 == 0) {
            this.updateDynamicLight(level, config);
        }

        if (config.enableParticles && level.isClientSide() && this.random.nextFloat() < 0.05F) {
            level.addParticle(
                    ParticleTypes.GLOW,
                    this.getX() + (this.random.nextDouble() - 0.5D) * 0.1D,
                    this.getY() + (this.random.nextDouble() - 0.5D) * 0.1D + 0.1D,
                    this.getZ() + (this.random.nextDouble() - 0.5D) * 0.1D,
                    0.0D, 0.0D, 0.0D
            );
        }
    }

    private boolean checkEnvironment(Level level) {
        if (level.getNearestPlayer(this, 64.0D) == null) {
            this.clearDynamicLight();
            this.discard();
            return false;
        }

        this.mutablePos.set(this.getBlockX(), this.getBlockY(), this.getBlockZ());
        if (level.isRainingAt(this.mutablePos)) {
            this.lifetime = Math.min(this.lifetime, this.age + 40);
        }
        return true;
    }

    private void fleeSprintingPlayers(Level level) {
        Player closePlayer = level.getNearestPlayer(this, 4.0D);
        if (closePlayer == null || !closePlayer.isSprinting()) {
            return;
        }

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

    private void updateFlight(Level level) {
        if (this.hoverTicks > 0) {
            this.hoverTicks--;
            this.vx *= 0.85D;
            this.vy *= 0.85D;
            this.vz *= 0.85D;
            this.vy += Mth.sin(this.age * 0.12F + this.wanderPhase) * 0.003D;

            if (this.hoverTicks == 0) {
                this.pickNewTarget(level);
            }
            return;
        }

        double dx = this.targetX - this.getX();
        double dy = this.targetY - this.getY();
        double dz = this.targetZ - this.getZ();
        double distSq = dx * dx + dy * dy + dz * dz;

        if (distSq < 0.64D || this.age % 120 == 0) {
            this.pickNewTarget(level);
            return;
        }

        double invDist = 1.0D / Math.sqrt(distSq);
        double cruiseSpeed = 0.035D;
        double accel = 0.06D;

        this.vx += (dx * invDist * cruiseSpeed - this.vx) * accel;
        this.vy += (dy * invDist * cruiseSpeed - this.vy) * accel;
        this.vz += (dz * invDist * cruiseSpeed - this.vz) * accel;

        float phase = this.age * 0.06F + this.wanderPhase;
        this.vx += Mth.cos(phase) * 0.0025D;
        this.vz += Mth.sin(phase) * 0.0025D;
        this.vy += Mth.sin(this.age * 0.10F + this.wanderPhase) * 0.0018D;
    }

    private void avoidObstacles(Level level) {
        this.mutablePos.set(
                this.getX() + this.vx * 12.0D,
                this.getY() + this.vy * 12.0D,
                this.getZ() + this.vz * 12.0D
        );
        BlockState stateAhead = level.getBlockState(this.mutablePos);
        if (!stateAhead.isAir() && !stateAhead.getCollisionShape(level, this.mutablePos).isEmpty()) {
            this.vy += 0.025D;
            this.vx *= 0.65D;
            this.vz *= 0.65D;
        }

        if (this.isInWater()) {
            this.vy += 0.05D;
        } else {
            this.mutablePos.set(this.getX(), this.getY() - 0.7D, this.getZ());
            if (!level.getBlockState(this.mutablePos).isAir()) {
                this.vy += 0.020D;
            }
        }
    }

    private void updateRotation() {
        double horizontalDistSq = this.vx * this.vx + this.vz * this.vz;
        if (horizontalDistSq <= 0.00004D) {
            return;
        }

        float targetYaw = (float) (Mth.atan2(this.vz, this.vx) * Mth.RAD_TO_DEG) + 90.0F;
        this.setYRot(Mth.approachDegrees(this.getYRot(), targetYaw, 8.0F));

        float horizontalSpeed = (float) Math.sqrt(horizontalDistSq);
        float targetPitch = Math.clamp(
                (float) (-Mth.atan2(this.vy, horizontalSpeed) * Mth.RAD_TO_DEG) * 0.4F,
                -30.0F, 30.0F
        );
        this.setXRot(Mth.approachDegrees(this.getXRot(), targetPitch, 6.0F));
    }

    private void pickNewTarget(Level level) {
        if (this.homePos == null) {
            return;
        }

        double anchorX = (this.getX() + this.homePos.getX()) * 0.5D;
        double anchorZ = (this.getZ() + this.homePos.getZ()) * 0.5D;
        double scanStartY = Math.max(this.getY() + 2.0D, this.homePos.getY() + 2.0D);

        double fallbackX = 0.0D, fallbackY = 0.0D, fallbackZ = 0.0D;
        boolean hasFallback = false;

        for (int i = 0; i < 8; i++) {
            double proposedX = anchorX + (this.random.nextDouble() - 0.5D) * 12.0D;
            double proposedZ = anchorZ + (this.random.nextDouble() - 0.5D) * 12.0D;

            this.mutablePos.set(proposedX, scanStartY, proposedZ);
            boolean foundSurface = false;
            boolean foundFlower = false;

            for (int j = 0; j < 8; j++) {
                BlockState state = level.getBlockState(this.mutablePos);
                if (!state.isAir()) {
                    foundSurface = true;
                    foundFlower = state.is(BlockTags.FLOWERS);
                    break;
                }
                this.mutablePos.move(0, -1, 0);
            }

            if (foundSurface) {
                double surfaceY = this.mutablePos.getY() + 1.0D;
                double proposedY = foundFlower
                        ? surfaceY + 0.45D + (this.random.nextDouble() * 0.6D)
                        : surfaceY + 0.8D + (this.random.nextDouble() * 2.0D);

                this.mutablePos.set(proposedX, proposedY, proposedZ);
                BlockState targetState = level.getBlockState(this.mutablePos);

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

        this.targetX = this.getX() + (this.random.nextDouble() - 0.5D) * 4.0D;
        this.targetY = Math.max(this.getY(), this.homePos.getY() + 1.0D);
        this.targetZ = this.getZ() + (this.random.nextDouble() - 0.5D) * 4.0D;
    }

    private boolean isInPlayerFieldOfView(Level level) {
        Player player = level.getNearestPlayer(this, LIGHT_MAX_DISTANCE);
        if (player == null) {
            return false;
        }

        double dx = this.getX() - player.getX();
        double dy = this.getY() - player.getEyeY();
        double dz = this.getZ() - player.getZ();
        double distSq = dx * dx + dy * dy + dz * dz;

        if (distSq <= LIGHT_ALWAYS_VISIBLE_DIST_SQ) {
            return true;
        }

        Vec3 look = player.getLookAngle();
        double dot = (dx * look.x + dy * look.y + dz * look.z) / Math.sqrt(distSq);
        return dot >= LIGHT_FOV_DOT_THRESHOLD;
    }

    private void updateDynamicLight(Level level, FireflyConfig config) {
        if (!level.isClientSide() || !config.enableDynamicLight || !this.isInPlayerFieldOfView(level)) {
            this.clearDynamicLight();
            return;
        }

        int bx = this.getBlockX();
        int by = this.getBlockY();
        int bz = this.getBlockZ();

        // Fallback one block up when hovering inside non-air foliage (short grass, flowers).
        this.mutablePos.set(bx, by, bz);
        if (!level.getBlockState(this.mutablePos).isAir()) {
            by++;
            this.mutablePos.set(bx, by, bz);
            if (!level.getBlockState(this.mutablePos).isAir()) {
                this.clearDynamicLight();
                return;
            }
        }

        // Hysteresis: keep the existing light block until the firefly moves at least 2 blocks away.
        if (this.hasLight) {
            int dx = bx - this.lastLightX;
            int dy = by - this.lastLightY;
            int dz = bz - this.lastLightZ;
            if (dx * dx + dy * dy + dz * dz < LIGHT_MOVE_THRESHOLD_SQ) {
                return;
            }
        }

        this.clearDynamicLight();

        int lightLevel = Math.clamp(config.lightLevel, 1, 15);
        this.mutablePos.set(bx, by, bz);

        if (level.getBrightness(LightLayer.BLOCK, this.mutablePos) >= lightLevel) {
            return;
        }

        level.setBlock(this.mutablePos, LIGHT_STATES[lightLevel], CLIENT_LIGHT_FLAGS);
        this.lastLightX = bx;
        this.lastLightY = by;
        this.lastLightZ = bz;
        this.hasLight = true;
    }

    private void clearDynamicLight() {
        if (!this.hasLight) {
            return;
        }

        this.mutablePos.set(this.lastLightX, this.lastLightY, this.lastLightZ);
        Level level = this.level();
        if (level.isClientSide() && level.getBlockState(this.mutablePos).is(Blocks.LIGHT)) {
            level.setBlock(this.mutablePos, AIR_STATE, CLIENT_LIGHT_FLAGS);
        }
        this.hasLight = false;
    }

    private void decrementActiveCount() {
        if (this.counted) {
            this.counted = false;
            if (activeClientCount > 0) {
                activeClientCount--;
            }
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