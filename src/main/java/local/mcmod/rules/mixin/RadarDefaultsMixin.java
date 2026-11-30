package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import xaero.hud.category.ObjectCategory;
import xaero.hud.minimap.radar.category.rule.EntityRadarCategoryHardRules;
import xaero.hud.minimap.radar.category.rule.EntityRadarListRuleTypes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.hud.minimap.radar.category.EntityRadarCategory;
import xaero.hud.minimap.radar.category.EntityRadarDefaultCategories;
import static xaero.hud.minimap.radar.category.setting.EntityRadarCategorySettings.*;

@Mixin(value = EntityRadarDefaultCategories.class, remap = false)
abstract class RadarDefaultsMixin {
    @Shadow @Final private boolean forServer;

    // In the pinned Xaero layout the third root child is the catch-all category.
    @WrapOperation(method = "setupDefault", at = @At(value = "INVOKE", ordinal = 2,
        target = "Lxaero/hud/minimap/radar/category/EntityRadarCategory$Builder;addSubCategoryBuilder(Lxaero/hud/category/ObjectCategory$Builder;)Lxaero/hud/category/ObjectCategory$Builder;"))
    private ObjectCategory.Builder<?, ?> mcmod$addTransport(EntityRadarCategory.Builder root, ObjectCategory.Builder<?, ?> other,
            Operation<ObjectCategory.Builder<?, ?>> original) {
        if (!forServer) {
            var transport = EntityRadarCategory.Builder.begin();
            transport.setName("mc_mod_rules.radar.transport");
            transport.setBaseRule(EntityRadarCategoryHardRules.IS_NOTHING);
            var types = transport.getIncludeListBuilder(EntityRadarListRuleTypes.ENTITY_TYPE);
            for (var id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
                boolean boat = (id.getNamespace().equals("tfc") || id.getNamespace().equals("afc"))
                    && (id.getPath().startsWith("boat/") || id.getPath().startsWith("chest_boat/"));
                if (boat || id.toString().equals("create:package")) types.addListElement(id.toString());
            }
            transport.setSettingValue(DISPLAYED, true);
            transport.setSettingValue(ICONS, 2.0);
            transport.setSettingValue(NAMES, 2.0);
            root.addSubCategoryBuilder(transport);
        }
        return original.call(root, other);
    }

    @Inject(method = "setupDefault", at = @At("RETURN"))
    private void mcmod$defaultLabels(CallbackInfoReturnable<EntityRadarCategory> result) {
        if (!forServer) mcmod$configure(result.getReturnValue());
    }

    @Unique private static void mcmod$configure(EntityRadarCategory category) {
        switch (category.getName()) {
            case "gui.xaero_entity_category_hostile", "gui.xaero_entity_category_friendly",
                 "gui.xaero_entity_category_hostile_tamed", "gui.xaero_entity_category_friendly_tamed",
                 "gui.xaero_entity_category_items" -> {
                category.setSettingValue(DISPLAYED, true);
                category.setSettingValue(ICONS, 2.0);
                category.setSettingValue(NAMES, 2.0);
                category.setSettingValue(ALWAYS_NAMETAGS, true);
            }
        }
        category.getDirectSubCategoryIterator().forEachRemaining(RadarDefaultsMixin::mcmod$configure);
    }
}
