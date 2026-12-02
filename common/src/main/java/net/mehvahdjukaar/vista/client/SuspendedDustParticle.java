package net.mehvahdjukaar.vista.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public class SuspendedDustParticle extends TextureSheetParticle {

    private final float twinkleOffset;

    private SuspendedDustParticle(ClientLevel world, double x, double y, double z, double motionX, double motionY, double motionZ, SpriteSet sprites) {
        super(world, x, y, z);
        this.xd = motionX;
        this.yd = motionY - 0.0015;
        this.zd = motionZ;
        this.gravity = 0;
        this.friction = 0.99f;

        this.quadSize = 0.06f + this.random.nextFloat() * 0.04f;
        this.lifetime = 50 + this.random.nextInt(70);
        this.hasPhysics = false;
        this.alpha = 0;
        this.twinkleOffset = this.random.nextFloat() * 10;
        float warm = 0.9f + this.random.nextFloat() * 0.1f;
        this.setColor(1, warm, warm * 0.9f);

        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.xd += (this.random.nextFloat() - 0.5f) * 0.0006f;
        this.yd += (this.random.nextFloat() - 0.5f) * 0.0006f;
        this.zd += (this.random.nextFloat() - 0.5f) * 0.0006f;

        float d = this.age / (float) this.lifetime;
        float twinkle = 0.55f + 0.45f * Mth.sin(this.age * 0.35f + twinkleOffset);
        this.alpha = Mth.sin(d * Mth.PI) * twinkle * 0.85f;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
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