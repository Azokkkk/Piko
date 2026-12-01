package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.disintegrator.DisintegratorMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FarmMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, PikoFarm.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<DisintegratorMenu>> DISINTEGRATOR = MENUS.register("disintegrator",
            () -> IMenuTypeExtension.create(DisintegratorMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.computer.ResearchComputerMenu>> RESEARCH_COMPUTER =
            MENUS.register("research_computer", () -> IMenuTypeExtension.create(fr.pikofarm.machine.computer.ResearchComputerMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.server.DnaServerMenu>> DNA_SERVER =
            MENUS.register("dna_server", () -> IMenuTypeExtension.create(fr.pikofarm.machine.server.DnaServerMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.spectrometer.SpectrometerMenu>> SPECTROMETER =
            MENUS.register("spectrometer", () -> IMenuTypeExtension.create(fr.pikofarm.machine.spectrometer.SpectrometerMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.synthesizer.SynthesizerMenu>> SYNTHESIZER =
            MENUS.register("synthesizer", () -> IMenuTypeExtension.create(fr.pikofarm.machine.synthesizer.SynthesizerMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.module.ModuleBayMenu>> MODULE_BAY =
            MENUS.register("module_bay", () -> IMenuTypeExtension.create(fr.pikofarm.machine.module.ModuleBayMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.generator.CatalystGeneratorMenu>> CATALYST_GENERATOR =
            MENUS.register("catalyst_generator", () -> IMenuTypeExtension.create(fr.pikofarm.machine.generator.CatalystGeneratorMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.recycler.RecyclerMenu>> RECYCLER =
            MENUS.register("recycler", () -> IMenuTypeExtension.create(fr.pikofarm.machine.recycler.RecyclerMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.sequencer.SequencerMenu>> SEQUENCER =
            MENUS.register("sequencer", () -> IMenuTypeExtension.create(fr.pikofarm.machine.sequencer.SequencerMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.chamber.FusionChamberMenu>> FUSION_CHAMBER =
            MENUS.register("fusion_chamber", () -> IMenuTypeExtension.create(fr.pikofarm.machine.chamber.FusionChamberMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.fabricator.PikoFabricatorMenu>> PIKO_FABRICATOR =
            MENUS.register("piko_fabricator", () -> IMenuTypeExtension.create(fr.pikofarm.machine.fabricator.PikoFabricatorMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.pikofarm.machine.factory.UniversalFactoryMenu>> UNIVERSAL_FACTORY =
            MENUS.register("universal_factory", () -> IMenuTypeExtension.create(fr.pikofarm.machine.factory.UniversalFactoryMenu::fromNetwork));

    private FarmMenus() {}
}
