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
import net.minecraft.entity.MovementType;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** All damage, cooldowns and movement impulses are decided on the logical server. */
public final class CombatController {
    private static final Map<String, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SIPHON_END = new ConcurrentHashMap<>();
    private static final Map<UUID, DashState> DASHES = new ConcurrentHashMap<>();
    private static long tick;
    private CombatController() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tick++;
            for (ServerWorld world : server.getWorlds()) {
                tickWorld(world);
                CoinSystem.tick(world);
                ShadowRunSystem.tick(world, tick);
                BlackHoleSystem.tick(world, tick);
            }
            if ((tick % 200) == 0) {
                COOLDOWNS.keySet().removeIf(key -> server.getPlayerManager().getPlayerList().stream()
                        .noneMatch(player -> key.endsWith(player.getUuidAsString())));
            }
        });
    }

    public static void activate(PlayerEntity player, int ability) {
        if (!(player.getWorld() instanceof ServerWorld) || !hasKatana(player)) return;
        switch (ability) {
            case 1 -> dash(player);
            case 2 -> shadowRun(player);
            case 3 -> siphon(player);
            case 4 -> blackHole(player);
            default -> { }
        }
    }

    public static void melee(PlayerEntity player) {
        if (!hasKatana(player) || cooling(player, "melee", KodConfig.values.meleeCooldownTicks)) return;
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
                target.takeKnockback(stage == 3 ? KodConfig.values.meleeFinalKnockback : KodConfig.values.meleeFirstKnockback, -look.x, -look.z);
            }
        }
        player.addVelocity(look.x * 0.16, Math.max(-0.02, look.y * 0.10), look.z * 0.16);
        player.velocityModified = true;
        SoundManager.slash(player, stage);
        VfxManager.slash(world, player.getPos(), look, stage);
        world.spawnParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, stage, 0.15, 0.12, 0.15, 0);
        world.spawnParticles(ParticleTypes.CRIT, center.x, center.y, center.z, stage * 5, 0.35, 0.25, 0.35, 0.04);
        world.spawnParticles(ParticleTypes.SMOKE, center.x, center.y, center.z, stage * 4, 0.35, 0.25, 0.35, 0.02);
    }

    private static void dash(PlayerEntity player) {
        if (cooling(player, "dash", KodConfig.values.dashCooldownTicks)) return;
        Vec3d direction = player.getRotationVec(1.0F).normalize();
        double dashSpeed = Math.max(0.25, KodConfig.values.dashSpeed);
        DASHES.put(player.getUuid(), new DashState(direction, Math.max(0.0, KodConfig.values.dashDistance)));
        player.fallDistance = 0;
        SoundManager.dash(player);
    }

    private static void shadowRun(PlayerEntity player) {
        if (cooling(player, "shadow", KodConfig.values.shadowRunCooldownTicks)) return;
        ShadowRunSystem.start(player, tick, KodConfig.values.shadowRunDurationTicks);
    }

    private static void siphon(PlayerEntity player) {
        if (cooling(player, "siphon", KodConfig.values.siphonCooldownTicks)) return;
        SIPHON_END.put(player.getUuid(), tick + KodConfig.values.siphonDurationTicks);
        SoundManager.siphon(player);
    }

    private static void blackHole(PlayerEntity player) {
        if (cooling(player, "hole", KodConfig.values.blackHoleCooldownTicks)) return;
        BlackHoleSystem.start(player, tick);
        SoundManager.singularity(player);
    }

    private static boolean hasKatana(PlayerEntity player) {
        return player.getMainHandStack().isOf(dev.katanaofdarkness.KatanaOfDarkness.KATANA)
                || player.getOffHandStack().isOf(dev.katanaofdarkness.KatanaOfDarkness.KATANA);
    }

    private static boolean cooling(PlayerEntity player, String ability, int duration) {
        String key = ability + ":" + player.getUuidAsString();
        Long until = COOLDOWNS.get(key);
        if (until != null && until > tick) return true;
        COOLDOWNS.put(key, tick + duration);
        return false;
    }

    private static final class DashState {
        final Vec3d direction; double distanceRemaining;
        DashState(Vec3d direction, double distanceRemaining) { this.direction = direction; this.distanceRemaining = distanceRemaining; }
    }

    private static void tickWorld(ServerWorld world) {
        for (PlayerEntity player : world.getPlayers()) {
            DashState dash = DASHES.get(player.getUuid());
            if (dash != null) {
                double stepDistance = Math.min(dash.distanceRemaining, Math.max(0.25, KodConfig.values.dashSpeed));
                Vec3d step = dash.direction.multiply(stepDistance);
                player.move(MovementType.SELF, step);
                dash.distanceRemaining -= stepDistance;
                VfxManager.dashWake(world, player.getPos().add(0, 0.8, 0));
                world.spawnParticles(ParticleTypes.SWEEP_ATTACK, player.getX(), player.getY() + 0.8, player.getZ(), 3, 0.35, 0.25, 0.35, 0);
                if (dash.distanceRemaining <= 0.0001 || player.horizontalCollision || player.verticalCollision) DASHES.remove(player.getUuid());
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
                        float before = target.getHealth();
                        target.damage(DamageSource.MAGIC, requested);
                        healed += Math.max(0.0F, before - target.getHealth());
                    }
                    if (healed > 0) player.heal((float) Math.min(healed, 8.0));
                }
            }


        }
    }
}
