package fr.piko.api.tool;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import fr.piko.api.PikoApi;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Les paliers des outils et de l'armure stellaire de Piko, par identifiant. Le palier d'un objet est dans le composant
 * {@link fr.piko.api.PikoComponents#TOOL_TIER}. Piko ne prevoit pas de palier d'addon : ces identifiants sont les seuls que ses outils
 * comprennent. Un identifiant inconnu est garde tel quel sur l'objet, qui se comporte alors comme un outil de stellarite.
 */
public final class PikoToolTiers {
    public static final ResourceLocation STELLARITE = PikoApi.id("stellarite");
    public static final ResourceLocation STELLAR_STEEL = PikoApi.id("stellar_steel");
    public static final ResourceLocation NEBULITE = PikoApi.id("nebulite");
    public static final ResourceLocation ORICHALCUM = PikoApi.id("orichalcum");
    public static final ResourceLocation ASTRALIUM = PikoApi.id("astralium");
    public static final ResourceLocation ARDENT_CELESTIUM = PikoApi.id("ardent_celestium");
    public static final ResourceLocation AURORIUM = PikoApi.id("aurorium");
    public static final ResourceLocation ABYSSIUM = PikoApi.id("abyssium");

    /**
     * La table figee des anciennes sauvegardes : avant l'API 0.12.0, le palier etait range par son rang dans cette liste. Elle ne change
     * jamais.
     */
    public static final List<ResourceLocation> LEGACY_ORDER = List.of(STELLARITE, STELLAR_STEEL, NEBULITE, ORICHALCUM, ASTRALIUM,
            ARDENT_CELESTIUM, AURORIUM, ABYSSIUM);

    /** Lit un ancien rang ou un identifiant, et ecrit toujours l'identifiant. */
    public static final Codec<ResourceLocation> CODEC = Codec.either(Codec.INT, ResourceLocation.CODEC)
            .xmap(either -> either.map(PikoToolTiers::fromLegacyRank, id -> id), Either::right);

    private PikoToolTiers() {}

    /** Le palier d'un ancien rang, borne a la table comme le faisait Piko avant l'API 0.12.0. */
    public static ResourceLocation fromLegacyRank(int rank) {
        return LEGACY_ORDER.get(Math.max(0, Math.min(LEGACY_ORDER.size() - 1, rank)));
    }
}
