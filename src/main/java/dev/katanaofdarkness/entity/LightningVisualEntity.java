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

/** Short-lived server-synchronized anchor for a client-rendered volumetric lightning bolt. */
public final class LightningVisualEntity extends Entity {
    private static final TrackedData<Integer> LIFETIME =
            DataTracker.registerData(LightningVisualEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private int visualAge;

    public LightningVisualEntity(EntityType<? extends LightningVisualEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(LIFETIME, 14);
    }

    public void setLifetime(int ticks) {
        dataTracker.set(LIFETIME, Math.max(2, Math.min(30, ticks)));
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
    public boolean isAttackable() { return false; }

    @Override
    public boolean collides() { return false; }
}
