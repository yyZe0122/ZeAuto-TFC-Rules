package local.mcmod.rules;

import com.bobmowzie.mowziesmobs.server.entity.effects.EntityAxeAttack;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.mcreator.borninchaosv.entity.PumpkinStaffProjectileEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

public final class SpecialAttackCaps {
    private static final CombatProfiles.SpecialWeapon PUMPKIN = CombatEquipment.special("born_in_chaos_v1:pumpkinstaffa");
    private static final CombatProfiles.SpecialWeapon AXE = CombatEquipment.special("mowziesmobs:wrought_axe");
    private static final CombatProfiles.SpecialWeapon SOULBANE = CombatEquipment.special("born_in_chaos_v1:soulbane");
    private static final String PUMPKIN_OWNER = "mc_mod_pumpkin_staff_owner";
    private static final String DAMAGE_BUDGET = "mc_mod_special_attack_budget";
    private static final String SPENT = "spent", PRIMARY = "primary";
    private static final Map<UUID, Cast> CASTS = new HashMap<>();
    private static final ThreadLocal<PumpkinStaffProjectileEntity> BLAST_PROJECTILE = new ThreadLocal<>();

    private record Cast(UUID player, CompoundTag targets) {}

    private record BeforeDamage(LivingEntity target, CompoundTag budget, float health, float absorption,
                                @Nullable BeforeDamage outer) {}

    private static final class CastDamage extends DamageSource {
        final Entity cast;
        final UUID player;
        final boolean primary;
        BeforeDamage before;

        CastDamage(DamageSource original, @Nullable Entity direct, @Nullable Entity attacker,
                   Entity cast, UUID player, boolean primary) {
            super(original.typeHolder(), direct, attacker, original.sourcePositionRaw());
            this.cast = cast;
            this.player = player;
            this.primary = primary;
        }
    }

    private static final class SoulbaneDamage extends DamageSource {
        SoulbaneDamage(DamageSource original, @Nullable Entity attacker) {
            super(original.typeHolder(), original.getDirectEntity(), attacker, original.sourcePositionRaw());
        }
    }

    public static void markPumpkinCast(PumpkinStaffProjectileEntity shot, ServerPlayer player) {
        shot.getPersistentData().putUUID(PUMPKIN_OWNER, player.getUUID());
    }

    public static DamageSource pumpkinDirectSource(PumpkinStaffProjectileEntity shot, DamageSource original) {
        var data = shot.getPersistentData();
        return data.hasUUID(PUMPKIN_OWNER)
            ? new CastDamage(original, shot, original.getEntity(), shot, data.getUUID(PUMPKIN_OWNER), true)
            : original;
    }

    public static void withPumpkinBlast(PumpkinStaffProjectileEntity shot, Runnable blast) {
        var outer = BLAST_PROJECTILE.get();
        if (shot.getPersistentData().hasUUID(PUMPKIN_OWNER)) BLAST_PROJECTILE.set(shot);
        else BLAST_PROJECTILE.remove();
        try {
            blast.run();
        } finally {
            if (outer == null) BLAST_PROJECTILE.remove();
            else BLAST_PROJECTILE.set(outer);
        }
    }

    public static DamageSource pumpkinBlastSource(DamageSource original, boolean primary) {
        var shot = BLAST_PROJECTILE.get();
        return shot == null ? original
            : new CastDamage(original, shot, shot.getOwner(), shot, shot.getPersistentData().getUUID(PUMPKIN_OWNER), primary);
    }

    public static DamageSource axeSlamSource(EntityAxeAttack axe, ServerPlayer player, DamageSource original) {
        return new CastDamage(original, original.getDirectEntity(), player, axe, player.getUUID(), false);
    }

    public static float axeSweepDamage() { return AXE.sweep(); }

    public static DamageSource soulbaneSource(DamageSource original, @Nullable Entity attacker) {
        return new SoulbaneDamage(original, attacker);
    }

    public static float soulbaneLimit() { return SOULBANE.delayed_cap(); }

    static void preDamage(LivingDamageEvent.Pre event) {
        var target = event.getEntity();
        if (event.getSource() instanceof SoulbaneDamage) {
            event.setNewDamage(Math.min(event.getNewDamage(), soulbaneLimit()));
        }
        var bossDamage = CombatMobs.scaleBossDamage(event);
        if (event.getSource() instanceof CastDamage hit) {
            var budget = targetBudget(hit, target.getUUID());
            float limit = hit.cast instanceof PumpkinStaffProjectileEntity
                ? (budget.getBoolean(PRIMARY) ? PUMPKIN.cast_cap() : PUMPKIN.splash_cap()) : AXE.slam_cap();
            float remaining = (float) Math.max(0, limit - budget.getDouble(SPENT));
            event.setNewDamage(Math.min(event.getNewDamage(), remaining));
            hit.before = new BeforeDamage(target, budget, target.getHealth(), target.getAbsorptionAmount(), hit.before);
        }
        CombatMobs.limitDamage(event, bossDamage);
    }

    static void postDamage(LivingDamageEvent.Post event) {
        if (!(event.getSource() instanceof CastDamage hit)) return;
        var before = hit.before;
        var target = event.getEntity();
        if (before == null || before.target() != target) return;
        hit.before = before.outer();

        float healthLoss = Math.max(0f, Math.min(event.getNewDamage(), before.health() - target.getHealth()));
        float absorptionLoss = Math.max(0f, Math.min(event.getReduction(DamageContainer.Reduction.ABSORPTION),
            before.absorption() - target.getAbsorptionAmount()));
        if (healthLoss > 0 || absorptionLoss > 0) {
            var budget = before.budget();
            budget.putDouble(SPENT, budget.getDouble(SPENT) + healthLoss + absorptionLoss);
        }
    }

    private static CompoundTag targetBudget(CastDamage hit, UUID target) {
        // The last arrow hit may discard its projectile before its blast runs.
        var targets = hit.cast.isRemoved() ? castBudget(hit.cast)
            : CASTS.computeIfAbsent(hit.cast.getUUID(), id -> new Cast(hit.player, castBudget(hit.cast))).targets();
        String key = target.toString();
        var budget = targets.getCompound(key);
        if (hit.primary) budget.putBoolean(PRIMARY, true);
        targets.put(key, budget);
        return budget;
    }

    private static CompoundTag castBudget(Entity cast) {
        // Attach the same ledger to the entity so unloading or clearing the cache keeps its balance.
        var data = cast.getPersistentData();
        var budget = data.getCompound(DAMAGE_BUDGET);
        data.put(DAMAGE_BUDGET, budget);
        return budget;
    }

    static void castLeftLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) CASTS.remove(event.getEntity().getUUID());
    }

    static void playerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID player = event.getEntity().getUUID();
        CASTS.values().removeIf(cast -> cast.player().equals(player));
    }

    static void serverStop(ServerStoppingEvent event) {
        CASTS.clear();
        BLAST_PROJECTILE.remove();
    }
}
