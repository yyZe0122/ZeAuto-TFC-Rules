package local.mcmod.rules.client;

import com.simibubi.create.infrastructure.config.AllConfigs;
import java.math.BigDecimal;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPointForge;
import net.caffeinemc.mods.sodium.api.config.option.OptionBinding;
import net.caffeinemc.mods.sodium.api.config.option.SteppedValidator;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.structure.StatefulOption;
import net.caffeinemc.mods.sodium.client.gui.SodiumOptions.LeavesQuality;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@ConfigEntryPointForge("mc_mod_rules")
public final class GraphicsPresets implements ConfigEntryPoint {
    // Stage the same options the Sodium screen edits, including its native save and renderer refresh hooks.
    private record Setting<T>(ResourceLocation id) {
        Setting(String id) { this(ResourceLocation.parse(id)); }

        @SuppressWarnings("unchecked")
        StatefulOption<T> option() { return (StatefulOption<T>) ConfigManager.CONFIG.getOption(id); }
        T get() { return option().getValidatedValue(); }
        void set(T value) { option().modifyValue(value); }
    }

    private static final Setting<Integer> VIEW = new Setting<>("sodium:general.render_distance");
    private static final Setting<Integer> SIMULATION = new Setting<>("sodium:general.simulation_distance");
    private static final Setting<LeavesQuality> LEAVES = new Setting<>("sodium:quality.leaves");
    private static final Setting<CloudStatus> CLOUDS = new Setting<>("sodium:quality.clouds");
    private static final Setting<ParticleStatus> PARTICLES = new Setting<>("sodium:quality.particles");
    private static final Setting<Integer> FAN = new Setting<>("mc_mod_rules:fan_particles");

    enum Preset {
        LOW("low", 8, 5, LeavesQuality.FAST, CloudStatus.OFF, ParticleStatus.DECREASED, 15),
        MEDIUM("medium", 10, 6, LeavesQuality.FANCY, CloudStatus.FAST, ParticleStatus.DECREASED, 35),
        HIGH("high", 16, 8, LeavesQuality.FANCY, CloudStatus.FANCY, ParticleStatus.ALL, 50);

        final String key;
        final int view, simulation, fan;
        final LeavesQuality leaves;
        final CloudStatus clouds;
        final ParticleStatus particles;

        Preset(String key, int view, int simulation, LeavesQuality leaves, CloudStatus clouds,
               ParticleStatus particles, int fan) {
            this.key = key;
            this.view = view;
            this.simulation = simulation;
            this.leaves = leaves;
            this.clouds = clouds;
            this.particles = particles;
            this.fan = fan;
        }

        void select() {
            VIEW.set(view);
            SIMULATION.set(simulation);
            LEAVES.set(leaves);
            CLOUDS.set(clouds);
            PARTICLES.set(particles);
            FAN.set(fan);
        }

        boolean matches() {
            return VIEW.get() == view && SIMULATION.get() == simulation && LEAVES.get() == leaves
                && CLOUDS.get() == clouds && PARTICLES.get() == particles && FAN.get() == fan;
        }
    }

    static Component label(String key, Object... args) {
        return Component.translatable("mc_mod_rules.graphics." + key, args);
    }

    // Sodium stages integers. Give a fractional Create value its own slider position until the next load.
    private static final class FanDensitySlider implements OptionBinding<Integer>, SteppedValidator {
        private static final int CUSTOM = -1;
        private double savedDensity;

        private int savedPercent() {
            int percent = (int) Math.round(savedDensity * 100);
            return savedDensity == percent / 100.0 ? percent : CUSTOM;
        }

        @Override
        public Integer load() {
            savedDensity = AllConfigs.client().fanParticleDensity.get();
            return savedPercent();
        }

        @Override
        public void save(Integer percent) {
            AllConfigs.client().fanParticleDensity.set(percent == CUSTOM ? savedDensity : percent / 100.0);
        }

        @Override public int min() { return savedPercent() == CUSTOM ? CUSTOM : 0; }
        @Override public int max() { return 100; }
        @Override public int step() { return 1; }

        Component format(int percent) {
            if (percent != CUSTOM) return Component.literal(percent + "%");
            var exact = BigDecimal.valueOf(savedDensity).movePointRight(2).stripTrailingZeros();
            return label("fan_custom", exact + "%");
        }
    }

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        var choose = builder.createExternalButtonOption(ResourceLocation.parse("mc_mod_rules:choose_preset"))
            .setName(label("choose")).setTooltip(label("choose_hint"))
            .setScreenConsumer(parent -> Minecraft.getInstance().setScreen(new GraphicsPresetScreen(parent, false)));
        var density = new FanDensitySlider();
        var fan = builder.createIntegerOption(FAN.id()).setName(label("fan")).setTooltip(label("fan_hint"))
            .setValidator(density).setDefaultValue(50).setValueFormatter(density::format).setBinding(density)
            .setStorageHandler(() -> AllConfigs.client().specification.save());
        builder.registerOwnModOptions().setName("TFC").addPage(builder.createOptionPage().setName(label("title"))
            .addOptionGroup(builder.createOptionGroup().addOption(choose).addOption(fan)));
    }
}
