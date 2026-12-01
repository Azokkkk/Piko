package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;

/** Les noms des unites de calcul, seuls : le numero d'un coeur ne depend pas de ce que l'ecran montre. */
class CpuNamesTest {
    /** Une unite sans monde : un coeur ou un processeur, avec ou sans nom d'enclume. */
    private static final class Unit implements CraftingCpu {
        private final BlockPos pos;
        private final boolean core;
        @Nullable
        private final Component custom;

        Unit(int x, boolean core, @Nullable Component custom) {
            this.pos = new BlockPos(x, 0, 0);
            this.core = core;
            this.custom = custom;
        }

        static Unit core(int x) {
            return new Unit(x, true, null);
        }

        static Unit processor(int x) {
            return new Unit(x, false, null);
        }

        @Override
        public BlockPos cpuPos() {
            return pos;
        }

        @Override
        public Component cpuName() {
            return Component.translatable("gui.piko.craft.cpu.processor_at", pos.getX());
        }

        @Nullable
        @Override
        public Component customName() {
            return custom;
        }

        @Override
        public boolean isCore() {
            return core;
        }

        @Override
        public long memoryCapacity() {
            return 0;
        }

        @Nullable
        @Override
        public CraftingJob job() {
            return null;
        }

        @Override
        public void start(CraftingJob job) {}

        @Override
        public void cancel(@Nullable ServerPlayer by) {}
    }

    /** La cle de traduction du nom, et son argument s'il y en a un. */
    private static String describe(Component name) {
        TranslatableContents contents = assertInstanceOf(TranslatableContents.class, name.getContents());
        return contents.getKey() + (contents.getArgs().length == 0 ? "" : " " + contents.getArgs()[0]);
    }

    private static List<String> describe(List<Component> names) {
        return names.stream().map(CpuNamesTest::describe).toList();
    }

    @Test
    void coresAreNumberedInTheOrderOfTheList() {
        List<Unit> cpus = List.of(Unit.core(1), Unit.processor(2), Unit.core(3));
        assertEquals(List.of("gui.piko.craft.cpu.core 1", "gui.piko.craft.cpu.processor_at 2", "gui.piko.craft.cpu.core 2"),
                describe(CpuNames.names(cpus)));
    }

    @Test
    void theRankIsTheOneInTheWholeListWhenSomeUnitsAreNotShown() {
        Unit frozen = Unit.core(1);
        Unit second = Unit.core(2);
        Unit processor = Unit.processor(3);
        Unit third = Unit.core(4);
        List<Unit> all = List.of(frozen, second, processor, third);
        // le chunk du coeur n°1 ne tourne plus : l'ecran ne le montre pas, mais les autres gardent leur numero
        List<Unit> shown = List.of(second, processor, third);
        assertEquals(List.of("gui.piko.craft.cpu.core 2", "gui.piko.craft.cpu.processor_at 3", "gui.piko.craft.cpu.core 3"),
                describe(CpuNames.names(shown, all)));
    }

    @Test
    void aNamedCoreStillCountsForTheRankOfTheOthers() {
        Unit named = new Unit(1, true, Component.translatable("custom.name"));
        List<Unit> all = List.of(named, Unit.core(2));
        assertEquals(List.of("custom.name", "gui.piko.craft.cpu.core 2"), describe(CpuNames.names(all, all)));
        // et il peut etre celui qu'on ne montre pas
        assertEquals(List.of("gui.piko.craft.cpu.core 2"), describe(CpuNames.names(all.subList(1, 2), all)));
    }

    @Test
    void theTwoFormsAgreeWhenEveryUnitIsShown() {
        List<Unit> cpus = List.of(Unit.core(5), Unit.core(6), Unit.processor(7), Unit.core(8));
        assertEquals(describe(CpuNames.names(cpus)), describe(CpuNames.names(cpus, cpus)));
    }

    @Test
    void aUnitMissingFromTheWholeListKeepsItsPositionName() {
        Unit stranger = Unit.core(9);
        assertEquals(List.of("gui.piko.craft.cpu.processor_at 9"), describe(CpuNames.names(List.of(stranger), List.of(Unit.core(1)))));
    }

    @Test
    void anEmptyListGivesNoName() {
        assertEquals(List.of(), CpuNames.names(List.of(), List.of()));
    }
}
