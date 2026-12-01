package fr.pikofarm.registry;

import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.ResourceKind;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.DnaKind;
import fr.pikofarm.dna.ResearchDataKind;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les types de ressource que PikoFarm range dans le reseau de Piko. */
public final class FarmKinds {
    public static final DeferredRegister<ResourceKind<?>> KINDS = DeferredRegister.create(PikoRegistries.RESOURCE_KIND_KEY, PikoFarm.MOD_ID);

    public static final DeferredHolder<ResourceKind<?>, DnaKind> DNA = KINDS.register("dna", DnaKind::new);
    public static final DeferredHolder<ResourceKind<?>, ResearchDataKind> RESEARCH_DATA = KINDS.register("research_data", ResearchDataKind::new);

    private FarmKinds() {}
}
