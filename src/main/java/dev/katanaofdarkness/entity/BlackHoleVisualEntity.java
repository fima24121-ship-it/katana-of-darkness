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

/** Server-synchronized anchor for the black-hole's client-rendered 3D core and orbital rings. */
public final class BlackHoleVisualEntity extends Entity {
    private static final TrackedData<Integer> LIFETIME =
            DataTracker.registerData(BlackHoleVisualEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> CHARGE_TICKS =
            DataTracker.registerData(BlackHoleVisualEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private int visualAge;

    public BlackHoleVisualEntity(EntityType<? extends BlackHoleVisualEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(LIFETIME, 220);
        dataTracker.startTracking(CHARGE_TICKS, 40);
    }

    public void setLifetime(int ticks) {
        dataTracker.set(LIFETIME, Math.max(20, ticks));
    }

    public int getLifetime() {
        return dataTracker.get(LIFETIME);
    }

    public void setChargeTicks(int ticks) { dataTracker.set(CHARGE_TICKS, Math.max(0, Math.min(120, ticks))); }
    public int getChargeTicks() { return dataTracker.get(CHARGE_TICKS); }

    public int getVisualAge() {
        return visualAge;
    }

    @Override
    public void tick() {
        super.tick();
        visualAge++;
        if (!world.isClient && visualAge >= getLifetime()) discard();
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        setLifetime(nbt.getInt("Lifetime"));
        setChargeTicks(nbt.getInt("ChargeTicks"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putInt("Lifetime", getLifetime());
        nbt.putInt("ChargeTicks", getChargeTicks());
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
