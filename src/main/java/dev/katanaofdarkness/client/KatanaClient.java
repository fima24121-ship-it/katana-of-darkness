package dev.katanaofdarkness.client;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.network.KodNetwork;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import org.lwjgl.glfw.GLFW;

public final class KatanaClient implements ClientModInitializer {
    private static KeyBinding dash, shadow, siphon, hole;
    private static int holeHoldTicks;
    private static boolean holeSent;
    @Override public void onInitializeClient() {
        dash = bind("key.kod.dash", GLFW.GLFW_KEY_V);
        shadow = bind("key.kod.shadow_run", GLFW.GLFW_KEY_Z);
        siphon = bind("key.kod.black_flame", GLFW.GLFW_KEY_G);
        hole = bind("key.kod.black_hole", GLFW.GLFW_KEY_X);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.getNetworkHandler() == null) return;
            if (dash.wasPressed()) send(1);
            if (shadow.wasPressed()) send(2);
            if (siphon.wasPressed()) send(3);
            if (hole.isPressed()) {
                holeHoldTicks++;
                if (holeHoldTicks >= 70 && !holeSent) { send(4); holeSent = true; }
            } else {
                holeHoldTicks = 0;
                holeSent = false;
            }
        });
        KatanaOfDarkness.LOGGER.info("KATANA OF DARKNESS client controls registered");
    }
    private static KeyBinding bind(String translation, int key) { return KeyBindingHelper.registerKeyBinding(new KeyBinding(translation, InputUtil.Type.KEYSYM, key, "category.kod.controls")); }
    private static void send(int ability) { PacketByteBuf b = PacketByteBufs.create(); b.writeVarInt(ability); ClientPlayNetworking.send(KodNetwork.ABILITY, b); }
}
