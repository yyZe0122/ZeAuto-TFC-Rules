package local.mcmod.rules;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.blay09.mods.waystones.api.WaystoneOrigin;
import net.blay09.mods.waystones.block.ModBlocks;
import net.blay09.mods.waystones.block.WaystoneBlockBase;
import net.dries007.tfc.common.blocks.rock.Rock;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

public final class AncientArrayGeneration {
    private static final int[] OFFSETS = {8, 4, 12};
    static final int BUILD_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private record Placement(BlockPos pos, BlockState state) {}
    private record Write(BlockPos pos, BlockState before, BlockState planned) {}

    public static void decorate(WorldGenLevel level, ChunkAccess chunk) {
        ArrayLayout layout = ArrayLayout.get(level.getLevel());
        if (layout == null) return;
        ChunkPos pos = chunk.getPos();
        if (!pos.equals(layout.candidate(level.getSeed(), pos)) || chunk.hasData(AncientArrays.RETIRED)) return;
        for (int dx : OFFSETS) {
            for (int dz : OFFSETS) {
                int x = pos.getMinBlockX() + dx, z = pos.getMinBlockZ() + dz;
                int floorY = findFloor(level, x, z);
                if (floorY != Integer.MIN_VALUE && layout.placeWild(level, new BlockPos(x, floorY + 1, z))) return;
            }
        }
    }

    static long distanceSquared(BlockPos pos, int x, int z) {
        long dx = (long) x - pos.getX(), dz = (long) z - pos.getZ();
        return dx * dx + dz * dz;
    }

