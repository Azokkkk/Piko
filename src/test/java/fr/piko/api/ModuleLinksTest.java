package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.machine.module.MachineModule;
import fr.piko.api.machine.module.ModuleLinks;
import fr.piko.api.machine.module.ModuleView;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

/** La liaison des modules a la Oritech, sur un monde simule : faces, qualite, rallonges, plafonds, disputes et bornes. */
class ModuleLinksTest {
    private static final ResourceKey<MachineModule> SPEED = key("speed");
    private static final ResourceKey<MachineModule> SINGLE = key("single");
    private static final ResourceKey<MachineModule> LOGS_ONLY = key("logs_only");
    private static final ResourceKey<MachineModule> EXTENDER = key("extender");

    private final Map<BlockPos, ModuleView.Node> world = new HashMap<>();
    private final ModuleView view = world::get;

    private static ResourceKey<MachineModule> key(String name) {
        return ResourceKey.create(PikoRegistries.MACHINE_MODULE_KEY, PikoApi.id("test_" + name));
    }

    private void host(BlockPos pos, int quality) {
        world.put(pos, new ModuleView.Host(quality, Blocks.FURNACE.defaultBlockState()));
    }

    private void module(BlockPos pos) {
        world.put(pos, new ModuleView.Module(SPEED, new MachineModule(4, false, Optional.empty())));
    }

    private void extender(BlockPos pos) {
        world.put(pos, new ModuleView.Module(EXTENDER, new MachineModule(8, true, Optional.empty())));
    }

    /** Un module fixe a la face d'un bloc : {@code support} va du module vers ce bloc. */
    private void fixedModule(BlockPos pos, Direction support) {
        world.put(pos, new ModuleView.Module(SPEED, new MachineModule(4, false, Optional.empty()), support));
    }

    private void fixedExtender(BlockPos pos, Direction support) {
        world.put(pos, new ModuleView.Module(EXTENDER, new MachineModule(8, true, Optional.empty()), support));
    }

    @Test
    void moduleOnAnyFaceLinks() {
        host(BlockPos.ZERO, 4);
        module(BlockPos.ZERO.above());
        module(BlockPos.ZERO.west());
        ModuleLinks.Links links = ModuleLinks.scan(view, BlockPos.ZERO);
        assertEquals(List.of(BlockPos.ZERO.above(), BlockPos.ZERO.west()), links.modules());
        assertEquals(2, links.count(SPEED));
    }

    @Test
    void qualityCapsModules() {
        host(BlockPos.ZERO, 1);
        module(BlockPos.ZERO.below());
        module(BlockPos.ZERO.above());
        module(BlockPos.ZERO.north());
        assertEquals(List.of(BlockPos.ZERO.below()), ModuleLinks.scan(view, BlockPos.ZERO).modules());
    }

    @Test
    void extendersAddPlacesUpToQuality() {
        host(BlockPos.ZERO, 2);
        for (int x = 1; x <= 3; x++) {
            extender(new BlockPos(x, 0, 0));
            module(new BlockPos(x, 1, 0));
        }
        ModuleLinks.Links links = ModuleLinks.scan(view, BlockPos.ZERO);
        assertEquals(List.of(new BlockPos(1, 0, 0), new BlockPos(2, 0, 0)), links.extenders());
        assertEquals(List.of(new BlockPos(1, 1, 0), new BlockPos(2, 1, 0)), links.modules());
    }

    @Test
    void maxPerHostRespected() {
        host(BlockPos.ZERO, 4);
        world.put(BlockPos.ZERO.below(), new ModuleView.Module(SINGLE, new MachineModule(1, false, Optional.empty())));
        world.put(BlockPos.ZERO.above(), new ModuleView.Module(SINGLE, new MachineModule(1, false, Optional.empty())));
        assertEquals(List.of(BlockPos.ZERO.below()), ModuleLinks.scan(view, BlockPos.ZERO).modules());
    }

    @Test
    void incompatibleModuleSkipped() {
        host(BlockPos.ZERO, 4);
        world.put(BlockPos.ZERO.above(), new ModuleView.Module(LOGS_ONLY, new MachineModule(4, false, Optional.of(BlockTags.LOGS))));
        assertEquals(List.of(), ModuleLinks.scan(view, BlockPos.ZERO).modules());
    }

    @Test
    void modulesDoNotChain() {
        host(BlockPos.ZERO, 4);
        module(BlockPos.ZERO.above());
        module(BlockPos.ZERO.above(2));
        assertEquals(List.of(BlockPos.ZERO.above()), ModuleLinks.scan(view, BlockPos.ZERO).modules());
    }

    @Test
    void contestedModuleLinksToNeither() {
        host(BlockPos.ZERO, 4);
        module(new BlockPos(1, 0, 0));
        host(new BlockPos(2, 0, 0), 4);
        assertEquals(List.of(), ModuleLinks.scan(view, BlockPos.ZERO).modules());
        assertEquals(List.of(), ModuleLinks.scan(view, new BlockPos(2, 0, 0)).modules());
    }

