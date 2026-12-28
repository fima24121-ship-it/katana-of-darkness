package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.config.KodConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** All damage, cooldowns and movement impulses are decided on the logical server. */
public final class CombatController {
    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SHADOW_END = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SIPHON_END = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HOLE_END = new ConcurrentHashMap<>();
    private static long tick;
    private CombatController() {}
    public static void register() { ServerTickEvents.END_SERVER_TICK.register(server -> {
        tick++;
        for (var world : server.getWorlds()) tickWorld(world);
        if ((tick % 200) == 0) COOLDOWNS.keySet().removeIf(id -> !server.getPlayerManager().getPlayerList().stream().anyMatch(p -> p.getUuid().equals(id)));
    }); }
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
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d center = player.getPos().add(look.multiply(2.0));
        Box area = new Box(center, center).expand(KodConfig.values.meleeRange, 1.7, KodConfig.values.meleeRange);
        for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
            Vec3d delta = target.getPos().subtract(player.getPos()).normalize();
            if (look.dotProduct(delta) > 0.15) { target.damage(player.getDamageSources().playerAttack(player), (float) KodConfig.values.meleeDamage); target.takeKnockback(0.35, -look.x, -look.z); }
        }
        player.addVelocity(look.x * 0.16, Math.max(-0.02, look.y * 0.10), look.z * 0.16);
        player.velocityModified = true;
        world.getPlayers().forEach(p -> { if (p.squaredDistanceTo(player) < 32 * 32) p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.ParticleS2CPacket(net.minecraft.particle.ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 0, 0, 0, 0, 1)); });
    }
    private static void dash(PlayerEntity p) {
        if (cooling(p, "dash", KodConfig.values.dashCooldownTicks)) return;
        Vec3d d = p.getRotationVec(1.0F).normalize().multiply(KodConfig.values.dashSpeed);
        p.setVelocity(d); p.velocityModified = true; p.fallDistance = 0;
    }
    private static void shadowRun(PlayerEntity p) {
        if (cooling(p, "shadow", KodConfig.values.shadowRunCooldownTicks)) return;
        SHADOW_END.put(p.getUuid(), tick + KodConfig.values.shadowRunDurationTicks);
    }
    private static void siphon(PlayerEntity p) {
        if (cooling(p, "siphon", KodConfig.values.siphonCooldownTicks)) return;
        SIPHON_END.put(p.getUuid(), tick + 100);
    }
    private static void blackHole(PlayerEntity p) {
        if (cooling(p, "hole", KodConfig.values.blackHoleCooldownTicks)) return;
        HOLE_END.put(p.getUuid(), tick + 200);
    }
    private static boolean cooling(PlayerEntity p, String key, int duration) {
        String id = key + ":" + p.getUuid();
        Long until = COOLDOWNS.get(UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        if (until != null && until > tick) return true;
        COOLDOWNS.put(UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8)), tick + duration);
        return false;
    }
    private static void tickWorld(ServerWorld world) {
        for (PlayerEntity p : world.getPlayers()) {
            Long shadow = SHADOW_END.get(p.getUuid());
            if (shadow != null) {
                if (shadow <= tick) SHADOW_END.remove(p.getUuid());
                else { Vec3d v = p.getVelocity(); if (p.isSprinting()) p.addVelocity(v.x * (KodConfig.values.shadowRunSpeed - 1) * 0.12, 0, v.z * (KodConfig.values.shadowRunSpeed - 1) * 0.12); }
            }
            Long siphon = SIPHON_END.get(p.getUuid());
            if (siphon != null) {
                if (siphon <= tick) SIPHON_END.remove(p.getUuid());
                else if (tick % 20 == 0) {
                    Box box = p.getBoundingBox().expand(KodConfig.values.siphonRadius);
                    double healed = 0;
                    for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, box, x -> x != p && x.isAlive())) {
                        float dealt = (float) Math.min(KodConfig.values.siphonDamagePerSecond + e.getMaxHealth() * KodConfig.values.siphonMaxHealthFractionPerSecond, e.getHealth());
                        if (e.damage(world.getDamageSources().magic(), dealt)) healed += dealt;
                    }
                    if (healed > 0) p.heal((float) Math.min(healed, 8.0));
                }
            }
            Long hole = HOLE_END.get(p.getUuid());
            if (hole != null) {
                if (hole <= tick) HOLE_END.remove(p.getUuid());
                else if (tick % 5 == 0) {
                    Vec3d center = p.getPos().add(0, 10, 0);
                    for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(KodConfig.values.blackHoleRadius), x -> x != p && x.isAlive())) {
                        Vec3d pull = center.subtract(e.getPos()); double dist = Math.max(2, pull.length());
                        e.addVelocity(pull.normalize().multiply(Math.min(0.42, 8.0 / dist)));
                        if (tick % 20 == 0) e.damage(world.getDamageSources().magic(), (float) (KodConfig.values.blackHoleDamagePerSecond / 4.0));
                    }
                }
            }
        }
    }
}
