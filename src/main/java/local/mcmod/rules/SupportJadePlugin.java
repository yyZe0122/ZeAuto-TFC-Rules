package local.mcmod.rules;

import local.mcmod.rules.client.CombatScale;
import net.dries007.tfc.common.blocks.rock.RockSpikeBlock;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.dries007.tfc.common.recipes.LandslideRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class SupportJadePlugin implements IWailaPlugin {
    public static final String HEALTH_CURRENT = "mc_mod_rules:health_current";
    public static final String HEALTH_MAX = "mc_mod_rules:health_max";
    public static final String HEALTH_PHASE = "mc_mod_rules:health_phase";
    public static final String HEALTH_PHASES = "mc_mod_rules:health_phases";

    public SupportJadePlugin() {}

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Provider.INSTANCE, Block.class);
        registration.registerEntityDataProvider(HealthProvider.INSTANCE, LivingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Provider.INSTANCE, Block.class);
        registration.addTooltipCollectedCallback(CombatScale::applyJadeHealth);
    }

    private enum HealthProvider implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.parse("mc_mod_rules:combat_health");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag tag, EntityAccessor accessor) {
            if (accessor.getEntity() instanceof LivingEntity living) {
                var health = CombatMobs.displayHealth(living);
                tag.putFloat(HEALTH_CURRENT, health.current());
                tag.putFloat(HEALTH_MAX, health.max());
                tag.putInt(HEALTH_PHASE, health.phase());
                tag.putInt(HEALTH_PHASES, health.totalPhases());
            }
        }
    }

    private enum Provider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final String STATUS = "mc_mod_rules:support_status";
        private static final ResourceLocation UID = ResourceLocation.parse(STATUS);

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public boolean shouldRequestData(BlockAccessor accessor) {
            return !accessor.isFakeBlock() && eligible(accessor.getBlockState());
        }

        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (accessor.isFakeBlock() || !(accessor.getLevel() instanceof ServerLevel level)) return;
            BlockPos pos = accessor.getPosition();
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) return;
            BlockState state = chunk.getBlockState(pos);
            if (!eligible(state)) return;
            boolean heldByQuarry = QuarrySupports.get(level).holds(pos);
            if (state.getBlock() instanceof RockSpikeBlock || heldByQuarry) {
                tag.putBoolean(STATUS, heldByQuarry);
                return;
            }
            var result = BeamSupportQuery.probePhysical(level, pos);
            if (result != BeamSupportQuery.Probe.UNKNOWN) tag.putBoolean(STATUS, result == BeamSupportQuery.Probe.SUPPORTED);
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!shouldRequestData(accessor)) return;
            CompoundTag tag = accessor.getServerData();
            BlockPos pos = accessor.getPosition();
            if (!tag.contains(STATUS, Tag.TAG_BYTE)
                    || !tag.contains("x", Tag.TAG_INT) || tag.getInt("x") != pos.getX()
                    || !tag.contains("y", Tag.TAG_INT) || tag.getInt("y") != pos.getY()
                    || !tag.contains("z", Tag.TAG_INT) || tag.getInt("z") != pos.getZ()) return;
            boolean supported = tag.getBoolean(STATUS);
            tooltip.add(Component.translatable(supported ? "mc_mod_rules.jade.supported" : "mc_mod_rules.jade.unsupported")
                .withStyle(supported ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }

        private static boolean eligible(BlockState state) {
            return state.getBlock() instanceof RockSpikeBlock || CollapseRecipe.canCollapse(state) || LandslideRecipe.canLandslide(state);
        }
    }
}
