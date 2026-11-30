package local.mcmod.rules.mixin;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import local.mcmod.rules.client.HandbookPageLookup;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.common.book.Book;

@Mixin(value = BookEntry.class, remap = false)
abstract class HandbookEntitySearchMixin implements HandbookPageLookup {
    @Unique private List<Target> mcmod$targets = List.of();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void mcmod$readEntityNames(JsonObject json, ResourceLocation id, Book book, String addedBy,
            HolderLookup.Provider registries, CallbackInfo ci) {
        if (!book.id.equals(HandbookPageLookup.FIELD_GUIDE)) return;
        var targets = new ArrayList<Target>();
        if (json.has("mc_mod_entities")) {
            json.getAsJsonObject("mc_mod_entities").entrySet().forEach(row -> {
                var key = ResourceLocation.parse(row.getKey());
                var type = BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElseThrow();
                targets.add(new Target(key, type.getDescription(), row.getValue().getAsInt()));
            });
        }
        if (json.has("extra_recipe_mappings")) {
            json.getAsJsonObject("extra_recipe_mappings").entrySet().forEach(row -> {
                var key = ResourceLocation.tryParse(row.getKey());
                if (key != null) BuiltInRegistries.ITEM.getOptional(key).ifPresent(item ->
                    targets.add(new Target(key, item.getDefaultInstance().getHoverName(), row.getValue().getAsInt())));
            });
        }
        mcmod$targets = targets;
    }

    @Inject(method = "isFoundByQuery", at = @At("RETURN"), cancellable = true)
    private void mcmod$findEntity(String query, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) return;
        for (var target : mcmod$targets) {
            if (target.matches(query)) {
                result.setReturnValue(true);
                return;
            }
        }
    }

    @Override
    public List<Target> mcmod$exactTargets(String query) {
        var bySpread = new LinkedHashMap<Integer, Target>();
        for (var target : mcmod$targets) {
            if (target.id().toString().equalsIgnoreCase(query)) return List.of(target);
            if (target.matchesAlias(query)) bySpread.putIfAbsent(target.spread(), target);
        }
        return List.copyOf(bySpread.values());
    }
}
