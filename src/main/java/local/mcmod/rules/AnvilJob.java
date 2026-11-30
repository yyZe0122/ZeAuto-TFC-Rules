package local.mcmod.rules;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public interface AnvilJob {
    void mcmod$selected(ServerPlayer player, ResourceLocation recipe);
    void mcmod$closed(ServerPlayer player);
    long mcmod$workpieceVersion();
    void mcmod$bumpWorkpieceVersion();
    void mcmod$syncWorkpieceVersion(long version);
}
