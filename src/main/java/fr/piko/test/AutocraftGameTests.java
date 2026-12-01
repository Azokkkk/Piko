package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.menu.GuiValue;
import fr.piko.network.CraftCancelPayload;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.CraftJobsWatchPayload;
import fr.piko.network.CraftLaunchPayload;
import fr.piko.network.CraftLaunchResultPayload;
import fr.piko.network.CraftPlanPayload;
import fr.piko.network.CraftPlanRequestPayload;
import fr.piko.network.TerminalActionPayload;
import fr.piko.network.TerminalContentsPayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.DriveStorageNetwork;
import fr.piko.storage.Pattern;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftPlan;
import fr.piko.storage.craft.CraftRateLimiter;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import fr.piko.api.text.Grouping;
import fr.piko.storage.craft.PatternHolder;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Fabrication automatique : taches, registre par monde et interception. Les tests reprennent le reseau de
 * {@link StorageGameTests} (ordinateur, cable, lecteur) ; l'unite de calcul factice se pose sur le lecteur, membre du graphe.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AutocraftGameTests {
    /** Unite de calcul factice : elle ne fait que tenir une tache (ou aucune) a une position donnee. */
    static final class StubCpu implements CraftingCpu {
        private final BlockPos pos;
        @Nullable
        private CraftingJob job;
        /** Combien de fois le reseau a dit que la memoire de la tache avait change. */
        int changes;

        private StubCpu(BlockPos pos, @Nullable CraftingJob job) {
            this.pos = pos;
            this.job = job;
        }

        /** Tache "objet <- charbon" dont l'unique operation est deja lancee : elle attend {@code amount} fois l'objet. */
        static StubCpu awaiting(BlockPos pos, Item item, int amount) {
            List<ItemStack> grid = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                grid.add(i == 0 ? new ItemStack(Items.COAL) : ItemStack.EMPTY);
            }
            CraftingPattern pattern = new CraftingPattern(grid, new ItemStack(item, amount));
            CraftingMemory memory = new CraftingMemory();
            memory.add(CraftKey.of(new ItemStack(Items.COAL)), 1);
            CraftingJob job = new CraftingJob(CraftKey.of(new ItemStack(item)), amount, memory,
                    new LinkedHashMap<>(Map.of(pattern, 1L)), null, 0);
            job.memory().takeAll(pattern.inputs());
            job.dispatched(pattern);
            return new StubCpu(pos, job);
        }

        /**
         * Tache qui attend {@code millibuckets} mB d'un liquide. Aucun motif de la phase 1 ne produit de liquide : on
         * ecrit donc l'attendu dans le NBT de la tache, puis on le relit par le codec.
         */
        static StubCpu awaitingFluid(BlockPos pos, Fluid fluid, int millibuckets) {
            CraftKey key = CraftKey.of(new FluidStack(fluid, 1));
            CraftingJob base = new CraftingJob(key, millibuckets, new CraftingMemory(), new LinkedHashMap<>(), null, 0);
            CompoundTag tag = (CompoundTag) CraftingJob.CODEC.encodeStart(NbtOps.INSTANCE, base).getOrThrow();
            CompoundTag entry = new CompoundTag();
            entry.put("key", CraftKey.CODEC.encodeStart(NbtOps.INSTANCE, key).getOrThrow());
            entry.putLong("amount", millibuckets);
            ListTag awaited = new ListTag();
            awaited.add(entry);
            tag.put("awaited", awaited);
            return new StubCpu(pos, CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
        }

        /** Unite sans tache. */
        static StubCpu idle(BlockPos pos) {
            return new StubCpu(pos, null);
        }

        @Override
        public BlockPos cpuPos() {
            return pos;
        }

        @Override
        public Component cpuName() {
            return Component.literal("stub " + pos.toShortString());
        }

        @Override
        public long memoryCapacity() {
            return 4_096;
        }

        @Nullable
        @Override
        public CraftingJob job() {
            return job;
        }

        @Override
        public void start(CraftingJob job) {
            this.job = job;
        }

        @Override
        public void cancel(@Nullable ServerPlayer by) {
            if (job != null) {
                job.stop();
            }
        }

        @Override
        public void memoryChanged() {
            changes++;
        }
    }

    /** Inscrit les unites dans cet ordre, joue le test, puis les retire toujours : le monde de test est partage. */
    static void withRegistered(GameTestHelper helper, Runnable body, StubCpu... cpus) {
        for (StubCpu cpu : cpus) {
            CraftingJobs.register(helper.getLevel(), cpu);
        }
        try {
            body.run();
        } finally {
            for (StubCpu cpu : cpus) {
                CraftingJobs.unregister(helper.getLevel(), cpu);
            }
        }
    }

    /**
     * Inscrit les unites tout de suite et les retire quand le test finit, qu'il reussisse, echoue ou depasse son delai : pour les
     * tests a sequence, ou l'unite doit rester inscrite pendant des ticks (le tirage du fournisseur tourne toutes les 10 ticks, une
     * ejection part quand la machine a fini). {@link #withRegistered} les retire des que son corps rend la main.
     */
    static void registerUntilEnd(GameTestHelper helper, StubCpu... cpus) {
        ServerLevel level = helper.getLevel();
        for (StubCpu cpu : cpus) {
            CraftingJobs.register(level, cpu);
        }
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo testInfo) {}

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
                unregister();
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                unregister();
            }

            @Override
            public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) {}

            private void unregister() {
                for (StubCpu cpu : cpus) {
                    CraftingJobs.unregister(level, cpu);
                }
            }
        });
    }

    static StorageNetwork live(GameTestHelper helper) {
        return StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE));
    }

    static CraftKey key(Item item) {
        return CraftKey.of(new ItemStack(item));
    }

    /** Un joueur qui apporte un objet attendu le donne a la tache, le reste va aux disques. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void interceptionFeedsWaitingJob(GameTestHelper helper) {
        StorageNetwork network = StorageGameTests.buildNetwork(helper);
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.DIAMOND, 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(network.isActive(), "reseau")).thenExecute(() -> withRegistered(helper, () -> {
            StorageNetwork live = live(helper);
            helper.assertTrue(live.insert(new ItemStack(Items.DIAMOND, 5), false).isEmpty(), "tout entre");
            helper.assertTrue(cpu.job().memory().get(CraftKey.of(new ItemStack(Items.DIAMOND))) == 3, "la tache prend ses 3");
            helper.assertTrue(StorageGameTests.stock(live, Items.DIAMOND) == 2, "2 vont aux disques");
            live.insertToStorage(new ItemStack(Items.DIAMOND, 4), false);
            helper.assertTrue(StorageGameTests.stock(live, Items.DIAMOND) == 6, "insertToStorage ne passe pas par les taches");
        }, cpu)).thenSucceed();
    }

    /** Simuler l'insertion ne touche pas la tache ; ce qu'elle n'attend pas va entierement aux disques. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void interceptionSimulationAndUnawaitedItems(GameTestHelper helper) {
        StorageNetwork network = StorageGameTests.buildNetwork(helper);
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.DIAMOND, 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(network.isActive(), "reseau")).thenExecute(() -> withRegistered(helper, () -> {
            StorageNetwork live = live(helper);
            helper.assertTrue(live.insert(new ItemStack(Items.DIAMOND, 5), true).isEmpty(), "la simulation accepte tout");
            helper.assertTrue(cpu.job().memory().isEmpty(), "la simulation ne donne rien a la tache");
            helper.assertTrue(cpu.job().awaited().get(key(Items.DIAMOND)) == 3, "les 3 attendus restent");
            helper.assertTrue(StorageGameTests.stock(live, Items.DIAMOND) == 0, "la simulation ne range rien");
            helper.assertTrue(live.insert(new ItemStack(Items.EMERALD, 7), false).isEmpty(), "l'inattendu entre");
            helper.assertTrue(StorageGameTests.stock(live, Items.EMERALD) == 7, "7 emeraudes aux disques");
            helper.assertTrue(cpu.job().memory().isEmpty() && cpu.job().awaited().get(key(Items.DIAMOND)) == 3, "la tache n'a rien pris");
        }, cpu)).thenSucceed();
    }

    /** Deux taches attendent le meme objet : la premiere inscrite se sert d'abord, la suivante prend le reste. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void interceptionFollowsRegistrationOrder(GameTestHelper helper) {
        StorageNetwork network = StorageGameTests.buildNetwork(helper);
        BlockPos drive = helper.absolutePos(StorageGameTests.DRIVE);
        StubCpu first = StubCpu.awaiting(drive, Items.DIAMOND, 3);
        StubCpu second = StubCpu.awaiting(drive, Items.DIAMOND, 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(network.isActive(), "reseau")).thenExecute(() -> withRegistered(helper, () -> {
            StorageNetwork live = live(helper);
            helper.assertTrue(live.insert(new ItemStack(Items.DIAMOND, 4), false).isEmpty(), "tout entre");
            helper.assertTrue(first.job().memory().get(key(Items.DIAMOND)) == 3, "la premiere prend ses 3");
            helper.assertTrue(second.job().memory().get(key(Items.DIAMOND)) == 1, "la seconde prend le reste");
            helper.assertTrue(StorageGameTests.stock(live, Items.DIAMOND) == 0, "rien n'arrive aux disques");
            helper.assertTrue(live.insert(new ItemStack(Items.DIAMOND, 4), false).isEmpty(), "tout entre encore");
            helper.assertTrue(second.job().memory().get(key(Items.DIAMOND)) == 3, "la seconde est servie");
            helper.assertTrue(StorageGameTests.stock(live, Items.DIAMOND) == 2, "2 vont aux disques");
        }, first, second)).thenSucceed();
    }

    /** Le registre ne rend que les unites du graphe qui ont une tache, dans l'ordre d'inscription ; une unite retiree disparait. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void registryListsCpusOfTheNetworkWithAJob(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        BlockPos inside = helper.absolutePos(StorageGameTests.DRIVE);
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        BlockPos outside = helper.absolutePos(new BlockPos(8, 1, 1));
        StubCpu a = StubCpu.awaiting(inside, Items.DIAMOND, 3);
        StubCpu busyOutside = StubCpu.awaiting(outside, Items.DIAMOND, 3);
        StubCpu idle = StubCpu.idle(inside);
        StubCpu b = StubCpu.awaiting(controller, Items.EMERALD, 2);
        helper.startSequence().thenExecute(() -> withRegistered(helper, () -> {
            var members = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE)).members();
            helper.assertTrue(members.contains(inside) && members.contains(controller) && !members.contains(outside), "graphe attendu");
            List<CraftingCpu> found = CraftingJobs.in(helper.getLevel(), members);
            helper.assertTrue(found.equals(List.of(a, b)), "unites du reseau avec une tache, dans l'ordre : " + found);
            CraftingJobs.register(helper.getLevel(), a);
            helper.assertTrue(CraftingJobs.in(helper.getLevel(), members).equals(List.of(a, b)), "inscrire deux fois ne duplique pas");
            CraftingJobs.unregister(helper.getLevel(), a);
            helper.assertTrue(CraftingJobs.in(helper.getLevel(), members).equals(List.of(b)), "une unite retiree n'est plus proposee");
            idle.start(CraftingJob.restitution(new CraftingMemory(), java.util.UUID.randomUUID()));
            helper.assertTrue(CraftingJobs.in(helper.getLevel(), members).equals(List.of(idle, b)), "une unite qui recoit une tache entre dans la liste");
        }, a, busyOutside, idle, b)).thenSucceed();
    }

    /** Hors ligne, rien n'est accepte : la tache ne prend rien non plus. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void offlineNetworkDoesNotFeedJobs(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        controller.getEnergy().setStored(0);
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.DIAMOND, 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertFalse(live(helper).isActive(), "sans energie le reseau est hors ligne"))
                .thenExecute(() -> withRegistered(helper, () -> {
                    StorageNetwork live = live(helper);
                    helper.assertTrue(live.insert(new ItemStack(Items.DIAMOND, 5), false).getCount() == 5, "rien n'entre hors ligne");
                    helper.assertTrue(cpu.job().memory().isEmpty(), "la tache ne prend rien hors ligne");
                    helper.assertTrue(cpu.job().awaited().get(key(Items.DIAMOND)) == 3, "les 3 attendus restent");
                }, cpu)).thenSucceed();
    }

    /** Un liquide attendu va a la tache, le reste au disque de liquides ; la simulation ne change rien. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void interceptionFeedsFluidJob(GameTestHelper helper) {
        StorageNetwork network = StorageGameTests.buildNetwork(helper);
        DiskDriveBlockEntity drive = helper.getBlockEntity(StorageGameTests.DRIVE);
        drive.disks().setStackInSlot(2, new ItemStack(PikoItems.FLUID_DISK_64.get()));
        StubCpu cpu = StubCpu.awaitingFluid(helper.absolutePos(StorageGameTests.DRIVE), Fluids.WATER, 2_500);
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(network.isActive(), "reseau")).thenExecute(() -> withRegistered(helper, () -> {
            StorageNetwork live = live(helper);
            helper.assertTrue(live.insertFluid(new FluidStack(Fluids.WATER, 4_000), true) == 4_000, "la simulation accepte tout");
            helper.assertTrue(cpu.job().memory().isEmpty() && live.fluidAmount(new FluidStack(Fluids.WATER, 1)) == 0, "la simulation ne change rien");
            helper.assertTrue(live.insertFluid(new FluidStack(Fluids.WATER, 4_000), false) == 4_000, "les 4 000 mB sont acceptes");
            helper.assertTrue(cpu.job().memory().get(water) == 2_500, "la tache prend ses 2 500 mB");
            helper.assertTrue(live.fluidAmount(new FluidStack(Fluids.WATER, 1)) == 1_500, "1 500 mB vont au disque");
            helper.assertTrue(live.insertFluidToStorage(new FluidStack(Fluids.WATER, 1_000), false) == 1_000, "rangement direct accepte");
            helper.assertTrue(cpu.job().memory().get(water) == 2_500 && live.fluidAmount(new FluidStack(Fluids.WATER, 1)) == 2_500,
                    "insertFluidToStorage ne passe pas par les taches");
        }, cpu)).thenSucceed();
    }

    // --- Lancement et reservation : processeur en (1,1,2), contre le cable ; energie a 0, les taches ne progressent pas ---

    private static final BlockPos PROCESSOR = new BlockPos(1, 1, 2);

    /** Reseau actif et processeur sans energie : la tache ne fait que garder sa reservation. */
    private static CraftingProcessorBlockEntity networkWithProcessor(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        processor.getEnergy().setStored(0);
        return processor;
    }

    /** Le lancement retire les ingredients du stock : un exportateur ne peut plus les prendre. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void launchReservesIngredients(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.amount() == 4 && job.target().equals(key(Items.STICK)), "la tache porte la cible et la quantite");
            helper.assertTrue(job.memory().get(key(Items.OAK_LOG)) == 1 && job.memory().view().size() == 1, "la memoire contient la buche");
            helper.assertTrue(job.steps().size() == 2, "deux etapes : planches puis batons");
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_LOG) == 0, "le stock n'a plus la buche");
            helper.assertTrue(network.extract(new ItemStack(Items.OAK_LOG), 64, false).isEmpty(), "un exportateur ne peut plus la prendre");
            helper.assertTrue(job.memory().get(key(Items.OAK_LOG)) == 1, "la tache garde sa buche");
        }).thenSucceed();
    }

    /** Le stock a change entre le plan et le lancement : refus, rien ne bouge. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void launchRefusedWhenStockGone(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertTrue(CraftingService.plan(helper.getLevel(), network, key(Items.STICK), 4).ok(), "le plan est complet");
            helper.assertTrue(network.extract(new ItemStack(Items.OAK_LOG), 1, false).getCount() == 1, "quelqu'un prend la buche");
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.MISSING, "le lancement recalcule et refuse : " + launch.status());
            helper.assertTrue(processor.isIdle(), "l'unite reste libre");
            network.insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_LOG) == 1, "la buche remise est la seule du stock");
        }).thenSucceed();
    }

    /** Une tache trop grosse pour 4 096 unites est refusee ; une unite occupee refuse une deuxieme tache. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void busyOrSmallCpuRefuses(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.OAK_LOG, 1_000), false).isEmpty(), "1 000 buches en stock");
            BlockPos cpu = helper.absolutePos(PROCESSOR);
            Launch big = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4_000, null, null);
            helper.assertTrue(big.status() == Status.NO_CPU, "6 500 unites ne tiennent pas dans 4 096 : " + big.status());
            // la memoire, comme toute quantite d'un message du serveur, a ses milliers groupes
            helper.assertTrue(big.message().getString().contains(Grouping.grouped(6_500)), "le message dit la memoire necessaire : " + big.message().getString());
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_LOG) == 1_000, "un refus ne retire rien");
            Launch fits = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 2_000, null, null);
            helper.assertTrue(fits.status() == Status.STARTED, "3 250 unites tiennent : " + fits.status() + " " + fits.message().getString());
            helper.assertTrue(!processor.isIdle(), "l'unite porte la tache");
            Launch second = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(second.status() == Status.NO_CPU, "l'unite occupee refuse : " + second.status());
            Launch named = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, cpu, null);
            helper.assertTrue(named.status() == Status.NO_CPU, "l'unite demandee par sa position est occupee : " + named.status());
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_LOG) == 750, "seuls les 250 de la premiere tache sont retires");
        }).thenSucceed();
    }

    /** Un retrait incomplet pendant la reservation : tout ce qui a deja ete retire est rendu, rien ne tombe, rien ne bouge. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void launchRollsBackWhenExtractionIsShort(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork real = live(helper);
            real.insert(new ItemStack(Items.OAK_PLANKS, 2), false);
            real.insert(new ItemStack(Items.OAK_LOG), false);
            // le stock "change" entre le plan et le retrait : la buche, retiree en second, n'est plus la
            StorageNetwork flaky = new DriveStorageNetwork(helper.getLevel(), helper.getBlockEntity(StorageGameTests.CONTROLLER),
                    StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE))) {
                @Override
                public ItemStack extract(ItemStack template, int amount, boolean simulate) {
                    return template.is(Items.OAK_LOG) ? ItemStack.EMPTY : super.extract(template, amount, simulate);
                }
            };
            var totals = CraftingService.plan(helper.getLevel(), flaky, key(Items.STICK), 8).totals();
            helper.assertTrue(totals.get(key(Items.OAK_PLANKS)).fromStock() == 2 && totals.get(key(Items.OAK_LOG)).fromStock() == 1,
                    "le plan prend 2 planches puis 1 buche dans le stock : " + totals);
            Launch launch = CraftingService.launch(helper.getLevel(), flaky, key(Items.STICK), 8, null, null);
            helper.assertTrue(launch.status() == Status.STOCK_CHANGED, "retrait incomplet : " + launch.status());
            helper.assertTrue(processor.isIdle(), "l'unite reste libre");
            helper.assertTrue(StorageGameTests.stock(real, Items.OAK_PLANKS) == 2, "les 2 planches retirees sont rendues");
            helper.assertTrue(StorageGameTests.stock(real, Items.OAK_LOG) == 1, "la buche n'a pas bouge");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Le processeur n'est dans le registre que tant qu'il est charge : casse, il n'y est plus (le registre retient son monde). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void processorLeavesRegistryWhenBroken(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            var members = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE)).members();
            network.insert(new ItemStack(Items.OAK_LOG), false);
            // l'unite est demandee par sa position : une unite libre a cette position est trouvee
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, helper.absolutePos(PROCESSOR), null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
            helper.assertTrue(CraftingJobs.in(helper.getLevel(), members).equals(List.of(processor)), "le processeur charge est inscrit");
            helper.setBlock(PROCESSOR, Blocks.AIR);
            helper.assertTrue(CraftingJobs.in(helper.getLevel(), members).isEmpty(), "le processeur casse est retire du registre");
        }).thenSucceed();
    }

    // --- Execution : l'assembleur du processeur, la tache qu'il fait avancer et la fin de tache ---

    /** 1 buche -> 4 batons, en chaine, par l'unite de calcul du processeur : tout ce qui reste est range, la tache disparait. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void processorCompletesChain(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle(), "la tache n'est pas finie")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 4, "4 batons ranges : " + StorageGameTests.stock(network, Items.STICK));
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_PLANKS) == 2, "2 planches restent");
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_LOG) == 0, "la buche est utilisee");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Deux processeurs qui portent les memes motifs travaillent ensemble pour une seule tache. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void twoProcessorsShareOneJob(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity first = StorageGameTests.processor(helper);
        BlockPos secondPos = new BlockPos(1, 1, 0);
        helper.setBlock(secondPos, PikoBlocks.CRAFTING_PROCESSOR.get());
        CraftingProcessorBlockEntity second = helper.getBlockEntity(secondPos);
        second.getEnergy().setStored(20_000);
        second.guiItems().setStackInSlot(0, StorageGameTests.pattern(helper, Map.of(0, Items.OAK_LOG)));
        second.guiItems().setStackInSlot(1, StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS)));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.OAK_LOG, 8), false).isEmpty(), "8 buches en stock");
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 64, helper.absolutePos(PROCESSOR), null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
            helper.assertTrue(second.isIdle(), "le second processeur n'a pas de tache : il ne fait qu'executer");
        }).thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(PROCESSOR).getValue(MachineBlock.LIT)
                && helper.getBlockState(secondPos).getValue(MachineBlock.LIT), "les deux assembleurs ne travaillent pas encore ensemble"))
                .thenWaitUntil(() -> {
                    helper.assertTrue(StorageGameTests.stock(live(helper), Items.STICK) == 64, "64 batons : " + StorageGameTests.stock(live(helper), Items.STICK));
                    helper.assertTrue(first.isIdle(), "la tache est finie");
                }).thenExecute(() -> {
                    helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 0, "les 8 buches sont utilisees");
                    helper.assertTrue(second.isIdle(), "le second processeur reste sans tache");
                }).thenSucceed();
    }

    /** Sauvegarde et rechargement en pleine tache : elle reprend a l'identique. Le reseau n'a pas d'energie a donner au processeur vide. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void jobSurvivesSaveAndLoad(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        StorageGameTests.withoutNetworkEnergy(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
        }).thenWaitUntil(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.reason() != null, "la tache attend une raison");
            helper.assertTrue(job.reason().getContents() instanceof TranslatableContents contents
                    && contents.getKey().equals("gui.piko.craft.reason.no_energy"), "sans energie : " + job.reason().getString());
        }).thenExecute(() -> {
            CraftingJob before = processor.job();
            Map<CraftKey, Long> memory = new LinkedHashMap<>(before.memory().view());
            Map<Pattern, Long> steps = new LinkedHashMap<>(before.steps());
            Map<CraftKey, Long> awaited = new LinkedHashMap<>(before.awaited());
            helper.assertTrue(memory.get(key(Items.OAK_LOG)) == 1 && steps.size() == 2, "la tache garde sa buche et ses deux etapes");
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = processor.saveWithoutMetadata(registries);
            processor.loadWithComponents(tag, registries);
            CraftingJob after = processor.job();
            helper.assertTrue(after != null && after != before, "la tache est relue, pas conservee telle quelle");
            helper.assertTrue(after.memory().view().equals(memory), "meme memoire : " + after.memory().view());
            helper.assertTrue(after.steps().equals(steps) && List.copyOf(after.steps().keySet()).equals(List.copyOf(steps.keySet())), "memes etapes, dans l'ordre");
            helper.assertTrue(after.awaited().equals(awaited) && after.amount() == 4 && key(Items.STICK).equals(after.target()), "meme cible et memes attendus");
            helper.assertTrue(after.state() == CraftingJob.State.WAITING, "la tache est toujours en attente");
            processor.getEnergy().setStored(20_000);
        }).thenWaitUntil(() -> helper.assertTrue(StorageGameTests.stock(live(helper), Items.STICK) == 4 && processor.isIdle(), "la tache reprend et se termine"))
                .thenSucceed();
    }

    /**
     * Rechargement en pleine fabrication : l'operation des batons (planches en cases 0 et 3) est dans l'assembleur. Si la grille
     * revenait sans ses cases vides, les 2 planches se retrouveraient en cases 0 et 1 et feraient une plaque de pression.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void assemblerOperationSurvivesSaveAndLoad(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
        }).thenWaitUntil(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.awaited().containsKey(key(Items.STICK)), "l'operation des batons n'est pas partie");
            helper.assertTrue(processor.guiValue(GuiValue.PROGRESS) > 0, "l'assembleur n'a pas commence les batons");
        }).thenExecute(() -> {
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = processor.saveWithoutMetadata(registries);
            processor.loadWithComponents(tag, registries);
            helper.assertTrue(processor.guiValue(GuiValue.PROGRESS) > 0, "l'operation en cours est relue avec son avancement");
        }).thenWaitUntil(() -> {
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_PRESSURE_PLATE) == 0, "une plaque de pression est apparue : la grille a change de forme");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.STICK) == 4 && processor.isIdle(), "la tache reprend et se termine");
        }).thenExecute(() -> {
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_PRESSURE_PLATE) == 0, "aucune plaque de pression");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_PLANKS) == 2, "les 2 planches de reste");
        }).thenSucceed();
    }

    /** Le stockage est plein a la fin : rien ne tombe ni ne se perd, la tache passe en restitution avec sa memoire. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void fullStorageSendsFinishedJobToRestitution(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
            // la buche est reservee : les disques se remplissent de pierre jusqu'au dernier objet
            for (long free = network.capacity() - network.used(); free > 0; free -= 64) {
                network.insert(new ItemStack(Items.COBBLESTONE, (int) Math.min(64, free)), false);
            }
            helper.assertTrue(network.used() == network.capacity(), "les disques sont pleins");
        }).thenWaitUntil(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.state() == CraftingJob.State.RESTITUTION, "la tache n'est pas en restitution");
        }).thenExecute(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job.memory().get(key(Items.STICK)) == 4 && job.memory().get(key(Items.OAK_PLANKS)) == 2
                    && job.memory().view().size() == 2, "la memoire garde les 4 batons et les 2 planches : " + job.memory().view());
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.STICK) == 0, "rien n'est entre dans les disques");
            helper.assertTrue(!processor.isIdle(), "l'unite garde sa tache de restitution");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    // --- Annulation, restitution et casse : un objet reserve n'est jamais perdu ni duplique ---

    /** Une buche en stock, puis 4 batons demandes : la buche est reservee (energie a 0, la tache la garde). */
    static CraftingJob launchSticks(GameTestHelper helper, CraftingProcessorBlockEntity processor) {
        StorageNetwork network = live(helper);
        network.insert(new ItemStack(Items.OAK_LOG), false);
        Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
        helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
        helper.assertTrue(StorageGameTests.stock(network, Items.OAK_LOG) == 0, "la buche est reservee");
        return processor.job();
    }

    /** Retire les deux disques du lecteur : le stockage n'a plus de place. Les donnees suivent l'identifiant, on les remet apres. */
    static List<ItemStack> removeDisks(GameTestHelper helper) {
        DiskDriveBlockEntity drive = helper.getBlockEntity(StorageGameTests.DRIVE);
        List<ItemStack> disks = new ArrayList<>(List.of(drive.disks().getStackInSlot(0), drive.disks().getStackInSlot(1)));
        drive.disks().setStackInSlot(0, ItemStack.EMPTY);
        drive.disks().setStackInSlot(1, ItemStack.EMPTY);
        return disks;
    }

    static void putDisksBack(GameTestHelper helper, List<ItemStack> disks) {
        DiskDriveBlockEntity drive = helper.getBlockEntity(StorageGameTests.DRIVE);
        drive.disks().setStackInSlot(0, disks.get(0));
        drive.disks().setStackInSlot(1, disks.get(1));
    }

    /** Un joueur factice, un par test (le monde de test est partage et les tests tournent ensemble). */
    static ServerPlayer fakePlayer(GameTestHelper helper, String name, GameType mode) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(mode);
        return player;
    }

    static ServerPlayer survivalWithPickaxe(GameTestHelper helper, String name) {
        ServerPlayer player = fakePlayer(helper, name, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        return player;
    }

    /** Les objets processeur tombes dans la zone du test. */
    private static List<ItemEntity> processorItems(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), e -> e.getItem().is(PikoItems.CRAFTING_PROCESSOR.get()));
    }

    static List<ItemEntity> itemsOf(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), e -> e.getItem().is(item));
    }

    private static CraftingMemory.Contents oneLog() {
        return new CraftingMemory.Contents(List.of(new CraftingMemory.Contents.Entry(key(Items.OAK_LOG), 1)));
    }

    /** Annuler rend tout de suite la memoire au stockage : l'unite est libre, rien ne tombe. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cancelReturnsEverything(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            processor.cancel(null);
            helper.assertTrue(processor.isIdle(), "la memoire est rendue tout de suite, l'unite est libre");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 1, "la buche est revenue au stock");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Disques pleins (ici absents) : la memoire reste, la tache passe en restitution, et se vide quand la place revient. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void cancelWithFullDisksRestitutes(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        List<ItemStack> disks = new ArrayList<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            disks.addAll(removeDisks(helper));
            processor.cancel(null);
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.state() == CraftingJob.State.RESTITUTION, "la tache passe en restitution");
            helper.assertTrue(job.memory().get(key(Items.OAK_LOG)) == 1 && job.memory().view().size() == 1, "elle garde la buche : " + job.memory().view());
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenIdle(25).thenExecute(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.state() == CraftingJob.State.RESTITUTION && job.memory().get(key(Items.OAK_LOG)) == 1,
                    "sans place, la memoire reste gardee apres un essai");
            putDisksBack(helper, disks);
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle() && StorageGameTests.stock(live(helper), Items.OAK_LOG) == 1,
                "la place est revenue : la memoire doit se vider")).thenSucceed();
    }

    /** Annuler pendant qu'une operation tourne : ce que l'assembleur rend va au stockage, la tache annulee n'intercepte rien. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void cancelledJobOutputGoesToStorage(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), live(helper), key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
        }).thenWaitUntil(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.awaited().containsKey(key(Items.OAK_PLANKS)), "l'operation des planches n'est pas partie");
            helper.assertTrue(processor.guiValue(GuiValue.PROGRESS) > 0, "l'assembleur n'a pas commence");
        }).thenExecute(() -> {
            processor.cancel(null);
            helper.assertTrue(processor.isIdle(), "la memoire etait vide : l'unite est libre");
        }).thenWaitUntil(() -> helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_PLANKS) == 4,
                "les 4 planches de l'operation en cours vont au stockage : " + StorageGameTests.stock(live(helper), Items.OAK_PLANKS)))
                .thenExecute(() -> {
                    helper.assertTrue(processor.isIdle(), "rien n'a relance la tache");
                    helper.assertEntityNotPresent(EntityType.ITEM);
                }).thenSucceed();
    }

    /** Une tache arretee n'attend plus rien : ce qui entre dans le reseau va aux disques, pas a sa memoire. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stoppedJobDoesNotIntercept(GameTestHelper helper) {
        StorageNetwork network = StorageGameTests.buildNetwork(helper);
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.DIAMOND, 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(network.isActive(), "reseau")).thenExecute(() -> withRegistered(helper, () -> {
            cpu.cancel(null);
            StorageNetwork live = live(helper);
            helper.assertTrue(live.insert(new ItemStack(Items.DIAMOND, 3), false).isEmpty(), "tout entre");
            helper.assertTrue(cpu.job().memory().isEmpty(), "la tache arretee ne prend rien");
            helper.assertTrue(StorageGameTests.stock(live, Items.DIAMOND) == 3, "les 3 diamants vont aux disques");
            helper.assertTrue(cpu.changes == 0, "la memoire n'a pas change");
        }, cpu)).thenSucceed();
    }

    /** Un ancien processeur a une liste "queue" : elle n'est plus lue, et n'est plus jamais ecrite. */
    @GameTest(template = "empty")
    public static void oldQueueIsIgnored(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = processor.saveWithoutMetadata(registries);
        CraftingPattern sticks = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS))
                .get(PikoDataComponents.CRAFTING_PATTERN.get());
        CompoundTag entry = new CompoundTag();
        entry.put("pattern", CraftingPattern.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), sticks).getOrThrow());
        entry.putInt("remaining", 3);
        ListTag queue = new ListTag();
        queue.add(entry);
        tag.put("queue", queue);
        processor.loadWithComponents(tag, registries);
        helper.assertTrue(processor.job() == null, "l'ancienne file ne devient pas une tache");
        helper.assertTrue(processor.heldPatterns().size() == 2, "les motifs sont toujours la");
        helper.assertTrue(!processor.saveWithoutMetadata(registries).contains("queue"), "la file est effacee a la sauvegarde");
        helper.succeed();
    }

    /**
     * Une tache qui ne s'encode pas (ici un motif sans resultat) ne fait pas perdre sa memoire : le bloc ecrit a la place une tache de
     * restitution qui la porte, et le chargement la rend au reseau.
     */
    @GameTest(template = "empty")
    public static void unencodableJobIsSavedAsRestitution(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        var registries = helper.getLevel().registryAccess();
        CompoundTag clean = processor.saveWithoutMetadata(registries);
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i == 0 ? new ItemStack(Items.OAK_LOG) : ItemStack.EMPTY);
        }
        CraftingPattern broken = new CraftingPattern(grid, ItemStack.EMPTY);
        CraftingMemory memory = new CraftingMemory();
        memory.add(key(Items.OAK_LOG), 3);
        processor.start(new CraftingJob(key(Items.STICK), 4, memory, new LinkedHashMap<>(Map.of(broken, 1L)), null, 0));
        try {
            CompoundTag saved = processor.saveWithoutMetadata(registries);
            helper.assertTrue(saved.contains("job"), "la tache est ecrite malgre tout");
            CraftingJob written = CraftingJob.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved.get("job")).getOrThrow();
            helper.assertTrue(written.state() == CraftingJob.State.RESTITUTION && written.target() == null && written.steps().isEmpty(),
                    "c'est une tache de restitution : " + written.state());
            helper.assertTrue(written.memory().get(key(Items.OAK_LOG)) == 3 && written.memory().view().size() == 1, "elle porte les 3 buches");
            processor.loadWithComponents(saved, registries);
            helper.assertTrue(processor.job() != null && processor.job().state() == CraftingJob.State.RESTITUTION
                    && processor.job().memory().get(key(Items.OAK_LOG)) == 3, "rechargee, l'unite rend les 3 buches");
        } finally {
            processor.loadWithComponents(clean, registries); // le bloc du test ne garde aucune tache
        }
        helper.succeed();
    }

    /**
     * Un joueur en survie casse le processeur avec une pioche, disques absents : la memoire ne peut pas etre versee, elle part
     * dans l'objet du butin. Repose, le bloc la rend dans son reseau.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void brokenProcessorKeepsMemoryInItem(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = survivalWithPickaxe(helper, "piko_casse_survie");
        List<ItemStack> disks = new ArrayList<>();
        CraftingProcessorBlockEntity[] placed = new CraftingProcessorBlockEntity[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            disks.addAll(removeDisks(helper));
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            helper.assertTrue(helper.getBlockState(PROCESSOR).isAir(), "le bloc a disparu");
            List<ItemEntity> items = processorItems(helper);
            helper.assertTrue(items.size() == 1, "un seul objet processeur tombe : " + items.size());
            ItemStack stack = items.getFirst().getItem().copy();
            items.getFirst().discard();
            helper.assertTrue(oneLog().equals(stack.get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la buche : "
                    + stack.get(PikoDataComponents.CRAFTING_MEMORY.get()));
            helper.assertTrue(itemsOf(helper, Items.OAK_LOG).isEmpty(), "aucune buche en vrac : la memoire n'est que dans l'objet");
            putDisksBack(helper, disks);
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 0, "rien n'a ete verse : la buche n'est que dans l'objet");
            helper.setBlock(PROCESSOR, PikoBlocks.CRAFTING_PROCESSOR.get());
            placed[0] = helper.getBlockEntity(PROCESSOR);
            placed[0].applyComponentsFromItemStack(stack);
            helper.assertTrue(placed[0].job() != null && placed[0].job().state() == CraftingJob.State.RESTITUTION, "le bloc repose demarre en restitution");
        }).thenWaitUntil(() -> helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 1 && placed[0].isIdle(),
                "la memoire doit se vider dans le reseau")).thenSucceed();
    }

    /** En creatif aucun butin ne tombe : c'est le bloc qui fait tomber l'objet, avec la memoire, comme une boite de Shulker. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void creativeBreakDropsMemory(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_casse_creatif", GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            removeDisks(helper); // sinon la memoire est versee et rien ne tombe
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            List<ItemEntity> items = processorItems(helper);
            helper.assertTrue(items.size() == 1, "un seul objet processeur tombe : " + items.size());
            helper.assertTrue(oneLog().equals(items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la buche");
            helper.assertTrue(itemsOf(helper, Items.OAK_LOG).isEmpty(), "aucune buche en vrac");
        }).thenSucceed();
    }

    /** Casse sans joueur : le butin est calcule avant le retrait du bloc, il garde toute la memoire et rien n'est verse. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void destroyBlockKeepsMemoryOnce(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            helper.assertTrue(helper.getLevel().destroyBlock(helper.absolutePos(PROCESSOR), true), "le bloc est detruit");
            List<ItemEntity> items = processorItems(helper);
            helper.assertTrue(items.size() == 1, "un seul objet processeur tombe : " + items.size());
            helper.assertTrue(oneLog().equals(items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la buche");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 0, "rien n'est verse : pas de double");
            helper.assertTrue(itemsOf(helper, Items.OAK_LOG).isEmpty(), "aucune buche en vrac");
        }).thenSucceed();
    }

    /** Un joueur casse le processeur avec une pioche et le stockage a de la place : la memoire y est versee, l'objet n'en porte plus. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void brokenProcessorPoursMemoryWhenThereIsRoom(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = survivalWithPickaxe(helper, "piko_casse_place");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 1, "la buche est revenue au stockage");
            List<ItemEntity> items = processorItems(helper);
            helper.assertTrue(items.size() == 1 && items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get()) == null,
                    "l'objet processeur ne porte plus de memoire : pas de double");
            helper.assertTrue(itemsOf(helper, Items.OAK_LOG).isEmpty(), "aucune buche en vrac");
        }).thenSucceed();
    }

    /** Sans le bon outil le butin ne tombe pas : c'est le bloc qui fait tomber l'objet, une seule fois, avec la memoire. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void breakWithoutToolDropsMemoryOnce(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_casse_sans_outil", GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        List<ItemStack> disks = new ArrayList<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            disks.addAll(removeDisks(helper));
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            List<ItemEntity> items = processorItems(helper);
            helper.assertTrue(items.size() == 1, "un seul objet processeur tombe : " + items.size());
            helper.assertTrue(oneLog().equals(items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la buche");
            helper.assertTrue(itemsOf(helper, Items.OAK_LOG).isEmpty(), "aucune buche en vrac");
            putDisksBack(helper, disks);
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 0, "rien n'est verse");
        }).thenSucceed();
    }

    /** Si les blocs ne laissent aucun butin (regle doTileDrops), la memoire tombe quand meme : l'objet est lache par le bloc. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void breakWithBlockDropsOffStillDropsMemory(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = survivalWithPickaxe(helper, "piko_casse_sans_butin");
        List<ItemStack> disks = new ArrayList<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            disks.addAll(removeDisks(helper));
            // la regle est celle du monde de test, partage : on la coupe le temps de la casse, sans rendre la main au serveur
            GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
            rule.set(false, helper.getLevel().getServer());
            try {
                helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            } finally {
                rule.set(true, helper.getLevel().getServer());
            }
            List<ItemEntity> items = processorItems(helper);
            helper.assertTrue(items.size() == 1, "un seul objet processeur tombe : " + items.size());
            helper.assertTrue(oneLog().equals(items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la buche");
            putDisksBack(helper, disks);
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 0, "rien n'est verse");
        }).thenSucceed();
    }

    /** Coupe (ou remet) la regle doTileDrops le temps de {@code body}, sans rendre la main au serveur ; l'ancienne valeur revient toujours. */
    static void withBlockDrops(GameTestHelper helper, boolean value, Runnable body) {
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean before = rule.get();
        rule.set(value, helper.getLevel().getServer());
        try {
            body.run();
        } finally {
            rule.set(before, helper.getLevel().getServer());
        }
    }

    /** Demonte le bloc a la cle (accroupi + clic droit) : la table de butin d'abord, puis la casse sans butin. */
    private static void wrenchDismantle(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        ItemStack wrench = new ItemStack(PikoItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        player.setShiftKeyDown(true);
        try {
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            InteractionResult result = wrench.getItem().useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, wrench, hit));
            helper.assertTrue(result == InteractionResult.CONSUME, "la cle demonte le bloc : " + result);
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    /** Un seul objet processeur tombe, avec la memoire ; rien n'est verse dans le stockage ni lache en vrac. */
    private static void assertMemoryDroppedOnce(GameTestHelper helper) {
        List<ItemEntity> items = processorItems(helper);
        helper.assertTrue(items.size() == 1, "un seul objet processeur tombe : " + items.size());
        helper.assertTrue(oneLog().equals(items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la buche");
        helper.assertTrue(itemsOf(helper, Items.OAK_LOG).isEmpty(), "aucune buche en vrac");
        helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 0, "rien n'est verse dans le stockage");
    }

    /** Demonte a la cle avec doTileDrops coupee : le butin ne tombe pas, la memoire non plus si le bloc ne la fait pas tomber. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wrenchWithBlockDropsOffStillDropsMemory(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_cle_sans_butin", GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            withBlockDrops(helper, false, () -> wrenchDismantle(helper, player, helper.absolutePos(PROCESSOR)));
            helper.assertTrue(helper.getBlockState(PROCESSOR).isAir(), "le bloc a disparu");
            assertMemoryDroppedOnce(helper);
        }).thenSucceed();
    }

    /** Meme demontage, regle active : le butin porte deja la memoire, le bloc ne la fait pas tomber une seconde fois. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wrenchWithBlockDropsOnDropsMemoryOnce(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_cle_avec_butin", GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            withBlockDrops(helper, true, () -> wrenchDismantle(helper, player, helper.absolutePos(PROCESSOR)));
            assertMemoryDroppedOnce(helper);
        }).thenSucceed();
    }

    /** Casse sans joueur (explosion, machine d'un autre mod : meme chemin) avec doTileDrops coupee : la memoire tombe quand meme. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void destroyBlockWithBlockDropsOffStillDropsMemory(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            withBlockDrops(helper, false, () -> helper.assertTrue(helper.getLevel().destroyBlock(helper.absolutePos(PROCESSOR), true), "le bloc est detruit"));
            assertMemoryDroppedOnce(helper);
        }).thenSucceed();
    }

    /** Le butin du processeur ne depend pas de l'explosion (une explosion enorme ne le fait pas disparaitre) et garde la memoire. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void processorLootSurvivesAnyExplosion(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            LootParams.Builder params = new LootParams.Builder(helper.getLevel())
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(PROCESSOR)))
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withParameter(LootContextParams.BLOCK_ENTITY, processor)
                    .withParameter(LootContextParams.EXPLOSION_RADIUS, 1.0e9f);
            List<ItemStack> drops = helper.getBlockState(PROCESSOR).getDrops(params);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(PikoItems.CRAFTING_PROCESSOR.get()), "le processeur tombe toujours : " + drops);
            helper.assertTrue(oneLog().equals(drops.getFirst().get(PikoDataComponents.CRAFTING_MEMORY.get())), "avec sa memoire");
        }).thenSucceed();
    }

    /**
     * Un processeur renomme a l'enclume porte ce nom dans les ecrans de plan et de taches (comme un CPU d'AE2), le garde au
     * rechargement et le rend dans son butin. Sans nom, il s'appelle par sa position.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void namedProcessorKeepsItsName(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.assertTrue(processor.cpuName().getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("gui.piko.craft.cpu.processor"), "sans nom : la position");
        ItemStack named = new ItemStack(PikoItems.CRAFTING_PROCESSOR.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Atelier"));
        processor.applyComponentsFromItemStack(named);
        helper.assertTrue(processor.cpuName().getString().equals("Atelier"), "le nom donne : " + processor.cpuName().getString());
        var registries = helper.getLevel().registryAccess();
        processor.loadWithComponents(processor.saveWithoutMetadata(registries), registries);
        helper.assertTrue(processor.cpuName().getString().equals("Atelier"), "le nom survit au rechargement : " + processor.cpuName().getString());
        LootParams.Builder params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(PROCESSOR)))
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .withParameter(LootContextParams.BLOCK_ENTITY, processor);
        List<ItemStack> drops = helper.getBlockState(PROCESSOR).getDrops(params);
        Component dropped = drops.isEmpty() ? null : drops.getFirst().get(DataComponents.CUSTOM_NAME);
        helper.assertTrue(dropped != null && dropped.getString().equals("Atelier"), "le butin garde le nom : " + drops);
        helper.succeed();
    }

    /**
     * Test de caracterisation du NBT du processeur : un processeur nomme, prioritaire et en pleine tache s'ecrit avec ces cles, ni
     * plus ni moins, et un processeur neuf qui relit ce NBT retrouve le meme nom, la meme priorite et la meme tache. Les cles sont
     * celles des mondes existants : la logique commune des unites de calcul ne doit pas les changer.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void processorTagKeysAreStable(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            ItemStack named = new ItemStack(PikoItems.CRAFTING_PROCESSOR.get());
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Atelier"));
            processor.applyComponentsFromItemStack(named);
            processor.setPriority(3);
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = processor.saveWithoutMetadata(registries);
            Set<String> expected = Set.of("energy", "patterns", "priority", "CustomName", "job", "assembler", "output", "progress");
            helper.assertTrue(tag.getAllKeys().equals(expected), "les cles du NBT : " + tag.getAllKeys());
            CraftingProcessorBlockEntity fresh = new CraftingProcessorBlockEntity(processor.getBlockPos(), processor.getBlockState());
            fresh.setLevel(helper.getLevel());
            fresh.loadWithComponents(tag, registries);
            helper.assertTrue(fresh.cpuName().getString().equals("Atelier"), "meme nom : " + fresh.cpuName().getString());
            helper.assertTrue(fresh.patternPriority() == 3, "meme priorite : " + fresh.patternPriority());
            CraftingJob before = processor.job();
            CraftingJob after = fresh.job();
            helper.assertTrue(after != null && after != before, "la tache est relue : " + after);
            helper.assertTrue(after.memory().view().equals(before.memory().view()) && !after.memory().isEmpty(), "meme memoire : " + after.memory().view());
            helper.assertTrue(after.steps().equals(before.steps()) && List.copyOf(after.steps().keySet()).equals(List.copyOf(before.steps().keySet())),
                    "memes etapes, dans l'ordre");
            helper.assertTrue(after.amount() == 4 && key(Items.STICK).equals(after.target()), "meme cible");
        }).thenSucceed();
    }

    /** L'objet porte la memoire dans son composant et non dans le NBT du bloc : la tache ne le suit pas deux fois. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void savedItemCarriesMemoryOnlyAsComponent(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticks(helper, processor);
            ItemStack stack = new ItemStack(PikoItems.CRAFTING_PROCESSOR.get());
            processor.saveToItem(stack, helper.getLevel().registryAccess());
            helper.assertTrue(oneLog().equals(stack.get(PikoDataComponents.CRAFTING_MEMORY.get())), "le composant garde la memoire");
            CustomData data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
            helper.assertTrue(data != null && !data.contains("job"), "le NBT du bloc n'a pas la tache");
        }).thenSucceed();
    }

    /** Un joueur casse le processeur en pleine fabrication : l'operation de l'assembleur retourne au stockage, rien ne tombe. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void brokenProcessorPoursAssemblerToStorage(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        ServerPlayer player = survivalWithPickaxe(helper, "piko_casse_assembleur");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), live(helper), key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
        }).thenWaitUntil(() -> {
            helper.assertTrue(processor.job() != null && processor.job().memory().isEmpty(), "la buche n'est pas encore partie chez l'assembleur");
            helper.assertTrue(processor.guiValue(GuiValue.PROGRESS) > 0, "l'assembleur n'a pas commence");
        }).thenExecute(() -> {
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 1, "la buche de l'operation est rendue au stockage");
            helper.assertTrue(itemsOf(helper, Items.OAK_LOG).isEmpty(), "aucune buche en vrac");
            List<ItemEntity> items = processorItems(helper);
            helper.assertTrue(items.size() == 1 && items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get()) == null,
                    "l'objet processeur ne porte pas de memoire (elle etait vide)");
        }).thenSucceed();
    }

    /** Pareil, mais le stockage est plein : la buche de l'assembleur est dans la machine, elle tombe avec les motifs. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void brokenProcessorDropsAssemblerWhenFull(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        ServerPlayer player = survivalWithPickaxe(helper, "piko_casse_assembleur_plein");
        List<ItemStack> disks = new ArrayList<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), live(helper), key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
        }).thenWaitUntil(() -> {
            helper.assertTrue(processor.job() != null && processor.job().memory().isEmpty(), "la buche n'est pas encore partie chez l'assembleur");
            helper.assertTrue(processor.guiValue(GuiValue.PROGRESS) > 0, "l'assembleur n'a pas commence");
        }).thenExecute(() -> {
            disks.addAll(removeDisks(helper));
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            List<ItemEntity> logs = itemsOf(helper, Items.OAK_LOG);
            helper.assertTrue(logs.size() == 1 && logs.getFirst().getItem().getCount() == 1, "la buche tombe, une seule fois : " + logs.size());
            putDisksBack(helper, disks);
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 0, "elle n'est pas aussi dans le stockage");
        }).thenSucceed();
    }

    /**
     * Casse en pleine fabrication : le tampon de l'assembleur (des resultats) passe par l'interception, comme au fil de l'eau. La
     * tache d'un autre processeur qui attend ces objets les recoit, ils ne vont pas aux disques derriere elle.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void brokenProcessorBufferFeedsWaitingJobs(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        ServerPlayer player = survivalWithPickaxe(helper, "piko_casse_tampon");
        StubCpu waiting = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.DIAMOND, 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> withRegistered(helper, () -> {
            // 3 diamants dans le tampon de l'assembleur, ecrits dans le NBT du bloc ; la casse suit dans le meme tick
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = processor.saveWithoutMetadata(registries);
            ListTag output = new ListTag();
            output.add(ItemStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), new ItemStack(Items.DIAMOND, 3)).getOrThrow());
            tag.put("output", output);
            processor.loadWithComponents(tag, registries);
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            helper.assertTrue(waiting.job().memory().get(key(Items.DIAMOND)) == 3, "la tache qui les attend recoit les 3 diamants : " + waiting.job().memory().view());
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.DIAMOND) == 0, "rien n'est alle aux disques derriere elle");
            helper.assertTrue(itemsOf(helper, Items.DIAMOND).isEmpty(), "rien ne tombe");
        }, waiting)).thenSucceed();
    }

    /** La liste des joueurs du serveur n'offre aucun moyen d'y inscrire un joueur factice : on passe par sa table par identifiant. */
    @SuppressWarnings("unchecked")
    private static Map<UUID, ServerPlayer> onlinePlayers(GameTestHelper helper) {
        try {
            Field field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            return (Map<UUID, ServerPlayer>) field.get(helper.getLevel().getServer().getPlayerList());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("la table des joueurs du serveur n'est pas lisible", e);
        }
    }

    /** Casser le processeur arrete la tache : le joueur qui l'avait lancee (s'il est en ligne) en est prevenu, comme a l'annulation. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void breakingTheProcessorTellsTheLauncher(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer breaker = survivalWithPickaxe(helper, "piko_casse_previent");
        List<Component> received = new ArrayList<>();
        UUID id = UUID.nameUUIDFromBytes("piko_lanceur_en_ligne".getBytes());
        FakePlayer launcher = new FakePlayer(helper.getLevel(), new GameProfile(id, "piko_lanceur_en_ligne")) {
            @Override
            public void sendSystemMessage(Component message) {
                received.add(message);
            }
        };
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), live(helper), key(Items.STICK), 4, null, id);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
            Map<UUID, ServerPlayer> online = onlinePlayers(helper);
            online.put(id, launcher);
            try {
                helper.assertTrue(breaker.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            } finally {
                online.remove(id);
            }
            helper.assertTrue(received.size() == 1, "le lanceur recoit un message : " + received);
            helper.assertTrue(received.getFirst().getContents() instanceof TranslatableContents contents
                            && contents.getKey().equals("message.piko.craft.cancelled") && contents.getArgs().length == 3
                            && ((Component) contents.getArgs()[0]).getString().equals("4") && ((Component) contents.getArgs()[2]).getString().equals("piko_casse_previent"),
                    "c'est le message d'annulation, avec le nom de celui qui casse : " + received.getFirst());
        }).thenSucceed();
    }

    /** Le lanceur n'est pas en ligne : casser le processeur marche sans rien envoyer (aucune erreur). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void breakingTheProcessorWithAnOfflineLauncherIsFine(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer breaker = survivalWithPickaxe(helper, "piko_casse_hors_ligne");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            Launch launch = CraftingService.launch(helper.getLevel(), live(helper), key(Items.STICK), 4, null, UUID.nameUUIDFromBytes("piko_lanceur_parti".getBytes()));
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status());
            helper.assertTrue(processor.job() != null, "la tache tourne");
            helper.assertTrue(breaker.gameMode.destroyBlock(helper.absolutePos(PROCESSOR)), "le bloc est casse");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 1, "la memoire est rendue au stockage");
        }).thenSucceed();
    }

    /** Un retrait qui leve une exception en pleine reservation : ce qui avait ete retire retourne au stockage, puis l'erreur remonte. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void reservationFailureGivesBackWhatWasTaken(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork real = live(helper);
            real.insert(new ItemStack(Items.OAK_PLANKS, 2), false);
            real.insert(new ItemStack(Items.OAK_LOG), false);
            // la buche, retiree en second, fait echouer le retrait
            StorageNetwork exploding = new DriveStorageNetwork(helper.getLevel(), helper.getBlockEntity(StorageGameTests.CONTROLLER),
                    StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE))) {
                @Override
                public ItemStack extract(ItemStack template, int amount, boolean simulate) {
                    if (template.is(Items.OAK_LOG)) {
                        throw new IllegalStateException("retrait en panne");
                    }
                    return super.extract(template, amount, simulate);
                }
            };
            boolean thrown = false;
            try {
                CraftingService.launch(helper.getLevel(), exploding, key(Items.STICK), 8, null, null);
            } catch (IllegalStateException expected) {
                thrown = true;
            }
            helper.assertTrue(thrown, "l'erreur remonte");
            helper.assertTrue(processor.isIdle(), "l'unite reste libre");
            helper.assertTrue(StorageGameTests.stock(real, Items.OAK_PLANKS) == 2, "les 2 planches retirees sont rendues");
            helper.assertTrue(StorageGameTests.stock(real, Items.OAK_LOG) == 1, "la buche n'a pas bouge");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Ce que le reseau donne a une tache est signale a son unite (pour qu'elle le sauvegarde) ; une simulation ne signale rien. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void interceptionTellsTheCpuItsMemoryChanged(GameTestHelper helper) {
        StorageNetwork network = StorageGameTests.buildNetwork(helper);
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.DIAMOND, 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(network.isActive(), "reseau")).thenExecute(() -> withRegistered(helper, () -> {
            StorageNetwork live = live(helper);
            live.insert(new ItemStack(Items.DIAMOND, 2), true);
            helper.assertTrue(cpu.changes == 0, "une simulation ne signale rien");
            live.insert(new ItemStack(Items.EMERALD, 2), false);
            helper.assertTrue(cpu.changes == 0, "ce que la tache n'attend pas ne signale rien");
            live.insert(new ItemStack(Items.DIAMOND, 2), false);
            helper.assertTrue(cpu.changes == 1, "un vrai apport est signale : " + cpu.changes);
            live.insertToStorage(new ItemStack(Items.DIAMOND, 1), false);
            helper.assertTrue(cpu.changes == 1, "le rangement direct ne passe pas par la tache");
        }, cpu)).thenSucceed();
    }

    /** Quand un monde se decharge (le gestionnaire de l'evenement de NeoForge), on en vide le registre ; un autre monde n'est pas touche. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void registryClearsOneLevelOnly(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        // le monde du test est partage avec d'autres tests en cours : on vide le Nether, jamais lui
        Level nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "le Nether est charge");
        BlockPos pos = helper.absolutePos(StorageGameTests.DRIVE);
        StubCpu here = StubCpu.awaiting(pos, Items.DIAMOND, 3);
        StubCpu there = StubCpu.awaiting(pos, Items.EMERALD, 2);
        CraftingJobs.register(helper.getLevel(), here);
        CraftingJobs.register(nether, there);
        try {
            helper.assertTrue(CraftingJobs.in(nether, java.util.Set.of(pos)).equals(List.of(there)), "l'unite est inscrite dans le Nether");
            // le gestionnaire est appele a la main : poster l'evenement sur le bus global atteindrait aussi les autres mods du serveur de test
            CraftingJobs.onLevelUnload(new LevelEvent.Unload(nether));
            helper.assertTrue(CraftingJobs.in(nether, java.util.Set.of(pos)).isEmpty(), "le registre du Nether est vide");
            helper.assertTrue(CraftingJobs.in(helper.getLevel(), java.util.Set.of(pos)).equals(List.of(here)), "celui du monde du test est intact");
        } finally {
            CraftingJobs.unregister(helper.getLevel(), here);
            CraftingJobs.unregister(nether, there);
        }
        helper.succeed();
    }

    // --- Terminal : lancement, plan et annulation depuis le menu (le meme code que les paquets) ---

    static TerminalMenu terminalMenu(GameTestHelper helper, ServerPlayer player) {
        return new TerminalMenu(1, player.getInventory(), helper.absolutePos(StorageGameTests.CONTROLLER));
    }

    /**
     * Les quatre paquets de fabrication (plan, lancement, suivi des taches, annulation), et le clic dans la grille, passent par
     * {@link TerminalMenu#openFor} : un joueur
     * trop loin du terminal pose, qui n'a plus le menu ouvert, ou dont le terminal sans fil s'est vide, n'obtient ni plan ni lancement, ne
     * suit ni n'annule rien, et n'use pas sa cadence. Revenu pres du terminal, le menu ouvert, les memes paquets passent.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void craftPayloadsNeedAValidTerminal(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        BlockPos terminalPos = CraftingTerminalGameTests.CRAFT_TERMINAL;
        helper.setBlock(terminalPos, PikoBlocks.TERMINAL.get());
        ServerPlayer player = fakePlayer(helper, "piko_paquets_terminal_valide", GameType.SURVIVAL);
        CraftRateLimiter.forget(player.getUUID());
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 14.5));
        player.moveTo(near.x, near.y, near.z);
        TerminalMenu menu = new TerminalMenu(7, player.getInventory(), helper.absolutePos(terminalPos));
        player.containerMenu = menu;
        CraftKey sticks = key(Items.STICK);
        BlockPos cpu = helper.absolutePos(new BlockPos(1, 1, 2));
        Runnable planLaunchWatch = () -> {
            CraftPlanRequestPayload.apply(player, new CraftPlanRequestPayload(7, sticks, 4));
            CraftLaunchPayload.apply(player, new CraftLaunchPayload(7, sticks, 4, Optional.empty()));
            CraftJobsWatchPayload.apply(player, new CraftJobsWatchPayload(7, true));
        };
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertTrue(menu.stillValid(player), "a 2 blocs, le menu est valide");

            // trop loin : le vanilla fermerait le menu au tick du joueur, mais un paquet traite avant ne doit rien faire
            player.moveTo(far.x, far.y, far.z);
            helper.assertFalse(menu.stillValid(player), "a plus de 8 blocs, le menu n'est plus valide");
            helper.assertTrue(TerminalMenu.openFor(player, 7) == null, "openFor le refuse");
            planLaunchWatch.run();
            helper.assertTrue(processor.job() == null && !menu.watchingJobs(), "trop loin : ni lancement, ni suivi des taches");
            // le clic dans la grille passe par la meme garde : trop loin, aucun objet ne sort du reseau
            TerminalActionPayload.apply(player, new TerminalActionPayload(7, TerminalMenu.EXTRACT_STACK, new ItemStack(Items.OAK_LOG)));
            helper.assertTrue(menu.getCarried().isEmpty() && live(helper).extract(new ItemStack(Items.OAK_LOG), 64, true).getCount() == 1,
                    "trop loin : le clic dans la grille ne sort rien");

            // revenu, mais le menu n'est plus celui ouvert
            player.moveTo(near.x, near.y, near.z);
            player.containerMenu = player.inventoryMenu;
            planLaunchWatch.run();
            helper.assertTrue(processor.job() == null && !menu.watchingJobs(), "menu ferme : ni lancement, ni suivi des taches");

            // les paquets refuses n'ont pas use la cadence : un plan direct passe encore
            helper.assertTrue(menu.requestPlan(sticks, 4) != null, "les paquets refuses n'ont pas use la cadence du plan");
        }).thenIdle(CraftRateLimiter.COOLDOWN_TICKS).thenExecute(() -> {
            // le menu de nouveau ouvert, a 2 blocs : les memes paquets passent
            player.containerMenu = menu;
            planLaunchWatch.run();
            helper.assertTrue(menu.requestPlan(sticks, 4) == null, "le paquet de plan a ete accepte : la cadence est usee");
            helper.assertTrue(processor.job() != null && processor.job().amount() == 4, "le lancement est parti (la cadence du lancement etait libre)");
            helper.assertTrue(menu.watchingJobs(), "l'ecran des taches est suivi");

            // l'annulation : refusee trop loin, puis menu ferme, puis acceptee
            player.moveTo(far.x, far.y, far.z);
            CraftCancelPayload.apply(player, new CraftCancelPayload(7, cpu));
            helper.assertTrue(processor.job().state() != CraftingJob.State.RESTITUTION, "trop loin : la tache continue");
            player.moveTo(near.x, near.y, near.z);
            player.containerMenu = player.inventoryMenu;
            CraftCancelPayload.apply(player, new CraftCancelPayload(7, cpu));
            CraftJobsWatchPayload.apply(player, new CraftJobsWatchPayload(7, false));
            helper.assertTrue(processor.job().state() != CraftingJob.State.RESTITUTION && menu.watchingJobs(),
                    "menu ferme : la tache continue, le suivi aussi");
            player.containerMenu = menu;
            CraftCancelPayload.apply(player, new CraftCancelPayload(7, cpu));
            helper.assertTrue(processor.job() == null || processor.job().state() == CraftingJob.State.RESTITUTION, "a 2 blocs, le menu ouvert : la tache est annulee");
        }).thenSucceed();
    }

    /**
     * Un terminal sans fil vide (0 FE) : {@code stillValid} est faux, et ses paquets de plan et de lancement ne font rien ; charge, ils
     * passent. Le joueur est a portee de l'ordinateur central : seule l'energie change.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void emptyWirelessTerminalPayloadsAreIgnored(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_paquets_sans_fil_vide", GameType.SURVIVAL);
        CraftRateLimiter.forget(player.getUUID());
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_TERMINAL.get());
        terminal.set(PikoDataComponents.ENERGY.get(), 0);
        terminal.set(PikoDataComponents.WIRELESS_LINK.get(),
                net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(StorageGameTests.CONTROLLER)));
        player.setItemInHand(InteractionHand.MAIN_HAND, terminal);
        TerminalMenu menu = new TerminalMenu(9, player.getInventory(), helper.absolutePos(StorageGameTests.CONTROLLER), InteractionHand.MAIN_HAND);
        player.containerMenu = menu;
        CraftKey sticks = key(Items.STICK);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertFalse(menu.stillValid(player), "vide, le terminal sans fil n'est plus valide");
            CraftPlanRequestPayload.apply(player, new CraftPlanRequestPayload(9, sticks, 4));
            CraftLaunchPayload.apply(player, new CraftLaunchPayload(9, sticks, 4, Optional.empty()));
            helper.assertTrue(processor.job() == null, "vide : rien n'est lance");
            // recharge : le menu redevient valide, et la cadence est intacte
            player.getItemInHand(InteractionHand.MAIN_HAND).set(PikoDataComponents.ENERGY.get(), 1_000);
            helper.assertTrue(menu.stillValid(player), "charge, il l'est de nouveau");
            CraftLaunchPayload.apply(player, new CraftLaunchPayload(9, sticks, 4, Optional.empty()));
            helper.assertTrue(processor.job() != null, "charge : le lancement part, la cadence n'avait pas ete usee");
        }).thenSucceed();
    }

    /** Terminal sans fil relie a l'ordinateur : une fabrication lancee depuis son menu va jusqu'au bout. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void wirelessTerminalLaunchesCraft(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_sans_fil_fabrique", GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_TERMINAL.get());
        terminal.set(PikoDataComponents.ENERGY.get(), 1_000);
        terminal.set(PikoDataComponents.WIRELESS_LINK.get(),
                net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(StorageGameTests.CONTROLLER)));
        player.setItemInHand(InteractionHand.MAIN_HAND, terminal);
        TerminalMenu menu = new TerminalMenu(1, player.getInventory(), helper.absolutePos(StorageGameTests.CONTROLLER), InteractionHand.MAIN_HAND);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertTrue(menu.stillValid(player), "a portee et charge : le terminal s'ouvre");
            Launch launch = menu.launchCraft(new ItemStack(Items.STICK), 4, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
        }).thenWaitUntil(() -> helper.assertTrue(StorageGameTests.stock(live(helper), Items.STICK) == 4, "4 batons ranges"))
                .thenSucceed();
    }

    /** Ctrl + Maj + clic : 16 fabrications, soit 16 fois les 4 batons que donne le motif. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void ctrlShiftClickLaunchesSixteen(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_ctrl_maj", GameType.SURVIVAL));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(live(helper).insert(new ItemStack(Items.OAK_LOG, 8), false).isEmpty(), "8 buches en stock");
            menu.handleAction(TerminalMenu.CRAFT_MANY, new ItemStack(Items.STICK));
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.amount() == 64, "16 fois 4 batons : " + (job == null ? "aucune tache" : job.amount()));
            helper.assertTrue(job.target().equals(key(Items.STICK)), "la tache fabrique des batons");
        }).thenSucceed();
    }

    /** Sans buche, le lancement est refuse et l'unite reste libre ; le message dit combien de buches manquent, les milliers groupes. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void missingIngredientsLaunchNothing(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_manque", GameType.SURVIVAL));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            Launch launch = menu.launchCraft(new ItemStack(Items.STICK), 8, null);
            helper.assertTrue(launch.status() == Status.MISSING, "il manque la buche : " + launch.status());
            helper.assertTrue(processor.isIdle(), "rien n'est lance s'il manque des ingredients");
            // 8 000 batons = 1 000 buches : « 1 000 × », pas « 1000 × »
            String missing = CraftingService.launch(helper.getLevel(), live(helper), key(Items.STICK), 8_000, null, null).message().getString();
            helper.assertTrue(missing.contains(Grouping.grouped(1_000) + " × "), "le message groupe la quantite qui manque : " + missing);
        }).thenSucceed();
    }

    /** Une demande de plan par 10 ticks, et une quantite toujours dans [1, 1 000 000]. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void planRequestIsThrottledAndClamped(GameTestHelper helper) {
        networkWithProcessor(helper);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_plan", GameType.SURVIVAL));
        long[] firstRequestTick = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            firstRequestTick[0] = helper.getLevel().getGameTime();
            CraftPlanPayload first = menu.requestPlan(new ItemStack(Items.STICK), -5);
            helper.assertTrue(first != null && first.amount() == 1, "une quantite negative devient 1");
            helper.assertTrue(menu.requestPlan(new ItemStack(Items.STICK), 4) == null, "la seconde demande du meme tick est ignoree");
        }).thenIdle(10).thenExecute(() -> {
            helper.assertTrue(helper.getLevel().getGameTime() - firstRequestTick[0] >= 10, "au moins 10 ticks se sont ecoules");
            CraftPlanPayload big = menu.requestPlan(new ItemStack(Items.STICK), Long.MAX_VALUE);
            helper.assertTrue(big != null && big.amount() == 1_000_000, "une quantite enorme est bornee a un million");
            helper.assertTrue(menu.requestPlan(new ItemStack(Items.STICK), 4) == null, "et la demande suivante attend de nouveau");
        }).thenSucceed();
    }

    /** La cle de traduction d'un message, ou son texte s'il n'en a pas. */
    static String messageKey(Component message) {
        return message.getContents() instanceof TranslatableContents contents ? contents.getKey() : message.getString();
    }

    /**
     * Un lancement par 10 ticks et par joueur, quel que soit le menu (le terminal sans fil se rouvre en un clic) : le second est
     * refuse avant tout plan, l'unite n'a recu qu'une tache. Un refus ne compte pas : 10 ticks apres le lancement accepte, un
     * lancement passe de nouveau.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void launchesAreRateLimitedPerPlayer(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_cadence_lancement", GameType.SURVIVAL);
        ItemStack stick = new ItemStack(Items.STICK);
        long[] accepted = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG, 2), false);
            accepted[0] = helper.getLevel().getGameTime();
            Launch first = terminalMenu(helper, player).launchCraft(stick, 4, null);
            helper.assertTrue(first.status() == Status.STARTED, "le premier lancement passe : " + first.status());
            CraftingJob job = processor.job();
            Launch second = terminalMenu(helper, player).launchCraft(stick, 4, null);
            helper.assertTrue(second.status() != Status.STARTED && messageKey(second.message()).equals("gui.piko.craft.too_fast"),
                    "le second du meme tick est refuse pour sa cadence : " + second.status() + " " + messageKey(second.message()));
            helper.assertTrue(second.plan() == null, "refuse avant tout calcul de plan");
            helper.assertTrue(processor.job() == job, "l'unite n'a recu qu'une tache");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.OAK_LOG) == 1, "une seule reservation : la seconde buche est au stock");
            processor.cancel(null); // l'unite est libre : un refus ne peut venir que de la cadence
            helper.assertTrue(processor.isIdle(), "l'unite est libre");
        }).thenIdle(5).thenExecute(() -> {
            helper.assertTrue(helper.getLevel().getGameTime() - accepted[0] < 10, "moins de 10 ticks se sont ecoules");
            Launch early = terminalMenu(helper, player).launchCraft(stick, 4, null);
            helper.assertTrue(messageKey(early.message()).equals("gui.piko.craft.too_fast"), "toujours refuse a mi-chemin : " + early.status());
        }).thenIdle(5).thenExecute(() -> {
            helper.assertTrue(helper.getLevel().getGameTime() - accepted[0] >= 10, "10 ticks apres le lancement accepte (le refus ne compte pas)");
            Launch later = terminalMenu(helper, player).launchCraft(stick, 4, null);
            helper.assertTrue(later.status() == Status.STARTED, "un lancement passe de nouveau : " + later.status() + " " + messageKey(later.message()));
            helper.assertTrue(processor.job() != null, "l'unite porte la nouvelle tache");
        }).thenSucceed();
    }

    /**
     * La deconnexion d'un joueur efface ses deux budgets. Le gestionnaire est appele a la main : poster l'evenement sur le bus
     * global atteindrait aussi les autres mods du serveur de test.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void logoutClearsTheRateBudgets(GameTestHelper helper) {
        networkWithProcessor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_cadence_deconnexion", GameType.SURVIVAL);
        TerminalMenu menu = terminalMenu(helper, player);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG, 2), false); // une buche pour la tache, une pour le plan d'apres
            helper.assertTrue(menu.requestPlan(new ItemStack(Items.STICK), 4) != null, "le plan est calcule");
            helper.assertTrue(menu.launchCraft(new ItemStack(Items.STICK), 4, null).status() == Status.STARTED, "le lancement passe");
            helper.assertTrue(menu.requestPlan(new ItemStack(Items.STICK), 4) == null, "le second plan du meme tick est refuse");
            helper.assertTrue(messageKey(menu.launchCraft(new ItemStack(Items.STICK), 4, null).message()).equals("gui.piko.craft.too_fast"),
                    "le second lancement du meme tick est refuse");
            CraftRateLimiter.onLogout(new PlayerEvent.PlayerLoggedOutEvent(player));
            helper.assertTrue(menu.requestPlan(new ItemStack(Items.STICK), 4) != null, "apres la deconnexion, le plan passe de nouveau");
            // l'unite est occupee par la premiere tache : le refus n'est plus celui de la cadence
            Launch again = menu.launchCraft(new ItemStack(Items.STICK), 4, null);
            helper.assertTrue(again.status() == Status.NO_CPU, "apres la deconnexion, le lancement est juge sur le fond : " + again.status());
        }).thenSucceed();
    }

    /** Ctrl + Maj + clic passe par la meme cadence : le second du meme tick ne lance rien, meme sur une unite libre. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void craftManyIsRateLimitedToo(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_cadence_ctrl_maj", GameType.SURVIVAL));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(live(helper).insert(new ItemStack(Items.OAK_LOG, 8), false).isEmpty(), "8 buches en stock");
            menu.handleAction(TerminalMenu.CRAFT_MANY, new ItemStack(Items.STICK));
            helper.assertTrue(processor.job() != null && processor.job().amount() == 64, "le premier lance 16 fois 4 batons");
            processor.cancel(null);
            helper.assertTrue(processor.isIdle(), "l'unite est libre");
            menu.handleAction(TerminalMenu.CRAFT_MANY, new ItemStack(Items.STICK));
            helper.assertTrue(processor.isIdle(), "le second du meme tick est refuse : rien n'est lance");
        }).thenSucceed();
    }

    /** Calculer puis Lancer, meme dans le meme tick : le plan et le lancement ont chacun leur cadence. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void planRequestDoesNotUseTheLaunchBudget(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_plan_puis_lance", GameType.SURVIVAL));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertTrue(menu.requestPlan(new ItemStack(Items.STICK), 4) != null, "le plan est calcule");
            Launch launch = menu.launchCraft(new ItemStack(Items.STICK), 4, null);
            helper.assertTrue(launch.status() == Status.STARTED, "le lancement du meme tick passe : " + launch.status() + " " + messageKey(launch.message()));
            helper.assertTrue(processor.job() != null, "l'unite porte la tache");
            // et l'autre sens : un lancement ne prend rien a la cadence des plans
            helper.assertTrue(menu.requestPlan(new ItemStack(Items.STICK), 4) == null, "la seconde demande de plan du meme tick reste refusee");
        }).thenSucceed();
    }

    /** Annuler ou lancer sur une position qui n'est pas une unite du reseau ne fait rien : seules les unites du reseau comptent. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cancelIgnoresForeignCpu(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithProcessor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_annule", GameType.SURVIVAL);
        TerminalMenu menu = terminalMenu(helper, player);
        BlockPos foreign = helper.absolutePos(new BlockPos(2, 1, 3));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_LOG, 2), false);
            Launch first = menu.launchCraft(new ItemStack(Items.STICK), 4, null);
            helper.assertTrue(first.status() == Status.STARTED, "la fabrication demarre : " + first.status());
            helper.assertFalse(menu.cancelCraft(foreign), "aucune unite du reseau a cette position");
            helper.assertTrue(processor.job() != null, "la tache est intacte");
            // un autre joueur : la cadence des lancements est par joueur, et le premier vient de lancer dans ce tick
            Launch elsewhere = terminalMenu(helper, fakePlayer(helper, "piko_annule_bis", GameType.SURVIVAL)).launchCraft(new ItemStack(Items.STICK), 4, foreign);
            helper.assertTrue(elsewhere.status() == Status.NO_CPU, "pas d'unite du reseau a cette position : " + elsewhere.status());
            helper.assertTrue(menu.cancelCraft(helper.absolutePos(PROCESSOR)), "l'unite du reseau annule");
            helper.assertTrue(processor.isIdle(), "la tache est annulee, sa memoire rendue");
        }).thenSucceed();
    }

    /** Encode puis relit une valeur par son codec, comme le fait le reseau, et verifie que rien ne reste dans le tampon. */
    static <T> T wire(GameTestHelper helper, StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            codec.encode(buf, value);
            T decoded = codec.decode(buf);
            helper.assertTrue(buf.readableBytes() == 0, "le paquet est relu en entier");
            return decoded;
        } finally {
            buf.release();
        }
    }

    /** Les paquets de plan et de taches se relisent a l'identique, les paquets du client aussi, et une liste trop longue est coupee. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void craftPayloadsSurviveTheWire(GameTestHelper helper) {
        networkWithProcessor(helper);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_fil", GameType.SURVIVAL));
        BlockPos processorPos = helper.absolutePos(PROCESSOR);
        ItemStack stick = new ItemStack(Items.STICK);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertTrue(menu.launchCraft(stick, 4, null).status() == Status.STARTED, "la fabrication demarre");
            // la buche est reservee : le plan d'une seconde fabrication la reclame comme manque
            CraftPlan plan = CraftingService.plan(helper.getLevel(), network, key(Items.STICK), 4);
            CraftPlanPayload planned = wire(helper, CraftPlanPayload.STREAM_CODEC,
                    CraftPlanPayload.of(5, CraftKey.of(new ItemStack(Items.STICK, 9)), 4, plan, network.cpus()));
            helper.assertTrue(planned.containerId() == 5 && planned.amount() == 4 && planned.target().equals(key(Items.STICK)),
                    "la cible est la cle des batons, sans le nombre de la pile");
            helper.assertTrue(planned.operations() == plan.operations() && planned.energy() == plan.energy() && planned.memory() == plan.memory()
                    && !planned.tooComplex(), "les totaux du plan");
            helper.assertTrue(planned.lines().size() == 3, "buche, planches, batons : " + planned.lines().size());
            helper.assertTrue(planned.lines().getFirst().key().equals(key(Items.OAK_LOG)) && planned.lines().getFirst().missing() == 1
                    && planned.lines().getFirst().toCraft() == 0, "les manques d'abord");
            helper.assertTrue(planned.lines().stream().skip(1).allMatch(line -> line.missing() == 0 && line.toCraft() > 0), "puis ce qui est a fabriquer");
            helper.assertTrue(planned.cpus().size() == 1 && planned.cpus().getFirst().pos().equals(processorPos) && !planned.cpus().getFirst().idle()
                    && planned.cpus().getFirst().capacity() == CraftingProcessorBlockEntity.MEMORY, "l'unite du reseau, occupee");

            CraftJobsPayload running = wire(helper, CraftJobsPayload.STREAM_CODEC, menu.jobs());
            helper.assertTrue(running.jobs().size() == 1, "une ligne par unite");
            CraftJobsPayload.Job job = running.jobs().getFirst();
            helper.assertTrue(job.pos().equals(processorPos) && job.state() == CraftJobsPayload.STATE_RUNNING && job.product().equals(Optional.of(key(Items.STICK)))
                    && job.amount() == 4 && job.done() == 0 && job.total() == 2 && job.reason().getString().isEmpty(), "la tache vient de demarrer");
            helper.assertTrue(job.capacity() == CraftingProcessorBlockEntity.MEMORY && job.used() == 1 && job.coprocessors() == 0 && job.health() == 0,
                    "l'unite : sa memoire, la buche qu'elle occupe, pas de coprocesseur, en regle");
            helper.assertTrue(job.memory().size() == 1 && job.memory().getFirst().key().equals(key(Items.OAK_LOG)) && job.memory().getFirst().amount() == 1,
                    "la buche reservee");
            helper.assertTrue(job.awaited().isEmpty(), "rien n'est encore attendu");
            helper.assertTrue(job.upcoming().size() == 2 && job.upcoming().get(0).key().equals(key(Items.OAK_PLANKS)) && job.upcoming().get(0).amount() == 4
                    && job.upcoming().get(1).key().equals(key(Items.STICK)) && job.upcoming().get(1).amount() == 4, "4 planches puis 4 batons a venir");

            menu.cancelCraft(processorPos);
            CraftJobsPayload.Job idle = wire(helper, CraftJobsPayload.STREAM_CODEC, menu.jobs()).jobs().getFirst();
            helper.assertTrue(idle.state() == CraftJobsPayload.STATE_IDLE && idle.product().isEmpty() && idle.memory().isEmpty(), "l'unite est libre");
            // une restitution n'a pas de cible : pas de produit, mais sa memoire se lit, liquides compris
            CraftingMemory leftovers = new CraftingMemory();
            leftovers.add(key(Items.COAL), 3);
            leftovers.add(CraftKey.of(new FluidStack(Fluids.WATER, 1)), 250);
            StubCpu giving = StubCpu.idle(processorPos);
            giving.start(CraftingJob.restitution(leftovers, java.util.UUID.randomUUID()));
            CraftJobsPayload.Job returning = wire(helper, CraftJobsPayload.STREAM_CODEC, CraftJobsPayload.of(1, List.of(giving), 0)).jobs().getFirst();
            helper.assertTrue(returning.state() == CraftJobsPayload.STATE_RESTITUTION && returning.product().isEmpty(), "restitution sans produit");
            helper.assertTrue(returning.memory().equals(List.of(new CraftJobsPayload.Amount(key(Items.COAL), 3),
                    new CraftJobsPayload.Amount(CraftKey.of(new FluidStack(Fluids.WATER, 1)), 250))), "sa memoire : " + returning.memory());

            // client -> serveur
            CraftLaunchPayload launch = wire(helper, CraftLaunchPayload.STREAM_CODEC, new CraftLaunchPayload(7, key(Items.STICK), -5, Optional.of(processorPos)));
            helper.assertTrue(launch.containerId() == 7 && launch.target().equals(key(Items.STICK)) && launch.amount() == -5
                    && launch.cpu().equals(Optional.of(processorPos)), "lancement sur une unite");
            helper.assertTrue(wire(helper, CraftLaunchPayload.STREAM_CODEC, new CraftLaunchPayload(7, key(Items.STICK), Long.MAX_VALUE, Optional.empty()))
                    .cpu().isEmpty(), "lancement automatique");
            CraftPlanRequestPayload request = wire(helper, CraftPlanRequestPayload.STREAM_CODEC, new CraftPlanRequestPayload(3, key(Items.STICK), 1_000_000));
            helper.assertTrue(request.containerId() == 3 && request.target().equals(key(Items.STICK)) && request.amount() == 1_000_000, "demande de plan");
            helper.assertTrue(wire(helper, CraftJobsWatchPayload.STREAM_CODEC, new CraftJobsWatchPayload(2, true)).watching(), "surveillance");
            helper.assertTrue(wire(helper, CraftCancelPayload.STREAM_CODEC, new CraftCancelPayload(2, processorPos)).cpu().equals(processorPos), "annulation");
            CraftLaunchResultPayload result = wire(helper, CraftLaunchResultPayload.STREAM_CODEC,
                    new CraftLaunchResultPayload(4, true, Component.translatable("gui.piko.craft.started", 4, "x")));
            helper.assertTrue(result.containerId() == 4 && result.started() && result.message().getString().equals(
                    Component.translatable("gui.piko.craft.started", 4, "x").getString()), "issue du lancement");

            // des listes trop longues : coupees avant l'envoi, jamais une erreur d'encodage
            List<CraftJobsPayload.Amount> manyAmounts = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                manyAmounts.add(new CraftJobsPayload.Amount(key(Items.STICK), i));
            }
            List<CraftJobsPayload.Job> manyJobs = new ArrayList<>();
            for (int i = 0; i < 70; i++) {
                manyJobs.add(new CraftJobsPayload.Job(processorPos, Component.empty(), 4_096, 0, 0, 0, CraftJobsPayload.STATE_IDLE, Component.empty(),
                        Optional.empty(), 0, 0, 0, 0, manyAmounts, manyAmounts, manyAmounts));
            }
            CraftJobsPayload jobs = wire(helper, CraftJobsPayload.STREAM_CODEC, new CraftJobsPayload(1, manyJobs));
            helper.assertTrue(jobs.jobs().size() == CraftJobsPayload.MAX_JOBS && jobs.jobs().getFirst().memory().size() == CraftJobsPayload.MAX_AMOUNTS
                    && jobs.jobs().getFirst().awaited().size() == CraftJobsPayload.MAX_AMOUNTS && jobs.jobs().getFirst().upcoming().size() == CraftJobsPayload.MAX_AMOUNTS,
                    "64 unites et 27 entrees par liste");
            List<CraftPlanPayload.Line> manyLines = new ArrayList<>();
            for (int i = 0; i < 600; i++) {
                manyLines.add(new CraftPlanPayload.Line(key(Items.STICK), i, 0, 0));
            }
            List<CraftPlanPayload.Cpu> manyCpus = new ArrayList<>();
            for (int i = 0; i < 70; i++) {
                manyCpus.add(new CraftPlanPayload.Cpu(processorPos, Component.empty(), 4_096, 0, true, 0, 0));
            }
            CraftPlanPayload longPlan = wire(helper, CraftPlanPayload.STREAM_CODEC,
                    new CraftPlanPayload(1, key(Items.STICK), 1, manyLines, 0, 0, 0, false, manyCpus));
            helper.assertTrue(longPlan.lines().size() == CraftPlanPayload.MAX_LINES && longPlan.cpus().size() == CraftPlanPayload.MAX_CPUS,
                    "512 lignes et 64 unites");
        }).thenSucceed();
    }

    // --- Terminal : ce que le serveur dit au client (taches actives, liquides fabricables) et la disposition du menu ---

    /** 2 planches de chene en stock, puis 4 batons demandes : le processeur qui n'a que le motif des batons prend la tache. */
    private static void launchSticksFromPlanks(GameTestHelper helper) {
        StorageNetwork network = live(helper);
        helper.assertTrue(network.insert(new ItemStack(Items.OAK_PLANKS, 2), false).isEmpty(), "2 planches en stock");
        Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
        helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
    }

    /** Le paquet de contenu compte les unites qui portent une tache : 0, puis 1 pendant la fabrication, puis 0 quand elle est finie. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void contentsCountActiveJobs(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = AutocraftMachineGameTests.processorWithSticks(helper, false);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_taches_actives", GameType.SURVIVAL));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(menu.contents().activeJobs() == 0, "aucune tache : " + menu.contents().activeJobs());
            launchSticksFromPlanks(helper);
            helper.assertTrue(processor.job() != null && menu.contents().activeJobs() == 1, "une tache en cours : " + menu.contents().activeJobs());
        }).thenWaitUntil(() -> {
            helper.assertTrue(processor.isIdle(), "la tache n'est pas finie");
            helper.assertTrue(menu.contents().activeJobs() == 0, "la tache est finie : " + menu.contents().activeJobs());
        }).thenSucceed();
    }

    /** Une tache de restitution (stockage plein a la fin) garde son unite occupee : elle compte aussi parmi les taches actives. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void contentsCountRestitution(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = AutocraftMachineGameTests.processorWithSticks(helper, false);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_taches_restitution", GameType.SURVIVAL));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchSticksFromPlanks(helper);
            // les planches sont reservees : les disques se remplissent de pierre jusqu'au dernier objet
            StorageNetwork network = live(helper);
            for (long free = network.capacity() - network.used(); free > 0; free -= 64) {
                network.insert(new ItemStack(Items.COBBLESTONE, (int) Math.min(64, free)), false);
            }
        }).thenWaitUntil(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && job.state() == CraftingJob.State.RESTITUTION, "la tache n'est pas en restitution");
        }).thenExecute(() -> helper.assertTrue(menu.contents().activeJobs() == 1, "la restitution compte : " + menu.contents().activeJobs()))
                .thenSucceed();
    }

    /** Sans reseau a la position du menu, le paquet dit hors ligne, sans tache ni liquide fabricable. */
    @GameTest(template = "empty5")
    public static void contentsWithoutNetworkAreOffline(GameTestHelper helper) {
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_sans_reseau", GameType.SURVIVAL));
        TerminalContentsPayload contents = menu.contents();
        helper.assertTrue(!contents.online() && contents.activeJobs() == 0 && contents.craftables().isEmpty()
                && contents.fluids().isEmpty() && contents.craftableFluids().isEmpty(), "hors ligne et vide : " + contents);
        helper.succeed();
    }

    /**
     * Le paquet de contenu ne parcourt les porteurs de motifs qu'une fois par envoi : les objets et les liquides fabricables se lisent
     * ensemble. Le reseau du menu compte ses lectures des porteurs ; le contenu est le meme que celui des deux lectures separees.
     */
    @GameTest(template = "empty5")
    public static void contentsReadsThePatternHoldersOnce(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        AutocraftMachineGameTests.provider(helper, AutocraftMachineGameTests.PROVIDER_B, Direction.EAST,
                AutocraftMachineGameTests.processingStack(new ProcessingPattern(
                        List.of(AutocraftMachineGameTests.entry(Items.COBBLESTONE, 1)), List.of(AutocraftMachineGameTests.entry(Fluids.WATER, 1000)))));
        helper.setBlock(AutocraftMachineGameTests.MACHINE_B, Blocks.CHEST);
        ServerPlayer player = fakePlayer(helper, "piko_un_parcours", GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            int[] reads = {0};
            StorageNetwork counting = new DriveStorageNetwork(helper.getLevel(), helper.getBlockEntity(StorageGameTests.CONTROLLER),
                    StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE))) {
                @Override
                public List<PatternHolder> patternHolders() {
                    reads[0]++;
                    return super.patternHolders();
                }
            };
            TerminalMenu menu = new TerminalMenu(1, player.getInventory(), helper.absolutePos(StorageGameTests.CONTROLLER)) {
                @Override
                protected StorageNetwork network() {
                    return counting;
                }
            };
            TerminalContentsPayload contents = menu.contents();
            helper.assertTrue(reads[0] == 1, "les porteurs sont lus une fois par envoi : " + reads[0]);
            helper.assertTrue(contents.craftables().stream().anyMatch(stack -> stack.is(Items.STICK)), "les batons du processeur : " + contents.craftables());
            helper.assertTrue(contents.craftableFluids().size() == 1 && contents.craftableFluids().getFirst().getFluid() == Fluids.WATER,
                    "l'eau du fournisseur : " + contents.craftableFluids());
            helper.assertTrue(counting.craftables().size() == contents.craftables().size() && counting.craftableFluids().size() == contents.craftableFluids().size(),
                    "le meme contenu que les deux lectures separees");
        }).thenSucceed();
    }

    /** Un motif qui fabrique de l'eau la propose dans l'onglet liquides, une fois, a 1 000 mB ; elle n'est pas un objet fabricable. */
    @GameTest(template = "empty5")
    public static void contentsListCraftableFluids(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        // deux motifs d'eau (1 000 et 500 mB) : une seule entree, a 1 000 mB
        AutocraftMachineGameTests.provider(helper, AutocraftMachineGameTests.PROVIDER_B, Direction.EAST,
                AutocraftMachineGameTests.processingStack(new ProcessingPattern(
                        List.of(AutocraftMachineGameTests.entry(Items.COBBLESTONE, 1)), List.of(AutocraftMachineGameTests.entry(Fluids.WATER, 1000)))),
                AutocraftMachineGameTests.processingStack(new ProcessingPattern(
                        List.of(AutocraftMachineGameTests.entry(Items.DIRT, 1)), List.of(AutocraftMachineGameTests.entry(Fluids.WATER, 500)))));
        helper.setBlock(AutocraftMachineGameTests.MACHINE_B, Blocks.CHEST);
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_liquides_fabricables", GameType.SURVIVAL));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            TerminalContentsPayload contents = menu.contents();
            helper.assertTrue(contents.craftableFluids().size() == 1, "l'eau, une seule fois : " + contents.craftableFluids());
            FluidStack water = contents.craftableFluids().getFirst();
            helper.assertTrue(FluidStack.isSameFluidSameComponents(water, new FluidStack(Fluids.WATER, 1)) && water.getAmount() == 1000,
                    "de l'eau a 1 000 mB : " + water);
            helper.assertTrue(contents.craftables().isEmpty(), "l'eau n'est pas un objet fabricable : " + contents.craftables());
            helper.assertTrue(contents.fluids().isEmpty(), "le stock n'a pas d'eau");
            TerminalContentsPayload wired = wire(helper, TerminalContentsPayload.STREAM_CODEC, contents);
            helper.assertTrue(wired.sameAs(contents) && wired.craftableFluids().size() == 1 && wired.activeJobs() == 0,
                    "le paquet se relit a l'identique, liquides fabricables compris");
            helper.assertTrue(!wired.sameAs(new TerminalContentsPayload(1, contents.online(), contents.used(), contents.capacity(),
                    List.of(), List.of(), contents.fluidUsed(), contents.fluidCapacity(), 0, List.of())),
                    "des liquides fabricables en plus ou en moins sont un changement a envoyer");
        }).thenSucceed();
    }

    /** Le terminal ordinaire garde sa disposition : 6 lignes, inventaire a 140, les 36 cases du joueur en tete du menu. */
    @GameTest(template = "empty5")
    public static void terminalLayoutIsUnchanged(GameTestHelper helper) {
        TerminalMenu menu = terminalMenu(helper, fakePlayer(helper, "piko_disposition", GameType.SURVIVAL));
        helper.assertTrue(menu.rows() == 6 && TerminalMenu.ROWS == 6, "six lignes : " + menu.rows());
        helper.assertTrue(menu.inventoryY() == 140 && TerminalMenu.INVENTORY_Y == 140, "inventaire a 140 : " + menu.inventoryY());
        helper.assertTrue(menu.slots.size() == 36, "36 cases : " + menu.slots.size());
        helper.assertTrue(menu.slots.get(0).x == 8 && menu.slots.get(0).y == 140, "premiere case en (8, 140) : " + menu.slots.get(0).x + ", " + menu.slots.get(0).y);
        helper.assertTrue(menu.slots.get(27).x == 8 && menu.slots.get(27).y == 140 + 58, "la barre d'acces commence en (8, 198)");
        helper.assertTrue(menu.view().stock().isEmpty() && !menu.view().online(), "la vue du client est vide tant que rien n'est arrive");
        helper.succeed();
    }
}
