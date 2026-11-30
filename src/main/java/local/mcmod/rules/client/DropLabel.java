package local.mcmod.rules.client;

import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;

/** Accessed on the render thread by both Xaero maps. */
public record DropLabel(Component name, int count, Component text) {
    private static final WeakHashMap<ItemEntity, DropLabel> labels = new WeakHashMap<>();

    public static Component forEntity(ItemEntity drop) {
        var stack = drop.getItem();
        var name = stack.getHoverName();
        int count = stack.getCount();
        var previous = labels.get(drop);
        if (previous != null && previous.count == count && previous.name.equals(name)) return previous.text;
        var text = Component.empty().append(name).append(" ×" + count);
        labels.put(drop, new DropLabel(name, count, text));
        return text;
    }
}
