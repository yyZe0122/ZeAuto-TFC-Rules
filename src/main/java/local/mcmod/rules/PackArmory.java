package local.mcmod.rules;

import java.util.ArrayList;
import java.util.List;
import net.dries007.tfc.common.TFCTiers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.xiyu.spartanweaponryunofficial.api.SpartanWeaponryAPI;
import org.xiyu.spartanweaponryunofficial.api.SpartanWeaponryAPI.WeaponItemType;
import org.xiyu.spartanweaponryunofficial.api.WeaponMaterial;
import org.xiyu.spartanweaponryunofficial.api.tags.ModWeaponTraitTags;
import org.xiyu.spartanweaponryunofficial.item.SwordBaseItem;

public final class PackArmory {
    private static final String NS = "mc_mod_rules";
    private static final String CHROMATIC = "chromatic_steel";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NS);
    private static final List<WeaponItemType> TYPES = List.of(WeaponItemType.LONGSWORD, WeaponItemType.HALBERD,
        WeaponItemType.PARRYING_DAGGER, WeaponItemType.SPEAR, WeaponItemType.BATTLE_HAMMER, WeaponItemType.FLANGED_MACE);
    private static final List<DeferredItem<Item>> WEAPONS = new ArrayList<>();
    private static final List<DeferredItem<Item>> INGREDIENTS = new ArrayList<>();
    static {
        List.of("copper", "bronze", "wrought_iron", "steel").forEach(PackArmory::heads);
        weapons("bismuth_bronze", TFCTiers.BISMUTH_BRONZE, 2f);
        weapons("black_bronze", TFCTiers.BLACK_BRONZE, 2f);
        weapons("black_steel", TFCTiers.BLACK_STEEL, 2.75f);
        weapons("red_steel", TFCTiers.RED_STEEL, 3f);
        weapons("blue_steel", TFCTiers.BLUE_STEEL, 3f);
        weapons(CHROMATIC, TFCTiers.RED_STEEL, 3.25f);
        INGREDIENTS.add(ITEMS.registerSimpleItem("cast_shot"));
    }

    private static void heads(String metal) {
        for (var type : TYPES) INGREDIENTS.add(ITEMS.registerSimpleItem(metal + "_" + type.getSerializedName() + "_head"));
    }

    private static void weapons(String metal, Tier tier, float attackDamageBonus) {
        heads(metal);
        var repair = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(
            metal.equals(CHROMATIC) ? NS : "c", "ingots/" + metal));
        var traits = metal.endsWith("bronze") ? ModWeaponTraitTags.BRONZE : ModWeaponTraitTags.STEEL;
        var material = WeaponMaterial.builder(metal, NS).tier(tier).attackDamageBonus(attackDamageBonus)
            .durability(metal.equals(CHROMATIC) ? 7600 : tier.getUses()).repairTag(repair).traitsTag(traits).build();
        for (var type : TYPES) WEAPONS.add(ITEMS.register(metal + "_" + type.getSerializedName(),
            () -> SpartanWeaponryAPI.createWeapon(type, material)));
    }

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(PackArmory::creative);
        bus.addListener(PackArmory::rarity);
        NeoForge.EVENT_BUS.addListener(PackArmory::anvil);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        var tab = event.getTabKey().location();
        if (tab.equals(ResourceLocation.withDefaultNamespace("combat"))) WEAPONS.forEach(event::accept);
        if (tab.equals(ResourceLocation.withDefaultNamespace("ingredients"))) INGREDIENTS.forEach(event::accept);
    }

    private static void rarity(ModifyDefaultComponentsEvent event) {
        for (var item : WEAPONS) if (item.getId().getPath().startsWith(CHROMATIC + "_"))
            event.modify(item, patch -> patch.set(DataComponents.RARITY, Rarity.EPIC));
    }

    public static boolean chromaticWeapon(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return stack.getItem() instanceof SwordBaseItem && id.getNamespace().equals(NS) && id.getPath().startsWith(CHROMATIC + "_");
    }

    private static void anvil(AnvilUpdateEvent event) {
        if (chromaticWeapon(event.getLeft()) && event.getRight().is(event.getLeft().getItem())) event.setCanceled(true);
    }

    private PackArmory() {}
}
