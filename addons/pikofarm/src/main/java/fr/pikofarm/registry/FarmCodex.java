package fr.pikofarm.registry;

import fr.piko.api.PikoRegistries;
import fr.piko.api.codex.CodexChapter;
import fr.pikofarm.PikoFarm;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les chapitres du Codex de PikoFarm : acte 2, apres les gadgets de Piko (70) ; le laboratoire, puis trois par lot (2 a 4), et les fermes. */
public final class FarmCodex {
    public static final DeferredRegister<CodexChapter> CHAPTERS = DeferredRegister.create(PikoRegistries.CODEX_CHAPTER_KEY, PikoFarm.MOD_ID);

    public static final DeferredHolder<CodexChapter, CodexChapter> LABORATORY =
            CHAPTERS.register("laboratory", () -> new CodexChapter(2, 75, FarmBlocks.SPECTROMETER));
    // trois chapitres
    public static final DeferredHolder<CodexChapter, CodexChapter> TIERS_MODULES =
            CHAPTERS.register("tiers_modules", () -> new CodexChapter(2, 76, FarmBlocks.MODULE_BAY));
    public static final DeferredHolder<CodexChapter, CodexChapter> RANK_TWO =
            CHAPTERS.register("rank_two", () -> new CodexChapter(2, 77, FarmBlocks.SEQUENCER));
    public static final DeferredHolder<CodexChapter, CodexChapter> CATALYSTS_RECYCLING =
            CHAPTERS.register("catalysts_recycling", () -> new CodexChapter(2, 78, FarmBlocks.CATALYST_GENERATOR));
    // la chambre (avec le plan du cube, que le tuto 3D montre aussi), les mutations, le rang III
    public static final DeferredHolder<CodexChapter, CodexChapter> FUSION_CHAMBER =
            CHAPTERS.register("fusion_chamber", () -> new CodexChapter(2, 79, FarmBlocks.FUSION_CHAMBER));
    public static final DeferredHolder<CodexChapter, CodexChapter> MUTATIONS =
            CHAPTERS.register("mutations", () -> new CodexChapter(2, 80, FarmItems.UNSTABLE_MATTER));
    public static final DeferredHolder<CodexChapter, CodexChapter> RANK_THREE =
            CHAPTERS.register("rank_three", () -> new CodexChapter(2, 81, FarmItems.QUANTUM_MODULE));
    // le rang IV et le fabricateur, le Pikoium au reacteur, l'usine universelle
    public static final DeferredHolder<CodexChapter, CodexChapter> RANK_FOUR =
            CHAPTERS.register("rank_four", () -> new CodexChapter(2, 82, FarmBlocks.PIKO_FABRICATOR));
    public static final DeferredHolder<CodexChapter, CodexChapter> PIKOIUM_REACTOR =
            CHAPTERS.register("pikoium_reactor", () -> new CodexChapter(2, 83, FarmItems.PIKOIUM_CELL));
    public static final DeferredHolder<CodexChapter, CodexChapter> UNIVERSAL_FACTORY =
            CHAPTERS.register("universal_factory", () -> new CodexChapter(2, 84, FarmBlocks.UNIVERSAL_FACTORY));
    // ce que copient les fermes de Mystical Agriculture et de Productive Bees
    public static final DeferredHolder<CodexChapter, CodexChapter> FARM_MATTERS =
            CHAPTERS.register("farm_matters", () -> new CodexChapter(2, 85, FarmBlocks.SPECTROMETER));

    private FarmCodex() {}
}
