package local.mcmod.rules;

import net.dries007.tfc.common.entities.livestock.OviparousAnimal;
import net.minecraft.server.level.ServerLevel;

public final class LivestockRules {
    private LivestockRules() {}

    public static float inherited(float familiarity, float original) {
        if (familiarity >= .99f) return 1f;
        if (familiarity >= .85f) return Math.min(1f, familiarity);
        return familiarity >= .50f ? .90f * familiarity : original;
    }

    public static void laidEgg(OviparousAnimal bird) {
        if (!(bird.level() instanceof ServerLevel)) return;
        float familiarity = bird.getFamiliarity();
        if (familiarity >= .70f || familiarity >= .35f && bird.getRandom().nextBoolean())
            bird.spawnAtLocation(CreatureResources.item("tfc:groundcover/guano"));
    }
}
