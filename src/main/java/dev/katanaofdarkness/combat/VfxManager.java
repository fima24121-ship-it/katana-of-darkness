package dev.katanaofdarkness.combat;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Bounded particle helpers for consistent dark/white combat effects. */
public final class VfxManager {
    private VfxManager() {}
    public static void slash(ServerWorld world, Vec3d origin, Vec3d forward, int stage) {
        Vec3d side = new Vec3d(-forward.z, 0, forward.x).normalize();
        int points = 7 + stage * 3;
        for (int i = 0; i < points; i++) {
            double angle = -1.15 + 2.3 * i / (points - 1.0);
            Vec3d offset = side.multiply(Math.sin(angle) * 2.0).add(forward.multiply(Math.cos(angle) * 1.4));
            Vec3d at = origin.add(offset).add(0, 0.9 + Math.sin(angle) * 0.35, 0);
            world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }
    public static void dashWake(ServerWorld world, Vec3d at) {
        ring(world, at, 1.8, ParticleTypes.SOUL, 18);
        ring(world, at, 1.1, ParticleTypes.END_ROD, 12);
    }
    /** Layered orbital core used by the ultimate; particle counts stay bounded per tick. */
    public static void singularity(ServerWorld world, Vec3d center, long age) {
        double rotation = age * 0.12;
        world.spawnParticles(ParticleTypes.PORTAL, center.x, center.y, center.z, 10, 0.45, 0.45, 0.45, 0.08);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 5, 0.28, 0.28, 0.28, 0.025);
        for (int ring = 0; ring < 3; ring++) {
            double radius = 1.8 + ring * 0.9;
            double y = Math.sin(rotation + ring * 1.1) * (0.25 + ring * 0.12);
            for (int i = 0; i < 16; i++) {
                double angle = rotation + i * Math.PI * 2.0 / 16.0 + ring * 0.7;
                double x = center.x + Math.cos(angle) * radius;
                double z = center.z + Math.sin(angle) * radius;
                world.spawnParticles(ring == 1 ? ParticleTypes.END_ROD : ParticleTypes.SOUL,
                        x, center.y + y, z, 1, 0, 0, 0, 0);
            }
        }
        // Rotating 4-block energy shell: 32 evenly distributed points per tick.
        for (int i = 0; i < 32; i++) {
            double vertical = 1.0 - 2.0 * (i + 0.5) / 32.0;
            double horizontal = Math.sqrt(1.0 - vertical * vertical);
            double angle = i * 2.399963229728653 + rotation;
            double x = center.x + Math.cos(angle) * horizontal * 4.0;
            double y = center.y + vertical * 4.0;
            double z = center.z + Math.sin(angle) * horizontal * 4.0;
            world.spawnParticles(i % 4 == 0 ? ParticleTypes.END_ROD : ParticleTypes.SOUL_FIRE_FLAME,
                    x, y, z, 1, 0, 0, 0, 0);
        }
        if (age % 5 == 0) ring(world, center, 4.2, ParticleTypes.ELECTRIC_SPARK, 28);
    }

    /** Five distinct vertical electric columns form the ultimate's closing lightning pattern. */
    public static void finalLightning(ServerWorld world, Vec3d center) {
        for (int strike = 0; strike < 5; strike++) {
            double angle = strike * Math.PI * 2.0 / 5.0;
            double x = center.x + Math.cos(angle) * (3.0 + (strike % 2) * 1.5);
            double z = center.z + Math.sin(angle) * (3.0 + (strike % 2) * 1.5);
            for (int segment = 0; segment < 12; segment++) {
                double y = center.y + 6.0 - segment;
                double jitterX = Math.sin(segment * 2.4 + strike) * 0.55;
                double jitterZ = Math.cos(segment * 1.8 + strike) * 0.55;
                world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x + jitterX, y, z + jitterZ,
                        3, 0.12, 0.18, 0.12, 0.03);
                world.spawnParticles(ParticleTypes.END_ROD, x + jitterX, y, z + jitterZ,
                        1, 0, 0, 0, 0);
            }
        }
    }

    public static void ring(ServerWorld world, Vec3d center, double radius, ParticleEffect particle, int count) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2.0 * i / count;
            double x = center.x + Math.cos(a) * radius;
            double z = center.z + Math.sin(a) * radius;
            world.spawnParticles(particle, x, center.y, z, 1, 0, 0, 0, 0);
        }
    }
}
