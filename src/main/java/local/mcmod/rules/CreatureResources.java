package local.mcmod.rules;

import com.bobmowzie.mowziesmobs.server.entity.umvuthana.trade.Trade;
import com.github.alexthe666.alexsmobs.entity.EntitySugarGlider;
import com.google.common.math.IntMath;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class CreatureResources {
    private static final Map<String, String> MATERIALS;
    static {
        try (var reader = new InputStreamReader(CreatureResources.class.getResourceAsStream(
                "/mc_mod_rules/creature_materials.json"), StandardCharsets.UTF_8)) {
            MATERIALS = new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {});
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static void forestForage(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var saplings = EntitySugarGlider.LEAF_TO_SAPLING;
            var rares = EntitySugarGlider.LEAF_TO_RARES;
            for (var entry : BuiltInRegistries.BLOCK.entrySet()) {
                var id = entry.getKey().location();
                if (!(id.getNamespace().equals("tfc") || id.getNamespace().equals("afc"))
                        || !id.getPath().startsWith("wood/leaves/")) continue;
                String wood = id.getPath().substring("wood/leaves/".length());
                BuiltInRegistries.ITEM.getOptional(id.withPath("wood/sapling/" + wood)).ifPresent(sapling -> saplings.put(entry.getValue(), sapling));
                switch (wood) {
                    case "oak" -> rares.put(entry.getValue(), List.of(item("tfc:food/red_apple")));
                    case "kapok" -> rares.put(entry.getValue(), rares.get(Blocks.JUNGLE_LEAVES).stream().map(original -> {
                        String replacement = material(BuiltInRegistries.ITEM.getKey(original).toString());
                        return replacement == null ? original : item(replacement);
                    }).toList());
                    case "acacia" -> rares.put(entry.getValue(), rares.get(Blocks.ACACIA_LEAVES));
                }
            }
        });
    }

    public static void milk(PlayerInteractEvent.EntityInteract event) {
        var animal = event.getTarget();
        if (!(animal instanceof Cow || animal instanceof Goat)
            || ((AgeableMob) animal).isBaby()) return;
        var held = event.getItemStack();
        if (!held.is(item("tfc:wooden_bucket"))) return;
        var tank = held.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        var milk = new FluidStack(NeoForgeMod.MILK.get(), 1000);
        if (tank == null || tank.fill(milk, FluidAction.SIMULATE) != 1000) return;
        if (!event.getLevel().isClientSide) {
            tank.fill(milk, FluidAction.EXECUTE);
            var player = event.getEntity();
            player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(held, player, tank.getContainer()));
            player.playSound(animal instanceof Goat
                ? SoundEvents.GOAT_MILK : SoundEvents.COW_MILK, 1f, 1f);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    public static String material(String id) { return MATERIALS.get(id); }

    public static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    public static ItemStack drop(ItemStack stack, Entity source) {
        String to = material(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (source instanceof Sheep && stack.is(ItemTags.WOOL))
            to = "tfc:wool";
        if (stack.is(Items.LEATHER) && source instanceof Mob) {
            String species = BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()).getPath();
            to = switch (species) {
                case "cow", "mooshroom", "horse", "donkey", "mule", "hoglin", "zoglin", "bison", "moose" -> "tfc:large_raw_hide";
                default -> "tfc:medium_raw_hide";
            };
        }
        return to == null ? SurvivalEquipment.reward(stack) : equivalent(stack, to);
    }

    static ItemStack containerReward(ItemStack stack) {
        var equipment = SurvivalEquipment.reward(stack);
        if (equipment != stack) return equipment;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String target = switch (id) {
            case "minecraft:coal" -> "tfc:ore/lignite";
            case "minecraft:mushroom_stew" -> "tfc:food/potato";
            case "minecraft:redstone", "minecraft:quartz", "minecraft:egg", "minecraft:book", "minecraft:paper",
                 "minecraft:sugar", "minecraft:bone", "minecraft:gunpowder", "minecraft:string", "minecraft:leather" -> null;
            default -> material(id);
        };
        return target == null ? stack : equivalent(stack,target);
    }

    private static ItemStack equivalent(ItemStack stack, String id) {
        return FoodCapability.updateFoodFromPrevious(stack, new ItemStack(item(id), stack.getCount()));
    }

    public static ItemStack sale(ItemStack stack) {
        if (stack.is(Items.EMERALD)) return equivalent(stack, "tfc:gem/emerald");
        return drop(stack, null);
    }

    // A tribe price of 30 old nuggets buys the same crop quantity as one farmer emerald.
    public static Trade tribe(Trade offer) {
        if (offer == null) return null;
        ItemStack input = offer.getInput(), output = offer.getOutput();
        if (input.is(Items.GOLD_NUGGET)) return priced(output, 30 * output.getCount(), input.getCount(), false, offer.weight());
        if (output.is(Items.GOLD_NUGGET)) return priced(input, 30 * input.getCount(), output.getCount(), true, offer.weight());
        // Two flint and five feathers used to be interchangeable. Sell or buy flint at that rate.
        if (input.is(Items.FLINT) && output.is(Items.FEATHER)) return priced(input, 48, 1, true, offer.weight());
        if (input.is(Items.FEATHER) && output.is(Items.FLINT)) return priced(output, 48, 1, false, offer.weight());
        return offer;
    }

    private static Trade priced(ItemStack original, int goods, int gems, boolean buying, int weight) {
        ItemStack product = sale(original);
        ItemStack emerald = new ItemStack(item("tfc:gem/emerald"));
        int divisor = IntMath.gcd(goods, gems);
        goods /= divisor;
        gems /= divisor;
        if (goods > product.getMaxStackSize() || gems > emerald.getMaxStackSize()) {
            // The merchant has one slot on each side. Round in the merchant's favor.
            int batch = buying ? Math.ceilDiv(goods, gems) : Math.max(1, goods / gems);
            goods = Math.min(product.getMaxStackSize(), batch);
            gems = 1;
        }
        product.setCount(goods);
        emerald.setCount(gems);
        return buying ? new Trade(product, emerald, weight) : new Trade(emerald, product, weight);
    }
}
