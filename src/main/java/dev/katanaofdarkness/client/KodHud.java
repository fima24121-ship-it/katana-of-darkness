package dev.katanaofdarkness.client;

import dev.katanaofdarkness.KatanaOfDarkness;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.util.math.MatrixStack;

/** Compact weapon HUD; rendered only while the katana is held. */
public final class KodHud {
    private static int[] cooldowns = new int[11];
    private static boolean registered;

    private KodHud() {}

    public static void updateCooldowns(int[] values) {
        if (values != null && values.length == 11) cooldowns = values.clone();
    }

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

        int x = 8, y = 8, width = 224, height = 169;
        DrawableHelper.fill(matrices, x, y, x + width, y + height, 0xD00A0B12);
        DrawableHelper.fill(matrices, x, y, x + width, y + 2, 0xFFE7E9F1);
        DrawableHelper.fill(matrices, x, y, x + 1, y + height, 0xFF5C4B85);
        client.textRenderer.draw(matrices, "KATANA OF DARKNESS", x + 9, y + 7, 0xFFF5F5FA);
        client.textRenderer.draw(matrices, "COMBAT SYSTEMS", x + width - 78, y + 8, 0xFFAAA5BC);

        String[] names = {"DASH", "SHADOW RUN", "BLACK FLAME", "SINGULARITY", "COIN CANNON"};
        String[] keys = {KatanaClient.getDashKeyName(), KatanaClient.getShadowKeyName(),
                KatanaClient.getSiphonKeyName(), KatanaClient.getHoleKeyName(),
                KatanaClient.getCoinKeyName() + " / " + KatanaClient.getPrecisionKeyName()};
        int barX = x + 9, barWidth = width - 18;
        for (int i = 0; i < names.length; i++) {
            int rowY = y + 25 + i * 18;
            int remaining = Math.max(0, cooldowns[i * 2]);
            int total = Math.max(1, cooldowns[i * 2 + 1]);
            int fill = remaining == 0 ? barWidth : Math.max(0, barWidth * (total - remaining) / total);
            client.textRenderer.draw(matrices, names[i], barX, rowY, 0xFFE0E1E9);
            client.textRenderer.draw(matrices, keys[i], x + 104, rowY, 0xFF9994AD);
            String state = remaining == 0 ? "READY" : String.format(java.util.Locale.ROOT, "%.1fs", remaining / 20.0);
            client.textRenderer.draw(matrices, state, x + width - 42, rowY, remaining == 0 ? 0xFFDCD7F4 : 0xFFB8A7E6);
            DrawableHelper.fill(matrices, barX, rowY + 10, barX + barWidth, rowY + 13, 0xFF292632);
            if (fill > 0) DrawableHelper.fill(matrices, barX, rowY + 10, barX + fill, rowY + 13,
                    remaining == 0 ? 0xFFBEB2E8 : 0xFF6D5A9B);
        }

        int charge = KatanaClient.getCoinChargeTicks();
        int maxCharge = KatanaClient.getMaxCoinChargeTicks();
        int chargeY = y + 124;
        DrawableHelper.fill(matrices, barX, chargeY, barX + barWidth, chargeY + 8, 0xFF292632);
        int chargeFill = Math.max(0, Math.min(barWidth, charge * barWidth / maxCharge));
        if (chargeFill > 0) DrawableHelper.fill(matrices, barX, chargeY, barX + chargeFill, chargeY + 8, 0xFFE2DDF2);
        String status = KatanaClient.isCoinCharging()
                ? "COIN CHARGE  " + (charge * 100 / maxCharge) + "%"
                : "HOLD " + KatanaClient.getCoinKeyName() + " TO CHARGE";
        client.textRenderer.draw(matrices, status, barX, y + 136, 0xFFF0EDF8);
        client.textRenderer.draw(matrices, "R " + cooldowns[10] + "/10",
                x + width - 48, y + 136, 0xFFD8C9F0);

        int holeCharge = KatanaClient.getBlackHoleChargeTicks();
        int holeMax = Math.max(1, KatanaClient.getMaxBlackHoleChargeTicks());
        int holeY = y + 151;
        DrawableHelper.fill(matrices, barX, holeY, barX + barWidth, holeY + 6, 0xFF292632);
        int holeFill = Math.max(0, Math.min(barWidth, holeCharge * barWidth / holeMax));
        if (holeFill > 0) DrawableHelper.fill(matrices, barX, holeY, barX + holeFill, holeY + 6, 0xFF8A78B9);
        if (KatanaClient.isBlackHoleCharging()) {
            client.textRenderer.draw(matrices, "SINGULARITY CHARGE  " + (holeCharge * 100 / holeMax) + "%",
                    barX, y + 158, 0xFFD8D0F0);
        }
    }}