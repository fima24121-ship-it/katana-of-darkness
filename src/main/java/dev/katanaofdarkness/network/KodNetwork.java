package dev.katanaofdarkness.network;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.combat.CombatController;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.util.Identifier;

public final class KodNetwork {
    public static final Identifier ABILITY = new Identifier(KatanaOfDarkness.MOD_ID, "ability");
    public static final Identifier COIN_FIRE = new Identifier(KatanaOfDarkness.MOD_ID, "coin_fire");
    private KodNetwork() {}
    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(ABILITY, (server, player, handler, buf, responseSender) -> {
            int ability = buf.readVarInt();
            server.execute(() -> CombatController.activate(player, ability));
        });
        ServerPlayNetworking.registerGlobalReceiver(COIN_FIRE, (server, player, handler, buf, responseSender) -> {
            int chargeTicks = Math.max(0, Math.min(60, buf.readVarInt()));
            boolean precision = buf.readBoolean();
            server.execute(() -> dev.katanaofdarkness.combat.CoinSystem.fire(player, chargeTicks, precision));
        });
    }
}
