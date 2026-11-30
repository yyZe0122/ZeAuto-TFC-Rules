package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import local.mcmod.rules.AnvilJob;
import local.mcmod.rules.AnvilRules;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.component.forge.ForgeStep;
import net.dries007.tfc.common.component.forge.Forging;
import net.dries007.tfc.common.component.forge.ForgingCapability;
import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AnvilBlockEntity.class, remap = false)
abstract class AnvilPlanMixin implements AnvilJob {
    @Unique private static final String mcmod$SET_RECIPE =
        "Lnet/dries007/tfc/common/component/forge/Forging;setRecipe(Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/dries007/tfc/common/recipes/AnvilRecipe$Inventory;)V";
    @Unique private static final AtomicLong mcmod$nextWorkpieceVersion = new AtomicLong();
    @Unique private UUID mcmod$smith;
    @Unique private long mcmod$workpieceVersion;

    @Override public UUID mcmod$smith() {
        return mcmod$smith;
    }

    @Override public long mcmod$workpieceVersion() {
        return mcmod$workpieceVersion;
    }

    @Override public void mcmod$bumpWorkpieceVersion() {
        var anvil = (AnvilBlockEntity) (Object) this;
        var level = anvil.getLevel();
        if (level == null || level.isClientSide) return;
        mcmod$workpieceVersion = mcmod$nextWorkpieceVersion.incrementAndGet();
        anvil.markForSync();
    }

    @Override public void mcmod$syncWorkpiece(long version, UUID smith) {
        mcmod$workpieceVersion = version;
        mcmod$smith = smith;
    }

    @Override public void mcmod$selected(ServerPlayer player, ResourceLocation plan) {
        var anvil = (AnvilBlockEntity) (Object) this;
        var recipe = anvil.getMainInputForging().getRecipe();
        if (recipe != null && recipe == AnvilRecipe.byId(plan) && !player.getUUID().equals(mcmod$smith)) {
            mcmod$smith = player.getUUID();
            anvil.markForSync();
        }
    }

    @Override public void mcmod$closed(ServerPlayer player) {
        if (!player.getUUID().equals(mcmod$smith)) return;
        mcmod$smith = null;
        var anvil = (AnvilBlockEntity) (Object) this;
        var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        if (anvil.getLevel() == null || AnvilRules.findAutoUniqueRecipe(anvil.getLevel(), stack, anvil.getTier()) == null) {
            var previous = anvil.getMainInputForging().getRecipe();
            ForgingCapability.clearRecipeIfNotWorked(stack);
            if (previous != null && anvil.getMainInputForging().getRecipe() == null) {
                mcmod$bumpWorkpieceVersion();
                return;
            }
        }
        anvil.markForSync();
    }

    @WrapOperation(method = "chooseRecipe", at = @At(value = "INVOKE", target = mcmod$SET_RECIPE))
    private void mcmod$syncChosenRecipe(Forging forging, RecipeHolder<AnvilRecipe> recipe,
            AnvilRecipe.Inventory inventory, Operation<Void> choose) {
        var previous = forging.getRecipe();
        int previousTarget = forging.target();
        choose.call(forging, recipe, inventory);
        if (forging.getRecipe() != previous || forging.target() != previousTarget) {
            mcmod$bumpWorkpieceVersion();
        }
    }

    @Inject(method = "createMenu", at = @At("HEAD"))
    private void mcmod$selectUniqueOnOpen(int windowId, Inventory inv, Player player, CallbackInfoReturnable<AbstractContainerMenu> cir) {
        var anvil = (AnvilBlockEntity) (Object) this;
        var level = anvil.getLevel();
        if (level == null || level.isClientSide) return;
        var forging = anvil.getMainInputForging();
        if (forging.getRecipe() == null) {
            var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
            var unique = AnvilRules.findAutoUniqueRecipe(level, stack, anvil.getTier());
            if (unique != null) {
                forging.setRecipe(unique, anvil.getInventory());
                mcmod$bumpWorkpieceVersion();
                return;
            }
        }
        if (mcmod$workpieceVersion == 0) mcmod$bumpWorkpieceVersion();
    }

    @Inject(method = "work", at = @At("HEAD"), cancellable = true)
    private void mcmod$requireSelection(ServerPlayer player, ForgeStep step, CallbackInfo ci) {
        if (player.getUUID().equals(mcmod$smith)) return;
        var anvil = (AnvilBlockEntity) (Object) this;
        var level = anvil.getLevel();
        var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        var unique = level == null ? null : AnvilRules.findAutoUniqueRecipe(level, stack, anvil.getTier());
        if (unique != null) {
            var forging = anvil.getMainInputForging();
            if (forging.getRecipe() == null) {
                forging.setRecipe(unique, anvil.getInventory());
                mcmod$bumpWorkpieceVersion();
            }
            return;
        }
        ci.cancel();
    }

    @Inject(method = "setAndUpdateSlots", at = @At("HEAD"))
    private void mcmod$clearIncomingPlan(int slot, CallbackInfo ci) {
        var anvil = (AnvilBlockEntity) (Object) this;
        if (slot == AnvilBlockEntity.SLOT_INPUT_MAIN && anvil.getLevel() != null && !anvil.getLevel().isClientSide) {
            mcmod$workpieceVersion = mcmod$nextWorkpieceVersion.incrementAndGet();
            mcmod$smith = null;
            var forging = anvil.getMainInputForging();
            if (forging.getRecipe() != null) forging.setRecipe(null, -1);
        }
    }

    @Inject(method = "setAndUpdateSlots", at = @At(value = "INVOKE", target = mcmod$SET_RECIPE, shift = At.Shift.AFTER))
    private void mcmod$versionAutoSelectedSlotPlan(int slot, CallbackInfo ci) {
        if (slot != AnvilBlockEntity.SLOT_INPUT_MAIN) {
            // TFC syncs at the end of setAndUpdateSlots. Main-input changes already advanced the version.
            mcmod$workpieceVersion = mcmod$nextWorkpieceVersion.incrementAndGet();
        }
    }

    @Redirect(method = {"chooseRecipe", "loadAdditional"}, at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
        target = "Lnet/dries007/tfc/common/blockentities/AnvilBlockEntity;lastRecipe:Lnet/minecraft/resources/ResourceLocation;"),
        require = 2, allow = 2)
    private void mcmod$skipPreviousPlan(AnvilBlockEntity anvil, ResourceLocation plan) {
        // Inputs outside the iron-bloom exception must be selected explicitly for each workpiece.
    }

    @Redirect(method = "setAndUpdateSlots", at = @At(value = "INVOKE",
        target = "Lnet/dries007/tfc/common/recipes/AnvilRecipe;getAll(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;I)Ljava/util/List;"))
    private List<RecipeHolder<AnvilRecipe>> mcmod$onlyAutoSelectIronBlooms(Level level, ItemStack stack, int tier) {
        var unique = AnvilRules.findAutoUniqueRecipe(level, stack, tier);
        return unique == null ? List.of() : List.of(unique);
    }
}
