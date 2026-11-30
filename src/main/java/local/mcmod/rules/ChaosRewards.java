package local.mcmod.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureEntityInfo;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ChaosRewards extends StructureProcessor {
    static final DeferredRegister<StructureProcessorType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, "mc_mod_rules");
    private static final Codec<Map<String, String>> IDS = Codec.unboundedMap(Codec.STRING, Codec.STRING);
    private static final MapCodec<ChaosRewards> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        IDS.fieldOf("items").forGetter(p -> p.items), IDS.optionalFieldOf("early_items", Map.of()).forGetter(p -> p.earlyItems),
        IDS.fieldOf("blocks").forGetter(p -> p.blocks)
    ).apply(instance, ChaosRewards::new));
    private static final Supplier<StructureProcessorType<ChaosRewards>> TYPE = TYPES.register("chaos_rewards", () -> () -> CODEC);
    static final Supplier<StructureProcessorType<ChaosFarm>> FARM = TYPES.register("chaos_farm", () -> () -> ChaosFarm.CODEC);
    private final Map<String, String> items;
    private final Map<String, String> earlyItems;
    private final Map<String, String> blocks;

    private ChaosRewards(Map<String, String> items, Map<String, String> earlyItems, Map<String, String> blocks) {
        this.items = items;
        this.earlyItems = earlyItems;
        this.blocks = blocks;
    }

    @Override protected StructureProcessorType<?> getType() { return TYPE.get(); }

    private static boolean lateRewards(LevelReader level) {
        return level instanceof ServerLevelAccessor server && ChaosSites.calendarChance(server.getLevel()) == 1;
    }

    @Override public StructureBlockInfo processBlock(LevelReader level, BlockPos origin, BlockPos pivot,
            StructureBlockInfo raw, StructureBlockInfo placed, StructurePlaceSettings settings) {
        var state = placed.state();
        var replacement = blocks.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        if (replacement != null) {
            return new StructureBlockInfo(placed.pos(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse(replacement)).defaultBlockState(), null);
        }
        CompoundTag tags = placed.nbt();
        if (tags == null || (!tags.contains("LootTable") && !tags.contains("Items"))) return placed;
        tags = tags.copy();
        boolean late = lateRewards(level);
        String loot = tags.getString("LootTable");
        if (loot.startsWith("minecraft:chests/"))
            tags.putString("LootTable", "mc_mod:chaos/" + (late ? "late/" : "early/") + loot.substring("minecraft:chests/".length()));
        var slots = tags.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < slots.size(); i++) {
            replaceReward(slots.getCompound(i), late);
        }
        return new StructureBlockInfo(placed.pos(), state, tags);
    }

    @Override public StructureEntityInfo processEntity(LevelReader level, BlockPos origin,
            StructureEntityInfo raw, StructureEntityInfo placed, StructurePlaceSettings settings, StructureTemplate template) {
        boolean stand = placed.nbt.getString("id").equals("minecraft:armor_stand");
        boolean defender = placed.nbt.getString("id").startsWith("born_in_chaos_v1:");
        if (!defender && !stand && !placed.nbt.contains("Item", Tag.TAG_COMPOUND)) return placed;
        var nbt = placed.nbt.copy();
        if (defender) CombatMobs.markTemplate(nbt);
        boolean late = lateRewards(level);
        if (nbt.contains("Item", Tag.TAG_COMPOUND)) replaceReward(nbt.getCompound("Item"), late);
        if (stand) {
            for (String slot : java.util.List.of("ArmorItems", "HandItems")) {
                var equipment = nbt.getList(slot, Tag.TAG_COMPOUND);
                for (int i = 0; i < equipment.size(); i++) replaceReward(equipment.getCompound(i), late);
            }
        }
        return new StructureEntityInfo(placed.pos, placed.blockPos, nbt);
    }

    private void replaceReward(CompoundTag stack, boolean late) {
        String original = stack.getString("id");
        String item = late ? items.get(original) : earlyItems.getOrDefault(original, items.get(original));
        if (item == null) {
            SurvivalEquipment.replaceDisplayStack(stack);
        } else {
            stack.putString("id", item);
            stack.remove("tag");
            stack.remove("components");
        }
    }
}
