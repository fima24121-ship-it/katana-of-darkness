package dev.katanaofdarkness;

import dev.katanaofdarkness.combat.CombatController;
import dev.katanaofdarkness.config.KodConfig;
import dev.katanaofdarkness.item.DarknessKatanaItem;
import dev.katanaofdarkness.entity.CoinVisualEntity;
import dev.katanaofdarkness.entity.SlashVisualEntity;
import dev.katanaofdarkness.entity.BlackHoleVisualEntity;
import dev.katanaofdarkness.entity.ShadowCloneEntity;
import dev.katanaofdarkness.entity.SiphonLinkEntity;
import dev.katanaofdarkness.entity.LightningVisualEntity;
import dev.katanaofdarkness.entity.CoinImpactVisualEntity;
import dev.katanaofdarkness.network.KodNetwork;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.registry.Registry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KatanaOfDarkness implements ModInitializer {
    public static final String MOD_ID = "katana_of_darkness";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final Item KATANA = Registry.register(Registry.ITEM,
            new Identifier(MOD_ID, "katana_of_darkness"),
            new DarknessKatanaItem(new FabricItemSettings().maxCount(1).group(ItemGroup.COMBAT)));

    public static final Item DARK_COIN = Registry.register(Registry.ITEM,
            new Identifier(MOD_ID, "dark_coin"),
            new Item(new FabricItemSettings().maxCount(64).group(ItemGroup.COMBAT)));

    public static final EntityType<CoinVisualEntity> COIN_VISUAL = Registry.register(Registry.ENTITY_TYPE,
            new Identifier(MOD_ID, "coin_visual"),
            EntityType.Builder.create(CoinVisualEntity::new, SpawnGroup.MISC)
                    .setDimensions(0.42F, 0.42F).maxTrackingRange(64).trackingTickInterval(1)
                    .disableSaving().build("coin_visual"));

    public static final EntityType<SlashVisualEntity> SLASH_VISUAL = Registry.register(Registry.ENTITY_TYPE,
            new Identifier(MOD_ID, "slash_visual"),
            EntityType.Builder.create(SlashVisualEntity::new, SpawnGroup.MISC)
                    .setDimensions(4.8F, 4.8F).maxTrackingRange(64).trackingTickInterval(1)
                    .disableSaving().build("slash_visual"));

    public static final EntityType<BlackHoleVisualEntity> BLACK_HOLE_VISUAL = Registry.register(Registry.ENTITY_TYPE,
            new Identifier(MOD_ID, "black_hole_visual"),
            EntityType.Builder.create(BlackHoleVisualEntity::new, SpawnGroup.MISC)
                    .setDimensions(7.5F, 12.0F).maxTrackingRange(80).trackingTickInterval(1)
                    .disableSaving().build("black_hole_visual"));

    public static final EntityType<ShadowCloneEntity> SHADOW_CLONE = Registry.register(Registry.ENTITY_TYPE,
            new Identifier(MOD_ID, "shadow_clone"),
            EntityType.Builder.create(ShadowCloneEntity::new, SpawnGroup.MISC)
                    .setDimensions(0.8F, 1.8F).maxTrackingRange(64).trackingTickInterval(1)
                    .disableSaving().build("shadow_clone"));

    public static final EntityType<SiphonLinkEntity> SIPHON_LINK = Registry.register(Registry.ENTITY_TYPE,
            new Identifier(MOD_ID, "siphon_link"),
            EntityType.Builder.create(SiphonLinkEntity::new, SpawnGroup.MISC)
                    .setDimensions(64.0F, 64.0F).maxTrackingRange(64).trackingTickInterval(1)
                    .disableSaving().build("siphon_link"));

    public static final EntityType<LightningVisualEntity> LIGHTNING_VISUAL = Registry.register(Registry.ENTITY_TYPE,
            new Identifier(MOD_ID, "lightning_visual"),
            EntityType.Builder.create(LightningVisualEntity::new, SpawnGroup.MISC)
                    .setDimensions(1.5F, 12.0F).maxTrackingRange(80).trackingTickInterval(1)
                    .disableSaving().build("lightning_visual"));

    public static final EntityType<CoinImpactVisualEntity> COIN_IMPACT_VISUAL = Registry.register(Registry.ENTITY_TYPE,
            new Identifier(MOD_ID, "coin_impact_visual"),
            EntityType.Builder.create(CoinImpactVisualEntity::new, SpawnGroup.MISC)
                    .setDimensions(7.5F, 7.5F).maxTrackingRange(64).trackingTickInterval(1)
                    .disableSaving().build("coin_impact_visual"));

    @Override public void onInitialize() {
        KodConfig.load();
        KodNetwork.registerServerReceivers();
        CombatController.register();
        LOGGER.info("KATANA OF DARKNESS initialized (server-authoritative combat)");
    }
}
