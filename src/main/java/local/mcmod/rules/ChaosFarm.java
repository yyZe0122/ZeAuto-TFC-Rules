package local.mcmod.rules;

import com.mojang.serialization.MapCodec;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.crop.Crop;
import net.dries007.tfc.common.blocks.crop.CropBlock;
import net.dries007.tfc.common.blocks.soil.SoilBlockType;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureEntityInfo;

final class ChaosFarm extends StructureProcessor {
    static final MapCodec<ChaosFarm> CODEC = MapCodec.unit(new ChaosFarm());

    @Override protected StructureProcessorType<?> getType() { return ChaosRewards.FARM.get(); }

    @Override public StructureBlockInfo processBlock(LevelReader level, BlockPos origin, BlockPos pivot,
            StructureBlockInfo raw, StructureBlockInfo placed, StructurePlaceSettings settings) {
        if (placed.state().is(Blocks.FARMLAND)) {
            var soil = SoilBlockType.Variant.MOLLISOL.getBlock(SoilBlockType.FARMLAND).get();
            return new StructureBlockInfo(placed.pos(), soil.defaultBlockState(), null);
        }
        if (!placed.state().is(Blocks.WHEAT)) return placed;

        var wheat = (CropBlock) TFCBlocks.CROPS.get(Crop.WHEAT).get();
        int age = placed.state().getValue(BlockStateProperties.AGE_7);
        float growth = (float) age / wheat.getMaxAge();
        var crop = new CompoundTag();
        crop.putString("id", "tfc:crop");
        crop.putFloat("growth", growth);
        crop.putFloat("yield", growth);
        long now = Calendars.get(level).getTicks();
        crop.putLong("tick", now);
        crop.putLong("lastGrowthTick", now);
        return new StructureBlockInfo(placed.pos(), wheat.defaultBlockState().setValue(wheat.getAgeProperty(), age), crop);
    }

    @Override public StructureEntityInfo processEntity(LevelReader level, BlockPos origin,
            StructureEntityInfo raw, StructureEntityInfo placed, StructurePlaceSettings settings, StructureTemplate template) {
        if (!placed.nbt.getString("id").equals("minecraft:villager")) return placed;
        var farmer = placed.nbt.copy();
        // The upstream template contains absolute POI coordinates from the author's world.
        var memories = farmer.getCompound("Brain").getCompound("memories");
        memories.remove("minecraft:job_site");
        memories.remove("minecraft:home");
        var offers = farmer.getCompound("Offers").getList("Recipes", Tag.TAG_COMPOUND);
        for (int i = 0; i < offers.size(); i++) {
            var offer = offers.getCompound(i);
            var sell = offer.getCompound("sell");
            if (sell.getString("id").equals("minecraft:emerald")) sell.putString("id", "tfc:gem/emerald");
            var buy = offer.getCompound("buy");
            switch (buy.getString("id")) {
                case "minecraft:potato" -> buy.putString("id", "tfc:food/potato");
                case "minecraft:beetroot" -> buy.putString("id", "tfc:food/beet");
            }
        }
        return new StructureEntityInfo(placed.pos, placed.blockPos, farmer);
    }
}
