package local.mcmod.rules;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record CombatProfiles(Nutrition nutrition, Map<String, RoleProfile> roles,
                             Map<String, EntityProfile> entities, Map<String, EntityProfile> parts,
                             Map<String, Resistance> resistance_groups, Encounters encounters, Equipment equipment,
                             LinkedHashMap<String, Integer> material_tiers, Map<String, Integer> item_tiers,
                             Map<String, Integer> item_prefix_tiers) {
    public static final CombatProfiles DATA;

    static {
        try (var reader = new InputStreamReader(CombatProfiles.class.getResourceAsStream(
                "/mc_mod_rules/combat_profiles.json"), StandardCharsets.UTF_8)) {
            DATA = new Gson().fromJson(reader, CombatProfiles.class);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public record Nutrition(float min, @SerializedName("default") float defaultValue, float max) {}

    public record RoleProfile(Float hp, Float attack, Integer tier, Float heavy_attack, boolean boss,
                              Float cap, Float small_hp, Float size_hp_factor) {}

    public record EntityProfile(String role, String attack_type, String resistance_group, Float hp, Float attack,
                                Float heavy_attack, Float armored_player_hit_cap_fraction, String encounter,
                                Integer phase) {}

    public record Resistance(float crushing, float piercing, float slashing) {}

    public record Encounters(double party_scale_per_extra_player, SitePromotions site_promotions,
                             Map<String, EncounterFamily> families) {}

    public record SitePromotions(List<String> guard, List<String> site, List<String> fight_gated_site) {}

    public record EncounterFamily(Float switch_threshold, List<Float> thresholds, JsonElement roam, JsonElement site,
                                  boolean transfer_overflow, boolean shared_pool, Float headless_minion_fraction,
                                  boolean split_remaining) {
        public int phaseCount(boolean fixedSite) {
            var budget = fixedSite ? site : roam;
            return budget != null && budget.isJsonArray() ? budget.getAsJsonArray().size() : 1;
        }
    }

    public record Equipment(float[] reference_sword, TfcWeapons tfc_weapons, Map<String, WeaponSeries> spartan_weapons,
                            Ranged ranged, Blocking shields, Blocking parry_daggers, int[] armor_slot_weights,
                            Map<String, ArmorSet> armor_sets, Map<String, StandaloneArmor> standalone_armor,
                            Map<String, SpecialWeapon> special_weapons) {}

    public record TfcWeapons(WeaponSeries sword, WeaponSeries mace, WeaponSeries axe, WeaponSeries javelin_melee,
                             float[] javelin_thrown, double hammer_mace_offset, Map<String, Melee> obsidian) {}

    public record WeaponSeries(Double[] damage, double speed) {
        Melee melee(int row) {
            return damage[row] == null ? null : new Melee(damage[row], speed, null);
        }
    }

    public record Melee(double damage, Double speed, Float thrown_damage) {}

    public record Ranged(float longbow_full, float crossbow_arrow, float crossbow_charge_seconds, float flintlock,
                         float flintlock_armor_pen, float revolver, BulletMix bullet_mix) {}

    public record BulletMix(double piercing, double slashing, double crushing) {}

    public record Blocking(Map<Integer, Block> tiers, Map<String, Integer> items) {}

    public record Block(float ratio, float cap) {}

    public record ArmorSet(int[] armor, double[] toughness, int[] resistance) {}

    public record StandaloneArmor(String set, String slot, int armor, double toughness, int[] resistance) {}

    public record SpecialWeapon(Double damage, Double speed, Float projectile_damage, Float tick_damage,
                                List<Float> chain, Float impact_cap, Float explosion_cap, Float cast_cap,
                                Float splash_cap, Float undead_bonus, Float wet_bonus, Float delayed_cap,
                                Float spirit_bonus, Float potato_damage, Integer reload_ticks, Float slam_damage,
                                Float boulder_damage, Float backstab_damage, Float sweep, Float slam_cap,
                                String native_effect) {}
}
