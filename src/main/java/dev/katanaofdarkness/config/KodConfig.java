package dev.katanaofdarkness.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class KodConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("katana-of-darkness.json");
    public static Values values = new Values();
    private KodConfig() {}
    public static void load() {
        try {
            if (Files.exists(FILE)) values = GSON.fromJson(Files.readString(FILE), Values.class);
            else save();
            if (values == null) values = new Values();
        } catch (Exception e) { values = new Values(); }
    }
    public static void save() { try { Files.createDirectories(FILE.getParent()); Files.writeString(FILE, GSON.toJson(values)); } catch (IOException ignored) {} }
    public static final class Values {
        public int meleeCooldownTicks = 7;
        public double meleeDamage = 8.0;
        public double meleeRange = 3.2;
        public int dashCooldownTicks = 50;
        public double dashSpeed = 2.15;
        public int shadowRunDurationTicks = 200;
        public int shadowRunCooldownTicks = 900;
        public double shadowRunSpeed = 1.65;
        public int siphonCooldownTicks = 1200;
        public double siphonRadius = 30.0;
        public double siphonDamagePerSecond = 1.0;
        public int siphonDurationTicks = 200;
        public double siphonMaxHealthFractionPerSecond = 0.03;
        public int blackHoleCooldownTicks = 2400;
        public double blackHoleRadius = 50.0;
        public double blackHoleDamagePerSecond = 6.0;
        public boolean allowTerrainDestruction = false;
        public int maxActiveCoins = 9;
        public int coinCooldownTicks = 20;
        public double coinDamage = 5.0;
        public double railgunImpactRadius = 10.0;
        public double railgunSplashDamage = 45.0;
        public int precisionSuccessfulHits = 10;
        public int precisionCooldownTicks = 10;
        public int blackHoleChargeTicks = 70;
        public int blackHoleDurationTicks = 200;
        public int blackHoleTerrainRadius = 15;
        public double dashDistance = 15.0;
        public double meleeFirstKnockback = 0.35;
        public double meleeFinalKnockback = 0.75;
        public int coinThreeChargeTicks = 5;
        public int coinSixChargeTicks = 10;
        public int coinNineChargeTicks = 15;
        public double coinThreeMultiplier = 3.0;
        public double coinSixMultiplier = 10.0;
        public double coinNineMultiplier = 50.0;
        public double coinSpeed = 2.8;
        public double coinChargeSpeedBonus = 0.012;
        public double coinSpread = 0.025;
        public double precisionProgressiveStep = 0.22;
        public double precisionFinalMultiplier = 50.0;
        public int railgunTerrainPenetrationBlocks = 5;
        public double blackHoleFreezeRadius = 40.0;
        public int blackHoleFreezeTicks = 70;
        public double blackHoleShockwaveRadius = 24.0;
        public double blackHoleShockwaveDamage = 18.0;
    }
}
