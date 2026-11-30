package local.mcmod.rules.mixin;

import net.dries007.tfc.config.ServerConfig;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = ServerConfig.class, remap = false)
abstract class TfcServerConfigMixin {
    @ModifyArg(method = "<init>(Lnet/dries007/tfc/config/ConfigBuilder;)V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/config/ConfigBuilder;"
            + "define(Ljava/lang/String;DDD)Ljava/util/function/Supplier;"),
        slice = @Slice(
            from = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
                target = "Lnet/dries007/tfc/config/ServerConfig;fireStarterChance:Ljava/util/function/Supplier;"),
            to = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
                target = "Lnet/dries007/tfc/config/ServerConfig;flintAndPyriteChance:Ljava/util/function/Supplier;")),
        index = 0, require = 1)
    private String mcmod$restorePyriteConfigKey(String key) {
        return "flintAndPyriteChance";
    }
}
