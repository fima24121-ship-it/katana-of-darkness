package dev.katanaofdarkness.network;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.combat.CombatController;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.util.Identifier;

public final class KodNetwork {
    public static final Identifier ABILITY = new Identifier(KatanaOfDarkness.MOD_ID, "ability");
    private KodNetwork() {}
    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(ABILITY, (server, player, handler, buf, responseSender) -> {
            int ability = buf.readVarInt();
            server.execute(() -> CombatController.activate(player, ability));
        });
    }
}
