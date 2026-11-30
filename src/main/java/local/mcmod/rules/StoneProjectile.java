package local.mcmod.rules;

import com.github.alexthe666.alexsmobs.entity.EntityAnacondaPart;
import com.github.alexthe666.alexsmobs.entity.EntityBoneSerpentPart;
import com.github.alexthe666.alexsmobs.entity.EntityVoidWormPart;
import java.util.Collections;
import java.util.IdentityHashMap;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

public final class StoneProjectile extends ThrowableItemProjectile {
    private static final ResourceKey<DamageType> STONE_IMPACT = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "stone_impact"));
    private float damage;
    private int armorThreshold;

    public StoneProjectile(EntityType<? extends StoneProjectile> type, Level level) {
        super(type, level);
    }

    StoneProjectile(ServerLevel level, LivingEntity owner, ItemStack ammo, float damage, int armorThreshold) {
        super(StoneWeapons.STONE_PROJECTILE.get(), owner, level);
        setItem(ammo.copyWithCount(1));
        this.damage = damage;
        this.armorThreshold = armorThreshold;
    }

    @Override protected Item getDefaultItem() { return StoneWeapons.defaultStone(); }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!level().isClientSide()) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel server)) return;
        Entity target = hit.getEntity();
        if (bodyOf(target) instanceof LivingEntity body
            && (body.getArmorValue() >= armorThreshold || body instanceof Mob mob && CombatMobs.blocksStoneProjectile(mob))) {
            ricochet(server, hit.getLocation());
            return;
        }

        var type = server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(STONE_IMPACT);
        target.hurt(new DamageSource(type, this, getOwner()), damage);
    }

    private static Entity bodyOf(Entity hit) {
        var visited = Collections.newSetFromMap(new IdentityHashMap<Entity, Boolean>());
        Entity current = hit;
        while (visited.add(current)) {
            Entity parent = switch (current) {
                case PartEntity<?> part -> part.getParent();
                case EntityVoidWormPart part -> part.getParent();
                case EntityBoneSerpentPart part -> part.getParent();
                case EntityAnacondaPart part -> part.getParent();
                default -> null;
            };
            if (parent == null) return current;
            current = parent;
        }
        return hit;
    }

    private void ricochet(ServerLevel level, Vec3 hit) {
        level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.STONE_HIT, SoundSource.NEUTRAL, .8f, 1.35f);
        var fragments = new ItemParticleOption(ParticleTypes.ITEM, getItem());
        var reverse = getDeltaMovement().normalize().scale(-1);
        for (int i = 0; i < 5; i++) {
            // A count of zero makes the packet offsets directional velocity.
            level.sendParticles(fragments, hit.x, hit.y, hit.z, 0, reverse.x + random.triangle(0, .25),
                reverse.y + random.triangle(0, .25), reverse.z + random.triangle(0, .25), .18);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("StoneDamage", damage);
        tag.putInt("StoneArmorThreshold", armorThreshold);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("StoneDamage");
        armorThreshold = tag.getInt("StoneArmorThreshold");
    }
}
