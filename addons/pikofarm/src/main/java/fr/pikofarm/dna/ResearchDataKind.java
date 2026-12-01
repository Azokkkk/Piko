package fr.pikofarm.dna;

import fr.piko.api.storage.ResourceKind;
import fr.pikofarm.registry.FarmItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;

/** Le type de ressource {@code pikofarm:research_data} : un seul nombre, les donnees de recherche du reseau. */
public final class ResearchDataKind extends ResourceKind<Unit> {
    public ResearchDataKind() {
        super(Unit.CODEC, StreamCodec.unit(Unit.INSTANCE));
    }

    @Override
    public Component name(Unit value) {
        return Component.translatable("resource.pikofarm.research_data");
    }

    @Override
    public ItemStack icon(Unit value) {
        return new ItemStack(FarmItems.RESEARCH_DISK.get());
    }
}
