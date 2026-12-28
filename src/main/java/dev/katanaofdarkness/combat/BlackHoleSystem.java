package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.config.KodConfig;
import dev.katanaofdarkness.entity.BlackHoleVisualEntity;
import net.minecraft.entity.Entity;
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

/** Server-authoritative singularity timeline, with a separately synchronized 3D client visual. */
public final class BlackHoleSystem {
    private static final Map<UUID, Singularity> ACTIVE = new HashMap<>();

    private BlackHoleSystem() {}

    public static void start(PlayerEntity player, long tick) {
        if (ACTIVE.containsKey(player.getUuid())) return;

        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d center = player.getPos().add(0, 10, 0);
        BlackHoleVisualEntity visual = new BlackHoleVisualEntity(KatanaOfDarkness.BLACK_HOLE_VISUAL, world);
        visual.refreshPositionAndAngles(center.x, center.y, center.z, 0.0F, 0.0F);
        visual.setLifetime(KodConfig.values.blackHoleFreezeTicks
                + KodConfig.values.blackHoleDurationTicks + 15);
        world.spawnEntity(visual);

        ACTIVE.put(player.getUuid(), new Singularity(world, center, tick, visual));
    }

    public static void cleanup(UUID ownerId) {
        Singularity singularity = ACTIVE.remove(ownerId);
        if (singularity != null) {
            restoreFrozen(singularity.world, singularity);
            singularity.visual.remove(Entity.RemovalReason.DISCARDED);
        }
    }

