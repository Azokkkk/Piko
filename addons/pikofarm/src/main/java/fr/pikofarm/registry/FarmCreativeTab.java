package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FarmCreativeTab {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PikoFarm.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.pikofarm.main"))
            .icon(() -> DnaVialItem.of(new Dna(PikoFarm.id("iron"), 62)))
            .displayItems((params, output) -> FarmItems.ITEMS.getEntries().forEach(item -> {
                if (item.get() == FarmItems.DNA_VIAL.get()) {
                    // pas de fiole vide : l'onglet montre une fiole de fer en exemple
                    output.accept(DnaVialItem.of(new Dna(PikoFarm.id("iron"), 62)));
                } else {
                    output.accept(item.get());
                }
            }))
            .build());

    private FarmCreativeTab() {}
}
