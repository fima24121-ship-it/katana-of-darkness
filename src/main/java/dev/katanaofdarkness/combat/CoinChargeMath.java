package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.config.KodConfig;

/** Pure charge-tier calculations shared by combat code and unit tests. */
public final class CoinChargeMath {
    private CoinChargeMath() {}

    public static int coinCount(int verifiedChargeTicks, KodConfig.Values config) {
        if (verifiedChargeTicks >= config.coinNineChargeTicks) return 9;
        if (verifiedChargeTicks >= config.coinSixChargeTicks) return 6;
        if (verifiedChargeTicks >= config.coinThreeChargeTicks) return 3;
        return 1;
    }

    public static double cannonMultiplier(int coins, KodConfig.Values config) {
        if (coins >= 9) return config.coinNineMultiplier;
        if (coins >= 6) return config.coinSixMultiplier;
        if (coins >= 3) return config.coinThreeMultiplier;
        return 1.0;
    }

    public static double precisionMultiplier(int successfulHits, boolean finalShot, KodConfig.Values config) {
        if (finalShot) return config.precisionFinalMultiplier;
        return 1.0 + Math.min(9, Math.max(0, successfulHits)) * config.precisionProgressiveStep;
    }
}
