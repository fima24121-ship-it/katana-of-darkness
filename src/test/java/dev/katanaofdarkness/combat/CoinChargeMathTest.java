package dev.katanaofdarkness.combat;

import dev.katanaofdarkness.config.KodConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoinChargeMathTest {
    private final KodConfig.Values config = new KodConfig.Values();

    @Test
    void chargeThresholdsSelectOneThreeSixAndNineCoins() {
        assertEquals(1, CoinChargeMath.coinCount(0, config));
        assertEquals(1, CoinChargeMath.coinCount(4, config));
        assertEquals(3, CoinChargeMath.coinCount(5, config));
        assertEquals(3, CoinChargeMath.coinCount(9, config));
        assertEquals(6, CoinChargeMath.coinCount(10, config));
        assertEquals(6, CoinChargeMath.coinCount(14, config));
        assertEquals(9, CoinChargeMath.coinCount(15, config));
    }

    @Test
    void cannonMultipliersMatchConfiguredTiers() {
        assertEquals(1.0, CoinChargeMath.cannonMultiplier(1, config), 0.0001);
        assertEquals(3.0, CoinChargeMath.cannonMultiplier(3, config), 0.0001);
        assertEquals(10.0, CoinChargeMath.cannonMultiplier(6, config), 0.0001);
        assertEquals(50.0, CoinChargeMath.cannonMultiplier(9, config), 0.0001);
    }

    @Test
    void precisionPowerProgressesAndFinalShotUsesConfiguredMultiplier() {
        assertEquals(1.0, CoinChargeMath.precisionMultiplier(0, false, config), 0.0001);
        assertEquals(2.1, CoinChargeMath.precisionMultiplier(5, false, config), 0.0001);
        assertEquals(50.0, CoinChargeMath.precisionMultiplier(9, true, config), 0.0001);
    }
}
