package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.mcreator.borninchaosv.entity.ThornshellCrabEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ThornshellCrabEntity.class, remap = false)
abstract class ThornshellCrabGroundMixin {
    @Unique private static final TagKey<Block> mcmod$crabGround = TagKey.create(Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "thornshell_crab_ground"));

    @ModifyExpressionValue(method = "lambda$init$0",
        at = @At(value = "FIELD", target = "Lnet/minecraft/tags/BlockTags;ANIMALS_SPAWNABLE_ON:Lnet/minecraft/tags/TagKey;"))
    private static TagKey<Block> mcmod$useCrabGround(TagKey<Block> original) {
        return mcmod$crabGround;
    }
}
