package local.mcmod.rules.mixin;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.CrafterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CrafterBlock.class)
abstract class ManualCoalPacketCrafterMixin {
    @Unique private static final ResourceLocation mcmod$manualCoalPacket =
        ResourceLocation.fromNamespaceAndPath("mc_mod", "crafting/sealed_coal_packet_manual_only");

    @Inject(method = "getPotentialResults(Lnet/minecraft/world/level/Level;"
        + "Lnet/minecraft/world/item/crafting/CraftingInput;)Ljava/util/Optional;", at = @At("RETURN"), cancellable = true)
    private static void mcmod$skipManualCoalPacket(CallbackInfoReturnable<Optional<RecipeHolder<CraftingRecipe>>> cir) {
        var result = cir.getReturnValue();
        if (result.isPresent() && result.get().id().equals(mcmod$manualCoalPacket)) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
