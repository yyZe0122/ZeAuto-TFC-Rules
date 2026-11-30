package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.mcreator.borninchaosv.procedures.SearedSpiritNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SearedSpiritNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure.class, remap = false)
abstract class SearedSpiritBiomeMixin {
    @Unique private static final TagKey<Biome> mcmod$plains = TagKey.create(Registries.BIOME,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "seared_spirit_spawnable"));

    @ModifyExpressionValue(method = "execute",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/tags/TagKey;create(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/tags/TagKey;"))
    private static TagKey<Biome> mcmod$plainsForSpirit(TagKey<Biome> original) {
        return mcmod$plains;
    }
}
