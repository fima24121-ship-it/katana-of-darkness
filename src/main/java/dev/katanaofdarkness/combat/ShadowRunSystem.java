package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.config.KodConfig;
import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.ShadowCloneEntity;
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
    private static final Map<UUID, Long> START = new HashMap<>();
    private static final java.util.Set<UUID> BOOSTED = new java.util.HashSet<>();
    private ShadowRunSystem() {}
    public static void cleanup(UUID playerId) {
        END.remove(playerId);
        NEXT_PULSE.remove(playerId);
        START.remove(playerId);
        BOOSTED.remove(playerId);
    }

    public static void start(PlayerEntity player, long tick, int duration) {
        END.put(player.getUuid(), tick + duration);
        NEXT_PULSE.put(player.getUuid(), tick + 10);
        START.put(player.getUuid(), tick);
        BOOSTED.remove(player.getUuid());
    }
    public static void tick(ServerWorld world, long tick) {
        for (PlayerEntity player : world.getPlayers()) {
            Long end = END.get(player.getUuid());
            if (end == null) continue;
            if (tick >= end) { END.remove(player.getUuid()); NEXT_PULSE.remove(player.getUuid()); START.remove(player.getUuid()); BOOSTED.remove(player.getUuid()); continue; }
            Vec3d look = player.getRotationVec(1.0F).normalize();
            if (!BOOSTED.contains(player.getUuid()) && tick - START.getOrDefault(player.getUuid(), tick) >= 10 && !player.isOnGround()) {
                player.addVelocity(0, 0.72, 0);
                player.velocityModified = true;
                BOOSTED.add(player.getUuid());
                world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY(), player.getZ(), 18, .45, .2, .45, .06);
            }
            float yaw = player.getYaw() * ((float) Math.PI / 180.0F);
            Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3d strafe = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3d input = forward.multiply(player.forwardSpeed).add(strafe.multiply(player.sidewaysSpeed));
            if (input.lengthSquared() > 0.001) {
                double speed = Math.max(0.05, (KodConfig.values.shadowRunSpeed - 1.0) * 0.25);
                Vec3d movement = input.normalize().multiply(speed);
                Vec3d current = player.getVelocity();
                Vec3d blended = current.multiply(0.25).add(movement.multiply(0.75));
                player.setVelocity(blended.x, current.y, blended.z);
                player.velocityModified = true;
            }
            if (!player.isOnGround() && player.isSneaking()) {
                player.addVelocity(0, -0.10, 0);
                player.velocityModified = true;
            }
            if (player.isOnGround() && player.forwardSpeed > 0) player.jump();
            world.spawnParticles(ParticleTypes.SOUL, player.getX(), player.getY()+0.8, player.getZ(), 5, .25, .45, .25, .02);
            world.spawnParticles(ParticleTypes.SMOKE, player.getX(), player.getY()+0.2, player.getZ(), 3, .2, .1, .2, .01);
            if (tick >= NEXT_PULSE.getOrDefault(player.getUuid(), tick + 10)) {
                Vec3d side = new Vec3d(-look.z, 0, look.x).normalize();
                java.util.Set<UUID> hit = new java.util.HashSet<>();
                Vec3d horizontalForward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
                for (int clone = -1; clone <= 1; clone++) {
                    Vec3d spawn = player.getPos().subtract(horizontalForward.multiply(1.0))
                            .add(side.multiply(clone * 0.85)).add(0, 0.05, 0);
                    ShadowCloneEntity afterimage = new ShadowCloneEntity(KatanaOfDarkness.SHADOW_CLONE, world);
                    afterimage.refreshPositionAndAngles(spawn.x, spawn.y, spawn.z, player.getYaw(), 0.0F);
                    afterimage.setNoGravity(true);
                    afterimage.setLifetime(12);
                    afterimage.setVelocity(horizontalForward.multiply(0.36)
                            .add(side.multiply(clone * 0.015)));
                    world.spawnEntity(afterimage);

                    Vec3d center = player.getPos().add(look.multiply(2.5)).add(side.multiply(clone * 1.15));
                    Box range = new Box(center, center).expand(1.35, 1.8, 1.35);
                    world.spawnParticles(ParticleTypes.SOUL, center.x, center.y + .8, center.z, 6, .2, .35, .2, .02);
                    for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, range, e -> e != player && e.isAlive())) {
                        if (hit.add(target.getUuid()) && target.getPos().subtract(player.getPos()).normalize().dotProduct(look) > .1) {
                            target.damage(net.minecraft.entity.damage.DamageSource.player(player), 3.0F);
                        }
                    }
                }
                NEXT_PULSE.put(player.getUuid(), tick + 10);
            }
        }
    }
}
