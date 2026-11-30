package local.mcmod.rules.mixin;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import it.ramp.create_quarry.ponder.QuarryScenes;
import local.mcmod.rules.IndustrialMaterials;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = QuarryScenes.class, remap = false)
abstract class QuarryPonderMixin {
    @Inject(method = "quarry", at = @At("HEAD"), cancellable = true)
    private static void mcmod$showBuriedVein(SceneBuilder builder, SceneBuildingUtil util, CallbackInfo ci) {
        var scene = new CreateSceneBuilder(builder);
        scene.title("quarry", "Quarry a Buried Vein");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.68f);
        scene.showBasePlate();
        var select = util.select();
        var vec = util.vector();
        var a = util.grid().at(2, 5, 2);
        var b = util.grid().at(6, 5, 6);
        var machine = a.west();
        var corners = select.position(a).add(select.position(b));
        var rim = select.fromTo(a, b);
        var roof = select.fromTo(2, 8, 6, 6, 8, 6);
        scene.world().showSection(select.fromTo(2, 1, 2, 7, 1, 6), Direction.UP);
        scene.overlay().showOutlineWithText(select.position(4, 1, 4), 75).attachKeyFrame()
            .text("Prospect first. This real vein lies at Y44 under four layers of rock.").placeNearTarget();
        scene.idle(85);
        scene.world().showSection(select.fromTo(2, 2, 2, 6, 4, 6), Direction.DOWN);
        scene.world().showSection(rim.copy().substract(corners), Direction.DOWN);
        scene.world().showSection(roof, Direction.DOWN);
        scene.overlay().showText(85).attachKeyFrame().text("Build at Y48, above the vein. An underground station can keep its roof.")
            .pointAt(vec.topOf(4, 5, 4)).placeNearTarget();
        scene.idle(95);
        scene.world().hideSection(roof, Direction.UP);
        scene.world().showSection(select.position(a).add(select.position(machine)), Direction.DOWN);
        scene.overlay().showControls(vec.topOf(a), Pointing.DOWN, 40).rightClick().withItem(AllItems.WRENCH.asStack());
        scene.idle(45);
        scene.world().showSection(select.position(b), Direction.DOWN);
        scene.overlay().showControls(vec.topOf(b), Pointing.DOWN, 55).rightClick().withItem(AllItems.WRENCH.asStack());
        scene.overlay().showOutlineWithText(rim, 90).attachKeyFrame()
            .text("Place the quarry against stake A. Wrench A, then the opposite corner B. Both edges count.").placeNearTarget();
        scene.idle(100);
        scene.world().showSection(select.position(machine.below()), Direction.UP);
        scene.world().setKineticSpeed(select.position(machine.below()), 16);
        scene.effects().rotationSpeedIndicator(machine.below());
        scene.world().showSection(select.position(machine.north()), Direction.SOUTH);
        scene.overlay().showText(80).attachKeyFrame().text("Drive the bottom with a vertical shaft. Put the output chest against a side.")
            .pointAt(vec.centerOf(machine.below())).placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(vec.topOf(machine), Pointing.DOWN, 45).rightClick().withItem(IndustrialMaterials.INDUSTRIAL_HEAD.toStack());
        scene.overlay().showText(80).attachKeyFrame().text("Right-click to fit a head. A hopper above can feed spares. An adjacent tank collects source fluids.")
            .pointAt(vec.topOf(machine)).placeNearTarget();
        scene.idle(48);
        scene.world().showSection(select.position(machine.above()).add(select.position(machine.west())), Direction.DOWN);
        scene.idle(42);
        scene.overlay().showText(95).attachKeyFrame().text("The first cut is at the machine's own height. It clears real blocks one layer at a time down to world bottom.")
            .pointAt(vec.topOf(4, 5, 4)).placeNearTarget();
        for (int y = 5; y >= 2; y--) {
            var layer = select.fromTo(2, y, 2, 6, y, 6).substract(corners);
            scene.overlay().showOutline(PonderPalette.GREEN, "cut", layer, 12);
            scene.idle(12);
            scene.world().setBlocks(layer, Blocks.AIR.defaultBlockState(), false);
            scene.idle(8);
        }
        scene.idle(25);
        scene.overlay().showOutlineWithText(select.position(7, 1, 3), 85).attachKeyFrame()
            .text("At Y44 the enclosed ore is removed. Ore beyond the stakes stays in the wall. Sort stone from ore at the chest.").placeNearTarget();
        scene.idle(28);
        scene.world().setBlocks(select.fromTo(2, 1, 2, 6, 1, 6), Blocks.AIR.defaultBlockState(), false);
        scene.idle(65);
        scene.overlay().showText(90).attachKeyFrame().text("No head, a full chest or an unloaded work chunk stalls the cut. Removing the station releases its bracing.")
            .pointAt(vec.topOf(machine)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
        ci.cancel();
    }
}