    @Nullable
    static BlockPos buildSpawn(ServerLevel level, BlockPos spawn) {
        ChunkPos chunk = new ChunkPos(spawn);
        var centers = new ArrayList<BlockPos>(196);
        for (int x = chunk.getMinBlockX() + 1; x < chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ() + 1; z < chunk.getMaxBlockZ(); z++) {
                if (x != spawn.getX() || z != spawn.getZ()) centers.add(new BlockPos(x, 0, z));
            }
        }
        centers.sort(Comparator.comparingLong(p -> distanceSquared(spawn, p.getX(), p.getZ())));
        for (BlockPos center : centers) {
            int floor = findFloor(level, center.getX(), center.getZ());
            if (floor == Integer.MIN_VALUE) continue;
            BlockPos core = center.atY(floor + 1);
            if (build(level, core)) return core;
        }
        // Only the new-world station may raise a dry three-by-three platform.
        for (BlockPos center : centers) {
            int feet = level.getMinBuildHeight() + 2;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    feet = Math.max(feet, level.getHeight(Heightmap.Types.WORLD_SURFACE, center.getX() + dx, center.getZ() + dz));
            BlockPos core = center.atY(Math.min(feet, level.getMaxBuildHeight() - 3));
            if (build(level, core)) return core;
        }
        return null;
    }

    private static int dryGround(WorldGenLevel level, int x, int z) {
        // The spawn chunk already has a full heightmap. During wild placement
        // use the actual top after TFC decoration, including canopies and fluids.
        int y = level instanceof ServerLevel
                ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1 : level.getMaxBuildHeight() - 1;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, y, z);
        while (y > level.getMinBuildHeight() + 1 && level.isEmptyBlock(cursor)) cursor.setY(--y);
        // Allow short grass and snow layers on top. Water, tree crowns,
        // bridges and ice over water are never a surface on which to build.
        for (int i = 0; i < 4 && y > level.getMinBuildHeight() + 1; ++i, --y) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES) || state.is(BlockTags.ICE)) break;
            if (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(AncientArrays.GROUND)) {
                BlockState below = level.getBlockState(pos.below());
                if (state.isFaceSturdy(level, pos, Direction.UP) && below.getFluidState().isEmpty()
                        && below.isFaceSturdy(level, pos.below(), Direction.UP)) return y;
                break;
            }
            if (!state.canBeReplaced()) break;
        }
        return Integer.MIN_VALUE;
    }

    private static int findFloor(WorldGenLevel level, int x, int z) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int y = dryGround(level, x + dx, z + dz);
                if (y == Integer.MIN_VALUE) return y;
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
        }
        return high - low <= 1 && high + 3 < level.getMaxBuildHeight() ? high : Integer.MIN_VALUE;
    }

    static boolean build(WorldGenLevel level, BlockPos core) {
        var rock = ChunkData.get(level, core).getRockData().getSurfaceRock(core.getX(), core.getZ());
        BlockState base = rock.raw().defaultBlockState();
        BlockState rune = Rock.BASALT.getBlock(Rock.BlockType.CHISELED).get().defaultBlockState();
        List<Placement> plan = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pad = core.offset(dx, -1, dz);
                boolean footing = AncientArrays.isFooting(dx, dz);
                if (footing) plan.add(new Placement(pad.below(), base));
                plan.add(new Placement(pad, footing ? base : rune));
                for (int h = 1; h <= 3; h++) {
                    if (dx == 0 && dz == 0 && h < 3) continue;
                    plan.add(new Placement(pad.above(h), Blocks.AIR.defaultBlockState()));
                }
            }
        }
        BlockState stone = ModBlocks.waystone.defaultBlockState()
                .setValue(WaystoneBlockBase.ORIGIN, WaystoneOrigin.WILDERNESS)
                .setValue(WaystoneBlockBase.FACING, Direction.NORTH);
        // Waystones creates its identity on block entity load. Do not mutate its
        // server-wide network from parallel world generation workers.
        plan.add(new Placement(core, stone.setValue(WaystoneBlockBase.HALF, DoubleBlockHalf.LOWER)));
        plan.add(new Placement(core.above(), stone.setValue(WaystoneBlockBase.HALF, DoubleBlockHalf.UPPER)));

        List<BlockState> previous = new ArrayList<>(plan.size());
        for (var placement : plan) {
            if (level.isOutsideBuildHeight(placement.pos)) return false;
            BlockState state = level.getBlockState(placement.pos);
            if (AncientArrays.core(state) || state.hasBlockEntity()) return false;
            previous.add(state);
        }

        List<Write> written = new ArrayList<>(plan.size());
        boolean complete = false;
        try {
            for (int i = 0; i < plan.size(); i++) {
                var placement = plan.get(i);
                BlockState before = previous.get(i);
                if (level.getBlockState(placement.pos) != before) return false;
                if (before == placement.state || before.isAir() && placement.state.isAir()) continue;
                boolean accepted;
                try {
                    accepted = level.setBlock(placement.pos, placement.state, BUILD_FLAGS);
                } finally {
                    BlockState installed = level.getBlockState(placement.pos);
                    if (installed != before) written.add(new Write(placement.pos, before, placement.state));
                }
                if (!accepted) return false;
            }
            for (var placement : plan) {
                BlockState installed = level.getBlockState(placement.pos);
                if (installed != placement.state && !(installed.isAir() && placement.state.isAir())) return false;
            }
            complete = true;
            return true;
        } catch (RuntimeException error) {
            LogUtils.getLogger().warn("Could not write ancient array at {}", core, error);
            return false;
        } finally {
            if (!complete) rollback(level, written);
        }
    }

    private static void rollback(WorldGenLevel level, List<Write> written) {
        for (var write : written.reversed()) {
            try {
                BlockState current = level.getBlockState(write.pos);
                if (current == write.before) continue;
                if (current != write.planned) {
                    LogUtils.getLogger().warn("Preserving changed block at {} during ancient array rollback", write.pos);
                    continue;
                }
                ArrayCoreProtection.restorePlacement(level, write.pos, current, write.before);
                if (level.getBlockState(write.pos) != write.before)
                    LogUtils.getLogger().warn("Could not restore ancient array block at {}", write.pos);
            } catch (RuntimeException error) {
                LogUtils.getLogger().warn("Could not restore ancient array block at {}", write.pos, error);
            }
        }
    }
}
