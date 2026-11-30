package local.mcmod.rules;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;

public final class BasinFoodMixinPlugin implements IMixinConfigPlugin {
    private static final String BASIN = "com/simibubi/create/content/processing/basin/BasinRecipe";
    private static final String COMPAT = "com.thethirdswan.tfc_food_compat.mixin.MixinCreateBasinRecipeCompat";
    private static final String CALLBACK = "(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;"
        + "Lnet/minecraft/world/item/crafting/Recipe;ZLorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V";
    private static final String BOWL = "com/eerussianguy/firmalife/common/blockentities/MixingBowlBlockEntity";
    private static final String BOWL_COMPAT = "com.thethirdswan.tfc_food_compat.mixin.MixinMixingBowlCompat";
    private static final String BOWL_CALLBACK = "(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V";

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (BOWL.equals(targetClass.name) && "local.mcmod.rules.mixin.MixingBowlFoodMixin".equals(mixinClassName)) {
            disableBowlCallbacks(targetClass);
            return;
        }
        if (!BASIN.equals(targetClass.name) || !"local.mcmod.rules.mixin.BasinFoodMixin".equals(mixinClassName)) return;

        MethodNode writer = null;
        for (var method : targetClass.methods) {
            if (!CALLBACK.equals(method.desc) || !mergedFrom(method, COMPAT)) continue;
            int writes = 0;
            for (var insn : method.instructions) {
                if (insn instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTSTATIC
                        && BASIN.equals(field.owner) && "Lnet/minecraft/world/item/ItemStack;".equals(field.desc)) writes++;
            }
            if (writes == 0) continue;
            if (writes != 1 || writer != null) throw new IllegalStateException("Ambiguous TFC Food Compat basin input callback");
            writer = method;
        }
        if (writer == null) throw new IllegalStateException("Missing locked TFC Food Compat basin input callback");

        // Leave the compat field initialized to EMPTY and its other recipe hooks intact.
        emptyCallback(writer);
    }

    private static void disableBowlCallbacks(ClassNode targetClass) {
        MethodNode capture = null, finish = null;
        for (var method : targetClass.methods) {
            if (!BOWL_CALLBACK.equals(method.desc) || !mergedFrom(method, BOWL_COMPAT)) continue;
            if (method.name.endsWith("$onGetOriginalIngredient") && capture == null) capture = method;
            else if (method.name.endsWith("$onFinishMixing") && finish == null) finish = method;
            else throw new IllegalStateException("Unexpected TFC Food Compat mixing bowl callback: " + method.name);
        }
        if (capture == null || finish == null)
            throw new IllegalStateException("Missing locked TFC Food Compat mixing bowl callbacks");
        emptyCallback(capture);
        emptyCallback(finish);
    }

    private static boolean mergedFrom(MethodNode method, String mixin) {
        var merged = Annotations.getVisible(method, MixinMerged.class);
        return merged != null && mixin.equals(Annotations.getValue(merged, "mixin"));
    }

    private static void emptyCallback(MethodNode method) {
        method.instructions.clear();
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        if (method.localVariables != null) method.localVariables.clear();
        method.tryCatchBlocks.clear();
        method.maxStack = 0;
    }
}
