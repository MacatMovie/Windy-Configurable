package xyz.bonfiremc.windy.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.joml.Quaternionf;
import xyz.bonfiremc.windy.LivingWindCompat;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

public class WindParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final boolean windAligned;
    private final float travelYaw;

    protected WindParticle(ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, SpriteSet sprites, int lifetime) {
        super(world, x, y, z, sprites.first());
        this.windAligned = LivingWindCompat.isActive() && Math.hypot(velocityX, velocityZ) > 1.0e-8;
        this.travelYaw = (float)Math.atan2(-velocityZ, velocityX);
        this.xd = velocityX;
        this.yd = velocityY;
        this.zd = velocityZ;
        this.hasPhysics = true;
        this.lifetime = lifetime;
        this.scale(50.5F);
        this.setAlpha(0.5F);
        this.setPos(x, y, z);
        this.setSpriteFromAge(sprites);
        this.sprites = sprites;
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        if (windAligned) {
            // Local +X is the animated travel direction. Select the front face per particle,
            // not per camera yaw: ribbons on the two sides of the player face opposite ways.
            // Existing particles retain their spawn velocity. Use that exact heading,
            // not the latest global direction (which may already have changed).
            float yaw = travelYaw;
            Quaternionf rotation = new Quaternionf().rotateY(yaw);
            Vec3 cam = camera.position();
            float px = (float)(Mth.lerp(partialTick, xo, x) - cam.x);
            float py = (float)(Mth.lerp(partialTick, yo, y) - cam.y);
            float pz = (float)(Mth.lerp(partialTick, zo, z) - cam.z);
            // Local +Z is the front normal of the standard camera-facing quad.
            // A half-turn about local X changes only the face, never the wind axis.
            boolean reverse = Math.sin(yaw) * px + Math.cos(yaw) * pz > 0.0;
            if (reverse) rotation.rotateX((float)Math.PI);
            // Swap only V on the reversed face: the artwork stays upright, and U still
            // increases in the original downwind direction. Submit exactly one quad.
            state.add(getLayer(), px, py, pz, rotation.x, rotation.y, rotation.z, rotation.w,
                    getQuadSize(partialTick), getU0(), getU1(),
                    reverse ? getV1() : getV0(), reverse ? getV0() : getV1(),
                    ARGB.colorFromFloat(alpha, rCol, gCol, bCol), getLightCoords(partialTick));
        } else {
            super.extract(state, camera, partialTick);
        }
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    public static class Normal extends WindParticle {
        private static final int LIFETIME = 50;

        public Normal(ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, SpriteSet sprites) {
            super(world, x, y, z, velocityX, velocityY, velocityZ, sprites, LIFETIME);
        }
    }

    public static class Strong extends WindParticle {
        private static final int LIFETIME = 25;

        public Strong(ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, SpriteSet sprites) {
            super(world, x, y, z, velocityX, velocityY, velocityZ, sprites, LIFETIME);
        }
    }

    public record Factory(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, RandomSource random) {
            return createShiftedParticle(world, x, y, z, velocityX, velocityY, velocityZ, this.sprites, false, random);
        }
    }

    public record StrongFactory(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, RandomSource random) {
            return createShiftedParticle(world, x, y, z, velocityX, velocityY, velocityZ, this.sprites, true, random);
        }
    }


    public static Particle createFromAnchor(ClientLevel world, double x, double y, double z, SpriteSet sprites, boolean strong, RandomSource random) {
        return createShiftedParticle(world, x, y, z, 0.0D, 0.0D, 0.0D, sprites, strong, random);
    }

    private static Particle createShiftedParticle(ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, SpriteSet sprites, boolean strong, RandomSource random) {
        int distance = random.nextInt(30) + 40;
        double angle = random.nextDouble() * Math.PI * 2.0D;
        double newY = y + random.nextInt(15) + random.nextInt(15);
        double shiftedX = (Math.cos(angle) * distance) + x;
        double shiftedZ = (Math.sin(angle) * distance) + z;
        if (LivingWindCompat.isActive()) {
            velocityX = LivingWindCompat.velocityX(strong);
            velocityZ = LivingWindCompat.velocityZ(strong);
        }
        return strong
                ? new Strong(world, shiftedX, newY, shiftedZ, velocityX, velocityY, velocityZ, sprites)
                : new Normal(world, shiftedX, newY, shiftedZ, velocityX, velocityY, velocityZ, sprites);
    }
}
