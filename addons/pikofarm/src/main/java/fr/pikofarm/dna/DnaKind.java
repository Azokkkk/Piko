package fr.pikofarm.dna;

import fr.piko.api.storage.ResourceKind;
import fr.pikofarm.resource.ResourceCatalog;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Le type de ressource {@code pikofarm:dna} : une case par signature dans le terminal de Piko. */
public final class DnaKind extends ResourceKind<Dna> {
    public DnaKind() {
        super(Dna.CODEC, Dna.STREAM_CODEC);
    }

    @Override
    public Component name(Dna dna) {
        // deux signatures qui different par un drapeau se distinguent dans le terminal
        net.minecraft.network.chat.MutableComponent name = Component.translatable("resource.pikofarm.dna", resourceName(dna.resource()), dna.quality());
        if (dna.stabilised()) {
            name.append(Component.translatable("resource.pikofarm.dna.stabilised"));
        }
        if (dna.optimised()) {
            name.append(Component.translatable("resource.pikofarm.dna.optimised"));
        }
        if (dna.fused()) {
            name.append(Component.translatable("resource.pikofarm.dna.fused"));
        }
        return name;
    }

    @Override
    public ItemStack icon(Dna dna) {
        return DnaVialItem.of(dna);
    }

    @Override
    public Component amountText(Dna dna, long amount) {
        return Component.translatable("quality.pikofarm." + fr.pikofarm.logic.AnalysisMath.qualityClass(dna.quality()));
    }

    /**
     * Le nom d'une matiere : celui de sa forme produite, ou son identifiant si ce monde ne la connait pas. Une variante a son propre
     * nom, {@code resource.<espace>.<chemin>} (son identifiant sans traduction) : le fer renforce n'est pas du fer.
     */
    public static Component resourceName(ResourceLocation resource) {
        if (ResourceCatalog.get().definition(resource).map(fr.pikofarm.resource.ResourceDefinition::variant).orElse(false)) {
            return Component.translatableWithFallback("resource." + resource.getNamespace() + "." + resource.getPath(), resource.toString());
        }
        ItemStack product = ResourceCatalog.get().product(resource);
        return product.isEmpty() ? Component.literal(resource.toString()) : product.getHoverName();
    }
}
