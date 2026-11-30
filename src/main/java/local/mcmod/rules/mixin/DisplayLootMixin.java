package local.mcmod.rules.mixin;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import local.mcmod.rules.SurvivalEquipment;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureTemplateManager.class)
abstract class DisplayLootMixin {
    @Shadow @Final private HolderGetter<Block> blockLookup;
    @Unique private static final Set<String> mcmod$displays = Set.of("village/taiga/houses/taiga_armorer_2",
        "woodland_mansion/1x2_a6", "igloo/bottom", "ancient_city/city_center/city_center_2");
    @Unique private static final Set<String> mcmod$monastery = Set.of("monastery/interior/monastery_shrine", "monastery/interior/monastery_weapons");

    // These vanilla resource templates encode takeable items directly, outside loot tables.
    @ModifyReturnValue(method = "loadFromResource", at = @At("RETURN"))
    private Optional<StructureTemplate> mcmod$displayLoot(Optional<StructureTemplate> loaded, ResourceLocation id) {
        boolean monastery = id.getNamespace().equals("mowziesmobs") && mcmod$monastery.contains(id.getPath());
        if (!monastery && !(id.getNamespace().equals("minecraft") && mcmod$displays.contains(id.getPath()))) return loaded;
        loaded.ifPresent(template -> {
            var data = template.save(new CompoundTag());
            var blocks = data.getList("blocks", Tag.TAG_COMPOUND);
            if (!monastery) for (int i = 0; i < blocks.size(); i++)
                mcmod$slots(blocks.getCompound(i).getCompound("nbt"), "Items");
            var entities = data.getList("entities", Tag.TAG_COMPOUND);
            for (int i = 0; i < entities.size(); i++) {
                var nbt = entities.getCompound(i).getCompound("nbt");
                if (monastery) {
                    String type = nbt.getString("id");
                    var item = nbt.getCompound("Item");
                    if ((type.equals("minecraft:item_frame") || type.equals("minecraft:glow_item_frame"))
                            && item.getString("id").equals("mowziesmobs:sculptor_staff")) {
                        item.putString("id", "mowziesmobs:sand_rake");
                        item.remove("components"); item.remove("tag");
                    }
                    continue;
                }
                if (nbt.getString("id").equals("minecraft:armor_stand"))
                    for (String key : List.of("ArmorItems", "HandItems")) mcmod$slots(nbt, key);
                if (nbt.contains("Item", Tag.TAG_COMPOUND)) SurvivalEquipment.replaceDisplayStack(nbt.getCompound("Item"));
                if (nbt.contains("Offers", Tag.TAG_COMPOUND)) {
                    var trades = nbt.getCompound("Offers").getList("Recipes", Tag.TAG_COMPOUND);
                    for (int j = 0; j < trades.size(); j++) {
                        var offer = trades.getCompound(j);
                        for (String key : List.of("buy", "buyB")) {
                            var price = offer.getCompound(key);
                            var metal = SurvivalEquipment.merchantMetal(price.getString("id"));
                            if (metal != null) price.putString("id", metal);
                        }
                        var sale = offer.getCompound("sell");
                        if (sale.getString("id").equals("minecraft:emerald")) sale.putString("id", "tfc:gem/emerald");
                        else SurvivalEquipment.replaceDisplayStack(sale);
                    }
                }
            }
            template.load(blockLookup, data);
        });
        return loaded;
    }

    @Unique private static void mcmod$slots(CompoundTag nbt, String key) {
        var slots = nbt.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < slots.size(); i++) SurvivalEquipment.replaceDisplayStack(slots.getCompound(i));
    }
}
