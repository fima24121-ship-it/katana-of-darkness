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

/** Short-lived server-spawned slash ribbon; geometry is rendered entirely on clients. */
public final class SlashVisualEntity extends Entity {
    private static final TrackedData<Integer> STAGE =
            DataTracker.registerData(SlashVisualEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private int visualAge;

    public SlashVisualEntity(EntityType<? extends SlashVisualEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(STAGE, 1);
    }

    public void setStage(int stage) {
        this.dataTracker.set(STAGE, Math.max(1, Math.min(3, stage)));
    }

    public int getStage() {
        return this.dataTracker.get(STAGE);
    }

    public int getVisualAge() {
        return visualAge;
    }

    @Override
    public void tick() {
        super.tick();
        visualAge++;
        if (!world.isClient && visualAge >= 9) discard();
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        setStage(nbt.getInt("Stage"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putInt("Stage", getStage());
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
