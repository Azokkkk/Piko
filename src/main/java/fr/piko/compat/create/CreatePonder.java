package fr.piko.compat.create;

import fr.piko.Piko;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/** Scenes Ponder propres a Create (Dynamo et Moteur), ajoutees par le plugin Piko quand Create est installe. */
public final class CreatePonder {
    private CreatePonder() {}

    public static void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(PikoCreateContent.KINETIC_DYNAMO.getId())
                .addStoryBoard(Piko.id("kinetic_dynamo"), PikoPonderScenes::kineticDynamo);
        helper.forComponents(PikoCreateContent.ELECTRIC_MOTOR.getId())
                .addStoryBoard(Piko.id("electric_motor"), PikoPonderScenes::electricMotor);
    }
}
