package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.config.KodConfig;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Timed singularity with staged charge, pull, damage and a final shockwave. */
public final class BlackHoleSystem {
    private static final Map<UUID, Singularity> ACTIVE = new HashMap<>();
    private BlackHoleSystem() {}
    public static void start(PlayerEntity player, long tick) {
        if (ACTIVE.containsKey(player.getUuid())) return;
        ACTIVE.put(player.getUuid(), new Singularity(player.getPos().add(0, 10, 0), tick));
    }
    public static void tick(ServerWorld world, long tick) {
        ACTIVE.entrySet().removeIf(entry -> {
            PlayerEntity owner = world.getPlayerByUuid(entry.getKey());
            if (owner == null || owner.isRemoved()) return true;
            Singularity s = entry.getValue();
            long elapsed = tick - s.start;
            Vec3d c = s.center;
            if (elapsed < 20) {
                world.spawnParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 24, 1.2, 1.2, 1.2, 0.12);
                return false;
            }
            if (elapsed <= 220) {
                world.spawnParticles(ParticleTypes.SOUL, c.x, c.y, c.z, 14, 0.8, 0.8, 0.8, 0.08);
                world.spawnParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 8, 0.6, 0.6, 0.6, 0.03);
                Box box = new Box(c, c).expand(KodConfig.values.blackHoleRadius);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, box,
                        e -> e != owner && e.isAlive())) {
                    Vec3d delta = c.subtract(target.getPos());
                    double distance = Math.max(2, delta.length());
                    double strength = Math.min(0.38, 7.5 / distance);
                    Vec3d force = delta.normalize().multiply(strength);
                    target.addVelocity(force.x, force.y, force.z);
                    if (elapsed % 20 == 0) target.damage(net.minecraft.entity.damage.DamageSource.MAGIC,
                            (float) KodConfig.values.blackHoleDamagePerSecond);
                }
                return false;
            }
            if (!s.finished) {
                s.finished = true;
                world.spawnParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 5, 1.2, 1.2, 1.2, 0.02);
                Box shock = new Box(c, c).expand(24);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, shock,
                        e -> e != owner && e.isAlive())) {
                    Vec3d away = target.getPos().subtract(c).normalize();
                    target.addVelocity(away.x * 2.2, Math.max(0.8, away.y * 2.2), away.z * 2.2);
                    target.damage(net.minecraft.entity.damage.DamageSource.MAGIC, 18.0F);
                }
                for (int i=0;i<5;i++) {
                    world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, c.x + i*1.3, c.y, c.z - i*0.8, 22, .3, 2, .3, .1);
                }
            }
            return elapsed > 230;
        });
    }
    private static final class Singularity {
        final Vec3d center; final long start; boolean finished;
        Singularity(Vec3d center,long start){this.center=center;this.start=start;}
    }
}
