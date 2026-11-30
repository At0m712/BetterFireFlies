package com.atom.firefly.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public class FireflyJarParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final double startX;
    private final double startY;
    private final double startZ;

    public FireflyJarParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        this.startX = x;
        this.startY = y;
        this.startZ = z;
        this.lifetime = 100 + this.random.nextInt(60);
        this.quadSize = 0.055F;
        this.hasPhysics = false;
        this.xd = (this.random.nextDouble() - 0.5D) * 0.008D;
        this.yd = (this.random.nextDouble() - 0.5D) * 0.006D;
        this.zd = (this.random.nextDouble() - 0.5D) * 0.008D;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public int getLightColor(float partialTick) {
        return 15728880;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        this.xd += (this.random.nextDouble() - 0.5D) * 0.003D;
        this.yd += (this.random.nextDouble() - 0.5D) * 0.002D;
        this.zd += (this.random.nextDouble() - 0.5D) * 0.003D;

        if (Math.abs(this.x + this.xd - this.startX) > 0.16D) {
            this.xd = -this.xd * 0.5D;
        }
        if (Math.abs(this.y + this.yd - this.startY) > 0.12D) {
            this.yd = -this.yd * 0.5D;
        }
        if (Math.abs(this.z + this.zd - this.startZ) > 0.16D) {
            this.zd = -this.zd * 0.5D;
        }

        this.xd *= 0.90D;
        this.yd *= 0.88D;
        this.zd *= 0.90D;

        this.move(this.xd, this.yd, this.zd);
        this.setSpriteFromAge(this.sprites);
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public TextureSheetParticle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new FireflyJarParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
