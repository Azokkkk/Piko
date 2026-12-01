package fr.piko.compat.mystical;

import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoTags;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Les graines de Mystical Agriculture que Piko ajoute pour ses ressources, sans aucune classe de Mystical Agriculture : le plugin, la
 * generation des donnees, le Codex et les tests lisent la meme liste.
 *
 * <p>Paliers et rendements valides, cales sur les graines de Mystical Agriculture du meme rang (fer 8 → 6, etain
 * 8 → 4 au palier 3 ; or 8 → 4, uranium 8 → 2 au palier 4 ; platine 8 → 2, diamant 9 → 1 au palier 5). La graine d'astralium a sa propre graine
 * de base, la graine stellaire de fabrication, au centre de l'autel d'infusion.
 *
 * <p>Celestium et eclat celeste : palier 5, car Stellaria ne s'ouvre qu'apres la nebulite et
 * l'astralium (controleur du portail) ; 8 → 2, comme la nebulite et le platine. Aucune graine pour le celestium ardent, l'aurorium ni
 * l'abyssium : elle donnerait l'alliage sans l'objet du boss (anti-but « sauter un boss » de la conception des boss).
 */
public final class PikoCrops {
    /**
     * Une graine : {@code name} sert aux textures et aux noms, {@code tier} est le palier de Mystical Agriculture (3 tertium, 4 imperium, 5
     * supremium), {@code material} va 4 fois autour de l'autel d'infusion, et {@code essences} essences donnent {@code count} {@code result}.
     * {@code stellar} : la graine de base est la graine stellaire de fabrication.
     */
    public record Crop(String name, int tier, TagKey<Item> material, Supplier<? extends Item> result, int essences, int count,
            boolean stellar) {
        /**
         * Le nom de la culture dans Mystical Agriculture, unique entre tous les mods : il enregistre graine, essence et plante sous son
         * propre espace de noms, et garde la premiere culture d'un nom. Forbidden Arcanus a aussi une stellarite.
         */
        public String cropName() {
            return "piko_" + name;
        }

        /** L'identifiant de la culture pour les recettes de Mystical Agriculture ({@code crop_component}, KubeJS). */
        public ResourceLocation cropId() {
            return ResourceLocation.fromNamespaceAndPath("piko", cropName());
        }

        public String seedsPath() {
            return cropName() + "_seeds";
        }

        public String essencePath() {
            return cropName() + "_essence";
        }

        public String blockPath() {
            return cropName() + "_crop";
        }
    }

    public static final List<Crop> ALL = List.of(
            new Crop("stellarite", 3, PikoTags.Items.INGOTS_STELLARITE, PikoItems.STELLARITE_INGOT, 8, 4, false),
            new Crop("nebula", 4, PikoTags.Items.GEMS_NEBULA, PikoItems.NEBULA_CRYSTAL, 8, 2, false),
            new Crop("orichalcum", 4, PikoTags.Items.INGOTS_ORICHALCUM, PikoItems.ORICHALCUM_INGOT, 8, 3, false),
            new Crop("astralite", 4, PikoTags.Items.GEMS_ASTRALITE, PikoItems.ASTRALITE_SHARD, 8, 2, false),
            new Crop("stellar_steel", 4, PikoTags.Items.INGOTS_STELLAR_STEEL, PikoItems.STELLAR_STEEL_INGOT, 8, 2, false),
            new Crop("nebulite", 5, PikoTags.Items.INGOTS_NEBULITE, PikoItems.NEBULITE_INGOT, 8, 2, false),
            new Crop("astralium", 5, PikoTags.Items.INGOTS_ASTRALIUM, PikoItems.ASTRALIUM_INGOT, 9, 1, true),
            // Stellaria : le portail demande nebulite et astralium, donc palier 5 ; pas de graine des alliages des boss
            new Crop("celestium", 5, PikoTags.Items.INGOTS_CELESTIUM, PikoItems.CELESTIUM_INGOT, 8, 2, false),
            new Crop("celestial_shard", 5, PikoTags.Items.GEMS_CELESTIAL_SHARD, PikoItems.CELESTIAL_SHARD, 8, 2, false));

    private PikoCrops() {}

    public static Crop byName(String name) {
        return ALL.stream().filter(crop -> crop.name().equals(name)).findFirst().orElseThrow();
    }
}
