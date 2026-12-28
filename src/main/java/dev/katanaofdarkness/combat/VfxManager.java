package dev.katanaofdarkness.combat;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Bounded particle helpers for consistent dark/white combat effects. */
public final class VfxManager {
    private VfxManager() {}
    public static void dashWake(ServerWorld world, Vec3d at) {
        ring(world, at, 1.8, ParticleTypes.SOUL, 18);
        ring(world, at, 1.1, ParticleTypes.END_ROD, 12);
    }
    /** Layered orbital core used by the ultimate; particle counts stay bounded per tick. */
    public static void singularity(ServerWorld world, Vec3d center, long age) {
        double rotation = age * 0.12;
        world.spawnParticles(ParticleTypes.PORTAL, center.x, center.y, center.z, 4, 0.35, 0.35, 0.35, 0.05);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 2, 0.22, 0.22, 0.22, 0.015);
        // The 3D singularity mesh supplies the large shell; particles are restrained accents.
        for (int ring = 0; ring < 2; ring++) {
            double radius = 1.9 + ring * 0.85;
            double y = Math.sin(rotation + ring * 1.1) * (0.20 + ring * 0.10);
            for (int i = 0; i < 10; i++) {
                double angle = rotation + i * Math.PI * 2.0 / 10.0 + ring * 0.7;
                double x = center.x + Math.cos(angle) * radius;
                double z = center.z + Math.sin(angle) * radius;
                world.spawnParticles(ring == 1 ? ParticleTypes.END_ROD : ParticleTypes.SOUL,
                        x, center.y + y, z, 1, 0, 0, 0, 0);
            }
        }
        for (int i = 0; i < 14; i++) {
            double vertical = 1.0 - 2.0 * (i + 0.5) / 14.0;
            double horizontal = Math.sqrt(1.0 - vertical * vertical);
            double angle = i * 2.399963229728653 + rotation;
            world.spawnParticles(i % 3 == 0 ? ParticleTypes.END_ROD : ParticleTypes.SOUL_FIRE_FLAME,
                    center.x + Math.cos(angle) * horizontal * 3.2,
                    center.y + vertical * 3.2,
                    center.z + Math.sin(angle) * horizontal * 3.2, 1, 0, 0, 0, 0);
        }
        if (age % 10 == 0) ring(world, center, 4.0, ParticleTypes.ELECTRIC_SPARK, 16);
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
