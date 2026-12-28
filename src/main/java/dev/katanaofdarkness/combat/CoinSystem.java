package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.config.KodConfig;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Lightweight server-owned coin projectiles. Each projectile advances once per server tick,
 * checks entity and block collision, and is removed on impact or timeout.
 */
public final class CoinSystem {
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static final java.util.Map<UUID, Integer> PRECISION_HITS = new java.util.HashMap<>();
    private static final java.util.Map<UUID, Long> PRECISION_COOLDOWN = new java.util.HashMap<>();
    private CoinSystem() {}

    public static void fire(PlayerEntity player, int chargeTicks, boolean precision) {
        if (!(player.getWorld() instanceof ServerWorld world)) return;
        int coins = precision ? 1 : chargeTicks >= 45 ? 9 : chargeTicks >= 30 ? 6 : chargeTicks >= 15 ? 3 : 1;
        double multiplier = precision ? 1.0 + Math.min(9, PRECISION_HITS.getOrDefault(player.getUuid(), 0)) * 0.22
                : coins == 9 ? 50.0 : coins == 6 ? 10.0 : coins == 3 ? 3.0 : 1.0;
        if (precision) {
            long until = PRECISION_COOLDOWN.getOrDefault(player.getUuid(), 0L);
            if (world.getTime() < until) return;
            PRECISION_COOLDOWN.put(player.getUuid(), world.getTime() + 10);
        }
        Vec3d direction = player.getRotationVec(1.0F).normalize();
        Vec3d origin = player.getCameraPosVec(1.0F).add(direction.multiply(0.8));
        for (int i = 0; i < coins; i++) {
            Vec3d spread = new Vec3d((i - (coins - 1) / 2.0) * 0.025, 0, 0);
            Vec3d velocity = direction.add(spread).normalize().multiply(2.8 + chargeTicks * 0.012);
            SHOTS.add(new Shot(player.getUuid(), world, origin, velocity, KodConfig.values.coinDamage * multiplier,
                    precision, coins == 9));
        }
        world.spawnParticles(ParticleTypes.END_ROD, origin.x, origin.y, origin.z, coins * 3, 0.12, 0.12, 0.12, 0.025);
        player.addVelocity(-direction.x * (0.12 + coins * 0.035), -direction.y * 0.08, -direction.z * (0.12 + coins * 0.035));
        player.velocityModified = true;
    }

    public static void tick(ServerWorld world) {
        Iterator<Shot> iterator = SHOTS.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            if (shot.world != world) continue;
            shot.age++;
            Vec3d next = shot.position.add(shot.velocity);
            Box hitBox = new Box(next.x - 0.32, next.y - 0.32, next.z - 0.32,
                    next.x + 0.32, next.y + 0.32, next.z + 0.32);
            PlayerEntity owner = world.getPlayerByUuid(shot.owner);
            LivingEntity hit = world.getEntitiesByClass(LivingEntity.class, hitBox,
                    e -> e.isAlive() && !e.getUuid().equals(shot.owner)).stream().findFirst().orElse(null);
            if (hit != null) {
                hit.damage(owner == null ? net.minecraft.entity.damage.DamageSource.MAGIC
                        : net.minecraft.entity.damage.DamageSource.player(owner), (float) shot.damage);
                if (shot.precision) PRECISION_HITS.merge(shot.owner, 1, (a,b) -> Math.min(10, a + 1));
                impact(world, next, shot.railgun);
                iterator.remove();
                continue;
            }
            BlockPos block = new BlockPos(next);
            if (!world.getBlockState(block).isAir()) {
                if (shot.railgun && KodConfig.values.allowTerrainDestruction && owner != null
                        && world.canPlayerModifyAt(owner, block)
                        && world.getBlockState(block).getHardness(world, block) >= 0) {
                    world.breakBlock(block, true, owner);
                    shot.position = next;
                    if (shot.age < 18) continue;
                }
                impact(world, next, shot.railgun);
                iterator.remove();
                continue;
            }
            shot.position = next;
            world.spawnParticles(ParticleTypes.END_ROD, next.x, next.y, next.z, 1, 0, 0, 0, 0);
            if (shot.age > 70) iterator.remove();
        }
    }

    private static void impact(ServerWorld world, Vec3d at, boolean railgun) {
        world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, railgun ? 8 : 2, 0.3, 0.3, 0.3, 0.04);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, railgun ? 80 : 12,
                railgun ? 1.8 : 0.35, railgun ? 1.8 : 0.35, railgun ? 1.8 : 0.35, 0.035);
        if (railgun) {
            Box area = new Box(at, at).expand(KodConfig.values.railgunImpactRadius);
            for (LivingEntity entity : world.getEntitiesByClass(LivingEntity.class, area, LivingEntity::isAlive)) {
                entity.damage(net.minecraft.entity.damage.DamageSource.MAGIC, (float) KodConfig.values.railgunSplashDamage);
            }
        }
    }

    private static final class Shot {
        final UUID owner; final ServerWorld world; final double damage; final boolean precision, railgun;
        Vec3d position, velocity; int age;
        Shot(UUID owner, ServerWorld world, Vec3d position, Vec3d velocity, double damage, boolean precision, boolean railgun) {
            this.owner=owner; this.world=world; this.position=position; this.velocity=velocity;
            this.damage=damage; this.precision=precision; this.railgun=railgun;
        }
    }
}
