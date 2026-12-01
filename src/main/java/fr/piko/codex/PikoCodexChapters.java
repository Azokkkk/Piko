package fr.piko.codex;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.codex.CodexChapter;
import fr.piko.registry.PikoItems;
import java.util.function.Supplier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Les chapitres du Codex de Piko, dans le registre de l'API (les memes que le guide web, sauf l'autocraft : deux chapitres ici, un sur
 * le site). L'ordre va de dix en dix, dans l'ordre de la partie, pour qu'un addon puisse s'intercaler.
 */
public final class PikoCodexChapters {
    public static final DeferredRegister<CodexChapter> CHAPTERS = DeferredRegister.create(PikoRegistries.CODEX_CHAPTER_KEY, Piko.MOD_ID);

    private static int next;

    static {
        chapter("start", 1, () -> PikoItems.RAW_STELLARITE.get());
        chapter("energy", 1, () -> PikoItems.COMBUSTION_GENERATOR.get());
        chapter("pikocat", 1, () -> PikoItems.STELLAR_KIBBLE.get());
        chapter("pipes", 2, () -> PikoItems.COPPER_ITEM_PIPE.get());
        chapter("machines", 2, () -> PikoItems.CRUSHER.get());
        chapter("storage", 2, () -> PikoItems.STORAGE_CONTROLLER.get());
        chapter("autocraft", 2, () -> PikoItems.PATTERN_PROVIDER.get());
        chapter("gadgets", 2, () -> PikoItems.ANALYZER.get());
        chapter("forge", 3, () -> PikoItems.FORGE_CONTROLLER.get());
        chapter("tools", 3, () -> PikoItems.HAMMER.get());
        chapter("altar", 3, () -> PikoItems.INFUSION_ALTAR.get());
        chapter("armor", 3, () -> PikoItems.NOVA_CHESTPLATE.get());
        chapter("chemistry", 3, () -> PikoItems.ELECTROLYZER.get());
        chapter("crafting_cpu", 3, () -> PikoItems.CRAFTING_CORE.get());
        chapter("reactor", 4, () -> PikoItems.REACTOR_CONTROLLER.get());
        chapter("teleporters", 4, () -> PikoItems.TELEPORTER.get());
        chapter("stellaria", 4, () -> PikoItems.STELLAR_PORTAL_CONTROLLER.get());
        chapter("sanctuary", 4, () -> PikoItems.SANCTUARY_KEY.get());
        chapter("compat", 5, () -> Items.CRAFTING_TABLE);
    }

    private static void chapter(String id, int act, Supplier<? extends ItemLike> icon) {
        int order = next;
        next += 10;
        CHAPTERS.register(id, () -> new CodexChapter(act, order, icon));
    }

    private PikoCodexChapters() {}
}
