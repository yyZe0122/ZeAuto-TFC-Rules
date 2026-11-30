package local.mcmod.rules;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public interface AnvilJob {
    void mcmod$selected(ServerPlayer player, ResourceLocation recipe);
    void mcmod$closed(ServerPlayer player);
    UUID mcmod$smith();
    long mcmod$workpieceVersion();
    void mcmod$bumpWorkpieceVersion();
    void mcmod$syncWorkpiece(long version, UUID smith);
}
