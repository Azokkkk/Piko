package fr.piko.compat.create;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.Direction;

/**
 * Schemas : assets/piko/ponder/*.nbt (5x2x5, plaque de base a y=0).
 * Les textes sont traduits via les cles piko.ponder.&lt;scene&gt;.text_N (voir PikoLang).
 */
final class PikoPonderScenes {
    private PikoPonderScenes() {}

    /** Moteur creatif (1,1,2) -> arbre (2,1,2) -> dynamo (3,1,2) -> batterie (4,1,2). */
    static void kineticDynamo(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("kinetic_dynamo", "Generating FE with the Kinetic Dynamo");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        Selection kinetic = util.select().fromTo(1, 1, 2, 3, 1, 2);
        scene.world().showSection(kinetic, Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(kinetic, 64);
        scene.overlay().showText(70)
                .text("The Kinetic Dynamo turns rotational force into FE")
                .pointAt(util.vector().topOf(3, 1, 2))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(4, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(70)
                .text("Energy is pushed into neighbouring blocks: batteries, cables or machines")
                .pointAt(util.vector().topOf(4, 1, 2))
                .placeNearTarget();
        scene.idle(80);

        scene.world().setKineticSpeed(kinetic, 256);
        scene.overlay().showText(70)
                .text("Faster rotation means more energy, but also more stress")
                .pointAt(util.vector().topOf(2, 1, 2))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    /** Batterie (1,1,2) -> moteur (2,1,2) -> arbres (3..4,1,2). */
    static void electricMotor(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("electric_motor", "Powering contraptions with the Electric Motor");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        scene.world().showSection(util.select().fromTo(1, 1, 2, 2, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(70)
                .text("The Electric Motor consumes FE to create rotational force")
                .pointAt(util.vector().topOf(2, 1, 2))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        Selection shafts = util.select().fromTo(2, 1, 2, 4, 1, 2);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 4, 1, 2), Direction.DOWN);
        scene.world().setKineticSpeed(shafts, 128);
        scene.overlay().showText(70)
                .text("It spins at 128 RPM as long as it receives energy")
                .pointAt(util.vector().topOf(4, 1, 2))
                .placeNearTarget();
        scene.idle(80);

        scene.world().setKineticSpeed(shafts, 0);
        scene.overlay().showText(70)
                .text("Without energy, it stops")
                .pointAt(util.vector().topOf(2, 1, 2))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }
}
