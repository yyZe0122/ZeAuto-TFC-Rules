package local.mcmod.rules;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

final class EquipmentLoot extends LootModifier {
    private record Supply(String item, int min, int max) {}
    private static final List<Supply> WORKSHOP = List.of(new Supply("born_in_chaos_v1:fire_dust",1,2),
        new Supply("born_in_chaos_v1:phantom_powder",1,1), new Supply("born_in_chaos_v1:spiritual_dust",1,2),
        new Supply("minecraft:redstone",1,3), new Supply("minecraft:quartz",1,2), new Supply("born_in_chaos_v1:pieceofdarkmetal",1,2));
    private static final List<Supply> FIELD = List.of(new Supply("tfc:torch",2,4), new Supply("tfc:rope",1,2),
        new Supply("tfc:jute_fiber",2,3), new Supply("minecraft:bone",1,3), new Supply("tfc:ore/small_native_copper",1,2),
        new Supply("tfc:ore/small_hematite",1,2));
    private static final Set<String> RARE = Set.of("skullbreaker_hammer", "nightmare_scythe", "great_reaper_axe", "dark_ritual_dagger",
        "frostbitten_blade", "dark_upgrade", "anluka_doors", "death_totem", "staff_of_magic_arrows", "orbofthe_summoner",
        "trident_hayfork", "mesh_door", "intoxicating_dagger", "wood_splitter_axe", "dark_metal_ingot", "dark_rod");
    private static final Set<String> ORES = Set.of("blocks/iron_ore", "blocks/deepslate_iron_ore",
        "blocks/copper_ore", "blocks/deepslate_copper_ore", "blocks/gold_ore", "blocks/deepslate_gold_ore",
        "blocks/nether_gold_ore", "blocks/gilded_blackstone", "blocks/diamond_ore", "blocks/deepslate_diamond_ore",
        "blocks/emerald_ore", "blocks/deepslate_emerald_ore");
    static final MapCodec<EquipmentLoot> CODEC = RecordCodecBuilder.mapCodec(
        instance -> codecStart(instance).apply(instance, EquipmentLoot::new));
    private EquipmentLoot(LootItemCondition[] conditions) { super(conditions); }
    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var table = context.getQueriedLootTableId();
        String path = table.getPath();
        boolean entityLoot = path.startsWith("entities/");
        boolean missingTable = table.equals(LootTableIdCondition.UNKNOWN_LOOT_TABLE) || table.equals(BuiltInLootTables.EMPTY.location());
        boolean fallbackDeath = missingTable && context.hasParam(LootContextParams.DAMAGE_SOURCE)
            && context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Mob guard && guard.getPersistentData().getBoolean(Garrisons.REINFORCEMENT);
        boolean gameplay = path.startsWith("gameplay/") && !path.contains("transmutation_table");
        boolean container = !path.contains("transmutation_table") && (path.startsWith("chests/") || path.startsWith("chest/")
            || path.startsWith("inject/chests/") || path.startsWith("chaos/") || path.startsWith("archaeology/") || path.startsWith("pots/")
            || path.startsWith("dispensers/") || table.getNamespace().equals("alexsmobs") && path.equals("gameplay/trader_elephant_chest"));
        if (entityLoot && table.getNamespace().equals("born_in_chaos_v1")) {
            loot.replaceAll(stack -> chaosMaterial(stack, path));
            if ((path.equals("entities/door_knight") || path.equals("entities/door_knight_not_despawn"))
                    && context.hasParam(LootContextParams.LAST_DAMAGE_PLAYER) && context.getRandom().nextFloat() < 0.02f) {
                loot.add(new ItemStack(CreatureResources.item("born_in_chaos_v1:anluka_doors")));
            }
        }
        if (entityLoot || fallbackDeath || container || gameplay) {
            var source = context.getParamOrNull(LootContextParams.THIS_ENTITY);
            int originalSize = loot.size();
            for (int i = 0; i < originalSize; i++) {
                var stack = container ? CreatureResources.containerReward(loot.get(i)) : CreatureResources.drop(loot.get(i), source);
                while (stack.getCount() > stack.getMaxStackSize()) loot.add(stack.split(stack.getMaxStackSize()));
                loot.set(i, stack);
            }
            if ((entityLoot || fallbackDeath) && source instanceof Mob mob && mob.getPersistentData().getBoolean(Garrisons.REINFORCEMENT)) {
                loot.removeIf(EquipmentLoot::restrictedDrop);
                var random = context.getRandom();
                if ((context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER) != null
                        || context.getParamOrNull(LootContextParams.ATTACKING_ENTITY) instanceof Player) && random.nextFloat() < .55f) {
                    var pool = Garrisons.highTierPost(mob) ? WORKSHOP : FIELD;
                    var supply = pool.get(random.nextInt(pool.size()));
                    loot.add(new ItemStack(CreatureResources.item(supply.item),random.nextIntBetweenInclusive(supply.min,supply.max)));
                }
            }
        } else if (path.startsWith("gameplay/") || (table.getNamespace().equals("minecraft") && ORES.contains(path))) {
            loot.replaceAll(SurvivalEquipment::reward);
        }
        return loot;
    }

    private static ItemStack chaosMaterial(ItemStack stack, String path) {
        boolean barrel = path.equals("entities/barrel_zombie");
        String replacement = switch (BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()) {
            case "minecraft:iron_ingot" -> "tfc:ore/small_hematite";
            case "minecraft:raw_iron" -> "tfc:ore/normal_hematite";
            case "minecraft:raw_copper" -> "tfc:ore/normal_native_copper";
            case "minecraft:raw_gold" -> "tfc:ore/normal_native_gold";
            case "minecraft:gold_nugget" -> "tfc:ore/small_native_gold";
            case "minecraft:wooden_shovel", "minecraft:shield" -> "tfc:wood/lumber/oak";
            case "minecraft:diamond" -> barrel ? "tfc:ore/diamond" : null;
            case "minecraft:emerald" -> barrel ? "tfc:ore/emerald" : null;
            default -> null;
        };
        return replacement == null ? stack : new ItemStack(CreatureResources.item(replacement), stack.getCount());
    }

    static boolean restrictedDrop(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = id.getPath();
        return switch (id.getNamespace()) {
            case "born_in_chaos_v1" -> RARE.contains(path) || path.startsWith("dark_metal_armor_");
            case "tfc" -> path.startsWith("metal/ingot/") || path.startsWith("metal/double_ingot/") || path.startsWith("metal/sheet/")
                || path.startsWith("metal/double_sheet/") || path.startsWith("metal/rod/");
            case "create" -> path.equals("precision_mechanism");
            default -> false;
        };
    }
}
