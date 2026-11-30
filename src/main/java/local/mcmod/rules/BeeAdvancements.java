package local.mcmod.rules;

import com.eerussianguy.firmalife.common.blocks.FLBlocks;
import com.eerussianguy.firmalife.common.capabilities.FLComponents;
import com.eerussianguy.firmalife.common.capabilities.bee.BeeComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

public final class BeeAdvancements {
    public static void award(ServerPlayer player, String criterion) {
        var advancement = player.server.getAdvancements().get(ResourceLocation.withDefaultNamespace("husbandry/" + criterion));
        if (advancement != null) player.getAdvancements().award(advancement, criterion);
    }

    static void pickup(ItemEntityPickupEvent.Post event) {
        var stack = event.getOriginalStack();
        if (event.getPlayer() instanceof ServerPlayer player && stack.is(FLBlocks.SKEP.get().asItem())
                && stack.getOrDefault(FLComponents.BEE.get(), BeeComponent.DEFAULT).hasQueen())
            award(player, "silk_touch_nest");
    }
}
