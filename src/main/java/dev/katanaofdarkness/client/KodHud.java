package dev.katanaofdarkness.client;

import dev.katanaofdarkness.KatanaOfDarkness;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.util.math.MatrixStack;

/** Compact weapon HUD; rendered only while the katana is held. */
public final class KodHud {
    private static boolean registered;

    private KodHud() {}

    public static void register() {
        if (registered) return;
        registered = true;
        HudRenderCallback.EVENT.register(KodHud::render);
    }

    private static void render(MatrixStack matrices, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        boolean holding = client.player.getMainHandStack().isOf(KatanaOfDarkness.KATANA)
                || client.player.getOffHandStack().isOf(KatanaOfDarkness.KATANA);
        if (!holding) return;

        int x = 8;
        int y = 8;
        int width = 174;
        int height = 82;
        DrawableHelper.fill(matrices, x, y, x + width, y + height, 0xB8101118);
        DrawableHelper.fill(matrices, x, y, x + width, y + 1, 0xFFE5E8EF);
        client.textRenderer.draw(matrices, "KATANA OF DARKNESS", x + 7, y + 6, 0xFFF4F4F7);
        client.textRenderer.draw(matrices,
                "DASH " + KatanaClient.getDashKeyName() + "   SHADOW " + KatanaClient.getShadowKeyName(),
                x + 7, y + 21, 0xFFB8BBC5);
        client.textRenderer.draw(matrices,
                "SIPHON " + KatanaClient.getSiphonKeyName() + "   VOID " + KatanaClient.getHoleKeyName(),
                x + 7, y + 34, 0xFFB8BBC5);
        client.textRenderer.draw(matrices,
                "COIN " + KatanaClient.getCoinKeyName() + "   PRECISION " + KatanaClient.getPrecisionKeyName(),
                x + 7, y + 47, 0xFFB8BBC5);

        int barX = x + 7;
        int barY = y + 65;
        int barWidth = width - 14;
        DrawableHelper.fill(matrices, barX, barY, barX + barWidth, barY + 7, 0xFF292B33);
        int charge = KatanaClient.getCoinChargeTicks();
        int fill = Math.max(0, Math.min(barWidth, charge * barWidth / KatanaClient.getMaxCoinChargeTicks()));
        if (fill > 0) DrawableHelper.fill(matrices, barX, barY, barX + fill, barY + 7, 0xFFE5E8EF);
        String status = KatanaClient.isCoinCharging()
                ? "CHARGING " + (charge * 100 / KatanaClient.getMaxCoinChargeTicks()) + "%"
                : "COIN CANNON READY";
        client.textRenderer.draw(matrices, status, barX, y + 56, 0xFFFFFFFF);
    }
}