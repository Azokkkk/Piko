package fr.piko.api;

import net.minecraft.resources.ResourceLocation;

/**
 * Point d'entree de l'API publique de Piko. Tout ce qui est sous {@code fr.piko.api} est stable pour les addons ; le reste de Piko
 * ne l'est pas, et un addon ne doit jamais en dependre.
 */
public final class PikoApi {
    /** L'identifiant du mod Piko, espace de noms de ses registres. */
    public static final String MOD_ID = "piko";
    /**
     * Version de l'API, la meme que {@code apiVersion} dans neoforge.mods.toml : 1.0.0 a la publication. Volontairement pas une
     * constante de compilation ({@code intern()}) : un addon lit la version de l'API installee, pas celle contre laquelle il a ete compile.
     */
    public static final String VERSION = "0.21.0".intern();

    /** Un identifiant dans l'espace de noms de Piko. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private PikoApi() {}
}
