package dev.katanaofdarkness.combat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-owned shadow sprint with vertical mobility and spectral attack pulses. */
public final class ShadowRunSystem {
    private static final Map<UUID, Long> END = new HashMap<>();
    private static final Map<UUID, Long> NEXT_PULSE = new HashMap<>();
    private ShadowRunSystem() {}
    public static void start(PlayerEntity player, long tick, int duration) {
        END.put(player.getUuid(), tick + duration);
        NEXT_PULSE.put(player.getUuid(), tick + 10);
    }
    public static void tick(ServerWorld world, long tick) {
        for (PlayerEntity player : world.getPlayers()) {
            Long end = END.get(player.getUuid());
            if (end == null) continue;
            if (tick >= end) { END.remove(player.getUuid()); NEXT_PULSE.remove(player.getUuid()); continue; }
            Vec3d look = player.getRotationVec(1.0F).normalize();
            if (player.isSprinting()) {
                Vec3d v = player.getVelocity();
                double speed = 0.18;
                player.addVelocity(look.x * speed, Math.max(-0.02, look.y * speed), look.z * speed);
                player.velocityModified = true;
            }
            if (player.isOnGround() && player.forwardSpeed > 0) player.jump();
            world.spawnParticles(ParticleTypes.SOUL, player.getX(), player.getY()+0.8, player.getZ(), 5, .25, .45, .25, .02);
            world.spawnParticles(ParticleTypes.SMOKE, player.getX(), player.getY()+0.2, player.getZ(), 3, .2, .1, .2, .01);
            if (tick >= NEXT_PULSE.getOrDefault(player.getUuid(), tick + 10)) {
                Vec3d center = player.getPos().add(look.multiply(2.5));
                Box range = new Box(center, center).expand(2.3, 1.8, 2.3);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, range,
                        e -> e != player && e.isAlive())) {
                    if (target.getPos().subtract(player.getPos()).normalize().dotProduct(look) > .25) {
                        target.damage(net.minecraft.entity.damage.DamageSource.player(player), 3.0F);
                    }
                }
                world.spawnParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 2, .4, .3, .4, 0);
                NEXT_PULSE.put(player.getUuid(), tick + 10);
            }
        }
    }
}
