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
    public static void ring(ServerWorld world, Vec3d center, double radius, ParticleEffect particle, int count) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2.0 * i / count;
            double x = center.x + Math.cos(a) * radius;
            double z = center.z + Math.sin(a) * radius;
            world.spawnParticles(particle, x, center.y, z, 1, 0, 0, 0, 0);
        }
    }
}