    public static void tick(ServerWorld world, long tick) {
        ACTIVE.entrySet().removeIf(entry -> {
            Singularity singularity = entry.getValue();
            if (singularity.world != world) return false;

            PlayerEntity owner = world.getPlayerByUuid(entry.getKey());
            if (owner == null || owner.isRemoved()) {
                restoreFrozen(world, singularity);
                singularity.visual.remove(Entity.RemovalReason.DISCARDED);
                return true;
            }

            long elapsed = tick - singularity.start;
            Vec3d center = singularity.center;

            // The charge/freeze phase is separate from the actual ten-second pull phase.
            if (elapsed < KodConfig.values.blackHoleFreezeTicks) {
                Box freezeArea = new Box(center, center).expand(KodConfig.values.blackHoleFreezeRadius);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, freezeArea,
                        entity -> entity != owner && entity.isAlive())) {
                    singularity.frozenVelocities.putIfAbsent(target.getUuid(), target.getVelocity());
                    Vec3d locked = singularity.frozenPositions.computeIfAbsent(
                            target.getUuid(), id -> target.getPos());
                    target.refreshPositionAndAngles(
                            locked.x, locked.y, locked.z, target.getYaw(), target.getPitch());
                    target.setVelocity(Vec3d.ZERO);
                    target.velocityModified = true;
                }
                world.spawnParticles(ParticleTypes.PORTAL, center.x, center.y, center.z,
                        8, 0.7, 0.7, 0.7, 0.06);
                return false;
            }

            // Restore every affected entity exactly once before gravity begins.
            restoreFrozen(world, singularity);
            long pullElapsed = elapsed - KodConfig.values.blackHoleFreezeTicks;

            if (pullElapsed <= KodConfig.values.blackHoleDurationTicks) {
                VfxManager.singularity(world, center, pullElapsed);
                Box pullArea = new Box(center, center).expand(KodConfig.values.blackHoleRadius);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, pullArea,
                        entity -> entity != owner && entity.isAlive())) {
                    Vec3d delta = center.subtract(target.getPos());
                    double distance = Math.max(2.0, delta.length());
                    double strength = Math.min(0.38, 7.5 / distance);
                    Vec3d force = delta.normalize().multiply(strength);
                    target.addVelocity(force.x, force.y, force.z);
                    target.velocityModified = true;

                    if (pullElapsed > 0 && pullElapsed % 20 == 0) {
                        target.damage(net.minecraft.entity.damage.DamageSource.MAGIC,
                                (float) KodConfig.values.blackHoleDamagePerSecond);
                    }
                }
                return false;
            }

            if (!singularity.finished) {
                singularity.finished = true;
                world.spawnParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z,
                        5, 1.2, 1.2, 1.2, 0.02);

                Box shockArea = new Box(center, center).expand(KodConfig.values.blackHoleShockwaveRadius);
                for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, shockArea,
                        entity -> entity != owner && entity.isAlive())) {
                    Vec3d away = target.getPos().subtract(center).normalize();
                    target.addVelocity(away.x * 2.2, Math.max(0.8, away.y * 2.2), away.z * 2.2);
                    target.velocityModified = true;
                    target.damage(net.minecraft.entity.damage.DamageSource.MAGIC,
                            (float) KodConfig.values.blackHoleShockwaveDamage);
                }

                consumeEligibleTerrain(world, owner, center);
                VfxManager.finalLightning(world, center);
            }

            if (pullElapsed > KodConfig.values.blackHoleDurationTicks + 10) {
                singularity.visual.remove(Entity.RemovalReason.DISCARDED);
                return true;
            }
            return false;
        });
    }

    private static void restoreFrozen(ServerWorld world, Singularity singularity) {
        if (singularity.unfrozen) return;
        Box area = new Box(singularity.center, singularity.center)
                .expand(KodConfig.values.blackHoleFreezeRadius + 2.0);
        for (LivingEntity entity : world.getEntitiesByClass(LivingEntity.class, area,
                target -> singularity.frozenVelocities.containsKey(target.getUuid()))) {
            entity.setVelocity(singularity.frozenVelocities.get(entity.getUuid()));
            entity.velocityModified = true;
        }
        singularity.unfrozen = true;
    }

    private static void consumeEligibleTerrain(ServerWorld world, PlayerEntity owner, Vec3d center) {
        if (!KodConfig.values.allowTerrainDestruction) return;
        int radius = Math.max(10, Math.min(20, KodConfig.values.blackHoleTerrainRadius));
        BlockPos origin = new BlockPos(center);
        // Consume small randomized pockets rather than flattening the entire sphere.
        for (int cluster = 0; cluster < 28; cluster++) {
            double angle = world.random.nextDouble() * Math.PI * 2.0;
            int distance = 10 + world.random.nextInt(Math.max(1, radius - 9));
            int vertical = world.random.nextInt(9) - 4;
            BlockPos pocket = origin.add((int) Math.round(Math.cos(angle) * distance),
                    vertical, (int) Math.round(Math.sin(angle) * distance));
            int pocketRadius = 1 + world.random.nextInt(3);
            for (BlockPos pos : BlockPos.iterateOutwards(pocket, pocketRadius, pocketRadius, pocketRadius)) {
                if (pos.getSquaredDistance(pocket) > pocketRadius * pocketRadius
                        || pos.getSquaredDistance(origin) > radius * radius) continue;
                if (!world.canPlayerModifyAt(owner, pos)) continue;
                String id = world.getBlockState(pos).getBlock().getTranslationKey();
                if (!(id.endsWith(".stone") || id.endsWith(".deepslate") || id.endsWith(".dirt")
                        || id.endsWith(".grass_block") || id.endsWith(".sand") || id.endsWith(".gravel")
                        || id.endsWith(".netherrack") || id.endsWith(".end_stone"))) continue;
                if (world.getBlockState(pos).getHardness(world, pos) >= 0) world.breakBlock(pos, true, owner);
            }
        }
    }

    private static final class Singularity {
        final ServerWorld world;
        final Vec3d center;
        final long start;
        final BlackHoleVisualEntity visual;
        final Map<UUID, Vec3d> frozenPositions = new HashMap<>();
        final Map<UUID, Vec3d> frozenVelocities = new HashMap<>();
        boolean finished;
        boolean unfrozen;

        Singularity(ServerWorld world, Vec3d center, long start, BlackHoleVisualEntity visual) {
            this.world = world;
            this.center = center;
            this.start = start;
            this.visual = visual;
        }
    }
}
