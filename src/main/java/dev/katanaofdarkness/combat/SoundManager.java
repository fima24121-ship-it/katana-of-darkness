package dev.katanaofdarkness.combat;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Server-broadcast sound cues use vanilla assets, so no external audio dependencies are required. */
public final class SoundManager {
    private SoundManager() {}
    public static void slash(PlayerEntity player, int stage) {
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                SoundCategory.PLAYERS, 0.9F, 0.75F + stage * 0.18F);
    }
    public static void dash(PlayerEntity player) {
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDER_DRAGON_FLAP,
                SoundCategory.PLAYERS, 0.55F, 1.65F);
    }
    public static void siphon(PlayerEntity player) {
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BEACON_AMBIENT,
                SoundCategory.PLAYERS, 0.8F, 0.55F);
    }
    public static void cannon(PlayerEntity player, int coins) {
        player.getWorld().playSound(null, player.getBlockPos(), coins >= 9
                ? SoundEvents.ENTITY_WITHER_SHOOT : SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH,
                SoundCategory.PLAYERS, 1.0F, coins >= 9 ? 0.65F : 0.9F);
    }
    public static void coinRicochet(World world, Vec3d position) {
        world.playSound(null, new BlockPos(position), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
                SoundCategory.PLAYERS, 0.65F, 1.65F);
    }
    public static void singularity(PlayerEntity player) {
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_WITHER_SPAWN,
                SoundCategory.PLAYERS, 0.8F, 0.75F);
    }
}
