package local.mcmod.rules;

import net.neoforged.neoforge.items.ItemStackHandler;

/** Per-operation scratch inventory for a packager forwarding a parcel directly from a frogport. */
public final class FrogportForwardingBuffer extends ItemStackHandler {
    public FrogportForwardingBuffer(int slots) {
        super(slots);
    }
}
