package local.mcmod.rules;

import com.nukateam.cgs.common.faundation.registry.items.CgsAmmo;
import com.nukateam.cgs.common.faundation.registry.items.CgsWeapons;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.mcreator.borninchaosv.init.BornInChaosV1ModMobEffects;
import net.dries007.tfc.common.TFCTiers;
import net.dries007.tfc.common.component.forge.ForgingBonusComponent;
import net.dries007.tfc.common.entities.misc.ThrownJavelin;
import net.dries007.tfc.common.items.JavelinItem;
import net.dries007.tfc.common.items.TFCShieldItem;
import net.dries007.tfc.util.PhysicalDamage;
import net.dries007.tfc.util.PhysicalDamageType;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.xiyu.spartanweaponryunofficial.api.ModToolActions;
import org.xiyu.spartanweaponryunofficial.item.SwordBaseItem;

public final class CombatEquipment {
    public static final ResourceKey<DamageType> FLINTLOCK_SHOT = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "flintlock_shot"));
    public static final ResourceKey<DamageType> REVOLVER_SHOT = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "revolver_shot"));
    public static final String JAVELIN_DAMAGE = "mcmod_javelin_damage";
    public static final String DARK_CHARGE_SHOT = "mcmod_dark_charge_shot";
    public static final String SOULBANE_OWNER = "mc_mod_soulbane_owner";
    private static final String MANAGED_ARROW = "mcmod_managed_arrow";
    private static final TagKey<EntityType<?>> SPIRIT = TagKey.create(Registries.ENTITY_TYPE,
        ResourceLocation.fromNamespaceAndPath("forge", "spirit"));
    private static final CombatProfiles.Equipment EQUIPMENT = CombatProfiles.DATA.equipment();
    private static final List<ArmorItem.Type> ARMOR_SLOTS = List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE,
        ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS);
    private static final Map<String, ArmorPiece> ARMOR_PIECES = armorPieces();
    private static final ExplosionDamageCalculator PHANTOM_BOMB_DAMAGE = new ExplosionDamageCalculator() {
        @Override public float getEntityDamageAmount(Explosion explosion, Entity entity) {
            return Math.min(super.getEntityDamageAmount(explosion, entity), special("born_in_chaos_v1:phantom_bomb").explosion_cap());
        }
    };

    private static int tier(ResourceLocation id, int fallback) {
        String key = id.toString();
        Integer exact = CombatProfiles.DATA.item_tiers().get(key);
        if (exact != null) return exact;
        for (var entry : CombatProfiles.DATA.item_prefix_tiers().entrySet())
            if (key.startsWith(entry.getKey())) return entry.getValue();
        for (var entry : CombatProfiles.DATA.material_tiers().entrySet())
            if (id.getPath().contains(entry.getKey())) return entry.getValue();
        return fallback;
    }

    static void attributes(ItemAttributeModifierEvent event) {
        if (SurvivalEquipment.hidden(event.getItemStack())) return;
        Item item = event.getItemStack().getItem();
        var id = BuiltInRegistries.ITEM.getKey(item);
        var melee = melee(item, id);
        if (melee != null) {
            replace(event, Attributes.ATTACK_DAMAGE, Item.BASE_ATTACK_DAMAGE_ID, melee.damage() - 1, EquipmentSlotGroup.MAINHAND);
            if (melee.speed() != null)
                replace(event, Attributes.ATTACK_SPEED, Item.BASE_ATTACK_SPEED_ID, melee.speed() - 4, EquipmentSlotGroup.MAINHAND);
        }

        var armor = ARMOR_PIECES.get(id.toString());
        if (armor == null) return;
        var armorSlot = armor.type().getSlot();
        var slot = EquipmentSlotGroup.bySlot(armorSlot);
        event.removeIf(entry -> entry.slot().test(armorSlot)
            && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE
            && (entry.attribute().equals(Attributes.ARMOR) || entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)));
        var modifier = ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "armor." + armor.type().getName());
        replace(event, Attributes.ARMOR, modifier, armor.armor(), slot);
        if (armor.toughness() > 0) replace(event, Attributes.ARMOR_TOUGHNESS, modifier, armor.toughness(), slot);
    }

    private static void replace(ItemAttributeModifierEvent event, Holder<Attribute> attribute, ResourceLocation id,
                                double value, EquipmentSlotGroup slot) {
        event.replaceModifier(attribute, new AttributeModifier(id, value, AttributeModifier.Operation.ADD_VALUE), slot);
    }

    @Nullable private static CombatProfiles.Melee melee(Item item, ResourceLocation id) {
        String key = id.toString();
        var special = EQUIPMENT.special_weapons().get(key);
        if (special != null && special.damage() != null)
            return new CombatProfiles.Melee(special.damage(), special.speed(), null);

        if (id.getNamespace().equals("tfc")) return tfcMelee(id);
        if (!(item instanceof SwordBaseItem)) return null;
        int tier = CombatProfiles.DATA.item_tiers().getOrDefault(key, 0);
        if (tier == 0) return null;
        for (var form : EQUIPMENT.spartan_weapons().entrySet())
            if (id.getPath().endsWith("_" + form.getKey())) return form.getValue().melee(tier - 1);
        return null;
    }

    @Nullable private static CombatProfiles.Melee tfcMelee(ResourceLocation id) {
        var weapons = EQUIPMENT.tfc_weapons();
        var obsidian = weapons.obsidian().get(id.toString());
        if (obsidian != null) return obsidian;
        if (id.getPath().equals("obsidian_knife")) return knife(3);
        var path = id.getPath().split("/", 3);
        if (path.length != 3 || !(path[0].equals("metal") || path[0].equals("stone"))) return null;
        int tier = tier(id, 0);
        return switch (path[1]) {
            case "sword" -> weapons.sword().melee(tier);
            case "mace" -> weapons.mace().melee(tier);
            case "axe" -> weapons.axe().melee(tier);
            case "javelin" -> weapons.javelin_melee().melee(tier);
            case "hammer" -> {
                var mace = weapons.mace().melee(tier);
                yield mace == null ? null : new CombatProfiles.Melee(mace.damage() + weapons.hammer_mace_offset(), mace.speed(), null);
            }
            case "knife" -> knife(tier);
            case "scythe" -> new CombatProfiles.Melee(weapons.javelin_melee().damage()[tier], null, null);
            default -> null;
        };
    }

    @Nullable private static CombatProfiles.Melee knife(int tier) {
        if (tier == 0) return null;
        var dagger = EQUIPMENT.spartan_weapons().get("parrying_dagger");
        return new CombatProfiles.Melee(dagger.damage()[tier - 1], null, null);
    }

    static void durability(ModifyDefaultComponentsEvent event) {
        event.getAllItems().filter(item -> item instanceof ArmorItem || item instanceof ShieldItem
                || item instanceof SwordItem || item instanceof ProjectileWeaponItem
                || item instanceof net.minecraft.world.item.MaceItem || item instanceof JavelinItem).forEach(item -> {
            var stack = item.getDefaultInstance();
            if (!stack.isDamageableItem() || SurvivalEquipment.hidden(stack)) return;
            int t = tier(BuiltInRegistries.ITEM.getKey(item), 2);
            int original = stack.getMaxDamage();
            int wear = Math.round(baseDurability(item, original) * (1 + .04f * t));
            if (wear != original) event.modify(item, patch -> patch.set(DataComponents.MAX_DAMAGE, wear));
        });
    }

    private static int baseDurability(Item item, int original) {
        if (!(item instanceof SwordBaseItem)) return original;
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (!id.getNamespace().equals("spartan_weaponry_unofficial")) return original;
        return switch (id.getPath().split("_", 2)[0]) {
            case "copper" -> TFCTiers.COPPER.getUses();
            case "bronze" -> TFCTiers.BRONZE.getUses();
            case "iron" -> TFCTiers.WROUGHT_IRON.getUses();
            case "steel" -> TFCTiers.STEEL.getUses();
            default -> original;
        };
    }

    public static float javelinBaseThrownDamage(JavelinItem item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        var obsidian = EQUIPMENT.tfc_weapons().obsidian().get(id.toString());
        if (obsidian != null) return obsidian.thrown_damage();
        return EQUIPMENT.tfc_weapons().javelin_thrown()[tier(id, 0)];
    }

    public static float javelinThrownDamage(ItemStack stack) {
        if (!(stack.getItem() instanceof JavelinItem item)) return 0;
        float damage = javelinBaseThrownDamage(item) * ForgingBonusComponent.get(stack).damage();
        return Math.round(damage * 2) / 2f;
    }

    public static boolean hasJavelinSnapshot(Entity direct) {
        return direct instanceof ThrownJavelin && direct.getPersistentData().contains(JAVELIN_DAMAGE, Tag.TAG_FLOAT);
    }

    public static void manageArrow(Entity shot, float damage) {
        if (shot.getClass() == Arrow.class || shot.getClass() == SpectralArrow.class) {
            ((AbstractArrow) shot).setBaseDamage(damage);
            shot.getPersistentData().putBoolean(MANAGED_ARROW, true);
        }
    }

    public static boolean isManagedArrow(Entity direct) {
        return direct instanceof AbstractArrow && direct.getPersistentData().getBoolean(MANAGED_ARROW);
    }

    public static float longbowFullDamage() { return EQUIPMENT.ranged().longbow_full(); }
    public static float crossbowArrowDamage() { return EQUIPMENT.ranged().crossbow_arrow(); }
    public static float crossbowChargeSeconds() { return EQUIPMENT.ranged().crossbow_charge_seconds(); }
    public static float flintlockArmorPenetration() { return EQUIPMENT.ranged().flintlock_armor_pen(); }
    public static CombatProfiles.BulletMix bulletMix() { return EQUIPMENT.ranged().bullet_mix(); }
    public static List<Float> tendonChainDamage() { return special("alexsmobs:tendon_whip").chain(); }

    public static float specialMeleeBonus(ItemStack weapon, Entity target) {
        var id = BuiltInRegistries.ITEM.getKey(weapon.getItem());
        if (!id.getNamespace().equals("born_in_chaos_v1")) return 0f;
        return switch (id.getPath()) {
            case "shell_mace" -> target instanceof LivingEntity living
                && !living.hasEffect(BornInChaosV1ModMobEffects.BARBEDATTACK)
                && (target.isInWaterRainOrBubble() || target.getType().is(EntityTypeTags.AQUATIC) || target instanceof Drowned)
                ? special(id.toString()).wet_bonus() : 0f;
            case "sharpened_dark_metal_sword" -> target.getType().is(EntityTypeTags.UNDEAD)
                ? special(id.toString()).undead_bonus() : 0f;
            case "spiritual_sword" -> target.getType().is(SPIRIT) ? special(id.toString()).spirit_bonus() : 0f;
            default -> 0f;
        };
    }

    static void clearReplacedSoulbaneOwner(MobEffectEvent.Added event) {
        var target = event.getEntity();
        var effect = event.getEffectInstance();
        if (target.level().isClientSide() || !effect.is(BornInChaosV1ModMobEffects.SOUL_STRATIFICATION)) return;

        var previous = event.getOldEffectInstance();
        if (previous == null || effect.getAmplifier() > previous.getAmplifier()
            || (effect.getAmplifier() == previous.getAmplifier() && !previous.isInfiniteDuration()
                && (effect.isInfiniteDuration() || effect.getDuration() > previous.getDuration()))) {
            target.getPersistentData().remove(SOULBANE_OWNER);
        }
    }

    public static boolean isStandardBullet(DamageSource source) {
        return source.is(FLINTLOCK_SHOT) || source.is(REVOLVER_SHOT);
    }

    static void armorPenetration(LivingIncomingDamageEvent event) {
        if (event.getSource().is(FLINTLOCK_SHOT))
            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) ->
                reduction * (1f - flintlockArmorPenetration()));
    }

    @Nullable public static ResourceKey<DamageType> gunDamageType(ItemStack weapon, @Nullable ResourceLocation ammo) {
        if (ammo == null) return null;
        if (weapon.is(CgsWeapons.FLINTLOCK.get()) && ammo.equals(CgsAmmo.PAPER_CARTRIDGE.getId())) return FLINTLOCK_SHOT;
        if (weapon.is(CgsWeapons.REVOLVER.get()) && ammo.equals(CgsAmmo.REVOLVER_ROUND.getId())) return REVOLVER_SHOT;
        return null;
    }

    static double projectileScale(DamageSource source, float amount) {
        var direct = source.getDirectEntity();
        if (direct == null || isStandardBullet(source) || direct instanceof ThrownJavelin || isManagedArrow(direct)) return 1;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType());
        float damage = switch (id.toString()) {
            case "alexsmobs:mosquito_spit" -> special("alexsmobs:blood_sprayer").projectile_damage();
            case "alexsmobs:sand_shot" -> special("alexsmobs:pocket_sand").projectile_damage();
            case "alexsmobs:hemolymph" -> special("alexsmobs:hemolymph_blaster").projectile_damage();
            case "mowziesmobs:dart" -> special("mowziesmobs:blowgun").projectile_damage();
            case "mowziesmobs:rock_sling" -> special("mowziesmobs:sculptor_staff").boulder_damage();
            case "mowziesmobs:boulder_projectile" -> special("mowziesmobs:earthrend_gauntlet").slam_damage();
            case "born_in_chaos_v1:staffof_blindness_projectile" ->
                special(direct.getPersistentData().getBoolean(DARK_CHARGE_SHOT)
                    ? "born_in_chaos_v1:dark_charge" : "born_in_chaos_v1:staffof_blindness").projectile_damage();
            case "born_in_chaos_v1:pumpkin_pistol_projectile", "born_in_chaos_v1:pumpkin_pistol_2_projectile" ->
                special("born_in_chaos_v1:pumpkinhandgun").projectile_damage();
            case "born_in_chaos_v1:staffof_magic_arrows_projectile", "born_in_chaos_v1:staffof_magic_arrows_2_projectile" ->
                special("born_in_chaos_v1:staff_of_magic_arrows").projectile_damage();
            case "born_in_chaos_v1:intoxicatind_bomb_projectile" ->
                Math.min(amount, special("born_in_chaos_v1:intoxicatind_bomb").impact_cap());
            case "born_in_chaos_v1:stimulating_bombprojectile" ->
                Math.min(amount, special("born_in_chaos_v1:stimulating_bomb").impact_cap());
            case "born_in_chaos_v1:rotten_easter_egg_projectile" -> special("born_in_chaos_v1:rotten_easter_egg").projectile_damage();
            case "born_in_chaos_v1:spiritual_easter_egg_projectile" -> special("born_in_chaos_v1:spiritual_easter_egg").projectile_damage();
            case "born_in_chaos_v1:monstrous_easter_egg_projectile" -> special("born_in_chaos_v1:monstrous_easter_egg").projectile_damage();
            default -> amount;
        };
        return damage == amount ? 1 : damage / (double) amount;
    }

    public static CombatProfiles.SpecialWeapon special(String id) {
        return EQUIPMENT.special_weapons().get(id);
    }

    public static Explosion phantomBombExplosion(Level level, @Nullable Entity source, double x, double y, double z,
                                                 float radius, Level.ExplosionInteraction interaction) {
        return level.explode(source, Explosion.getDefaultDamageSource(level, source), PHANTOM_BOMB_DAMAGE,
            x, y, z, radius, false, interaction);
    }

    public static boolean isParryWeapon(ItemStack stack) {
        return EQUIPMENT.parry_daggers().items().containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
            || stack.canPerformAction(ModToolActions.MELEE_BLOCK);
    }

    @Nullable static CombatProfiles.Block blocking(ItemStack stack) {
        if (SurvivalEquipment.hidden(stack)) return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (isParryWeapon(stack)) {
            var table = EQUIPMENT.parry_daggers();
            return table.tiers().get(table.items().getOrDefault(id.toString(), tier(id, 1)));
        }
        var table = EQUIPMENT.shields();
        Integer override = table.items().get(id.toString());
        if (override != null && stack.canPerformAction(ItemAbilities.SHIELD_BLOCK)) return table.tiers().get(override);
        return stack.getItem() instanceof TFCShieldItem ? table.tiers().get(tier(id, 1)) : null;
    }

    public static float shieldRatio(ItemStack stack) {
        var blocking = blocking(stack);
        return blocking == null ? 0 : blocking.ratio();
    }

    public static float shieldCap(ItemStack stack) {
        var blocking = blocking(stack);
        return blocking == null ? 0 : blocking.cap();
    }

    public static PhysicalDamageType.Multiplier resistance(PhysicalDamageType.Multiplier nativeValue, ItemStack stack) {
        if (SurvivalEquipment.hidden(stack)) return nativeValue;
        var piece = ARMOR_PIECES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return piece == null ? nativeValue : piece.resistance();
    }

    private record ArmorPiece(ArmorItem.Type type, int armor, double toughness, PhysicalDamage resistance) {}

    private static Map<String, ArmorPiece> armorPieces() {
        Map<String, ArmorPiece> items = new HashMap<>();
        Map<String, ArmorPiece[]> sets = new HashMap<>();
        EQUIPMENT.armor_sets().forEach((material, set) -> {
            var resistance = set.resistance();
            int[] crushing = splitResistance(resistance[0]), piercing = splitResistance(resistance[1]),
                slashing = splitResistance(resistance[2]);
            var pieces = new ArmorPiece[ARMOR_SLOTS.size()];
            for (int slot = 0; slot < pieces.length; slot++) {
                var type = ARMOR_SLOTS.get(slot);
                var piece = new ArmorPiece(type, set.armor()[slot], set.toughness()[slot],
                    new PhysicalDamage(piercing[slot], slashing[slot], crushing[slot]));
                pieces[slot] = piece;
                String part = type.getName();
                String tfcPart = type == ArmorItem.Type.LEGGINGS ? "greaves" : part;
                String id = switch (material) {
                    case "leather" -> "minecraft:leather_" + part;
                    case "dark_metal" -> "born_in_chaos_v1:dark_metal_armor_" + part;
                    case "chromatic_steel" -> "mc_mod_rules:chromatic_steel_" + tfcPart;
                    default -> "tfc:metal/" + tfcPart + "/" + material;
                };
                items.put(id, piece);
            }
            sets.put(material, pieces);
        });
        EQUIPMENT.standalone_armor().forEach((id, profile) -> {
            if (profile.set() != null) {
                var type = ArmorItem.Type.valueOf(profile.slot().toUpperCase(Locale.ROOT));
                items.put(id, sets.get(profile.set())[ARMOR_SLOTS.indexOf(type)]);
            } else {
                var type = ArmorItem.Type.valueOf(id.substring(id.lastIndexOf('_') + 1).toUpperCase(Locale.ROOT));
                var resistance = profile.resistance();
                items.put(id, new ArmorPiece(type, profile.armor(), profile.toughness(),
                    new PhysicalDamage(resistance[1], resistance[2], resistance[0])));
            }
        });
        return Map.copyOf(items);
    }

    private static int[] splitResistance(int total) {
        var weights = EQUIPMENT.armor_slot_weights();
        int[] points = new int[weights.length], remainders = new int[weights.length];
        Integer[] order = new Integer[weights.length];
        int left = total;
        for (int slot = 0; slot < weights.length; slot++) {
            int share = total * weights[slot];
            points[slot] = Math.floorDiv(share, 100);
            remainders[slot] = Math.floorMod(share, 100);
            left -= points[slot];
            order[slot] = slot;
        }
        Arrays.sort(order, Comparator.<Integer>comparingInt(slot -> remainders[slot]).reversed());
        for (int i = 0; i < left; i++) points[order[i]]++;
        return points;
    }
}
