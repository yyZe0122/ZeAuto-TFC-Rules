package local.mcmod.rules.client;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import net.dries007.tfc.config.TFCConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.Accessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.JadeIds;
import snownee.jade.api.ui.IBoxElement;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.impl.ui.HealthElement;

import static local.mcmod.rules.SupportJadePlugin.HEALTH_CURRENT;
import static local.mcmod.rules.SupportJadePlugin.HEALTH_MAX;
import static local.mcmod.rules.SupportJadePlugin.HEALTH_PHASE;
import static local.mcmod.rules.SupportJadePlugin.HEALTH_PHASES;

public final class CombatScale {
    private static final ThreadLocal<DecimalFormat> AMOUNT_FORMAT = ThreadLocal.withInitial(() -> {
        var format = new DecimalFormat("#,##0.#", DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format;
    });

    private CombatScale() {}

    public static int scale() {
        return switch (TFCConfig.CLIENT.healthDisplayStyle.get()) {
            case TFC, TFC_CURRENT -> 50;
            case VANILLA, VANILLA_CURRENT -> 1;
        };
    }

    public static boolean currentOnly() {
        return switch (TFCConfig.CLIENT.healthDisplayStyle.get()) {
            case TFC_CURRENT, VANILLA_CURRENT -> true;
            case TFC, VANILLA -> false;
        };
    }

    public static String formatAmount(double internalValue) {
        return AMOUNT_FORMAT.get().format(internalValue * scale());
    }

    public static String formatInteger(long scaled) {
        return AMOUNT_FORMAT.get().format(scaled);
    }

    public static void applyJadeHealth(IBoxElement box, Accessor<?> accessor) {
        if (!(accessor instanceof EntityAccessor entityAccessor)
            || !(entityAccessor.getEntity() instanceof LivingEntity living)) return;

        CompoundTag tag = entityAccessor.getServerData();
        if (tag == null || !tag.contains("EntityId", Tag.TAG_INT) || tag.getInt("EntityId") != living.getId()
            || !tag.contains(HEALTH_CURRENT, Tag.TAG_FLOAT) || !tag.contains(HEALTH_MAX, Tag.TAG_FLOAT)
            || !tag.contains(HEALTH_PHASE, Tag.TAG_INT) || !tag.contains(HEALTH_PHASES, Tag.TAG_INT)) return;

        String current = formatAmount(tag.getFloat(HEALTH_CURRENT));
        Component amount = currentOnly()
            ? Component.translatable("mc_mod_rules.combat.health_current", current)
            : Component.translatable("mc_mod_rules.combat.health", current, formatAmount(tag.getFloat(HEALTH_MAX)));
        int totalPhases = tag.getInt(HEALTH_PHASES);
        Component health = totalPhases > 1
            ? Component.translatable("mc_mod_rules.combat.phase", amount, tag.getInt(HEALTH_PHASE), totalPhases) : amount;
        box.getTooltip().replace(JadeIds.MC_ENTITY_HEALTH, rows -> rows.stream()
            .map(row -> row.stream().map(element -> element instanceof HealthElement
                ? IElementHelper.get().text(health).tag(JadeIds.MC_ENTITY_HEALTH) : element).toList())
            .toList());
    }
}
