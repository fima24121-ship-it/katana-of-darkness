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
    private static final List<SpecialCoin> SPECIAL_COINS = new ArrayList<>();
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
        long active = SHOTS.stream().filter(s -> s.owner.equals(player.getUuid())).count()
                + SPECIAL_COINS.stream().filter(c -> c.owner.equals(player.getUuid())).count();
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
        if (precision) {
            Vec3d tossVelocity = direction.multiply(0.12).add(0, 0.08, 0);
            SpecialCoin coin = new SpecialCoin(player.getUuid(), world, origin, tossVelocity,
                    KodConfig.values.coinDamage * multiplier, precisionFinal);
            world.spawnEntity(coin.visual);
            SPECIAL_COINS.add(coin);
            world.spawnParticles(ParticleTypes.END_ROD, origin.x, origin.y, origin.z, 7,
                    0.10, 0.10, 0.10, 0.018);
            player.addVelocity(-direction.x * 0.12, -direction.y * 0.08, -direction.z * 0.12);
            player.velocityModified = true;
            return;
        }
        Vec3d right = direction.crossProduct(new Vec3d(0, 1, 0)).normalize();
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        for (int i = 0; i < coins; i++) {
            Vec3d spread = right.multiply((i - (coins - 1) / 2.0) * KodConfig.values.coinSpread);
            Vec3d velocity = direction.add(spread).normalize().multiply(KodConfig.values.coinSpeed + verifiedChargeTicks * KodConfig.values.coinChargeSpeedBonus);
            Shot shot = new Shot(player.getUuid(), world, origin, velocity, KodConfig.values.coinDamage * multiplier,
                    false, coins == 9, coins == 9);
            world.spawnEntity(shot.visual);
            SHOTS.add(shot);
        }
        world.spawnParticles(ParticleTypes.END_ROD, origin.x, origin.y, origin.z, coins * 3, 0.12, 0.12, 0.12, 0.025);
        player.addVelocity(-direction.x * (0.12 + coins * 0.035), -direction.y * 0.08, -direction.z * (0.12 + coins * 0.035));
        player.velocityModified = true;
    }

    public static void cleanup(UUID ownerId) {
        PRECISION_HITS.remove(ownerId);
        FIRE_COOLDOWN.remove(ownerId);
        CHARGE_START.remove(ownerId);
        Iterator<Shot> shots = SHOTS.iterator();
        while (shots.hasNext()) {
            Shot shot = shots.next();
            if (shot.owner.equals(ownerId)) {
                shot.visual.remove(Entity.RemovalReason.DISCARDED);
                shots.remove();
            }
        }
        Iterator<SpecialCoin> coins = SPECIAL_COINS.iterator();
        while (coins.hasNext()) {
            SpecialCoin coin = coins.next();
            if (coin.owner.equals(ownerId)) {
                coin.visual.remove(Entity.RemovalReason.DISCARDED);
                coins.remove();
            }
        }
    }

    public static void cleanup(UUID ownerId) {
        PRECISION_HITS.remove(ownerId);
        FIRE_COOLDOWN.remove(ownerId);
        CHARGE_START.remove(ownerId);
        Iterator<Shot> shots = SHOTS.iterator();
        while (shots.hasNext()) {
            Shot shot = shots.next();
            if (shot.owner.equals(ownerId)) {
                shot.visual.remove(Entity.RemovalReason.DISCARDED);
                shots.remove();
            }
        }
        Iterator<SpecialCoin> coins = SPECIAL_COINS.iterator();
        while (coins.hasNext()) {
            SpecialCoin coin = coins.next();
            if (coin.owner.equals(ownerId)) {
                coin.visual.remove(Entity.RemovalReason.DISCARDED);
                coins.remove();
            }
        }
    }

    public static int getCooldownRemaining(PlayerEntity player) {
        if (!(player.getWorld() instanceof ServerWorld world)) return 0;
        long remaining = FIRE_COOLDOWN.getOrDefault(player.getUuid(), 0L) - world.getTime();
        return (int) Math.max(0L, remaining);
    }

    public static void tick(ServerWorld world) {
        tickSpecialCoins(world);
        Iterator<Shot> iterator = SHOTS.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            if (shot.world != world) continue;
            PlayerEntity owner = world.getPlayerByUuid(shot.owner);
            if (owner == null || owner.isRemoved()) {
                shot.visual.remove(Entity.RemovalReason.DISCARDED);
                iterator.remove();
                continue;
            }
            shot.age++;
            // Coins are physical projectiles: gravity, drag, swept entity/block collision and target penetration.
            shot.velocity = shot.velocity.add(0, -0.012, 0).multiply(0.992);
            Vec3d next = shot.position.add(shot.velocity);
            double radius = shot.precision ? 0.48 : 0.32;
            Box hitBox = new Box(
                    Math.min(shot.position.x, next.x), Math.min(shot.position.y, next.y), Math.min(shot.position.z, next.z),
                    Math.max(shot.position.x, next.x), Math.max(shot.position.y, next.y), Math.max(shot.position.z, next.z))
                    .expand(radius);
            for (SpecialCoin coin : SPECIAL_COINS) {
                if (coin.world == world && !coin.activated && coin.owner.equals(shot.owner)
                        && hitBox.expand(0.45).contains(coin.position.x, coin.position.y, coin.position.z)) {
                    activateSpecialCoin(world, coin, shot);
                    break;
                }
            }
            LivingEntity hit = world.getEntitiesByClass(LivingEntity.class, hitBox,
                    e -> e.isAlive() && !e.getUuid().equals(shot.owner) && !shot.hitEntities.contains(e.getUuid()))
                    .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(shot.position))).orElse(null);
            if (hit != null) {
                shot.hitEntities.add(hit.getUuid());
                SoundManager.coinRicochet(world, hit.getPos());
                if (shot.finisher && !shot.finisherDetonated) {
                    impact(world, hit.getPos(), shot);
                    shot.finisherDetonated = true;
                }
                boolean damaged = hit.damage(owner == null ? net.minecraft.entity.damage.DamageSource.MAGIC
                        : net.minecraft.entity.damage.DamageSource.player(owner), (float) shot.damage);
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
                    SoundManager.coinRicochet(world, hitResult.getPos());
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
        world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, shot.finisher ? 8 : 2, 0.3, 0.3, 0.3, 0.04);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, shot.finisher ? 80 : 12,
                shot.finisher ? 1.8 : 0.35, shot.finisher ? 1.8 : 0.35, shot.finisher ? 1.8 : 0.35, 0.035);
        if (shot.finisher) splash(world, at, shot.owner);
    }

    private static void splash(ServerWorld world, Vec3d at, UUID owner) {
        Box area = new Box(at, at).expand(KodConfig.values.railgunImpactRadius);
        for (LivingEntity entity : world.getEntitiesByClass(LivingEntity.class, area,
                e -> e.isAlive() && !e.getUuid().equals(owner))) {
            entity.damage(net.minecraft.entity.damage.DamageSource.MAGIC,
                    (float) KodConfig.values.railgunSplashDamage);
        }
    }

    private static void activateSpecialCoin(ServerWorld world, SpecialCoin coin, Shot shot) {
        int successful = PRECISION_HITS.getOrDefault(coin.owner, 0);
        boolean finisher = successful >= KodConfig.values.precisionSuccessfulHits - 1;
        coin.damage = KodConfig.values.coinDamage
                * CoinChargeMath.precisionMultiplier(successful, finisher, KodConfig.values);
        coin.finisher = finisher;
        coin.activated = true;
        coin.age = 0;
        coin.travelled = 0.0;
        coin.velocity = shot.velocity.normalize().multiply(1.05).add(0, 0.08, 0);
        long now = world.getTime();
        long remaining = Math.max(0L, FIRE_COOLDOWN.getOrDefault(coin.owner, now) - now);
        FIRE_COOLDOWN.put(coin.owner, now + remaining / 2);
        int next = successful + 1;
        if (next >= KodConfig.values.precisionSuccessfulHits) PRECISION_HITS.remove(coin.owner);
        else PRECISION_HITS.put(coin.owner, next);
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, coin.position.x, coin.position.y, coin.position.z,
                12, 0.12, 0.12, 0.12, 0.035);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, coin.position.x, coin.position.y, coin.position.z,
                7, 0.10, 0.10, 0.10, 0.02);
        SoundManager.coinRicochet(world, coin.position);
    }

    private static void tickSpecialCoins(ServerWorld world) {
        Iterator<SpecialCoin> iterator = SPECIAL_COINS.iterator();
        while (iterator.hasNext()) {
            SpecialCoin coin = iterator.next();
            if (coin.world != world) continue;
            PlayerEntity owner = world.getPlayerByUuid(coin.owner);
            if (owner == null || owner.isRemoved()) {
                coin.visual.remove(Entity.RemovalReason.DISCARDED);
                iterator.remove();
                continue;
            }

            coin.age++;
            coin.velocity = coin.velocity.add(0, coin.activated ? -0.008 : -0.003, 0)
                    .multiply(coin.activated ? 0.992 : 0.995);
            Vec3d next = coin.position.add(coin.velocity);
            if (coin.activated) {
                Box swept = new Box(
                        Math.min(coin.position.x, next.x), Math.min(coin.position.y, next.y), Math.min(coin.position.z, next.z),
                        Math.max(coin.position.x, next.x), Math.max(coin.position.y, next.y), Math.max(coin.position.z, next.z))
                        .expand(0.36);
                LivingEntity target = world.getEntitiesByClass(LivingEntity.class, swept,
                        e -> e.isAlive() && !e.getUuid().equals(coin.owner) && !coin.hitEntities.contains(e.getUuid()))
                        .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(coin.position))).orElse(null);
                if (target != null) {
                    coin.hitEntities.add(target.getUuid());
                    if (coin.finisher) {
                        target.damage(net.minecraft.entity.damage.DamageSource.player(owner), (float) coin.damage);
                        specialImpact(world, target.getPos(), coin);
                    } else {
                        target.damage(net.minecraft.entity.damage.DamageSource.player(owner), (float) coin.damage);
                        specialImpact(world, target.getPos(), coin);
                    }
                    coin.visual.remove(Entity.RemovalReason.DISCARDED);
                    iterator.remove();
                    continue;
                }
            }

            HitResult blockHit = world.raycast(new RaycastContext(coin.position, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, owner));
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                BlockHitResult hit = (BlockHitResult) blockHit;
                if (coin.activated) {
                    specialImpact(world, hit.getPos(), coin);
                    coin.visual.remove(Entity.RemovalReason.DISCARDED);
                    iterator.remove();
                    continue;
                }
                Vec3d normal = new Vec3d(hit.getSide().getOffsetX(), hit.getSide().getOffsetY(), hit.getSide().getOffsetZ());
                double speed = coin.velocity.dotProduct(normal);
                coin.velocity = coin.velocity.subtract(normal.multiply(2.0 * speed)).multiply(0.45);
                coin.position = hit.getPos().add(normal.multiply(0.04));
                coin.bounces++;
                if (coin.bounces > 2) {
                    coin.visual.remove(Entity.RemovalReason.DISCARDED);
                    iterator.remove();
                    continue;
                }
            } else {
                coin.position = next;
            }

            coin.travelled += coin.velocity.length();
            coin.spin += (float) (28.0 + coin.velocity.length() * 12.0);
            coin.visual.setPosition(coin.position.x, coin.position.y, coin.position.z);
            coin.visual.setVelocity(coin.velocity);
            coin.visual.setYaw(coin.spin * 0.55F);
            coin.visual.setPitch(coin.spin * 0.72F);
            coin.visual.setRoll(coin.spin);
            if ((!coin.activated && (coin.age > 40 || coin.travelled > 3.0))
                    || (coin.activated && (coin.age > 30 || coin.travelled > 4.5))) {
                if (coin.activated) specialImpact(world, coin.position, coin);
                coin.visual.remove(Entity.RemovalReason.DISCARDED);
                iterator.remove();
            }
        }
    }

    private static void specialImpact(ServerWorld world, Vec3d at, SpecialCoin coin) {
        world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, coin.finisher ? 7 : 2,
                0.22, 0.22, 0.22, 0.025);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, coin.finisher ? 42 : 10,
                coin.finisher ? 0.9 : 0.28, coin.finisher ? 0.9 : 0.28, coin.finisher ? 0.9 : 0.28, 0.025);
        if (coin.finisher) splash(world, at, coin.owner);
    }

    private static final class SpecialCoin {
        final UUID owner;
        final ServerWorld world;
        final CoinVisualEntity visual;
        final Set<UUID> hitEntities = new HashSet<>();
        Vec3d position, velocity;
        double damage, travelled;
        boolean activated, finisher;
        int age, bounces;
        float spin;

        SpecialCoin(UUID owner, ServerWorld world, Vec3d position, Vec3d velocity,
                    double damage, boolean finisher) {
            this.owner = owner;
            this.world = world;
            this.position = position;
            this.velocity = velocity;
            this.damage = damage;
            this.finisher = finisher;
            this.visual = new CoinVisualEntity(KatanaOfDarkness.COIN_VISUAL, world);
            this.visual.refreshPositionAndAngles(position.x, position.y, position.z, 0.0F, 0.0F);
            this.visual.setLarge(true);
            this.visual.setNoGravity(true);
            this.visual.setInvulnerable(true);
            this.visual.setVelocity(velocity);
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