    /** Deux machines empilees, le module pose sur celle du bas : il reste a elle (un bug signale du 27 novembre). */
    @Test
    void fixedModuleBetweenTwoMachinesStaysWithItsSupport() {
        host(BlockPos.ZERO, 4);
        fixedModule(BlockPos.ZERO.above(), Direction.DOWN);
        host(BlockPos.ZERO.above(2), 4);
        assertEquals(List.of(BlockPos.ZERO.above()), ModuleLinks.scan(view, BlockPos.ZERO).modules());
        assertEquals(List.of(), ModuleLinks.scan(view, BlockPos.ZERO.above(2)).modules());
        assertEquals(java.util.Set.of(BlockPos.ZERO), ModuleLinks.claimants(view, BlockPos.ZERO.above()));
        // les deux machines l'atteignent toujours : la seconde doit etre prevenue quand il change
        assertEquals(java.util.Set.of(BlockPos.ZERO, BlockPos.ZERO.above(2)), ModuleLinks.hostsReaching(view, BlockPos.ZERO.above()));
    }

    @Test
    void fixedExtenderBetweenTwoMachinesStaysWithItsSupport() {
        host(BlockPos.ZERO, 4);
        fixedExtender(new BlockPos(1, 0, 0), Direction.WEST);
        host(new BlockPos(2, 0, 0), 4);
        assertEquals(List.of(new BlockPos(1, 0, 0)), ModuleLinks.scan(view, BlockPos.ZERO).extenders());
        assertEquals(List.of(), ModuleLinks.scan(view, new BlockPos(2, 0, 0)).extenders());
    }

    /** Pose sur une rallonge fixee a la machine : le module suit la rallonge jusqu'a sa machine, meme si une autre le touche. */
    @Test
    void fixedModuleOnAFixedExtenderFollowsItToItsMachine() {
        host(BlockPos.ZERO, 4);
        fixedExtender(new BlockPos(1, 0, 0), Direction.WEST);
        fixedModule(new BlockPos(1, 1, 0), Direction.DOWN);
        host(new BlockPos(1, 2, 0), 4);
        assertEquals(List.of(new BlockPos(1, 1, 0)), ModuleLinks.scan(view, BlockPos.ZERO).modules());
        assertEquals(List.of(), ModuleLinks.scan(view, new BlockPos(1, 2, 0)).modules());
    }

    /** Fixe a autre chose qu'une machine ou une rallonge (un bloc de pierre) : la regle des disputes revient. */
    @Test
    void fixedOnSomethingElseKeepsTheDisputeRule() {
        host(BlockPos.ZERO, 4);
        fixedModule(new BlockPos(1, 0, 0), Direction.DOWN);
        host(new BlockPos(2, 0, 0), 4);
        assertEquals(List.of(), ModuleLinks.scan(view, BlockPos.ZERO).modules());
        assertEquals(List.of(), ModuleLinks.scan(view, new BlockPos(2, 0, 0)).modules());
        assertEquals(java.util.Set.of(BlockPos.ZERO, new BlockPos(2, 0, 0)), ModuleLinks.claimants(view, new BlockPos(1, 0, 0)));
    }

    /** Fixe a une machine qui ne le prend pas (plus de place) : il reste eteint, la voisine ne le prend pas non plus. */
    @Test
    void fixedModuleIsNeverTakenByTheOtherMachine() {
        host(BlockPos.ZERO, 1);
        fixedModule(BlockPos.ZERO.below(), Direction.UP);
        fixedModule(BlockPos.ZERO.above(), Direction.DOWN);
        host(BlockPos.ZERO.above(2), 4);
        assertEquals(List.of(BlockPos.ZERO.below()), ModuleLinks.scan(view, BlockPos.ZERO).modules());
        assertEquals(List.of(), ModuleLinks.scan(view, BlockPos.ZERO.above(2)).modules());
    }

    @Test
    void contestedExtenderChainLinksToNeither() {
        host(BlockPos.ZERO, 4);
        for (int x = 1; x <= 3; x++) {
            extender(new BlockPos(x, 0, 0));
        }
        host(new BlockPos(4, 0, 0), 4);
        assertEquals(List.of(), ModuleLinks.scan(view, BlockPos.ZERO).extenders());
        assertEquals(List.of(), ModuleLinks.scan(view, new BlockPos(4, 0, 0)).extenders());
    }

    @Test
    void extenderRingTerminates() {
        host(BlockPos.ZERO, 4);
        for (int x = 1; x <= 3; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 2 || z != 0) {
                    extender(new BlockPos(x, 0, z));
                }
            }
        }
        assertEquals(4, ModuleLinks.scan(view, BlockPos.ZERO).extenders().size());
    }

    @Test
    void searchIsBounded() {
        host(BlockPos.ZERO, 4);
        for (int x = 1; x <= 200; x++) {
            extender(new BlockPos(x, 0, 0));
        }
        assertEquals(4, ModuleLinks.scan(view, BlockPos.ZERO).extenders().size());
        assertTrue(ModuleLinks.hostsReaching(view, new BlockPos(200, 0, 0)).isEmpty());
        assertEquals(java.util.Set.of(BlockPos.ZERO), ModuleLinks.hostsReaching(view, BlockPos.ZERO.relative(Direction.EAST)));
    }
}
