package fr.pikofarm.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Les reglages du client (pikofarm-client.toml). animations reduites, pour qui les trouve genantes. */
public final class FarmClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue REDUCED_ANIMATIONS = BUILDER
            .comment("Animations reduites : hologrammes et faisceaux fixes, liquide sans vague, liens de l'arbre sans flux.",
                    "Reduced animations: still holograms and beams, calm liquid, no flow on research tree links.")
            .define("reducedAnimations", false);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private FarmClientConfig() {}

    /** Vrai si le joueur a choisi les animations reduites ; faux tant que la config n'est pas chargee. */
    public static boolean reducedAnimations() {
        return SPEC.isLoaded() && REDUCED_ANIMATIONS.get();
    }
}
