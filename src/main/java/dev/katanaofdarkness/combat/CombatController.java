package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.config.KodConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** All damage, cooldowns and movement impulses are decided on the logical server. */
public final class CombatController {
    private static final Map<String, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SHADOW_END = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SIPHON_END = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HOLE_END = new ConcurrentHashMap<>();
    private static long tick;
    private CombatController() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tick++;
            for (ServerWorld world : server.getWorlds()) tickWorld(world);
            if ((tick % 200) == 0) {
                COOLDOWNS.keySet().removeIf(key -> server.getPlayerManager().getPlayerList().stream()
                        .noneMatch(player -> key.endsWith(player.getUuidAsString())));
            }
        });
    }

    public static void activate(PlayerEntity player, int ability) {
        if (!(player.getWorld() instanceof ServerWorld)) return;
        switch (ability) {
            case 1 -> dash(player);
            case 2 -> shadowRun(player);
            case 3 -> siphon(player);
            case 4 -> blackHole(player);
            default -> { }
        }
    }

    public static void melee(PlayerEntity player) {
        if (cooling(player, "melee", KodConfig.values.meleeCooldownTicks)) return;
        ServerWorld world = (ServerWorld) player.getWorld();
        int stage = ComboSystem.next(player, tick);
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d center = player.getPos().add(look.multiply(stage == 3 ? 2.5 : 2.0));
        Box area = new Box(center, center).expand(KodConfig.values.meleeRange, 1.7, KodConfig.values.meleeRange);
        for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, area,
                entity -> entity != player && entity.isAlive())) {
            Vec3d delta = target.getPos().subtract(player.getPos()).normalize();
            if (look.dotProduct(delta) > 0.15) {
                float multiplier = stage == 3 ? 1.8F : (stage == 2 ? 1.2F : 1.0F);
                target.damage(DamageSource.player(player), (float) KodConfig.values.meleeDamage * multiplier);
                target.takeKnockback(stage == 3 ? 0.75 : 0.35, -look.x, -look.z);
            }
        }
        player.addVelocity(look.x * 0.16, Math.max(-0.02, look.y * 0.10), look.z * 0.16);
        player.velocityModified = true;
        world.spawnParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, stage, 0.15, 0.12, 0.15, 0);
        world.spawnParticles(ParticleTypes.CRIT, center.x, center.y, center.z, stage * 5, 0.35, 0.25, 0.35, 0.04);
        world.spawnParticles(ParticleTypes.SMOKE, center.x, center.y, center.z, stage * 4, 0.35, 0.25, 0.35, 0.02);
    }

    private static void dash(PlayerEntity player) {
        if (cooling(player, "dash", KodConfig.values.dashCooldownTicks)) return;
        Vec3d direction = player.getRotationVec(1.0F).normalize().multiply(KodConfig.values.dashSpeed);
        player.setVelocity(direction);
        player.velocityModified = true;
        player.fallDistance = 0;
    }

    private static void shadowRun(PlayerEntity player) {
        if (cooling(player, "shadow", KodConfig.values.shadowRunCooldownTicks)) return;
        SHADOW_END.put(player.getUuid(), tick + KodConfig.values.shadowRunDurationTicks);
    }

    private static void siphon(PlayerEntity player) {
        if (cooling(player, "siphon", KodConfig.values.siphonCooldownTicks)) return;
        SIPHON_END.put(player.getUuid(), tick + 100);
    }

    private static void blackHole(PlayerEntity player) {
        if (cooling(player, "hole", KodConfig.values.blackHoleCooldownTicks)) return;
        HOLE_END.put(player.getUuid(), tick + 200);
    }

    private static boolean cooling(PlayerEntity player, String ability, int duration) {
        String key = ability + ":" + player.getUuidAsString();
        Long until = COOLDOWNS.get(key);
        if (until != null && until > tick) return true;
        COOLDOWNS.put(key, tick + duration);
        return false;
    }

    private static void tickWorld(ServerWorld world) {
        for (PlayerEntity player : world.getPlayers()) {
            Long shadow = SHADOW_END.get(player.getUuid());
            if (shadow != null) {
                if (shadow <= tick) SHADOW_END.remove(player.getUuid());
                else if (player.isSprinting()) {
                    Vec3d velocity = player.getVelocity();
                    double factor = (KodConfig.values.shadowRunSpeed - 1.0) * 0.12;
                    player.addVelocity(velocity.x * factor, 0, velocity.z * factor);
                }
            }

            Long siphon = SIPHON_END.get(player.getUuid());
            if (siphon != null) {
                if (siphon <= tick) SIPHON_END.remove(player.getUuid());
                else if (tick % 20 == 0) {
                    Box box = player.getBoundingBox().expand(KodConfig.values.siphonRadius);
                    double healed = 0;
                    for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, box,
                            entity -> entity != player && entity.isAlive())) {
                        float requested = (float) (KodConfig.values.siphonDamagePerSecond
                                + target.getMaxHealth() * KodConfig.values.siphonMaxHealthFractionPerSecond);
                        float dealt = Math.min(requested, target.getHealth());
                        if (target.damage(DamageSource.MAGIC, dealt)) healed += dealt;
                    }
                    if (healed > 0) player.heal((float) Math.min(healed, 8.0));
                }
            }

            Long hole = HOLE_END.get(player.getUuid());
            if (hole != null) {
                if (hole <= tick) HOLE_END.remove(player.getUuid());
                else if (tick % 5 == 0) {
                    Vec3d center = player.getPos().add(0, 10, 0);
                    Box box = player.getBoundingBox().expand(KodConfig.values.blackHoleRadius);
                    for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, box,
                            entity -> entity != player && entity.isAlive())) {
                        Vec3d pull = center.subtract(target.getPos());
                        double distance = Math.max(2.0, pull.length());
                        Vec3d impulse = pull.normalize().multiply(Math.min(0.42, 8.0 / distance));
                        target.addVelocity(impulse.x, impulse.y, impulse.z);
                        if (tick % 20 == 0) {
                            target.damage(DamageSource.MAGIC, (float) (KodConfig.values.blackHoleDamagePerSecond / 4.0));
                        }
                    }
                }
            }
        }
    }
}
