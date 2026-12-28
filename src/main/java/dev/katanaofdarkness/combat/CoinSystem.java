package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.config.KodConfig;
import net.minecraft.entity.Entity;
import dev.katanaofdarkness.entity.CoinVisualEntity;
import net.minecraft.entity.LivingEntity;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.Comparator;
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
    private static final java.util.Map<UUID, Long> FIRE_COOLDOWN = new java.util.HashMap<>();
    private static final java.util.Map<UUID, Long> CHARGE_START = new java.util.HashMap<>();
    private CoinSystem() {}

    /** Records the beginning of a charge on the server; client-reported charge duration is never trusted. */
    public static void beginCharge(PlayerEntity player) {
        if (player.getWorld() instanceof ServerWorld world
                && (player.getMainHandStack().isOf(KatanaOfDarkness.KATANA)
                || player.getOffHandStack().isOf(KatanaOfDarkness.KATANA))) {
            CHARGE_START.put(player.getUuid(), world.getTime());
        }
    }

    public static void fire(PlayerEntity player, int ignoredClientChargeTicks, boolean precision) {
        if (!(player.getWorld() instanceof ServerWorld world)
                || (!player.getMainHandStack().isOf(KatanaOfDarkness.KATANA)
                && !player.getOffHandStack().isOf(KatanaOfDarkness.KATANA))) return;
        long now = world.getTime();
        Long chargeStarted = precision ? null : CHARGE_START.remove(player.getUuid());
        if (!precision && chargeStarted == null) return;
        int verifiedChargeTicks = precision ? 0 : (int) Math.max(0, Math.min(60, now - chargeStarted));
        long cooldown = precision ? KodConfig.values.precisionCooldownTicks : KodConfig.values.coinCooldownTicks;
        if (now < FIRE_COOLDOWN.getOrDefault(player.getUuid(), 0L)) return;
        int coins = precision ? 1 : CoinChargeMath.coinCount(verifiedChargeTicks, KodConfig.values);
        long active = SHOTS.stream().filter(s -> s.owner.equals(player.getUuid())).count();
        if (active + coins > Math.max(1, KodConfig.values.maxActiveCoins)) return;
        FIRE_COOLDOWN.put(player.getUuid(), now + cooldown);
        int precisionCount = PRECISION_HITS.getOrDefault(player.getUuid(), 0);
        boolean precisionFinal = precision && precisionCount >= KodConfig.values.precisionSuccessfulHits - 1;
        double multiplier = precision
                ? CoinChargeMath.precisionMultiplier(precisionCount, precisionFinal, KodConfig.values)
                : CoinChargeMath.cannonMultiplier(coins, KodConfig.values);
        SoundManager.cannon(player, coins);
        Vec3d direction = player.getRotationVec(1.0F).normalize();
        Vec3d origin = player.getCameraPosVec(1.0F).add(direction.multiply(0.8));
        Vec3d right = direction.crossProduct(new Vec3d(0, 1, 0)).normalize();
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        for (int i = 0; i < coins; i++) {
            Vec3d spread = right.multiply((i - (coins - 1) / 2.0) * KodConfig.values.coinSpread);
            Vec3d velocity = direction.add(spread).normalize().multiply(KodConfig.values.coinSpeed + verifiedChargeTicks * KodConfig.values.coinChargeSpeedBonus);
            Shot shot = new Shot(player.getUuid(), world, origin, velocity, KodConfig.values.coinDamage * multiplier,
                    precision, !precision && coins == 9, coins == 9 || precisionFinal);
            world.spawnEntity(shot.visual);
            SHOTS.add(shot);
        }
        world.spawnParticles(ParticleTypes.END_ROD, origin.x, origin.y, origin.z, coins * 3, 0.12, 0.12, 0.12, 0.025);
        player.addVelocity(-direction.x * (0.12 + coins * 0.035), -direction.y * 0.08, -direction.z * (0.12 + coins * 0.035));
        player.velocityModified = true;
    }

    public static int getCooldownRemaining(PlayerEntity player) {
        if (!(player.getWorld() instanceof ServerWorld world)) return 0;
        long remaining = FIRE_COOLDOWN.getOrDefault(player.getUuid(), 0L) - world.getTime();
        return (int) Math.max(0L, remaining);
    }

    public static void tick(ServerWorld world) {
        Iterator<Shot> iterator = SHOTS.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            if (shot.world != world) continue;
            shot.age++;
            // Coins are physical projectiles: gravity, drag, swept entity/block collision and target penetration.
            shot.velocity = shot.velocity.add(0, -0.012, 0).multiply(0.992);
            Vec3d next = shot.position.add(shot.velocity);
            double radius = shot.precision ? 0.48 : 0.32;
            Box hitBox = new Box(
                    Math.min(shot.position.x, next.x), Math.min(shot.position.y, next.y), Math.min(shot.position.z, next.z),
                    Math.max(shot.position.x, next.x), Math.max(shot.position.y, next.y), Math.max(shot.position.z, next.z))
                    .expand(radius);
            PlayerEntity owner = world.getPlayerByUuid(shot.owner);
            LivingEntity hit = world.getEntitiesByClass(LivingEntity.class, hitBox,
                    e -> e.isAlive() && !e.getUuid().equals(shot.owner) && !shot.hitEntities.contains(e.getUuid()))
                    .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(shot.position))).orElse(null);
            if (hit != null) {
                shot.hitEntities.add(hit.getUuid());
                if (shot.finisher && !shot.finisherDetonated) {
                    impact(world, hit.getPos(), shot);
                    shot.finisherDetonated = true;
                }
                boolean damaged = hit.damage(owner == null ? net.minecraft.entity.damage.DamageSource.MAGIC
                        : net.minecraft.entity.damage.DamageSource.player(owner), (float) shot.damage);
                if (shot.precision && damaged) {
                    int count = PRECISION_HITS.getOrDefault(shot.owner, 0) + 1;
                    if (count >= KodConfig.values.precisionSuccessfulHits) PRECISION_HITS.remove(shot.owner);
                    else PRECISION_HITS.put(shot.owner, count);
                }
                world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, hit.getX(), hit.getY() + hit.getHeight() * 0.55, hit.getZ(),
                        10, 0.12, 0.16, 0.12, 0.025);
                world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, hit.getX(), hit.getY() + hit.getHeight() * 0.5, hit.getZ(),
                        5, 0.10, 0.12, 0.10, 0.012);
                shot.damage *= 0.88;
                shot.position = next.add(shot.velocity.normalize().multiply(radius + 0.12));
            } else {
            HitResult blockHit = world.raycast(new RaycastContext(shot.position, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, owner));
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                BlockHitResult hitResult = (BlockHitResult) blockHit;
                BlockPos block = hitResult.getBlockPos();
                if (shot.railgun && KodConfig.values.allowTerrainDestruction && owner != null
                        && world.canPlayerModifyAt(owner, block)
                        && world.getBlockState(block).getHardness(world, block) >= 0
                        && shot.blocksPenetrated < KodConfig.values.railgunTerrainPenetrationBlocks) {
                    world.breakBlock(block, true, owner);
                    shot.blocksPenetrated++;
                    shot.position = hitResult.getPos().add(shot.velocity.normalize().multiply(0.08));
                } else {
                    if (shot.bounces >= shot.maxBounces) {
                        impact(world, hitResult.getPos(), shot);
                        shot.visual.remove(Entity.RemovalReason.DISCARDED);
                        iterator.remove();
                        continue;
                    }
                    Vec3d normal = new Vec3d(hitResult.getSide().getOffsetX(),
                            hitResult.getSide().getOffsetY(), hitResult.getSide().getOffsetZ());
                    double normalSpeed = shot.velocity.dotProduct(normal);
                    shot.velocity = shot.velocity.subtract(normal.multiply(2.0 * normalSpeed)).multiply(0.78);
                    if (hitResult.getSide().getAxis() == net.minecraft.util.math.Direction.Axis.Y) {
                        shot.velocity = new Vec3d(shot.velocity.x, shot.velocity.y * 0.82, shot.velocity.z);
                    }
                    shot.position = hitResult.getPos().add(normal.multiply(0.055));
                    shot.bounces++;
                    world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, hitResult.getPos().x, hitResult.getPos().y,
                            hitResult.getPos().z, 8, 0.08, 0.08, 0.08, 0.025);
                    world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, hitResult.getPos().x, hitResult.getPos().y,
                            hitResult.getPos().z, 5, 0.06, 0.06, 0.06, 0.015);
                }
            } else {
                shot.position = next;
            }
            }
            shot.spin += (float) (22.0 + shot.velocity.length() * 9.0);
            shot.visual.setPosition(shot.position.x, shot.position.y, shot.position.z);
            shot.visual.setVelocity(shot.velocity);
            shot.visual.setYaw(shot.spin * 0.55F);
            shot.visual.setPitch(shot.spin * 0.72F);
            shot.visual.setRoll(shot.spin);
            world.spawnParticles(ParticleTypes.END_ROD, shot.position.x, shot.position.y, shot.position.z, 1, 0, 0, 0, 0);
            if (shot.age > 100 || shot.velocity.lengthSquared() < 0.012) {
                impact(world, shot.position, shot);
                shot.visual.remove(Entity.RemovalReason.DISCARDED);
                iterator.remove();
            }
        }
    }

    private static void impact(ServerWorld world, Vec3d at, Shot shot) {
        boolean finisher = shot.finisher;
        world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, finisher ? 8 : 2, 0.3, 0.3, 0.3, 0.04);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, finisher ? 80 : 12,
                finisher ? 1.8 : 0.35, finisher ? 1.8 : 0.35, finisher ? 1.8 : 0.35, 0.035);
        if (finisher) {
            Box area = new Box(at, at).expand(KodConfig.values.railgunImpactRadius);
            for (LivingEntity entity : world.getEntitiesByClass(LivingEntity.class, area,
                    e -> e.isAlive() && !e.getUuid().equals(shot.owner))) {
                entity.damage(net.minecraft.entity.damage.DamageSource.MAGIC, (float) KodConfig.values.railgunSplashDamage);
            }
        }
    }

    private static final class Shot {
        final UUID owner; final ServerWorld world; double damage; final boolean precision, railgun, finisher;
        boolean finisherDetonated;
        Vec3d position, velocity; int age, blocksPenetrated;
        final CoinVisualEntity visual;
        float spin;
        final Set<UUID> hitEntities = new HashSet<>();
        int bounces;
        final int maxBounces = 5;
        Shot(UUID owner, ServerWorld world, Vec3d position, Vec3d velocity, double damage, boolean precision, boolean railgun, boolean finisher) {
            this.owner=owner; this.world=world; this.position=position; this.velocity=velocity;
            this.damage=damage; this.precision=precision; this.railgun=railgun; this.finisher=finisher;
            this.visual = new CoinVisualEntity(KatanaOfDarkness.COIN_VISUAL, world);
            this.visual.refreshPositionAndAngles(position.x, position.y, position.z, 0.0F, 0.0F);
            this.visual.setLarge(precision);
            this.visual.setNoGravity(true);
            this.visual.setInvulnerable(true);
            this.visual.setVelocity(velocity);
        }
    }
}
