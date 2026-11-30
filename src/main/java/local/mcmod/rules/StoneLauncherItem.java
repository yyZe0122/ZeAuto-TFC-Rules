package local.mcmod.rules;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class StoneLauncherItem extends Item {
    private static final TagKey<Item> AMMO = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("c", "stones/loose"));
    private final int chargeTicks;
    private final float impactDamage;
    private final int armorThreshold;
    private final float speed;

    StoneLauncherItem(Properties properties, int chargeTicks, float impactDamage, int armorThreshold, float speed) {
        super(properties);
        this.chargeTicks = chargeTicks;
        this.impactDamage = impactDamage;
        this.armorThreshold = armorThreshold;
        this.speed = speed;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var tool = player.getItemInHand(hand);
        if (!player.isCreative() && findAmmo(player).isEmpty()) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("mc_mod_rules.stone_launcher.no_ammo"), true);
            }
            return InteractionResultHolder.fail(tool);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(tool);
    }

    @Override
    public void releaseUsing(ItemStack tool, Level level, LivingEntity user, int remainingTicks) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)
            || getUseDuration(tool, user) - remainingTicks < chargeTicks) return;

        var ammo = findAmmo(player);
        if (ammo.isEmpty()) {
            if (!player.isCreative()) return;
            ammo = StoneWeapons.defaultStone().getDefaultInstance();
        }

        var stone = new StoneProjectile(server, player, ammo, impactDamage, armorThreshold);
        stone.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, speed, 1f);
        if (!server.addFreshEntity(stone)) return;

        if (!player.isCreative()) {
            ammo.shrink(1);
            tool.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        }
        server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW,
            SoundSource.PLAYERS, .5f, 1f);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    private static ItemStack findAmmo(Player player) {
        var offhand = player.getOffhandItem();
        if (offhand.is(AMMO)) return offhand;
        var mainHand = player.getMainHandItem();
        if (mainHand.is(AMMO)) return mainHand;
        for (var stack : player.getInventory().items) {
            if (stack.is(AMMO)) return stack;
        }
        return ItemStack.EMPTY;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

    public float impactDamage() { return impactDamage; }
}
