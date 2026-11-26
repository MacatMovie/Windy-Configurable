package xyz.bonfiremc.windy.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import xyz.bonfiremc.windy.LivingWindCompat;

public class WindParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    /**
     * Minecraft 1.20.1 only exposes camera-facing SingleQuadParticle rendering, so Windy
     * renders the quad itself when Living Wind has a synchronized wind state. The sprite UV layout makes the
     * visible animation travel opposite local +X, so the ribbon is rotated accordingly to
     * make the animation travel in Living Wind's horizontal wind direction.
     */
    private static Quaternionf livingWindRotation() {
        double windX = LivingWindCompat.velocityX(false);
        double windZ = LivingWindCompat.velocityZ(false);
        double length = Math.sqrt(windX * windX + windZ * windZ);

        if (length < 1.0E-8D) {
            // Match the 1.21.1 implementation: never fall back to a camera-facing billboard
            // merely because the synchronized wind vector is momentarily zero.
            return new Quaternionf();
        }

        windX /= length;
        windZ /= length;
        // The particle sprite's animation direction is opposite local +X because of
        // TextureSheetParticle's UV layout. Flip the world-space ribbon by 180 degrees so
        // the visible animation travels with the wind instead of back toward its source.
        float yaw = (float) (Math.atan2(-windZ, windX) + Math.PI);
        return new Quaternionf().rotateY(yaw);
    }

    protected WindParticle(ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, SpriteSet sprites, int lifetime) {
        super(world, x, y, z, velocityX, velocityY, velocityZ);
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
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        if (!LivingWindCompat.isActive()) {
            super.render(buffer, camera, partialTick);
            return;
        }

        renderLivingWindQuad(buffer, camera, livingWindRotation(), partialTick);
    }

    private void renderLivingWindQuad(VertexConsumer buffer, Camera camera, Quaternionf rotation, float partialTick) {
        Vec3 cameraPos = camera.getPosition();
        float renderX = (float) (this.xo + (this.x - this.xo) * partialTick - cameraPos.x);
        float renderY = (float) (this.yo + (this.y - this.yo) * partialTick - cameraPos.y);
        float renderZ = (float) (this.zo + (this.z - this.zo) * partialTick - cameraPos.z);
        float quadSize = this.getQuadSize(partialTick);

        Vector3f[] corners = new Vector3f[]{
                new Vector3f(-1.0F, -1.0F, 0.0F),
                new Vector3f(-1.0F, 1.0F, 0.0F),
                new Vector3f(1.0F, 1.0F, 0.0F),
                new Vector3f(1.0F, -1.0F, 0.0F)
        };

        for (Vector3f corner : corners) {
            corner.rotate(rotation);
            corner.mul(quadSize);
            corner.add(renderX, renderY, renderZ);
        }

        float u0 = this.getU0();
        float u1 = this.getU1();
        float v0 = this.getV0();
        float v1 = this.getV1();
        int light = this.getLightColor(partialTick);

        // Front face.
        renderVertex(buffer, corners[0], u1, v1, light);
        renderVertex(buffer, corners[1], u1, v0, light);
        renderVertex(buffer, corners[2], u0, v0, light);
        renderVertex(buffer, corners[3], u0, v1, light);

        // Back face. Render the same physical corners with reversed winding so the ribbon
        // remains visible from either side. Keeping each corner's original UV also mirrors
        // the texture naturally when viewed from behind, matching the fixed 1.21.1 behavior.
        renderVertex(buffer, corners[3], u0, v1, light);
        renderVertex(buffer, corners[2], u0, v0, light);
        renderVertex(buffer, corners[1], u1, v0, light);
        renderVertex(buffer, corners[0], u1, v1, light);
    }

    private void renderVertex(VertexConsumer buffer, Vector3f position, float u, float v, int light) {
        buffer.vertex(position.x(), position.y(), position.z())
                .uv(u, v)
                .color(this.rCol, this.gCol, this.bCol, this.alpha)
                .uv2(light)
                .endVertex();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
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
        public Particle createParticle(SimpleParticleType parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
            return createShiftedParticle(world, x, y, z, velocityX, velocityY, velocityZ, this.sprites, false);
        }
    }

    public record StrongFactory(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
            return createShiftedParticle(world, x, y, z, velocityX, velocityY, velocityZ, this.sprites, true);
        }
    }


    public static Particle createFromAnchor(ClientLevel world, double x, double y, double z, SpriteSet sprites, boolean strong) {
        return createShiftedParticle(world, x, y, z, 0.0D, 0.0D, 0.0D, sprites, strong);
    }

    private static Particle createShiftedParticle(ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, SpriteSet sprites, boolean strong) {
        RandomSource random = world.random;
        int distance = random.nextInt(30) + 40;
        double angle = random.nextDouble() * Math.PI * 2.0D;
        double newY = y + random.nextInt(15) + random.nextInt(15);
        double shiftedX = (Math.cos(angle) * distance) + x;
        double shiftedZ = (Math.sin(angle) * distance) + z;
        double resolvedVelocityX = velocityX;
        double resolvedVelocityZ = velocityZ;
        if (LivingWindCompat.isActive()) {
            resolvedVelocityX = LivingWindCompat.velocityX(strong);
            resolvedVelocityZ = LivingWindCompat.velocityZ(strong);
        }
        return strong
                ? new Strong(world, shiftedX, newY, shiftedZ, resolvedVelocityX, velocityY, resolvedVelocityZ, sprites)
                : new Normal(world, shiftedX, newY, shiftedZ, resolvedVelocityX, velocityY, resolvedVelocityZ, sprites);
    }
}
