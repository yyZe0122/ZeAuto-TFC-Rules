package local.mcmod.rules;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blocks.HorizontalPipeBlock;
import net.dries007.tfc.common.blocks.wood.HorizontalSupportBlock;
import net.dries007.tfc.common.blocks.wood.VerticalSupportBlock;
import net.dries007.tfc.util.data.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

public final class MovingDrillSupports {
    private static final String RETRIES = "ZeBraceRetries";
    private static final String TRAVEL = "ZeTravel";
    private static final int FRAME_COST = 7;
    private static final int RETRY_TICKS = 20;
    private static final int MESSAGE_TICKS = 80;
    private static final int[] SIDE_OFFSETS = {0, -1, 1};
    private static final Map<MinecraftServer, Map<UUID, Integer>> MESSAGE_TICKS_BY_SERVER = new WeakHashMap<>();
    private static final TagKey<Item> WOODEN_SUPPORTS = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "wooden_supports"));
    private static final TagKey<Block> RAW_STONES = TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:stones/raw"));
    private static final TagKey<Block> HARDENED_STONES = TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:stones/hardened"));

    private MovingDrillSupports() {}

    public static void rememberTravel(MovementContext context) {
        Vec3 motion = context.motion;
        if (motion.lengthSqr() > 0.0D) {
            Direction travel = Direction.getNearest(motion.x, motion.y, motion.z);
            context.data.putInt(TRAVEL, travel.get3DDataValue());
        }
    }

    public static boolean waiting(MovementContext context, BlockPos face, BlockState state) {
        return needsSupport(context, face, state) && !tryBrace(context, face);
    }

    public static boolean stopBeforeBreaking(MovementContext context, BlockPos face, BlockState state) {
        if (!needsSupport(context, face, state)) return false;
        // This may be Create's newly selected target. Re-read its state next tick even if a frame can be built now.
        tryBrace(context, face);
        return true;
    }

    private static boolean needsSupport(MovementContext context, BlockPos face, BlockState state) {
        return !context.world.isClientSide && state.is(TFCTags.Blocks.CAN_TRIGGER_COLLAPSE)
            && !Support.isSupported(context.world, face);
    }

    private static boolean tryBrace(MovementContext context, BlockPos face) {
        long now = context.world.getGameTime();
        var retries = context.data.getCompound(RETRIES);
        String key = Long.toString(face.asLong());
        if (retries.contains(key, Tag.TAG_LONG) && now < retries.getLong(key)) return false;

        FrameResult result = buildFrame(context, face, travelDirection(context));
        if (result == FrameResult.BUILT && Support.isSupported(context.world, face)) {
            retries.remove(key);
            return true;
        }
        for (String old : List.copyOf(retries.getAllKeys())) {
            if (retries.getLong(old) <= now) retries.remove(old);
        }
        retries.putLong(key, now + RETRY_TICKS);
        context.data.put(RETRIES, retries);
        notifyNearby(context.world, face, result == FrameResult.BUILT ? FrameResult.BLOCKED_WALL : result);
        return false;
    }

    private static Direction travelDirection(MovementContext context) {
        if (context.data.contains(TRAVEL, Tag.TAG_INT)) return Direction.from3DDataValue(context.data.getInt(TRAVEL));
        Vec3 facing = context.rotation.apply(Vec3.atLowerCornerOf(context.state.getValue(BlockStateProperties.FACING).getNormal()));
        return Direction.getNearest(facing.x, facing.y, facing.z);
    }

    private static void notifyNearby(Level world, BlockPos face, FrameResult result) {
        if (!(world instanceof ServerLevel level)) return;
        int now = level.getServer().getTickCount();
        var sentAt = MESSAGE_TICKS_BY_SERVER.computeIfAbsent(level.getServer(), server -> new HashMap<>());
        sentAt.values().removeIf(tick -> now - tick >= MESSAGE_TICKS);
        Vec3 center = Vec3.atCenterOf(face);
        Component message = Component.translatable("mc_mod_rules.drill." + result.name().toLowerCase(Locale.ROOT));
        for (var player : level.players()) {
            if (player.distanceToSqr(center) <= 256 && sentAt.putIfAbsent(player.getUUID(), now) == null) {
                player.displayClientMessage(message, true);
            }
        }
    }

    // Later entries represent candidates that progressed farther through the placement checks.
    private enum FrameResult { BLOCKED_WALL, NEED_FOOTING, CARRIAGE_CONFLICT, NEED_SUPPORTS, BUILT }

    private record Timber(Item item, BlockState post, BlockState beam, Map<Integer, Integer> slots) {}

    private static FrameResult buildFrame(MovementContext context, BlockPos face, Direction travel) {
        IItemHandler hold = context.contraption.getStorage().getAllItems();
        Timber timber = timber(hold);
        if (timber == null) return FrameResult.NEED_SUPPORTS;

        Set<Long> swept = new HashSet<>();
        for (BlockPos local : context.contraption.getBlocks().keySet()) {
            BlockPos world = BlockPos.containing(context.contraption.entity.toGlobalVector(Vec3.atCenterOf(local), 1));
            swept.add(lane(world, travel));
        }
        var job = new FrameJob(context.world, face, travel, hold, timber, swept);
        FrameResult failure = FrameResult.BLOCKED_WALL;
        if (travel.getAxis().isHorizontal()) {
            Direction cross = travel.getClockWise();
            // Each head may be at the edge or the top of the same three-wide working face.
            for (int back = 2; back <= 4; back++) {
                for (int side : SIDE_OFFSETS) {
                    for (int down = 0; down <= 2; down++) {
                        BlockPos floor = face.relative(travel.getOpposite(), back).relative(cross, side).below(down);
                        FrameResult candidate = job.erect(floor, cross, false);
                        if (candidate == FrameResult.BUILT || candidate == FrameResult.NEED_SUPPORTS) return candidate;
                        if (candidate.compareTo(failure) > 0) failure = candidate;
                    }
                }
            }
        }
        // A single-head tunnel and a pulley shaft both need to leave the carriage path clear.
        for (Direction wall : Direction.Plane.HORIZONTAL) {
            if (wall.getAxis() == travel.getAxis()) continue;
            for (int distance = 1; distance <= 4; distance++) {
                BlockPos floor = face.relative(wall, distance);
                floor = switch (travel) {
                    case DOWN -> floor.below(2);
                    case UP -> floor.below(3);
                    default -> floor.relative(travel.getOpposite(), 2).below();
                };
                FrameResult candidate = job.erect(floor, wall.getClockWise(), true);
                if (candidate == FrameResult.BUILT || candidate == FrameResult.NEED_SUPPORTS) return candidate;
                if (candidate.compareTo(failure) > 0) failure = candidate;
            }
        }
        return failure;
    }

    private static long lane(BlockPos pos, Direction travel) {
        return switch (travel.getAxis()) {
            case X -> ChunkPos.asLong(pos.getY(), pos.getZ());
            case Y -> ChunkPos.asLong(pos.getX(), pos.getZ());
            case Z -> ChunkPos.asLong(pos.getX(), pos.getY());
        };
    }

    private record FrameJob(Level level, BlockPos face, Direction travel, IItemHandler hold, Timber timber, Set<Long> swept) {
        FrameResult erect(BlockPos floor, Direction cross, boolean recess) {
            BlockPos beam = floor.above(2);
            var support = Support.get(timber.beam);
            if (support == null || !support.canSupport(beam, face)
                    || (travel == Direction.DOWN && !support.canSupport(beam, face.below()))) return FrameResult.BLOCKED_WALL;

            BlockPos first = floor.relative(cross), second = floor.relative(cross.getOpposite());
            List<BlockPos> positions = List.of(first, first.above(), first.above(2), second, second.above(), second.above(2), beam);
            for (BlockPos pos : positions) {
                if (!space(level, pos, recess)) return FrameResult.BLOCKED_WALL;
            }
            if (!hasFooting(first.below()) || !hasFooting(second.below())) return FrameResult.NEED_FOOTING;
            for (BlockPos pos : positions) {
                if (swept.contains(lane(pos, travel))) return FrameResult.CARRIAGE_CONFLICT;
            }

            List<ItemStack> paid = new ArrayList<>();
            for (var entry : timber.slots.entrySet()) {
                var stack = hold.extractItem(entry.getKey(), entry.getValue(), false);
                paid.add(stack);
                if (stack.getItem() != timber.item || stack.getCount() != entry.getValue()) {
                    deliver(level, beam, hold, paid);
                    return FrameResult.NEED_SUPPORTS;
                }
            }
            for (BlockPos pos : positions) {
                if (!clearRecess(pos, recess)) {
                    deliver(level, beam, hold, paid);
                    return FrameResult.BLOCKED_WALL;
                }
            }

            BlockState span = timber.beam.setValue(HorizontalPipeBlock.PROPERTY_BY_DIRECTION.get(cross), true)
                .setValue(HorizontalPipeBlock.PROPERTY_BY_DIRECTION.get(cross.getOpposite()), true);
            int installed = 0;
            for (BlockPos pos : positions) {
                BlockState planned = pos.equals(beam) ? span : timber.post;
                if (level.isEmptyBlock(pos)) {
                    boolean accepted = level.setBlock(pos, planned, Block.UPDATE_CLIENTS);
                    boolean matches = level.getBlockState(pos) == planned;
                    // A callback can already have taken a beam from a successful write.
                    if (accepted || matches) installed++;
                    if (accepted && matches) continue;
                }
                int refund = positions.size() - installed;
                for (BlockPos earlier : positions.subList(0, installed).reversed()) {
                    BlockState expected = earlier.equals(beam) ? span : timber.post;
                    if (level.getBlockState(earlier) == expected
                            && level.setBlock(earlier, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS)
                            && level.isEmptyBlock(earlier)) {
                        refund++;
                    }
                }
                for (ItemStack stack : paid.reversed()) {
                    stack.limitSize(refund);
                    refund -= stack.getCount();
                }
                deliver(level, beam, hold, paid);
                return FrameResult.BLOCKED_WALL;
            }
            for (BlockPos pos : positions) level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
            return FrameResult.BUILT;
        }

        private boolean clearRecess(BlockPos pos, boolean recess) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) return true;
            if (!space(level, pos, recess) || !level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
                    || !level.isEmptyBlock(pos)) return false;

            level.levelEvent(2001, pos, Block.getId(state));
            if (level instanceof ServerLevel server && !level.restoringBlockSnapshots
                    && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
                var drops = Block.getDrops(state, server, pos, null, null, ItemStack.EMPTY);
                var event = new BlockDropsEvent(server, pos, state, null, new ArrayList<>(), null, ItemStack.EMPTY);
                if (!NeoForge.EVENT_BUS.post(event).isCanceled() && event.getDroppedExperience() > 0)
                    state.getBlock().popExperience(server, pos, event.getDroppedExperience());
                state.spawnAfterBreak(server, pos, ItemStack.EMPTY, false);
                deliver(level, pos, hold, drops);
            }
            return true;
        }

        private boolean hasFooting(BlockPos pos) {
            return level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP);
        }
    }

    private static void deliver(Level level, BlockPos pos, IItemHandler hold, List<ItemStack> stacks) {
        for (var stack : stacks) {
            var rest = ItemHandlerHelper.insertItemStacked(hold, stack, false);
            if (!rest.isEmpty()) Block.popResource(level, pos, rest);
        }
    }

    private static boolean space(Level level, BlockPos pos, boolean recess) {
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir()) return true;
        if (!recess || state.hasBlockEntity() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0) return false;
        return state.is(TFCTags.Blocks.CAN_TRIGGER_COLLAPSE)
            && (state.is(RAW_STONES) || state.is(HARDENED_STONES) || state.is(Tags.Blocks.ORES));
    }

    private static Timber timber(IItemHandler hold) {
        Map<Item, Map<Integer, Integer>> grouped = new LinkedHashMap<>();
        Map<Item, Integer> totals = new LinkedHashMap<>();
        for (int slot = 0; slot < hold.getSlots(); slot++) {
            var stack = hold.getStackInSlot(slot);
            Item item = stack.getItem();
            Block post, beam;
            if (stack.is(IndustrialMaterials.IRON_BANDED_SUPPORT)) {
                post = IndustrialMaterials.IRON_BANDED_VERTICAL_SUPPORT.get();
                beam = IndustrialMaterials.IRON_BANDED_HORIZONTAL_SUPPORT.get();
            } else if (stack.is(WOODEN_SUPPORTS)) {
                var id = BuiltInRegistries.ITEM.getKey(item);
                if (!id.getPath().startsWith("wood/support/")) continue;
                String species = id.getPath().substring("wood/support/".length());
                post = BuiltInRegistries.BLOCK.get(id.withPath("wood/vertical_support/" + species));
                beam = BuiltInRegistries.BLOCK.get(id.withPath("wood/horizontal_support/" + species));
                if (!(post instanceof VerticalSupportBlock) || !(beam instanceof HorizontalSupportBlock)) continue;
            } else {
                continue;
            }
            int previous = totals.getOrDefault(item, 0);
            int count = hold.extractItem(slot, FRAME_COST - previous, true).getCount();
            if (count == 0) continue;
            var slots = grouped.computeIfAbsent(item, key -> new LinkedHashMap<>());
            slots.put(slot, count);
            if (previous + count == FRAME_COST) return new Timber(item, post.defaultBlockState(), beam.defaultBlockState(), slots);
            totals.put(item, previous + count);
        }
        return null;
    }
}
