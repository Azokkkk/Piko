package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.energy.EnergyBuffer;
import fr.piko.api.machine.ParallelProcesses;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.item.WrenchItem;
import fr.piko.registry.PikoBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

/** Les correctifs de la relecture finale du lot A2b. */
class ReviewFixesTest {
    @Test
    void wrenchHandlesAddonMachines() {
        // un bloc d'un autre espace de noms construit sur le PikoEntityBlock de l'API : la cle le tourne et le demonte
        assertTrue(WrenchItem.handles(ResourceLocation.fromNamespaceAndPath("pikofarm", "synthesizer"), PikoBlocks.CRUSHER.get()));
        assertTrue(WrenchItem.handles(ResourceLocation.fromNamespaceAndPath("piko", "crusher"), PikoBlocks.CRUSHER.get()));
        assertFalse(WrenchItem.handles(ResourceLocation.withDefaultNamespace("stone"), Blocks.STONE));
    }

    @Test
    void poweredWithoutLitDoesNotCrash() {
        // un levier a POWERED mais pas LIT : comme un generateur d'addon sans facade allumee
        assertFalse(PoweredBlockEntity.shouldBePowered(Blocks.LEVER.defaultBlockState(), 0));
        assertTrue(PoweredBlockEntity.shouldBePowered(Blocks.LEVER.defaultBlockState(), 10));
    }

    @Test
    void restoredProgressSurvivesFirstTick() {
        ParallelProcesses<String> processes = new ParallelProcesses<>(7, 10);
        processes.setProgress(0, 6); // relu d'une sauvegarde
        EnergyBuffer energy = new EnergyBuffer(1000, 1000, 0, () -> {});
        energy.setStored(100);
        processes.tick(1, energy, new ParallelProcesses.Handler<>() {
            @Override public String find(int index) { return "x"; }
            @Override public boolean keepsProgress(String previous, String current) { return true; }
            @Override public boolean canRun(int index, String operation) { return true; }
            @Override public int ticks(int index, String operation) { return 10; }
            @Override public int cost(int index, String operation) { return 1; }
            @Override public void complete(int index, String operation) {}
        });
        assertEquals(7, processes.progress(0), "la progression relue continue au lieu de repartir de zero");
    }
}
