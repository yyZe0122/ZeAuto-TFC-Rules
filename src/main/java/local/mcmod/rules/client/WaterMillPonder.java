package local.mcmod.rules.client;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class WaterMillPonder implements PonderPlugin {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> PonderIndex.addPlugin(new WaterMillPonder()));
    }

    @Override public String getModId() { return "mc_mod_rules"; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(AllBlocks.WATER_WHEEL.getId(), AllBlocks.SHAFT.getId(),
                AllItems.VERTICAL_GEARBOX.getId(), AllBlocks.MILLSTONE.getId())
            .addStoryBoard("water_mill", WaterMillPonder::grind);
    }

    private static void grind(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        scene.title("water_mill", "Build a Water Mill");
        scene.configureBasePlate(0, 0, 6);
        scene.showBasePlate();
        var select = util.select();
        var wheel = util.grid().at(1, 2, 3);
        var shaft = wheel.east();
        var gearbox = shaft.east();
        var mill = gearbox.above();
        scene.world().showSection(select.position(wheel), Direction.DOWN);
        scene.world().showSection(select.fromTo(1, 1, 2, 1, 3, 2), Direction.DOWN);
        scene.world().setKineticSpeed(select.position(wheel), 8);
        scene.overlay().showText(80).attachKeyFrame().text("Set the axle horizontal. Let water fall down one side of the rim.")
            .pointAt(util.vector().centerOf(1, 2, 2)).placeNearTarget();
        scene.idle(90);
        scene.world().showSection(select.position(shaft), Direction.WEST);
        scene.world().setKineticSpeed(select.position(shaft), 8);
        scene.overlay().showOutlineWithText(select.position(shaft), 70).attachKeyFrame()
            .text("Connect a horizontal shaft directly to the wheel hub.").placeNearTarget();
        scene.idle(80);
        scene.world().showSection(select.position(gearbox), Direction.WEST);
        scene.world().setKineticSpeed(select.position(gearbox), 8);
        scene.overlay().showOutlineWithText(select.position(gearbox), 80).attachKeyFrame()
            .text("Face one socket of a vertical gearbox toward the shaft. Leave its top socket free.").placeNearTarget();
        scene.idle(90);
        scene.world().showSection(select.position(mill), Direction.DOWN);
        scene.world().setKineticSpeed(select.position(mill), 8);
        scene.overlay().showControls(util.vector().topOf(mill), Pointing.DOWN, 55).withItem(new ItemStack(Items.BONE));
        scene.overlay().showText(80).attachKeyFrame().text("Seat the millstone on the gearbox. Drop one bone in from above.")
            .pointAt(util.vector().topOf(mill)).placeNearTarget();
        var bone = scene.world().createItemEntity(util.vector().topOf(mill).add(0, 0.8, 0), Vec3.ZERO, new ItemStack(Items.BONE));
        scene.idle(12);
        scene.world().modifyEntity(bone, Entity::discard);
        scene.idle(78);
        scene.overlay().showControls(util.vector().centerOf(mill), Pointing.RIGHT, 55).rightClick();
        scene.overlay().showText(75).attachKeyFrame().text("When grinding finishes, right-click with an empty hand for at least three bone meal.")
            .pointAt(util.vector().topOf(mill)).placeNearTarget();
        scene.world().createItemEntity(util.vector().topOf(mill), new Vec3(0.05, 0.12, 0), new ItemStack(Items.BONE_MEAL, 3));
        scene.idle(85);
        scene.markAsFinished();
    }
}
