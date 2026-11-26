package net.mehvahdjukaar.vista.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public class SuspendedDustParticle extends TextureSheetParticle {

    private SuspendedDustParticle(ClientLevel world, double x, double y, double z, double motionX, double motionY, double motionZ, SpriteSet sprites) {
        super(world, x, y, z);
        this.xd = motionX;
        this.yd = motionY - 0.0015;
        this.zd = motionZ;
        this.gravity = 0;
        this.friction = 0.99f;

        this.quadSize = 0.012f + this.random.nextFloat() * 0.018f;
        this.lifetime = 50 + this.random.nextInt(70);
        this.hasPhysics = false;
        this.alpha = 0;

        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.xd += (this.random.nextFloat() - 0.5f) * 0.0006f;
        this.yd += (this.random.nextFloat() - 0.5f) * 0.0006f;
        this.zd += (this.random.nextFloat() - 0.5f) * 0.0006f;

        float d = this.age / (float) this.lifetime;
        this.alpha = Mth.sin(d * Mth.PI);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Factory implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprite;

        public Factory(SpriteSet spriteSet) {
            this.sprite = spriteSet;
        }

        @Override
        public Particle createParticle(SimpleParticleType typeIn, ClientLevel worldIn, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new SuspendedDustParticle(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, sprite);
        }
    }

}