package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.Piko;
import net.minecraft.resources.ResourceLocation;

/**
 * La sauvegarde de la cible d'un astrolabe : une chaine. Celles de Piko s'ecrivent sans espace de noms ({@code "abyss"}) pour qu'un jar
 * plus ancien les relise ; celles des addons en entier. Une chaine sans {@code :} est de Piko ; une chaine illisible devient le
 * sanctuaire (l'objet ne se perd jamais avec son composant).
 */
public final class AstrolabeTargetCodec {
    public static final Codec<ResourceLocation> CODEC = Codec.STRING.xmap(AstrolabeTargetCodec::read, AstrolabeTargetCodec::write);

    private AstrolabeTargetCodec() {}

    static ResourceLocation read(String name) {
        ResourceLocation id = name.indexOf(':') < 0 ? ResourceLocation.tryBuild(Piko.MOD_ID, name) : ResourceLocation.tryParse(name);
        return id == null || name.isEmpty() ? PikoAstrolabeTarget.SANCTUARY.key() : id;
    }

    static String write(ResourceLocation id) {
        return id.getNamespace().equals(Piko.MOD_ID) ? id.getPath() : id.toString();
    }
}
