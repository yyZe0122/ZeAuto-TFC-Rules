package local.mcmod.rules.mixin;

import local.mcmod.rules.CreatureResources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.dries007.tfc.common.blocks.rock.Ore;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = {
    "net.mcreator.borninchaosv.procedures.SeaTerrorStomachPriShchielchkiePKMProcedure",
    "net.mcreator.borninchaosv.procedures.CreepyGiftPriShchielchkiePKMProcedure",
    "net.mcreator.borninchaosv.procedures.KrampussBagPriShchielchkiePKMProcedure",
    "net.mcreator.borninchaosv.procedures.EvilCarvedPumpkinPProcedure"
}, remap = false)
abstract class MonsterRewardMixin {
    @ModifyArg(method = "execute*", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;<init>(Lnet/minecraft/world/level/ItemLike;)V"), index = 0)
    private static ItemLike mcmod$rewardMaterial(ItemLike material) {
        if (material == Items.RAW_GOLD) return TFCItems.GRADED_ORES.get(Ore.NATIVE_GOLD).get(Ore.Grade.NORMAL).get();
        String id = BuiltInRegistries.ITEM.getKey(material.asItem()).toString();
        var replacement = switch (id) {
            case "create:precision_mechanism" -> "born_in_chaos_v1:pileof_dark_metal";
            case "minecraft:fishing_rod" -> "tfc:jute_fiber";
            default -> CreatureResources.material(id);
        };
        return replacement == null ? material : CreatureResources.item(replacement);
    }
}
