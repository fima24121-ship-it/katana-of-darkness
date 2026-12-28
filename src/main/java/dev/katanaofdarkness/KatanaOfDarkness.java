package dev.katanaofdarkness;

import dev.katanaofdarkness.combat.CombatController;
import dev.katanaofdarkness.config.KodConfig;
import dev.katanaofdarkness.item.DarknessKatanaItem;
import dev.katanaofdarkness.network.KodNetwork;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.util.Identifier;
import net.minecraft.util.registry.Registry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KatanaOfDarkness implements ModInitializer {
    public static final String MOD_ID = "katana_of_darkness";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final Item KATANA = Registry.register(Registry.ITEM,
            new Identifier(MOD_ID, "katana_of_darkness"),
            new DarknessKatanaItem(new FabricItemSettings().maxCount(1).group(ItemGroups.COMBAT)));

    @Override public void onInitialize() {
        KodConfig.load();
        KodNetwork.registerServerReceivers();
        CombatController.register();
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(KATANA));
        LOGGER.info("KATANA OF DARKNESS initialized (server-authoritative combat)");
    }
}
