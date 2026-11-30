package local.mcmod.rules.mixin;

import com.simibubi.create.content.logistics.packagePort.PackagePortAutomationInventoryWrapper;
import com.simibubi.create.content.logistics.packagePort.PackagePortBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PackagePortAutomationInventoryWrapper.class, remap = false)
public interface PackagePortInventoryAccessor {
    @Accessor("ppbe") PackagePortBlockEntity mcmod$packagePort();
}
