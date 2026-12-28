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

/** Networked visual body for a thrown, physically simulated coin. */
public final class CoinVisualEntity extends Entity {
    private static final TrackedData<Float> ROLL =
            DataTracker.registerData(CoinVisualEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Boolean> LARGE =
            DataTracker.registerData(CoinVisualEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    public CoinVisualEntity(EntityType<? extends CoinVisualEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(ROLL, 0.0F);
        this.dataTracker.startTracking(LARGE, false);
    }

    public void setRoll(float roll) {
        this.dataTracker.set(ROLL, roll);
    }

    public float getRoll() {
        return this.dataTracker.get(ROLL);
    }

    public void setLarge(boolean large) {
        this.dataTracker.set(LARGE, large);
    }

    public boolean isLarge() {
        return this.dataTracker.get(LARGE);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        setRoll(nbt.getFloat("Roll"));
        setLarge(nbt.getBoolean("Large"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putFloat("Roll", getRoll());
        nbt.putBoolean("Large", isLarge());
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
