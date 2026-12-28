package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.config.KodConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import dev.katanaofdarkness.network.KodNetwork;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.SlashVisualEntity;
import dev.katanaofdarkness.entity.ShadowCloneEntity;
import dev.katanaofdarkness.entity.SiphonLinkEntity;
import java.util.Comparator;
import net.minecraft.entity.MovementType;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** All damage, cooldowns and movement impulses are decided on the logical server. */
public final class CombatController {
    private static final Map<String, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SIPHON_END = new ConcurrentHashMap<>();
    private static final Map<UUID, DashState> DASHES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HOLE_CHARGE_START = new ConcurrentHashMap<>();
    private static long tick;
    private CombatController() {}

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.player.getUuid();
            String suffix = ":" + id;
            COOLDOWNS.keySet().removeIf(key -> key.endsWith(suffix));
            SIPHON_END.remove(id);
            DASHES.remove(id);
            HOLE_CHARGE_START.remove(id);
            CoinSystem.cleanup(id);
            ShadowRunSystem.cleanup(id);
            BlackHoleSystem.cleanup(id);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tick++;
            for (ServerWorld world : server.getWorlds()) {
                tickWorld(world);
                CoinSystem.tick(world);
                ShadowRunSystem.tick(world, tick);
                BlackHoleSystem.tick(world, tick);
            }
            if ((tick % 5) == 0) {
                for (PlayerEntity player : server.getPlayerManager().getPlayerList()) {
                    if (!hasKatana(player)) continue;
                    net.minecraft.network.PacketByteBuf state = PacketByteBufs.create();
                    writeCooldown(state, player, "dash", KodConfig.values.dashCooldownTicks);
                    writeCooldown(state, player, "shadow", KodConfig.values.shadowRunCooldownTicks);
                    writeCooldown(state, player, "siphon", KodConfig.values.siphonCooldownTicks);
                    writeCooldown(state, player, "hole", KodConfig.values.blackHoleCooldownTicks);
                    state.writeVarInt(CoinSystem.getCooldownRemaining(player));
                    state.writeVarInt(Math.max(KodConfig.values.coinCooldownTicks, KodConfig.values.precisionCooldownTicks));
                    state.writeVarInt(CoinSystem.getPrecisionHits(player));
                    ServerPlayNetworking.send((net.minecraft.server.network.ServerPlayerEntity) player, KodNetwork.HUD_STATE, state);
                }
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
            case 5 -> beginBlackHoleCharge(player);
            case 6 -> HOLE_CHARGE_START.remove(player.getUuid());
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
        SlashVisualEntity slash = new SlashVisualEntity(KatanaOfDarkness.SLASH_VISUAL, world);
        slash.refreshPositionAndAngles(center.x, center.y + 0.9, center.z, player.getYaw(), player.getPitch());
        slash.setStage(stage);
        world.spawnEntity(slash);
    }

