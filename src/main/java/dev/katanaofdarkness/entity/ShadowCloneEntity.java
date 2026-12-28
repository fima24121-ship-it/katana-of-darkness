package dev.katanaofdarkness.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Short-lived server-driven spectral afterimage used by Shadow Run. */
public final class ShadowCloneEntity extends Entity {
    private int visualAge;
    private int lifetime = 12;

    public ShadowCloneEntity(EntityType<? extends ShadowCloneEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    public void setLifetime(int ticks) {
        lifetime = Math.max(2, Math.min(30, ticks));
    }

    public int getLifetime() {
        return lifetime;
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
            if (visualAge >= lifetime) discard();
        }
    }

    @Override
    protected void initDataTracker() {
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        lifetime = Math.max(2, Math.min(30, nbt.getInt("Lifetime")));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putInt("Lifetime", lifetime);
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
