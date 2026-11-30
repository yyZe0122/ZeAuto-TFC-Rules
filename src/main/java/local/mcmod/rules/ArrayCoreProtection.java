package local.mcmod.rules;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class ArrayCoreProtection {
    private record Removal(Level level, BlockPos lower) {}
    private record Rollback(Level level, BlockPos pos, BlockState installed) {}
    private static final ThreadLocal<Removal> DISMANTLING = new ThreadLocal<>();
    private static final ThreadLocal<Rollback> ROLLING_BACK = new ThreadLocal<>();

    public static boolean manualBreak(ServerPlayer player, BlockPos pos, BooleanSupplier vanillaBreak) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!AncientArrays.core(state)) return vanillaBreak.getAsBoolean();
        if (player instanceof FakePlayer || !player.getMainHandItem().is(AncientArrays.PICKS)) return false;
        BlockPos lower = AncientArrays.lower(pos, state).immutable();
        Removal previous = DISMANTLING.get();
        DISMANTLING.set(new Removal(level, lower));
        try {
            // Leave claim checks, player permissions, durability and the native
            // two-part teardown inside the normal player mining path.
            return vanillaBreak.getAsBoolean();
        } finally {
            if (previous == null) DISMANTLING.remove(); else DISMANTLING.set(previous);
            if (!AncientArrays.core(level.getBlockState(lower))) {
                var chunk = level.getChunkAt(lower);
                chunk.setData(AncientArrays.RETIRED, true);
                chunk.setUnsaved(true);
            }
        }
    }

    public static boolean mayRemove(Level level, BlockPos pos, BlockState oldState) {
        Rollback rollback = ROLLING_BACK.get();
        if (rollback != null && rollback.level == level && rollback.pos.equals(pos) && rollback.installed == oldState) return true;
        Removal allowed = DISMANTLING.get();
        return allowed != null && allowed.level == level && allowed.lower.equals(AncientArrays.lower(pos, oldState));
    }

    static void restorePlacement(WorldGenLevel level, BlockPos pos, BlockState installed, BlockState previous) {
        Rollback enclosing = ROLLING_BACK.get();
        ROLLING_BACK.set(new Rollback(level.getLevel(), pos, installed));
        try {
            level.setBlock(pos, previous, AncientArrayGeneration.BUILD_FLAGS);
        } finally {
            if (enclosing == null) ROLLING_BACK.remove(); else ROLLING_BACK.set(enclosing);
        }
    }

    static void breakSpeed(PlayerEvent.BreakSpeed event) {
        if (AncientArrays.core(event.getState()) && !event.getEntity().getMainHandItem().is(AncientArrays.PICKS))
            event.setNewSpeed(0);
    }
}
