package dev.katanaofdarkness.combat;

import net.minecraft.entity.player.PlayerEntity;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Three-step server-side combo window; expires automatically after inactivity. */
public final class ComboSystem {
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
    private ComboSystem() {}
    public static int next(PlayerEntity player, long tick) {
        State old = STATES.get(player.getUuid());
        int stage = old == null || tick - old.lastTick > 14 ? 1 : old.stage % 3 + 1;
        STATES.put(player.getUuid(), new State(stage, tick));
        return stage;
    }
    private record State(int stage, long lastTick) {}
}
