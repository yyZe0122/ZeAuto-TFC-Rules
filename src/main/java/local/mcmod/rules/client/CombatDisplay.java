package local.mcmod.rules.client;

import com.mojang.datafixers.util.Either;
import java.util.List;
import local.mcmod.rules.CombatEquipment;
import net.dries007.tfc.common.items.JavelinItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class CombatDisplay {
    private static final String COMBAT = "mc_mod_rules.combat.";
    private static final String RENDERED = COMBAT + "rendered";
    private static final String CHOCOLATE = "item.born_in_chaos_v1.chocolate_heart.description_0";

    private static final ResourceLocation BAT_ICONS = ResourceLocation.fromNamespaceAndPath("betteradvancedtooltips", "icons");

    private CombatDisplay() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void gatherTooltip(RenderTooltipEvent.GatherComponents event) {
        var stack = event.getItemStack();
        var lines = event.getTooltipElements();
        for (int index = 0; index < lines.size(); index++) {
            if (!(lines.get(index).left().orElse(null) instanceof Component line)) continue;
            Component original = originalLine(line);
            Component rendered = renderLine(original, stack);
            if (rendered == line) continue;

            var wrapped = Component.translatable(RENDERED, rendered, original);
            if (original != line) {
                wrapped.setStyle(line.getStyle());
                wrapped.getSiblings().addAll(line.getSiblings());
            }
            lines.set(index, Either.left(wrapped));
        }

        if (stack.isEmpty()) return;
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        switch (itemId.toString()) {
            case "spartan_weaponry_unofficial:longbow_wooden_strengthened" -> putHint(lines, COMBAT + "bow_full",
                CombatScale.formatAmount(CombatEquipment.longbowFullDamage()));
            case "mc_mod_rules:wrought_iron_light_crossbow" -> putHint(lines, COMBAT + "crossbow_arrow",
                CombatScale.formatAmount(CombatEquipment.crossbowArrowDamage()));
            case "cgs:flintlock", "cgs:revolver" -> {
                var mix = CombatEquipment.bulletMix();
                putHint(lines, COMBAT + "composite", percent(mix.piercing()), percent(mix.slashing()), percent(mix.crushing()));
                if (itemId.getPath().equals("flintlock")) {
                    putHint(lines, COMBAT + "armor_penetration", percent(CombatEquipment.flintlockArmorPenetration()));
                }
            }
        }
    }

    private static Component originalLine(Component line) {
        if (line.getContents() instanceof TranslatableContents text && RENDERED.equals(text.getKey())
            && text.getArgs().length > 1 && text.getArgs()[1] instanceof Component original) return original;
        return line;
    }

    private static Component renderLine(Component line, ItemStack stack) {
        var siblings = line.getSiblings();
        if (!siblings.isEmpty()) {
            var marker = siblings.getFirst();
            if (BAT_ICONS.equals(marker.getStyle().getFont())
                && marker.getContents() instanceof PlainTextContents.LiteralContents icon
                && ("P".equals(icon.text()) || "Q".equals(icon.text()))) return line;
        }

        Component result = line;
        if (line.getContents() instanceof TranslatableContents text) {
            ComponentContents replacement = renderTranslation(text, stack);
            if (replacement != text) {
                var updated = withContents(line, replacement);
                // The original chocolate tooltip sets its blue color in the translation string.
                if (CHOCOLATE.equals(text.getKey())) updated.withStyle(ChatFormatting.BLUE);
                result = updated;
            }
        }
        for (int index = 0; index < siblings.size(); index++) {
            Component sibling = siblings.get(index);
            Component rendered = renderLine(sibling, stack);
            if (rendered == sibling) continue;
            if (result == line) result = withContents(line, line.getContents());
            result.getSiblings().set(index, rendered);
        }
        return result;
    }

    private static ComponentContents renderTranslation(TranslatableContents text, ItemStack stack) {
        var args = text.getArgs();
        return switch (text.getKey()) {
            case "attribute.modifier.equals.0", "attribute.modifier.plus.0", "attribute.modifier.take.0",
                 "neoforge.modifier.plus", "neoforge.modifier.take" -> renderAttribute(text);
            case "tfc.tooltip.javelin.thrown_damage" -> stack.getItem() instanceof JavelinItem
                ? withArgument(text, 0, CombatScale.formatAmount(CombatEquipment.javelinThrownDamage(stack))) : text;
            case "info.ntgl.damage", "info.ntgl.explosionDamage", "create.potato_cannon.ammo.attack_damage",
                 "tooltip.spartan_weaponry_unofficial.modifiers.projectile.base_damage.value" -> scaleArgument(text, 0);
            case "mc_mod_rules.shield.melee" -> stack.isEmpty() ? scaleArgument(text, 1)
                : withArgument(text, 1, CombatScale.formatAmount(CombatEquipment.shieldCap(stack)));
            case "tooltip.spartan_weaponry_unofficial.modifiers.projectile.base_damage" ->
                args.length > 0 && args[0] instanceof Component amount
                    ? withArgument(text, 0, renderLine(amount, stack)) : text;
            case "tooltip.spartan_weaponry_unofficial.trait.sweep_damage.fixed.desc" -> args.length > 0
                ? Component.translatable(COMBAT + "sweep", CombatScale.formatAmount(1.0), args[0]).getContents() : text;
            case "item.mowziesmobs.spear.text.1" ->
                Component.translatable(COMBAT + "spear_threshold", CombatScale.formatAmount(30.0)).getContents();
            case "item.mowziesmobs.geomancer_beads.text.0" ->
                Component.translatable(COMBAT + "beads_bonus", CombatScale.formatAmount(3.0)).getContents();
            case CHOCOLATE -> Component.translatable(COMBAT + "chocolate_heal", CombatScale.formatAmount(2.0)).getContents();
            default -> text;
        };
    }

    private static TranslatableContents renderAttribute(TranslatableContents text) {
        var args = text.getArgs();
        if (args.length < 2 || !isCombatAttribute(args[1])) return text;
        if (args[0] instanceof Component amount && amount.getContents() instanceof TranslatableContents value) {
            if (!"neoforge.value.flat".equals(value.getKey())) return text;
            var scaled = scaleArgument(value, 0);
            return scaled == value ? text : withArgument(text, 0, withContents(amount, scaled));
        }
        return text.getKey().startsWith("neoforge.") ? text : scaleArgument(text, 0);
    }

    private static boolean isCombatAttribute(Object description) {
        if (description instanceof Component component && component.getContents() instanceof TranslatableContents text) {
            description = text.getKey();
        }
        return description instanceof String key && (key.equals(Attributes.ATTACK_DAMAGE.value().getDescriptionId())
            || key.equals(Attributes.MAX_HEALTH.value().getDescriptionId())
            || key.equals(Attributes.MAX_ABSORPTION.value().getDescriptionId()));
    }

    private static TranslatableContents scaleArgument(TranslatableContents text, int index) {
        // At vanilla scale, keep the source's original precision and formatting.
        var args = text.getArgs();
        if (args.length <= index || CombatScale.scale() == 1) return text;
        Object argument = args[index];
        if (argument instanceof Number number) {
            double value = number.doubleValue();
            return Double.isFinite(value) ? withArgument(text, index, CombatScale.formatAmount(value)) : text;
        }

        String raw;
        if (argument instanceof String string) raw = string;
        else if (argument instanceof Component component && component.getContents() instanceof PlainTextContents.LiteralContents literal) {
            raw = literal.text();
        } else return text;

        String token = raw.strip();
        double value;
        try {
            value = Double.parseDouble(token);
        } catch (NumberFormatException ignored) {
            return text;
        }
        if (!Double.isFinite(value)) return text;
        String amount = (token.startsWith("+") ? "+" : "") + CombatScale.formatAmount(value);
        int start = raw.indexOf(token);
        String formatted = raw.substring(0, start) + amount + raw.substring(start + token.length());
        return withArgument(text, index, argument instanceof Component component
            ? withContents(component, Component.literal(formatted).getContents()) : formatted);
    }

    private static TranslatableContents withArgument(TranslatableContents text, int index, Object value) {
        var original = text.getArgs();
        if (original.length <= index || original[index] == value) return text;
        var args = original.clone();
        args[index] = value;
        return new TranslatableContents(text.getKey(), text.getFallback(), args);
    }

    private static MutableComponent withContents(Component source, ComponentContents contents) {
        var result = MutableComponent.create(contents).setStyle(source.getStyle());
        result.getSiblings().addAll(source.getSiblings());
        return result;
    }

    private static void putHint(List<Either<FormattedText, TooltipComponent>> lines, String key, Object... args) {
        for (int index = 0; index < lines.size(); index++) {
            if (lines.get(index).left().orElse(null) instanceof Component line
                && line.getContents() instanceof TranslatableContents text && key.equals(text.getKey())) {
                lines.set(index, Either.left(withContents(line, new TranslatableContents(key, text.getFallback(), args))));
                return;
            }
        }
        lines.add(Either.left(Component.translatable(key, args).withStyle(ChatFormatting.GRAY)));
    }

    private static int percent(double ratio) {
        return (int) Math.round(ratio * 100);
    }
}
