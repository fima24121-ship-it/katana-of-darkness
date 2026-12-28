package dev.katanaofdarkness.client;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.network.KodNetwork;
import dev.katanaofdarkness.config.KodConfig;
import dev.katanaofdarkness.client.render.CoinVisualEntityRenderer;
import dev.katanaofdarkness.client.render.SlashVisualEntityRenderer;
import dev.katanaofdarkness.client.render.BlackHoleVisualEntityRenderer;
import dev.katanaofdarkness.client.render.ShadowCloneEntityRenderer;
import dev.katanaofdarkness.client.render.SiphonLinkEntityRenderer;
import dev.katanaofdarkness.client.render.LightningVisualEntityRenderer;
import dev.katanaofdarkness.client.render.CoinImpactVisualEntityRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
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
    private static KeyBinding dash, shadow, siphon, hole, coin, precision;
    private static int coinChargeTicks;
    private static boolean coinWasHeld;
    private static int holeHoldTicks;
    private static boolean holeSent;

    @Override
    public void onInitializeClient() {
        WeaponAnimationController.register();
        EntityRendererRegistry.register(KatanaOfDarkness.COIN_VISUAL, CoinVisualEntityRenderer::new);
        EntityRendererRegistry.register(KatanaOfDarkness.SLASH_VISUAL, SlashVisualEntityRenderer::new);
        EntityRendererRegistry.register(KatanaOfDarkness.BLACK_HOLE_VISUAL, BlackHoleVisualEntityRenderer::new);
        EntityRendererRegistry.register(KatanaOfDarkness.SHADOW_CLONE, ShadowCloneEntityRenderer::new);
        EntityRendererRegistry.register(KatanaOfDarkness.SIPHON_LINK, SiphonLinkEntityRenderer::new);
        EntityRendererRegistry.register(KatanaOfDarkness.LIGHTNING_VISUAL, LightningVisualEntityRenderer::new);
        EntityRendererRegistry.register(KatanaOfDarkness.COIN_IMPACT_VISUAL, CoinImpactVisualEntityRenderer::new);
        dash = bind("key.kod.dash", GLFW.GLFW_KEY_V);
        shadow = bind("key.kod.shadow_run", GLFW.GLFW_KEY_Z);
        siphon = bind("key.kod.black_flame", GLFW.GLFW_KEY_G);
        hole = bind("key.kod.black_hole", GLFW.GLFW_KEY_X);
        // C is deliberately used instead of F: F is Minecraft's swap-hands key.
        coin = bind("key.kod.coin_fire", GLFW.GLFW_KEY_C);
        precision = bind("key.kod.precision_coin", GLFW.GLFW_KEY_R);

        ClientPlayNetworking.registerGlobalReceiver(KodNetwork.HUD_STATE, (minecraft, handler, buffer, responseSender) -> {
            int[] values = new int[11];
            for (int i = 0; i < values.length; i++) values[i] = buffer.readVarInt();
            minecraft.execute(() -> KodHud.updateCooldowns(values));
        });
        KodHud.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.getNetworkHandler() == null) {
                resetInputState();
                return;
            }

            boolean holdingKatana = client.player.getMainHandStack().isOf(KatanaOfDarkness.KATANA)
                    || client.player.getOffHandStack().isOf(KatanaOfDarkness.KATANA);
            if (!holdingKatana) {
                if (holeHoldTicks > 0 && !holeSent) send(6);
                resetInputState();
                WeaponAnimationController.tick(client);
                return;
            }

            if (client.options.useKey.wasPressed()
                    && client.player.getMainHandStack().isOf(KatanaOfDarkness.KATANA)) {
                WeaponAnimationController.triggerFire();
            }
            WeaponAnimationController.tick(client);

            if (dash.wasPressed()) send(1);
            if (shadow.wasPressed()) send(2);
            if (siphon.wasPressed()) send(3);
            if (precision.wasPressed()) sendCoin(0, true);

            if (coin.isPressed()) {
                if (!coinWasHeld) sendChargeStart();
                coinWasHeld = true;
                coinChargeTicks = Math.min(60, coinChargeTicks + 1);
            } else if (coinWasHeld) {
                sendCoin(coinChargeTicks, false);
                coinChargeTicks = 0;
                coinWasHeld = false;
            }

            if (hole.isPressed()) {
                if (holeHoldTicks == 0) send(5);
                holeHoldTicks++;
                if (holeHoldTicks >= KodConfig.values.blackHoleChargeTicks + 5 && !holeSent) {
                    send(4);
                    holeSent = true;
                }
            } else {
                if (holeHoldTicks > 0 && !holeSent) send(6);
                holeHoldTicks = 0;
                holeSent = false;
            }
        });
        KatanaOfDarkness.LOGGER.info("KATANA OF DARKNESS client controls registered");
    }

    private static void resetInputState() {
        coinChargeTicks = 0;
        coinWasHeld = false;
        holeHoldTicks = 0;
        holeSent = false;
    }

    private static KeyBinding bind(String translation, int key) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding(translation, InputUtil.Type.KEYSYM, key, "category.kod.controls"));
    }

    private static void send(int ability) {
        PacketByteBuf b = PacketByteBufs.create();
        b.writeVarInt(ability);
        ClientPlayNetworking.send(KodNetwork.ABILITY, b);
    }

    private static void sendChargeStart() {
        ClientPlayNetworking.send(KodNetwork.COIN_CHARGE, PacketByteBufs.create());
    }

    private static void sendCoin(int charge, boolean precisionMode) {
        WeaponAnimationController.triggerFire();
        PacketByteBuf b = PacketByteBufs.create();
        b.writeVarInt(charge);
        b.writeBoolean(precisionMode);
        ClientPlayNetworking.send(KodNetwork.COIN_FIRE, b);
    }

    public static boolean isCoinCharging() {
        return coinWasHeld;
    }

    public static int getCoinChargeTicks() {
        return coinChargeTicks;
    }

    public static int getMaxCoinChargeTicks() {
        return 60;
    }

    public static String getCoinKeyName() {
        return coin == null ? "C" : coin.getBoundKeyLocalizedText().getString();
    }

    public static String getPrecisionKeyName() {
        return precision == null ? "R" : precision.getBoundKeyLocalizedText().getString();
    }

    public static String getDashKeyName() {
        return dash == null ? "V" : dash.getBoundKeyLocalizedText().getString();
    }

    public static String getShadowKeyName() {
        return shadow == null ? "Z" : shadow.getBoundKeyLocalizedText().getString();
    }

    public static String getSiphonKeyName() {
        return siphon == null ? "G" : siphon.getBoundKeyLocalizedText().getString();
    }

    public static boolean isBlackHoleCharging() { return holeHoldTicks > 0 && !holeSent; }
    public static int getBlackHoleChargeTicks() { return holeHoldTicks; }
    public static int getMaxBlackHoleChargeTicks() { return KodConfig.values.blackHoleChargeTicks; }

    public static String getHoleKeyName() {
        return hole == null ? "X" : hole.getBoundKeyLocalizedText().getString();
    }
}