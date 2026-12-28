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
        ACTIVE.put(player.getUuid(), new Singularity((ServerWorld) player.getWorld(), player.getPos().add(0, 10, 0), tick));
    }
    public static void tick(ServerWorld world, long tick) {
        ACTIVE.entrySet().removeIf(entry -> {
            Singularity s = entry.getValue();
            if (s.world != world) return false;
            PlayerEntity owner = world.getPlayerByUuid(entry.getKey());
            if (owner == null || owner.isRemoved()) return true;
            long elapsed = tick - s.start;
            Vec3d c = s.center;
            if (elapsed < KodConfig.values.blackHoleFreezeTicks) {
                Box freeze = new Box(c, c).expand(KodConfig.values.blackHoleFreezeRadius);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, freeze,
                        e -> e != owner && e.isAlive())) {
                    Vec3d locked = s.frozenPositions.computeIfAbsent(target.getUuid(), id -> target.getPos());
                    target.refreshPositionAndAngles(locked.x, locked.y, locked.z, target.getYaw(), target.getPitch());
                    target.setVelocity(Vec3d.ZERO);
                    target.velocityModified = true;
                }
                world.spawnParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 24, 1.2, 1.2, 1.2, 0.12);
                return false;
            }
            if (elapsed <= KodConfig.values.blackHoleDurationTicks) {
                VfxManager.singularity(world, c, pullElapsed);
                Box box = new Box(c, c).expand(KodConfig.values.blackHoleRadius);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, box,
                        e -> e != owner && e.isAlive())) {
                    Vec3d delta = c.subtract(target.getPos());
                    double distance = Math.max(2, delta.length());
                    double strength = Math.min(0.38, 7.5 / distance);
                    Vec3d force = delta.normalize().multiply(strength);
                    target.addVelocity(force.x, force.y, force.z);
                    if (pullElapsed > 0 && pullElapsed % 20 == 0) target.damage(net.minecraft.entity.damage.DamageSource.MAGIC,
                            (float) KodConfig.values.blackHoleDamagePerSecond);
                }
                return false;
            }
            if (!s.finished) {
                s.finished = true;
                world.spawnParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 5, 1.2, 1.2, 1.2, 0.02);
                Box shock = new Box(c, c).expand(KodConfig.values.blackHoleShockwaveRadius);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, shock,
                        e -> e != owner && e.isAlive())) {
                    Vec3d away = target.getPos().subtract(c).normalize();
                    target.addVelocity(away.x * 2.2, Math.max(0.8, away.y * 2.2), away.z * 2.2);
                    target.damage(net.minecraft.entity.damage.DamageSource.MAGIC,
                            (float) KodConfig.values.blackHoleShockwaveDamage);
                }
                consumeEligibleTerrain(world, owner, c);
                VfxManager.finalLightning(world, c);
            }
            return elapsed > KodConfig.values.blackHoleDurationTicks + 10;
        });
    }
    private static void consumeEligibleTerrain(ServerWorld world, PlayerEntity owner, Vec3d center) {
        if (!KodConfig.values.allowTerrainDestruction) return;
        int radius = Math.max(10, Math.min(20, KodConfig.values.blackHoleTerrainRadius));
        BlockPos origin = new BlockPos(center);
        for (BlockPos pos : BlockPos.iterateOutwards(origin, radius, radius, radius)) {
            if (pos.getSquaredDistance(origin) > radius * radius) continue;
            if (!world.canPlayerModifyAt(owner, pos)) continue;
            String id = world.getBlockState(pos).getBlock().getTranslationKey();
            if (!(id.endsWith(".stone") || id.endsWith(".deepslate") || id.endsWith(".dirt")
                    || id.endsWith(".grass_block") || id.endsWith(".sand") || id.endsWith(".gravel")
                    || id.endsWith(".netherrack") || id.endsWith(".end_stone"))) continue;
            if (world.getBlockState(pos).getHardness(world, pos) >= 0) world.breakBlock(pos, true, owner);
        }
    }
    private static final class Singularity {
        final ServerWorld world; final Vec3d center; final long start; boolean finished;
        final Map<UUID, Vec3d> frozenPositions = new HashMap<>();
        Singularity(ServerWorld world, Vec3d center,long start){this.world=world;this.center=center;this.start=start;}
    }
}
