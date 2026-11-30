package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.io.InputStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PathPackResources.class, remap = false)
abstract class FirmalifeHandbookPackMixin implements PackResources {
    @Unique
    private static boolean mcmod$isDuplicateResource(ResourceLocation id) {
        return (id.getNamespace().equals("tfc") && id.getPath().startsWith("patchouli_books/field_guide/"))
            || (id.getNamespace().equals("firmalife") && id.getPath().startsWith("lang/"));
    }

    @Inject(method = "getResource(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/server/packs/resources/IoSupplier;", at = @At("HEAD"), cancellable = true)
    private void mcmod$skipDuplicateResource(PackType type, ResourceLocation id, CallbackInfoReturnable<IoSupplier<InputStream>> result) {
        if (type == PackType.CLIENT_RESOURCES && packId().equals("firmalife_data") && mcmod$isDuplicateResource(id)) {
            result.setReturnValue(null);
        }
    }

    @WrapMethod(method = "listResources")
    private void mcmod$omitDuplicateResources(PackType type, String namespace, String path, ResourceOutput output, Operation<Void> original) {
        if (type != PackType.CLIENT_RESOURCES || !packId().equals("firmalife_data")) {
            original.call(type, namespace, path, output);
            return;
        }
        original.call(type, namespace, path, (ResourceOutput) (id, resource) -> {
            if (!mcmod$isDuplicateResource(id)) output.accept(id, resource);
        });
    }
}
