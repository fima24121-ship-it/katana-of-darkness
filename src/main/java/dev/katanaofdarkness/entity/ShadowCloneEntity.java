package dev.katanaofdarkness.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Short-lived server-driven spectral afterimage used by Shadow Run. */
public final class ShadowCloneEntity extends Entity {
    private static final TrackedData<Integer> LIFETIME =
            DataTracker.registerData(ShadowCloneEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private int visualAge;

    public ShadowCloneEntity(EntityType<? extends ShadowCloneEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    public void setLifetime(int ticks) {
        dataTracker.set(LIFETIME, Math.max(2, Math.min(30, ticks)));
    }

    public int getLifetime() {
        return dataTracker.get(LIFETIME);
    }

    public int getVisualAge() {
        return visualAge;
    }

    @Override
    public void tick() {
        super.tick();
        visualAge++;
        if (!world.isClient) {
            Vec3d velocity = getVelocity();
            setPosition(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
            setVelocity(velocity.multiply(0.92));
            if (visualAge >= getLifetime()) discard();
        }
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(LIFETIME, 12);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        setLifetime(nbt.getInt("Lifetime"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putInt("Lifetime", getLifetime());
    }

    @Override
    public Packet<?> createSpawnPacket() {
        return new EntitySpawnS2CPacket(this);
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean collides() {
        return false;
    }
}
