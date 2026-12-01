package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Les etiquettes de PikoFarm. */
public final class FarmTags {
    private FarmTags() {}

    public static final class Items {
        /** Ce qui ne se copie jamais : objets de boss et matieres de fin de jeu ; un serveur peut la completer. */
        public static final TagKey<Item> NOT_REPLICABLE = TagKey.create(Registries.ITEM, PikoFarm.id("not_replicable"));
        /** Ce que le desintegrateur reduit en matiere brute (8 pour 1). */
        /** Ce qui entre dans la case du catalyseur du synthetiseur. */
        public static final TagKey<Item> CATALYSTS = TagKey.create(Registries.ITEM, PikoFarm.id("catalysts"));
        public static final TagKey<Item> DISINTEGRABLE = TagKey.create(Registries.ITEM, PikoFarm.id("disintegrable"));
        /** Ce qui entre dans le recycleur : les trois dechets ; un pack de donnees qui y ajoute une recette la complete. */
        public static final TagKey<Item> RECYCLABLE = TagKey.create(Registries.ITEM, PikoFarm.id("recyclable"));

        private Items() {}
    }

    public static final class Blocks {
        /** Les machines qui acceptent le module de precision. */
        public static final TagKey<Block> SPECTROMETERS = TagKey.create(Registries.BLOCK, PikoFarm.id("spectrometers"));
        /** Les machines de traitement qui acceptent les modules de vitesse, d'efficacite et de condensateur. */
        public static final TagKey<Block> MODULE_HOSTS = TagKey.create(Registries.BLOCK, PikoFarm.id("module_hosts"));

        private Blocks() {}
    }
}
