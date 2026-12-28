package dev.katanaofdarkness.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.world.World;

/** Server-synchronized endpoint for a short-lived 3D life-drain beam. */
public final class SiphonLinkEntity extends Entity {
    private static final TrackedData<Float> ORIGIN_X =
            DataTracker.registerData(SiphonLinkEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> ORIGIN_Y =
            DataTracker.registerData(SiphonLinkEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> ORIGIN_Z =
            DataTracker.registerData(SiphonLinkEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> LIFETIME =
            DataTracker.registerData(SiphonLinkEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private int visualAge;

    public SiphonLinkEntity(EntityType<? extends SiphonLinkEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(ORIGIN_X, 0.0F);
        dataTracker.startTracking(ORIGIN_Y, 0.0F);
        dataTracker.startTracking(ORIGIN_Z, 0.0F);
        dataTracker.startTracking(LIFETIME, 20);
    }

    public void setOrigin(double x, double y, double z) {
        dataTracker.set(ORIGIN_X, (float) x);
        dataTracker.set(ORIGIN_Y, (float) y);
        dataTracker.set(ORIGIN_Z, (float) z);
    }

    public double getOriginX() { return dataTracker.get(ORIGIN_X); }
    public double getOriginY() { return dataTracker.get(ORIGIN_Y); }
    public double getOriginZ() { return dataTracker.get(ORIGIN_Z); }

    public void setLifetime(int ticks) {
        dataTracker.set(LIFETIME, Math.max(2, Math.min(40, ticks)));
    }

    public int getLifetime() { return dataTracker.get(LIFETIME); }
    public int getVisualAge() { return visualAge; }

    @Override
    public void tick() {
        super.tick();
        visualAge++;
        if (!world.isClient && visualAge >= getLifetime()) discard();
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        setOrigin(nbt.getDouble("OriginX"), nbt.getDouble("OriginY"), nbt.getDouble("OriginZ"));
        setLifetime(nbt.getInt("Lifetime"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putDouble("OriginX", getOriginX());
        nbt.putDouble("OriginY", getOriginY());
        nbt.putDouble("OriginZ", getOriginZ());
        nbt.putInt("Lifetime", getLifetime());
    }

    @Override
    public Packet<?> createSpawnPacket() {
        return new EntitySpawnS2CPacket(this);
    }

    @Override
    public boolean isAttackable() { return false; }

    @Override
    public boolean collides() { return false; }
}
