package fr.pikofarm.compat.productivebees;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.resource.ResourceCatalog;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Le pont vers Productive Bees, sans compiler contre lui : un rayon de Productive Bees (un objet {@code productivebees:*honeycomb})
 * porte le composant {@code productivebees:bee_type}, l'identifiant de son abeille ; l'abeille {@code productivebees:iron} designe la
 * definition {@code pikofarm:iron}, ou a defaut la premiere definition qui a le meme chemin. Le composant est lu par le registre ; sans
 * Productive Bees, rien ne passe. Le pont attrape tout : un rayon illisible ne s'analyse pas, il ne casse pas la machine.
 */
public final class CombBridge {
    public static final String MOD_ID = "productivebees";
    /** Le bonus de qualite d'une analyse de rayon : l'abeille a deja trie la matiere. */
    public static final int QUALITY_BONUS = 10;
    private static final ResourceLocation BEE_TYPE = ResourceLocation.fromNamespaceAndPath(MOD_ID, "bee_type");
    private static volatile Optional<DataComponentType<?>> beeType;

    private CombBridge() {}

    /** La ressource du rayon, ou vide pour tout autre objet. */
    public static Optional<ResourceLocation> resource(ItemStack stack) {
        try {
            if (stack.isEmpty()) {
                return Optional.empty();
            }
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!item.getNamespace().equals(MOD_ID) || !item.getPath().endsWith("honeycomb")) {
                return Optional.empty();
            }
            Optional<DataComponentType<?>> type = beeType();
            if (type.isEmpty() || !(stack.get(type.get()) instanceof ResourceLocation bee)) {
                return Optional.empty();
            }
            return match(bee, ResourceCatalog.get());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * La definition que designe une abeille : celle de la sortie principale de sa centrifugeuse, sinon la sienne dans PikoFarm,
     * sinon la premiere (par identifiant) de meme chemin.
     */
    static Optional<ResourceLocation> match(ResourceLocation bee, ResourceCatalog catalog) {
        // une variante ne s'analyse jamais, pas meme par un rayon
        java.util.function.Predicate<ResourceLocation> analysable = id -> catalog.definition(id).map(d -> !d.variant()).orElse(false);
        Optional<ResourceLocation> centrifuge = catalog.combResource(bee).filter(analysable);
        if (centrifuge.isPresent()) {
            return centrifuge;
        }
        ResourceLocation own = PikoFarm.id(bee.getPath());
        if (analysable.test(own)) {
            return Optional.of(own);
        }
        return catalog.ids().stream().filter(id -> id.getPath().equals(bee.getPath())).filter(analysable).findFirst();
    }

    /** Le composant de Productive Bees, cherche une fois (les registres sont figes apres le chargement). */
    private static Optional<DataComponentType<?>> beeType() {
        Optional<DataComponentType<?>> type = beeType;
        if (type == null) {
            type = Optional.ofNullable(BuiltInRegistries.DATA_COMPONENT_TYPE.get(BEE_TYPE));
            beeType = type;
        }
        return type;
    }
}
