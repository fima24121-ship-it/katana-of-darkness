package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.LightningVisualEntity;
import dev.katanaofdarkness.entity.CoinImpactVisualEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Spawns custom mesh-based 3D lightning instead of vanilla particle columns. */
public final class VfxManager {
    private VfxManager() {}

    public static void coinImpact(ServerWorld world, Vec3d at, boolean finisher) {
        CoinImpactVisualEntity visual = new CoinImpactVisualEntity(KatanaOfDarkness.COIN_IMPACT_VISUAL, world);
        visual.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        visual.setFinisher(finisher);
        visual.setLifetime(finisher ? 14 : 9);
        world.spawnEntity(visual);
    }

    public static void dashWave(ServerWorld world, Vec3d at) {
        CoinImpactVisualEntity visual = new CoinImpactVisualEntity(KatanaOfDarkness.COIN_IMPACT_VISUAL, world);
        visual.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        visual.setWave(true);
        visual.setLifetime(12);
        world.spawnEntity(visual);
    }

    public static void finalLightning(ServerWorld world, Vec3d center) {
        for (int strike = 0; strike < 5; strike++) {
            double angle = strike * Math.PI * 2.0 / 5.0;
            double radius = 3.0 + (strike % 2) * 1.5;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            LightningVisualEntity bolt = new LightningVisualEntity(KatanaOfDarkness.LIGHTNING_VISUAL, world);
            bolt.refreshPositionAndAngles(x, center.y - 6.0, z, 0.0F, 0.0F);
            bolt.setLifetime(14);
            world.spawnEntity(bolt);
        }
    }
}
