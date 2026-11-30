package local.mcmod.rules;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StoneWeapons {
    private static final String MOD_ID = "mc_mod_rules";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    private static final ResourceLocation GRANITE = ResourceLocation.fromNamespaceAndPath("tfc", "rock/loose/granite");

    public static final DeferredItem<StoneLauncherItem> WOVEN_SLING = ITEMS.register("woven_sling",
        () -> new StoneLauncherItem(new Item.Properties().durability(64), 16, 2.5f, 4, 1.4f));
    public static final DeferredItem<StoneLauncherItem> STAFF_SLING = ITEMS.register("staff_sling",
        () -> new StoneLauncherItem(new Item.Properties().durability(128), 28, 4f, 6, 1.85f));
    public static final DeferredItem<StoneLauncherItem> IRON_SLINGSHOT = ITEMS.register("iron_slingshot",
        () -> new StoneLauncherItem(new Item.Properties().durability(192), 14, 3f, 4, 1.55f));
    public static final DeferredHolder<EntityType<?>, EntityType<StoneProjectile>> STONE_PROJECTILE =
        ENTITIES.register("stone_projectile", id -> EntityType.Builder.<StoneProjectile>of(StoneProjectile::new, MobCategory.MISC)
            .sized(.25f, .25f).clientTrackingRange(4).updateInterval(10).build(id.toString()));

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(StoneWeapons::creativeTab);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(ResourceLocation.withDefaultNamespace("combat"))) {
            event.accept(WOVEN_SLING);
            event.accept(STAFF_SLING);
            event.accept(IRON_SLINGSHOT);
        }
    }

    static Item defaultStone() {
        return BuiltInRegistries.ITEM.get(GRANITE);
    }

    private StoneWeapons() {}
}
