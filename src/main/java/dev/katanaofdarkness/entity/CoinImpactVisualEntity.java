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

/** Short-lived server-synchronized anchor for a volumetric expanding coin shockwave. */
public final class CoinImpactVisualEntity extends Entity {
    private static final TrackedData<Integer> LIFETIME =
            DataTracker.registerData(CoinImpactVisualEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> FINISHER =
            DataTracker.registerData(CoinImpactVisualEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> WAVE = DataTracker.registerData(CoinImpactVisualEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private int visualAge;

    public CoinImpactVisualEntity(EntityType<? extends CoinImpactVisualEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    @Override protected void initDataTracker() {
        dataTracker.startTracking(LIFETIME, 9);
        dataTracker.startTracking(FINISHER, false);
        dataTracker.startTracking(WAVE, false);
    }

    public void setLifetime(int ticks) { dataTracker.set(LIFETIME, Math.max(2, Math.min(24, ticks))); }
    public int getLifetime() { return dataTracker.get(LIFETIME); }
    public void setFinisher(boolean value) { dataTracker.set(FINISHER, value); }
    public boolean isFinisher() { return dataTracker.get(FINISHER); }
    public void setWave(boolean value) { dataTracker.set(WAVE, value); }
    public boolean isWave() { return dataTracker.get(WAVE); }
    public int getVisualAge() { return visualAge; }

    @Override public void tick() {
        super.tick();
        visualAge++;
        if (!world.isClient && visualAge >= getLifetime()) discard();
    }

    @Override protected void readCustomDataFromNbt(NbtCompound nbt) {
        setLifetime(nbt.getInt("Lifetime"));
        setFinisher(nbt.getBoolean("Finisher"));
        setWave(nbt.getBoolean("Wave"));
    }

    @Override protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putInt("Lifetime", getLifetime());
        nbt.putBoolean("Finisher", isFinisher());
        nbt.putBoolean("Wave", isWave());
    }

    @Override public Packet<?> createSpawnPacket() { return new EntitySpawnS2CPacket(this); }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean collides() { return false; }
}