    private static void dash(PlayerEntity player) {
        if (cooling(player, "dash", KodConfig.values.dashCooldownTicks)) return;
        Vec3d direction = player.getRotationVec(1.0F).normalize();
        DASHES.put(player.getUuid(), new DashState(direction, Math.max(0.0, KodConfig.values.dashDistance)));
        player.fallDistance = 0;
        ServerWorld world = (ServerWorld) player.getWorld();
        VfxManager.dashWave(world, player.getPos().add(0.0, 0.08, 0.0));
        SlashVisualEntity dashSlash = new SlashVisualEntity(KatanaOfDarkness.SLASH_VISUAL, world);
        Vec3d slashAt = player.getPos().add(direction.multiply(1.35));
        dashSlash.refreshPositionAndAngles(slashAt.x, slashAt.y + 0.95, slashAt.z, player.getYaw(), player.getPitch());
        dashSlash.setStage(3);
        world.spawnEntity(dashSlash);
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

    private static void beginBlackHoleCharge(PlayerEntity player) {
        HOLE_CHARGE_START.putIfAbsent(player.getUuid(), tick);
    }

    private static void blackHole(PlayerEntity player) {
        Long chargeStarted = HOLE_CHARGE_START.remove(player.getUuid());
        if (chargeStarted == null || tick - chargeStarted < KodConfig.values.blackHoleChargeTicks) return;
        if (cooling(player, "hole", KodConfig.values.blackHoleCooldownTicks)) return;
        BlackHoleSystem.start(player, tick);
        SoundManager.singularity(player);
    }

    private static boolean hasKatana(PlayerEntity player) {
        return player.getMainHandStack().isOf(dev.katanaofdarkness.KatanaOfDarkness.KATANA)
                || player.getOffHandStack().isOf(dev.katanaofdarkness.KatanaOfDarkness.KATANA);
    }

    private static void writeCooldown(net.minecraft.network.PacketByteBuf buffer, PlayerEntity player,
                                       String ability, int duration) {
        String key = ability + ":" + player.getUuidAsString();
        long remaining = COOLDOWNS.getOrDefault(key, 0L) - tick;
        buffer.writeVarInt((int) Math.max(0L, remaining));
        buffer.writeVarInt(Math.max(1, duration));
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
                Vec3d beforeDash = player.getPos();
                Vec3d step = dash.direction.multiply(stepDistance);
                player.move(MovementType.SELF, step);
                player.fallDistance = 0.0F;
                if (tick % 2 == 0) {
                    ShadowCloneEntity afterimage = new ShadowCloneEntity(KatanaOfDarkness.SHADOW_CLONE, world);
                    afterimage.refreshPositionAndAngles(beforeDash.x, beforeDash.y, beforeDash.z,
                            player.getYaw(), player.getPitch());
                    afterimage.setLifetime(7);
                    afterimage.setVelocity(Vec3d.ZERO);
                    world.spawnEntity(afterimage);
                }
                dash.distanceRemaining -= stepDistance;
                if (dash.distanceRemaining <= 0.0001 || player.horizontalCollision || player.verticalCollision) {
                    player.fallDistance = 0.0F;
                    DASHES.remove(player.getUuid());
                }
            }

            Long siphon = SIPHON_END.get(player.getUuid());
            if (siphon != null) {
                if (siphon <= tick) SIPHON_END.remove(player.getUuid());
                else if (tick % 20 == 0) {
                    Box box = player.getBoundingBox().expand(KodConfig.values.siphonRadius);
                    double healed = 0;
                    java.util.List<LivingEntity> targets = world.getEntitiesByClass(LivingEntity.class, box,
                            entity -> entity != player && entity.isAlive()).stream()
                            .sorted(Comparator.comparingDouble(entity -> entity.squaredDistanceTo(player)))
                            .toList();
                    int renderedLinks = 0;
                    for (LivingEntity target : targets) {
                        float requested = (float) (KodConfig.values.siphonDamagePerSecond
                                + target.getMaxHealth() * KodConfig.values.siphonMaxHealthFractionPerSecond);
                        float before = target.getHealth();
                        target.damage(DamageSource.MAGIC, requested);
                        healed += Math.max(0.0F, before - target.getHealth());
                        if (renderedLinks < 8) {
                            SiphonLinkEntity link = new SiphonLinkEntity(KatanaOfDarkness.SIPHON_LINK, world);
                            double targetY = target.getY() + target.getHeight() * 0.55;
                            link.refreshPositionAndAngles(target.getX(), targetY, target.getZ(), 0.0F, 0.0F);
                            link.setOrigin(player.getX(), player.getY() + 1.0, player.getZ());
                            link.setLifetime(20);
                            world.spawnEntity(link);
                            renderedLinks++;
                        }
                    }
                    if (healed > 0) player.heal((float) Math.min(healed, 8.0));
                }
            }


        }
    }
}
