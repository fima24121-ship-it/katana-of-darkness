package dev.katanaofdarkness.client;

import dev.katanaofdarkness.KatanaOfDarkness;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/** Client-only weapon pose state machine; model predicates select the matching held pose. */
public final class WeaponAnimationController {
    private enum State { IDLE, RUN, AIM, FIRE, RECOIL, RECOVERY }
    private static State state = State.IDLE;
    private static int timer;
    private WeaponAnimationController() {}

    public static void register() {
        ModelPredicateProviderRegistry.register(KatanaOfDarkness.KATANA,
                new Identifier(KatanaOfDarkness.MOD_ID, "anim"),
                (stack, world, entity, seed) -> stack.getOrCreateNbt().getFloat("kod_anim"));
    }

    public static void triggerFire() {
        state = State.FIRE;
        timer = 0;
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null) return;
        ItemStack mainHand = client.player.getMainHandStack();
        ItemStack offHand = client.player.getOffHandStack();
        boolean mainKatana = mainHand.isOf(KatanaOfDarkness.KATANA);
        boolean offKatana = offHand.isOf(KatanaOfDarkness.KATANA);
        if (!mainKatana && !offKatana) {
            state = State.IDLE;
            return;
        }
        if (state == State.FIRE) {
            if (++timer >= 2) { state = State.RECOIL; timer = 0; }
        } else if (state == State.RECOIL) {
            if (++timer >= 4) { state = State.RECOVERY; timer = 0; }
        } else if (state == State.RECOVERY) {
            if (++timer >= 5) { state = State.IDLE; timer = 0; }
        } else if (client.options.useKey.isPressed()) {
            state = State.AIM;
        } else if (client.player.isSprinting()) {
            state = State.RUN;
        } else {
            state = State.IDLE;
        }
        float pose = switch (state) {
            case IDLE -> 0.0F;
            case RUN -> 0.25F;
            case AIM -> 0.5F;
            case FIRE -> 0.75F;
            case RECOIL, RECOVERY -> 1.0F;
        };
        if (mainKatana) mainHand.getOrCreateNbt().putFloat("kod_anim", pose);
        if (offKatana) offHand.getOrCreateNbt().putFloat("kod_anim", pose);
    }
}
