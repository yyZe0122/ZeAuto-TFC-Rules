package local.mcmod.rules;

import com.mojang.serialization.Codec;
import local.mcmod.rules.mixin.WaystoneBlockEntityAccessor;
import net.blay09.mods.waystones.api.TeleportDestination;
import net.blay09.mods.waystones.api.MutableWaystone;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneOrigin;
import net.blay09.mods.waystones.api.WaystoneTeleportContext;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.api.WaystoneVisibility;
import net.blay09.mods.waystones.api.error.WaystoneTeleportError;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.blay09.mods.waystones.block.ModBlocks;
import net.blay09.mods.waystones.block.WaystoneBlockBase;
import net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase;
import net.blay09.mods.waystones.core.WaystoneIndexManager;
import net.blay09.mods.waystones.core.WaystoneManagerImpl;
import net.blay09.mods.waystones.core.WaystoneSyncManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

public final class AncientArrays {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "mc_mod_rules");
    public static final Supplier<AttachmentType<Boolean>> RETIRED = ATTACHMENTS.register("ruined_array",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());
    static final Supplier<AttachmentType<BlockPos>> INITIAL_CORE = ATTACHMENTS.register("initial_array",
            () -> AttachmentType.builder(() -> BlockPos.ZERO).serialize(BlockPos.CODEC).build());
    static final Supplier<AttachmentType<ArrayLayout>> LAYOUT = ATTACHMENTS.register("array_layout",
            () -> AttachmentType.builder(holder -> ArrayLayout.atSpawn((ServerLevel) holder)).serialize(ArrayLayout.CODEC).build());
    static final TagKey<Block> GROUND = blockTag("array_ground");
    private static final TagKey<Block> STONE = blockTag("array_stone");
    private static final TagKey<Block> RUNES = blockTag("array_runes");
    public static final TagKey<Item> PICKS = TagKey.create(Registries.ITEM, id("array_core_picks"));

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("mc_mod_rules", path);
    }

    private static TagKey<Block> blockTag(String name) {
        return TagKey.create(Registries.BLOCK, id(name));
    }

    public static boolean core(BlockState state) {
        return state.is(ModBlocks.waystone) && state.getValue(WaystoneBlockBase.ORIGIN) == WaystoneOrigin.WILDERNESS;
    }

    public static BlockPos lower(BlockPos pos, BlockState state) {
        return core(state) && state.getValue(WaystoneBlockBase.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    static boolean isFooting(int x, int z) {
        return Math.abs(x) == Math.abs(z);
    }

    private static boolean solidStone(Level level, BlockPos pos, TagKey<Block> material) {
        BlockState state = level.getBlockState(pos);
        return state.is(material) && state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(level, pos);
    }

    // A deep cave is harmless. Only the four engraved tiles, the central and
    // corner pads, and the stone immediately below those five pads are needed.
    public static boolean intact(Level level, BlockPos base) {
        BlockState bottom = level.getBlockState(base), top = level.getBlockState(base.above());
        if (!core(bottom) || bottom.getValue(WaystoneBlockBase.HALF) != DoubleBlockHalf.LOWER ||
                !core(top) || top.getValue(WaystoneBlockBase.HALF) != DoubleBlockHalf.UPPER ||
                !bottom.getFluidState().isEmpty() || !top.getFluidState().isEmpty()) return false;
        if (!level.isClientSide && level.getChunkAt(base).hasData(RETIRED)) return false;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos pad = base.offset(x, -1, z);
                if (isFooting(x, z)) {
                    if (!solidStone(level, pad, STONE) || !solidStone(level, pad.below(), STONE)) return false;
                } else if (!solidStone(level, pad, RUNES)) return false;
            }
        }
        return true;
    }

    public static Optional<TeleportDestination> landing(Level level, BlockPos base) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos feet = base.relative(dir);
            if (!level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above()) ||
                    !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
            Vec3 center = Vec3.atBottomCenterOf(feet);
            AABB space = new AABB(center.x - 0.3, center.y, center.z - 0.3,
                    center.x + 0.3, center.y + 1.8, center.z + 0.3);
            if (level.getWorldBorder().isWithinBounds(space) && !level.containsAnyLiquid(space) &&
                    !level.getBlockCollisions(null, space).iterator().hasNext())
                return Optional.of(new TeleportDestination(level, center, dir));
        }
        return Optional.empty();
    }

    private static Stream<ChunkPos> landingChunks(BlockPos base) {
        return ChunkPos.rangeClosed(new ChunkPos(base.offset(-2, 0, -2)), new ChunkPos(base.offset(2, 0, 2)));
    }

    public static boolean platformReady(ServerLevel level, BlockPos base) {
        return landingChunks(base).allMatch(pos -> level.getChunkSource().getChunkNow(pos.x, pos.z) != null);
    }

    static void prepareDestination(WaystoneTeleportEvent.Prepare event) {
        var context = event.getContext();
        if (!(context.getEntity() instanceof ServerPlayer player) ||
                context.getFromWaystone().isEmpty() || !context.getWarpItem().isEmpty()) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        Waystone source = context.getFromWaystone().get();
        Waystone target = context.getTargetWaystone();
        if (!sharedOverworldWaystone(source) || !sharedOverworldWaystone(target)) return;
        BlockPos from = source.getPos();
        if (!nearLoadedSource(player, from)) return;
        BlockState state = level.getBlockState(from);
        BlockPos base = lower(from, state);
        if (!core(state) || !canReachCore(player, base)) return;
        BlockPos dest = target.getPos();
        if (WaystoneManagerImpl.get(level.getServer()).getWaystoneById(target.getWaystoneUid())
                .filter(station -> dest.equals(station.getPos()) && sharedOverworldWaystone(station)).isEmpty()) return;
        landingChunks(dest).forEach(event::addChunkPosition);
    }

    private static boolean sharedOverworldWaystone(Waystone station) {
        return station.getDimension() == Level.OVERWORLD && WaystoneTypes.WAYSTONE.equals(station.getWaystoneType()) &&
                station.getOrigin() == WaystoneOrigin.WILDERNESS && shared(station);
    }

    private static boolean nearLoadedSource(ServerPlayer player, BlockPos from) {
        return player.canInteractWithBlock(from, 2.0) &&
                player.serverLevel().getChunkSource().getChunkNow(from.getX() >> 4, from.getZ() >> 4) != null;
    }

    private static boolean canReachCore(Player player, BlockPos base) {
        return player.canInteractWithBlock(base, 1.0) || player.canInteractWithBlock(base.above(), 1.0);
    }

    public static String unavailable(Level level, BlockPos base) {
        if (!intact(level, base)) return "mc_mod_rules.array.broken";
        if (landing(level, base).isEmpty()) return "mc_mod_rules.array.blocked";
        return null;
    }

    private static boolean sameStation(Level level, BlockPos base, Waystone waystone) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        var uid = waystone.getWaystoneUid();
        if (WaystoneManagerImpl.get(serverLevel.getServer()).getWaystoneById(uid)
                .filter(station -> station.getDimension() == serverLevel.dimension() &&
                        (base.equals(station.getPos()) || base.above().equals(station.getPos()))).isEmpty() ||
                !(serverLevel.getBlockEntity(base) instanceof WaystoneBlockEntityBase be)) return false;
        if (!be.getWaystone().isValid() && uid.equals(((WaystoneBlockEntityAccessor) be).mcmod$waystoneUid())) {
            be.onLoad();
        }
        Waystone bound = be.getWaystone();
        return bound.isValid() && uid.equals(bound.getWaystoneUid());
    }

    public static boolean shared(Waystone station) {
        return station.hasOwner() && station.getVisibility() == WaystoneVisibility.GLOBAL;
    }

    public static void shareDiscovered(MinecraftServer server, Waystone station) {
        // Waystones assigns the first visitor as owner during successful activation.
        if (!station.hasOwner() || shared(station) || !(station instanceof MutableWaystone mutable)) return;
        WaystoneVisibility previous = station.getVisibility();
        mutable.setVisibility(WaystoneVisibility.GLOBAL);
        WaystoneIndexManager.visibilityChanged(server, station, previous);
        WaystoneManagerImpl.get(server).setDirty();
        WaystoneSyncManager.sendWaystoneUpdateToAll(server, station);
    }

    public static Optional<WaystoneTeleportError> checkTrip(WaystoneTeleportContext context, boolean checkDestination) {
        if (!(context.getEntity() instanceof ServerPlayer player) || context.getFromWaystone().isEmpty())
            return error("mc_mod_rules.array.at_core");
        var source = context.getFromWaystone().get();
        var target = context.getTargetWaystone();
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD || source.getDimension() != level.dimension() ||
                target.getDimension() != level.dimension() || source.getOrigin() != WaystoneOrigin.WILDERNESS ||
                target.getOrigin() != WaystoneOrigin.WILDERNESS || !context.getWarpItem().isEmpty())
            return error("mc_mod_rules.array.at_core");
        // Never load an alleged source just because a menu or item refers to it.
        BlockPos from = source.getPos();
        if (!nearLoadedSource(player, from)) return error("mc_mod_rules.array.at_core");
        BlockState state = level.getBlockState(from);
        BlockPos base = lower(from, state);
        if (!core(state) || !canReachCore(player, base) || !sameStation(level, base, source))
            return error("mc_mod_rules.array.at_core");
        if (!shared(source) || !shared(target))
            return error("mc_mod_rules.array.visit");
        String reason = unavailable(level, base);
        if (reason != null) return error(reason);
        if (checkDestination) {
            if (!platformReady(level, target.getPos())) return error("mc_mod_rules.array.blocked");
            BlockPos dest = lower(target.getPos(), level.getBlockState(target.getPos()));
            reason = unavailable(level, dest);
            if (reason != null) return error(reason);
            if (!sameStation(level, dest, target)) return error("mc_mod_rules.array.broken");
        }
        return Optional.empty();
    }

    private static Optional<WaystoneTeleportError> error(String key) {
        return Optional.of(new WaystoneTeleportError(Component.translatable(key)));
    }
}
