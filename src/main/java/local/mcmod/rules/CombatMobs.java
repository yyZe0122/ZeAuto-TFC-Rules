package local.mcmod.rules;

import com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBreath;
import com.bobmowzie.mowziesmobs.server.entity.effects.EntityMagicEffect;
import com.bobmowzie.mowziesmobs.server.entity.frostmaw.EntityFrostmaw;
import com.bobmowzie.mowziesmobs.server.entity.sculptor.EntitySculptor;
import com.github.alexthe666.alexsmobs.entity.EntityCachalotWhale;
import com.github.alexthe666.alexsmobs.entity.EntityMobProjectile;
import com.github.alexthe666.alexsmobs.entity.EntityVoidWorm;
import com.github.alexthe666.alexsmobs.entity.EntityVoidWormPart;
import java.util.UUID;
import net.dries007.tfc.common.player.IPlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class CombatMobs {
    private static final CombatProfiles TUNING = CombatProfiles.DATA;
    private static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "encounter_health");
    static final String SITE = "mc_mod_site_encounter";
    private static final String PARTY = "mc_mod_boss_party", SPENT = "mc_mod_spent_budget",
        EFFECTIVE_MAX = "mc_mod_effective_max", BASE_SPILLOVER = "mc_mod_base_spillover",
        RECENT = "mc_mod_recent_boss", RECENT_TIME = "mc_mod_recent_boss_time", SUCCESSOR = "mc_mod_boss_successor",
        SCULPTOR_FIGHT = "mc_mod_sculptor_fight", WORM_SHARE = "mc_mod_worm_share";
    private static final int MAX_PHYSICAL_HEALTH = 1024;
    private static final ThreadLocal<BossHit> BOSS_HIT = new ThreadLocal<>();

    private enum Role {
        NATIVE, WILDLIFE, SIZE, SWARM, COMMON, VETERAN, ELITE, GUARD, ROAM, SITE, WINDOW;

        CombatProfiles.RoleProfile tuning() { return TUNING.roles().get(name()); }
    }

    private record Profile(Role role, CombatProfiles.EntityProfile entity) {
        CombatProfiles.EncounterFamily family() {
            return entity == null || entity.encounter() == null ? null : TUNING.encounters().families().get(entity.encounter());
        }

        boolean minion() {
            var family = family();
            return family != null && family.headless_minion_fraction() != null && entity.phase() == null;
        }

        boolean boss() { return role.tuning().boss() && !minion(); }
    }

    private record Phase(double budget, float threshold, double laterBudget, int number, int total, boolean transferOverflow) {
        double physicalMax() { return threshold + Math.min(MAX_PHYSICAL_HEALTH - threshold, budget); }

        double overflow() { return Math.max(1, budget / (physicalMax() - threshold)); }

        double remaining(float health) { return Math.max(0, health - threshold) * overflow(); }

        float damageFloor() { return transferOverflow ? threshold : threshold - .001f; }

        double maxSpillover() {
            // Only a two-form encounter transfers damage, with no health reserve in the second form.
            return Math.max(0, laterBudget - Math.max(1, laterBudget / MAX_PHYSICAL_HEALTH));
        }
    }

    record BossDamage(Mob boss, Profile profile, Phase phase, double group) {
        double multiplier() { return phase.overflow() * group; }
    }

    private record BossHit(BossDamage damage, DamageSource source, float health, double baseSpillover, BossHit outer) {}

    private static CombatProfiles.EntityProfile entityProfile(String id) {
        var entry = TUNING.entities().get(id);
        return entry != null ? entry : TUNING.parts().get(id);
    }

    private static String spawnProfileId(String id) {
        return id.startsWith("born_in_chaos_v1:") && id.endsWith("_not_despawn")
            ? id.substring(0, id.length() - "_not_despawn".length()) : id;
    }

    private static Profile profile(Mob mob) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        String spawnId = spawnProfileId(id);
        var entry = entityProfile(id);
        if (entry == null && !spawnId.equals(id)) entry = entityProfile(spawnId);
        Role role = entry == null
            ? (mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER ? Role.COMMON : Role.WILDLIFE)
            : Role.valueOf(entry.role());
        var promotions = TUNING.encounters().site_promotions();
        if (promotions.fight_gated_site().contains(id))
            role = mob instanceof EntitySculptor sculptor && sculptor.isFighting() ? Role.SITE : Role.NATIVE;
        else if (mob.getPersistentData().getBoolean(SITE)) {
            if (promotions.guard().contains(spawnId)) role = Role.GUARD;
            else if (role == Role.ROAM || promotions.site().contains(id)) role = Role.SITE;
        }
        return new Profile(role, entry);
    }

    static boolean unique(EntityType<?> type) {
        if (type == EntityType.ELDER_GUARDIAN || type == EntityType.ENDER_DRAGON || type == EntityType.WITHER || type == EntityType.WARDEN) return true;
        var entry = entityProfile(spawnProfileId(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString()));
        return entry != null && Role.valueOf(entry.role()).tuning().boss();
    }

    public static boolean isBoss(Mob mob) { return profile(mob).boss(); }

    public static boolean blocksStoneProjectile(Mob mob) {
        return switch (profile(mob).role()) {
            case VETERAN, ELITE, GUARD, ROAM, SITE, WINDOW -> true;
            default -> false;
        };
    }

    private static Phase phase(Mob boss, Profile profile) {
        var family = profile.family();
        var entry = profile.entity();
        double base = entry != null && entry.hp() != null ? entry.hp() : profile.role().tuning().hp();
        if (family == null) return new Phase(base, 0, 0, 0, 0, false);
        if (family.split_remaining()) {
            var data = boss.getPersistentData();
            if (data.contains(WORM_SHARE)) base = data.getDouble(WORM_SHARE);
            return new Phase(base, 0, 0, 0, 0, false);
        }

        var pool = profile.role() == Role.SITE ? family.site() : family.roam();
        int number = entry.phase();
        if (family.shared_pool()) return new Phase(pool.getAsDouble(), 0, 0, number, 2, false);

        var stages = pool.getAsJsonArray();
        float threshold = threshold(family, number);
        double laterBudget = 0;
        for (int later = number + 1; later <= stages.size(); later++)
            laterBudget += stages.get(later - 1).getAsDouble() - threshold(family, later);
        return new Phase(stages.get(number - 1).getAsDouble() - threshold, threshold, laterBudget,
            number, stages.size(), family.transfer_overflow() && threshold > 0);
    }

    private static float threshold(CombatProfiles.EncounterFamily family, int phase) {
        if (family.thresholds() != null && phase <= family.thresholds().size()) return family.thresholds().get(phase - 1);
        return phase == 1 && family.switch_threshold() != null ? family.switch_threshold() : 0;
    }

    static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) return;
        applyHealth(mob, profile(mob));
        if (mob instanceof EntitySculptor sculptor) resetSculptorFight(sculptor);
        if (mob instanceof EntityVoidWorm worm) trackWormHead(worm, worm.isAlive());
    }

    static void encounterTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof EntitySculptor sculptor && !sculptor.level().isClientSide()) {
            applyHealth(sculptor, profile(sculptor));
            resetSculptorFight(sculptor);
        } else if (event.getEntity() instanceof EntityVoidWorm worm && !worm.level().isClientSide()) {
            trackWormHead(worm, worm.isAlive());
        }
    }

    private static void resetSculptorFight(EntitySculptor sculptor) {
        // The native tick heals the Sculptor after it loses its target.
        if (sculptor.isFighting() || sculptor.getHealth() < sculptor.getMaxHealth()) return;
        var data = sculptor.getPersistentData();
        data.remove(PARTY);
        data.remove(SPENT);
        data.remove(EFFECTIVE_MAX);
        data.remove(SCULPTOR_FIGHT);
    }

    static void encounterDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof EntityVoidWorm worm) trackWormHead(worm, false);
    }

    static void wormLeftLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof EntityVoidWorm worm) {
            var reason = worm.getRemovalReason();
            boolean alive = worm.getHealth() > 0 && (reason == null || !reason.shouldDestroy());
            trackWormHead(worm, alive);
        }
    }

    static void structureGuard(FinalizeSpawnEvent event) {
        var type = event.getEntity().getType();
        var spawn = event.getSpawnType();
        if ((spawn == MobSpawnType.STRUCTURE && (type == EntityType.EVOKER || type == EntityType.PIGLIN_BRUTE))
            || (type == EntityType.WARDEN && spawn == MobSpawnType.TRIGGERED))
            event.getEntity().getPersistentData().putBoolean(SITE, true);
    }

    private static void applyHealth(Mob mob, Profile profile) {
        var role = profile.role();
        var tuning = role.tuning();
        var entry = profile.entity();
        var max = mob.getAttribute(Attributes.MAX_HEALTH);
        double scale = 1;
        if (role == Role.SIZE && mob instanceof Slime slime) {
            float hp = slime.getSize() == 1 ? tuning.small_hp() : tuning.size_hp_factor() * slime.getSize();
            scale = exactHealthScale(max, hp);
        } else if (profile.minion()) {
            var family = profile.family();
            scale = exactHealthScale(max, tuning.hp() * family.headless_minion_fraction());
        } else if (role != Role.NATIVE && entry != null && entry.hp() != null) {
            double hp = profile.boss() ? phase(mob, profile).physicalMax() : entry.hp();
            scale = hp / defaults(mob).getBaseValue(Attributes.MAX_HEALTH);
        } else if (profile.boss()) {
            scale = exactHealthScale(max, phase(mob, profile).physicalMax());
        } else if (tuning.hp() != null) {
            scale = exactHealthScale(max, tuning.hp());
        }

        var old = max.getModifier(HEALTH);
        if (old == null ? scale == 1 : old.amount() == scale - 1) return;
        double fraction = mob.getHealth() / (double) mob.getMaxHealth();
        if (scale == 1) max.removeModifier(HEALTH);
        else max.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, scale - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        mob.setHealth((float) (fraction * mob.getMaxHealth()));
    }

    private static AttributeSupplier defaults(Mob mob) {
        @SuppressWarnings("unchecked") var type = (EntityType<? extends LivingEntity>) mob.getType();
        return DefaultAttributes.getSupplier(type);
    }

    private static double exactHealthScale(AttributeInstance max, double target) {
        double base = max.getBaseValue();
        double multipliedBase = 0, multipliedTotal = 1;
        for (var modifier : max.getModifiers()) {
            if (modifier.id().equals(HEALTH)) continue;
            switch (modifier.operation()) {
                case ADD_VALUE -> base += modifier.amount();
                case ADD_MULTIPLIED_BASE -> multipliedBase += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> multipliedTotal *= 1 + modifier.amount();
            }
        }
        return target / (base * multipliedTotal) - multipliedBase;
    }

    public static void markTemplate(CompoundTag nbt) {
        var id = ResourceLocation.parse(nbt.getString("id"));
        String spawnId = spawnProfileId(id.toString());
        var entry = entityProfile(spawnId);
        if (!TUNING.encounters().site_promotions().guard().contains(spawnId)
            && !(id.getNamespace().equals("born_in_chaos_v1") && entry != null && Role.valueOf(entry.role()).tuning().boss())) return;
        CompoundTag data = nbt.getCompound("NeoForgeData");
        data.putBoolean(SITE, true);
        nbt.put("NeoForgeData", data);
    }

    public static void summoned(Entity entity) {
        if (entity instanceof Mob mob && isBoss(mob)) {
            mob.getPersistentData().putBoolean(SITE, true);
            applyHealth(mob, profile(mob));
        }
    }

    public static void nextPhase(Entity entity, Entity parent) {
        if (!(entity instanceof Mob next) || !(parent instanceof Mob previous) || !(next.level() instanceof ServerLevel world)) return;
        var previousProfile = profile(previous);
        var family = previousProfile.family();
        if (family == null || profile(next).family() != family) return;

        var old = previous.getPersistentData();
        var data = next.getPersistentData();
        data.putBoolean(SITE, old.getBoolean(SITE));
        var nextProfile = profile(next);
        applyHealth(next, nextProfile);
        if (nextProfile.minion()) return;

        data.put(PARTY, old.getCompound(PARTY).copy());
        data.putDouble(SPENT, old.getDouble(SPENT));
        data.putDouble(EFFECTIVE_MAX, effectiveMax(old, phase(previous, previousProfile)));
        old.putUUID(SUCCESSOR, next.getUUID());
        for (ServerPlayer player : world.players()) {
            var recent = player.getPersistentData();
            if (recent.hasUUID(RECENT) && recent.getUUID(RECENT).equals(previous.getUUID()))
                recent.putUUID(RECENT, next.getUUID());
        }

        if (family.shared_pool()) {
            double fraction = previous.getHealth() / (double) previous.getMaxHealth();
            next.setHealth((float) (next.getMaxHealth() * fraction));
        } else if (old.getDouble(BASE_SPILLOVER) > 0) {
            double loss = old.getDouble(BASE_SPILLOVER) / phase(next, nextProfile).overflow();
            next.setHealth((float) Math.max(1, next.getHealth() - loss));
            old.remove(BASE_SPILLOVER);
        }
    }

    public static void splitWorm(EntityVoidWorm original, EntityVoidWorm child) {
        if (!(original.level() instanceof ServerLevel world) || !original.isAlive() || world.getEntity(child.getUUID()) != child) return;
        var profile = profile(original);
        if (!profile.family().split_remaining()) return;
        var oldPhase = phase(original, profile);
        double remaining = oldPhase.remaining(original.getHealth()) / 2;
        double share = oldPhase.budget() / 2;
        var data = original.getPersistentData();
        var childData = child.getPersistentData();
        childData.putBoolean(SITE, data.getBoolean(SITE));
        data.putDouble(WORM_SHARE, share);
        childData.putDouble(WORM_SHARE, share);
        var childProfile = profile(child);
        applyHealth(original, profile);
        applyHealth(child, childProfile);
        original.setHealth((float) (remaining / phase(original, profile).overflow()));
        child.setHealth((float) (remaining / phase(child, childProfile).overflow()));
        var encounter = WormEncounters.find(original);
        if (encounter == null) {
            var combat = new CompoundTag();
            combat.put(PARTY, data.getCompound(PARTY).copy());
            combat.putDouble(SPENT, data.getDouble(SPENT));
            combat.putDouble(EFFECTIVE_MAX, effectiveMax(data, oldPhase));
            encounter = WormEncounters.create(world, original.getUUID(), combat);
            encounter.attach(original);
            data.remove(PARTY);
            data.remove(SPENT);
            data.remove(EFFECTIVE_MAX);
        }
        encounter.attach(child);
        trackWormHead(encounter, original, original.isAlive());
        trackWormHead(encounter, child, child.isAlive());
    }

    private static WormEncounters.Encounter wormEncounter(Mob boss) {
        return boss instanceof EntityVoidWorm worm ? WormEncounters.find(worm) : null;
    }

    private static void trackWormHead(EntityVoidWorm worm, boolean alive) {
        var encounter = WormEncounters.find(worm);
        if (encounter != null) trackWormHead(encounter, worm, alive);
    }

    private static void trackWormHead(WormEncounters.Encounter encounter, EntityVoidWorm worm, boolean alive) {
        double remaining = alive ? phase(worm, profile(worm)).remaining(worm.getHealth()) : 0;
        encounter.updateHead(worm, alive, remaining);
    }

    private static CompoundTag encounterState(Mob boss, WormEncounters.Encounter encounter) {
        return encounter == null ? boss.getPersistentData() : encounter.combat();
    }

    private static double effectiveMax(CompoundTag state, Phase phase) {
        return state.contains(EFFECTIVE_MAX) ? state.getDouble(EFFECTIVE_MAX) : phase.budget() + phase.laterBudget();
    }

    private static double baseRemaining(Mob boss, Phase phase, WormEncounters.Encounter encounter) {
        if (encounter == null)
            return phase.remaining(boss.getHealth()) + phase.laterBudget() - boss.getPersistentData().getDouble(BASE_SPILLOVER);

        var server = ((ServerLevel) boss.level()).getServer();
        for (String id : encounter.headIds()) {
            UUID uuid = UUID.fromString(id);
            // Entity lookups only see loaded heads. The ledger still includes unloaded heads.
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(uuid) instanceof EntityVoidWorm head) {
                    trackWormHead(encounter, head, head.isAlive());
                    break;
                }
            }
        }
        return encounter.remaining();
    }

    static LivingEntity attacker(DamageSource source) {
        if (source.getEntity() instanceof EntityVoidWormPart segment) return segment.getWorm();
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile shot && shot.getOwner() instanceof LivingEntity owner) return owner;
        if (direct instanceof EntityMagicEffect spell) {
            var caster = spell.getCaster();
            if (caster != null) return caster;
        }
        if (direct instanceof EntityMobProjectile shot && shot.getShooter() instanceof LivingEntity owner) return owner;
        return source.getEntity() instanceof LivingEntity living ? living : null;
    }

    private static LivingEntity attacker(DamageSource source, LivingEntity target) {
        var direct = attacker(source);
        if (direct != null || !(target.level() instanceof ServerLevel world)) return direct;
        String key;
        if (source.is(NeoForgeMod.POISON_DAMAGE) && target.hasEffect(MobEffects.POISON)) key = "mc_mod_poison_source";
        else if (source.is(DamageTypes.WITHER) && target.hasEffect(MobEffects.WITHER)) key = "mc_mod_wither_source";
        else return null;
        var data = target.getPersistentData();
        return data.hasUUID(key) && world.getEntity(data.getUUID(key)) instanceof LivingEntity owner ? owner : null;
    }

    private static ServerPlayer controller(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) return player;
        return entity instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer player ? player : null;
    }

    private static void engage(Mob boss, ServerPlayer player) {
        if (player == null || player.isSpectator() || player.isCreative() || boss.level() != player.level()) return;
        var data = boss.getPersistentData();
        if (data.hasUUID(SUCCESSOR) && player.serverLevel().getEntity(data.getUUID(SUCCESSOR)) instanceof Mob next) {
            boss = next;
            data = next.getPersistentData();
        }
        var profile = profile(boss);
        if (!boss.isAlive() || !profile.boss()) return;

        var encounter = wormEncounter(boss);
        var state = encounterState(boss, encounter);
        var party = state.getCompound(PARTY);
        if (!party.contains(player.getStringUUID())) {
            double oldGroup = group(profile, party.size());
            party.putBoolean(player.getStringUUID(), true);
            double newGroup = group(profile, party.size());
            var phase = phase(boss, profile);
            double max = effectiveMax(state, phase);
            if (newGroup > oldGroup) max += (newGroup - oldGroup) * baseRemaining(boss, phase, encounter);
            state.putDouble(EFFECTIVE_MAX, max);
            state.put(PARTY, party);
            if (encounter != null) encounter.markChanged();
        }

        var recent = player.getPersistentData();
        recent.putUUID(RECENT, boss.getUUID());
        recent.putLong(RECENT_TIME, boss.level().getGameTime());
        if (boss instanceof EntitySculptor) {
            if (!data.hasUUID(SCULPTOR_FIGHT)) data.putUUID(SCULPTOR_FIGHT, UUID.randomUUID());
            recent.putUUID(SCULPTOR_FIGHT, data.getUUID(SCULPTOR_FIGHT));
        }
    }

    private static double group(Profile profile, int players) {
        if (profile.role() == Role.WINDOW) return 1;
        return 1 + TUNING.encounters().party_scale_per_extra_player() * Math.max(0, players - 2);
    }

    public static void support(LivingEntity target, Entity helper) {
        if (!(target instanceof ServerPlayer ally) || !(helper instanceof ServerPlayer player) || ally == player) return;
        var recent = ally.getPersistentData();
        if (!recent.hasUUID(RECENT) || ally.level().getGameTime() - recent.getLong(RECENT_TIME) > 600
            || !(ally.serverLevel().getEntity(recent.getUUID(RECENT)) instanceof Mob boss) || !boss.isAlive()
            || player.distanceToSqr(boss) > 96 * 96) return;

        if (boss instanceof EntitySculptor) {
            var data = boss.getPersistentData();
            if (!data.hasUUID(SCULPTOR_FIGHT) || !recent.hasUUID(SCULPTOR_FIGHT)
                || !data.getUUID(SCULPTOR_FIGHT).equals(recent.getUUID(SCULPTOR_FIGHT))) return;
        }
        engage(boss, player);
    }

    static void assist(MobEffectEvent.Added event) {
        var effect = event.getEffectInstance();
        var source = event.getEffectSource();
        if (effect.getEffect().value().isBeneficial()) support(event.getEntity(), source);
        if (event.getEntity().level().isClientSide() || !(effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER))) return;
        var old = event.getOldEffectInstance();
        if (old != null && (old.getAmplifier() > effect.getAmplifier()
            || old.getAmplifier() == effect.getAmplifier() && old.getDuration() > effect.getDuration())) return;
        var data = event.getEntity().getPersistentData();
        String key = effect.is(MobEffects.POISON) ? "mc_mod_poison_source" : "mc_mod_wither_source";
        if (source instanceof Projectile shot) source = shot.getOwner();
        if (source instanceof LivingEntity owner) data.putUUID(key, owner.getUUID());
        else data.remove(key);
    }

    static void shield(LivingShieldBlockEvent event) {
        if (event.getBlocked() && event.getBlockedDamage() > 0 && event.getEntity() instanceof ServerPlayer player
            && attacker(event.getDamageSource()) instanceof Mob mob) engage(mob, player);
    }

    private static boolean creeperBlast(DamageSource source) {
        return source.getDirectEntity() instanceof Creeper && source.is(DamageTypeTags.IS_EXPLOSION);
    }

    static void damage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide() || event.getAmount() <= 0 || event.getAmount() == Float.MAX_VALUE) return;
        var source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || creeperBlast(source)) return;
        var owner = attacker(source, event.getEntity());
        if (owner instanceof Mob mob && mob != event.getEntity()) {
            if (mob instanceof EntityCachalotWhale
                || (mob instanceof EntityFrostmaw && source.getDirectEntity() instanceof EntityIceBreath)) return;
            event.setAmount(calibratedAttack(mob, profile(mob), source, event.getAmount()));
        } else if (owner instanceof Player) {
            double scale = CombatEquipment.projectileScale(source, event.getAmount());
            if (scale != 1) event.setAmount((float) (event.getAmount() * scale));
        }
    }

    private static float calibratedAttack(Mob mob, Profile profile, DamageSource source, float damage) {
        var role = profile.role();
        if (role == Role.NATIVE) return damage;
        if (role == Role.SIZE && mob instanceof Slime slime) {
            int size = slime.getSize();
            if (size == 1) return damage;
            double target = 2.5 + 2 * Math.log(size / 2.0) / Math.log(2);
            int nativeAttack = size + (mob.getType() == EntityType.MAGMA_CUBE ? 2 : 0);
            return (float) (damage * target / nativeAttack);
        }

        var tuning = role.tuning();
        var entry = profile.entity();
        Float attack = entry != null && entry.attack() != null ? entry.attack() : tuning.attack();
        if (attack == null) return damage;
        var defaults = defaults(mob);
        double baseAttack = defaults.hasAttribute(Attributes.ATTACK_DAMAGE) ? defaults.getBaseValue(Attributes.ATTACK_DAMAGE) : 0;
        if (baseAttack <= 0) baseAttack = 5; // Fallback for scripted attacks with no native attack attribute.
        if (source.is(DamageTypes.MOB_ATTACK) && !mob.getMainHandItem().isEmpty() && mob.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            double armed = mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (armed > baseAttack) damage *= (float) (baseAttack / armed);
        }
        if (role == Role.ROAM || role == Role.WINDOW) damage = (float) Math.min(damage, 2.2 * baseAttack);
        float scaled = (float) (damage * attack / baseAttack);
        Float heavy = entry != null && entry.heavy_attack() != null ? entry.heavy_attack() : tuning.heavy_attack();
        return heavy == null ? scaled : Math.min(scaled, heavy);
    }

    private static boolean appliesDamageRules(LivingDamageEvent.Pre event) {
        return !event.getEntity().level().isClientSide() && event.getNewDamage() > 0
            && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    static BossDamage scaleBossDamage(LivingDamageEvent.Pre event) {
        if (!appliesDamageRules(event)) return null;
        var target = event.getEntity();
        var source = event.getSource();
        if (source.is(NeoForgeMod.POISON_DAMAGE))
            event.setNewDamage(Math.min(event.getNewDamage(), Math.max(0, target.getHealth() - 1)));
        if (!(target instanceof Mob boss) || event.getNewDamage() <= 0) return null;

        var profile = profile(boss);
        if (boss instanceof EntitySculptor) applyHealth(boss, profile);
        if (!profile.boss()) return null;
        var phase = phase(boss, profile);
        if (phase.threshold() <= 0 || boss.getHealth() > phase.damageFloor())
            engage(boss, controller(attacker(source, target)));

        var state = encounterState(boss, wormEncounter(boss));
        var damage = new BossDamage(boss, profile, phase, group(profile, state.getCompound(PARTY).size()));
        event.setNewDamage((float) (event.getNewDamage() / damage.multiplier()));
        return damage;
    }

    static void limitDamage(LivingDamageEvent.Pre event, BossDamage scaled) {
        if (!appliesDamageRules(event)) return;
        var target = event.getEntity();
        var source = event.getSource();
        if (scaled == null) {
            if (target instanceof Player player) {
                var owner = attacker(source, target);
                capPlayerDamage(event, player, owner);
                if (player instanceof ServerPlayer serverPlayer && owner instanceof Mob mob) engage(mob, serverPlayer);
            } else if (target instanceof EntityVoidWormPart segment) {
                var worm = segment.getWorm();
                if (worm != null) engage(worm, controller(attacker(source, target)));
            }
            return;
        }

        var boss = scaled.boss();
        var phase = scaled.phase();
        float health = boss.getHealth();
        float damage = event.getNewDamage();
        float absorption = boss.getAbsorptionAmount();
        if (scaled.profile().role() == Role.WINDOW)
            damage = Math.min(damage, scaled.profile().role().tuning().cap() + absorption);

        double baseSpillover = 0;
        if (phase.threshold() > 0) {
            float floor = phase.damageFloor();
            if (health <= floor) {
                event.setNewDamage(0);
                return;
            }
            // Pumpkins require strictly less than the reserve to transform.
            float limit = health - floor + absorption;
            if (phase.transferOverflow()) {
                // Convert the hit's excess to the two-player budget before anyone else can join.
                baseSpillover = Math.min(Math.max(0, damage - limit) * phase.overflow(), phase.maxSpillover());
            }
            damage = Math.min(damage, limit);
        }

        event.setNewDamage(damage);
        BOSS_HIT.set(new BossHit(scaled, source, health, baseSpillover, BOSS_HIT.get()));
    }

    private static void capPlayerDamage(LivingDamageEvent.Pre event, Player player, LivingEntity owner) {
        var source = event.getSource();
        if (source.getDirectEntity() instanceof Creeper creeper && source.is(DamageTypeTags.IS_EXPLOSION)) {
            boolean near = player.distanceToSqr(source.getSourcePosition()) < 9;
            float fraction = creeper.isPowered() ? (near ? 1f : .85f) : (near ? .90f : .65f);
            event.setNewDamage(Math.min(event.getNewDamage(), player.getMaxHealth() * fraction));
        } else if (owner instanceof EntityCachalotWhale whale) {
            for (var armor : player.getArmorSlots()) {
                if (armor.isEmpty()) continue;
                float fraction = profile(whale).entity().armored_player_hit_cap_fraction();
                event.setNewDamage(Math.min(event.getNewDamage(), player.getMaxHealth() * fraction));
                break;
            }
        }
    }

    static void postDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof EntityVoidWorm worm) trackWormHead(worm, worm.isAlive());

        var hit = BOSS_HIT.get();
        if (hit == null || hit.damage().boss() != event.getEntity() || hit.source() != event.getSource()) return;
        if (hit.outer() == null) BOSS_HIT.remove();
        else BOSS_HIT.set(hit.outer());
        if (event.getNewDamage() <= 0) return;

        var scaled = hit.damage();
        var boss = scaled.boss();
        var phase = scaled.phase();
        float health = boss.getHealth();
        double lost = Math.max(0, phase.remaining(hit.health()) - phase.remaining(health));
        if (lost <= 0) return;

        var encounter = wormEncounter(boss);
        var state = encounterState(boss, encounter);
        if (!state.contains(EFFECTIVE_MAX)) state.putDouble(EFFECTIVE_MAX, effectiveMax(state, phase));
        if (hit.baseSpillover() > 0 && health <= phase.threshold()) {
            double existing = state.getDouble(BASE_SPILLOVER);
            double updated = Math.min(phase.maxSpillover(), existing + hit.baseSpillover());
            state.putDouble(BASE_SPILLOVER, updated);
            lost += updated - existing;
        }
        state.putDouble(SPENT, state.getDouble(SPENT) + lost * scaled.group());
        if (encounter != null) encounter.markChanged();
    }

    public record HealthDisplay(float current, float max, int phase, int totalPhases) {}

    public static HealthDisplay displayHealth(LivingEntity entity) {
        if (entity instanceof Player player) {
            float mod = IPlayerInfo.get(player).getHealthModifier();
            return new HealthDisplay((player.getHealth() + player.getAbsorptionAmount()) * mod,
                player.getMaxHealth() * mod, 0, 0);
        }
        if (entity instanceof Mob boss) {
            var profile = profile(boss);
            if (profile.boss()) {
                var phase = phase(boss, profile);
                var encounter = wormEncounter(boss);
                var state = encounterState(boss, encounter);
                double max = effectiveMax(state, phase);
                double remaining = baseRemaining(boss, phase, encounter) * group(profile, state.getCompound(PARTY).size());
                return new HealthDisplay((float) Math.min(max, remaining), (float) max, phase.number(), phase.total());
            }
        }
        return new HealthDisplay(entity.getHealth() + entity.getAbsorptionAmount(), entity.getMaxHealth(), 0, 0);
    }
}
