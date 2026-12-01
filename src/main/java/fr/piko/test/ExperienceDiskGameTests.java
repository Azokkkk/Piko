package fr.piko.test;

import static fr.piko.test.InventoryInterfaceGameTests.CABLE;
import static fr.piko.test.InventoryInterfaceGameTests.DRIVE;
import static fr.piko.test.InventoryInterfaceGameTests.INTERFACE;
import static fr.piko.test.InventoryInterfaceGameTests.find;
import static fr.piko.test.InventoryInterfaceGameTests.network;
import static fr.piko.test.InventoryInterfaceGameTests.player;
import static fr.piko.test.InventoryInterfaceGameTests.terminal;

import fr.piko.Piko;
import fr.piko.machine.MachineKind;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.menu.MachineMenu;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.DiskData;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.DiskStore;
import fr.piko.storage.DriveStorageNetwork;
import fr.piko.storage.ExperienceMath;
import fr.piko.storage.FurnaceExperience;
import fr.piko.storage.PlayerExperience;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TransferBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Disque d'experience (fiche 11) : le reseau (ordinateur, cable, lecteur), un importeur au-dessus du cable tourne vers le haut,
 * et le four qu'il vide au-dessus de lui. Le four electrique garde l'XP de ses cuissons, fraction comprise ; elle part vers le joueur qui prend la
 * sortie a la main, ou vers le reseau qui la tire. Le terminal rend et reprend les niveaux.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ExperienceDiskGameTests {
    static final BlockPos IMPORTER = new BlockPos(1, 2, 1);
    static final BlockPos FURNACE = new BlockPos(1, 3, 1);
    /** Un four electrique a part, pour la main du joueur. */
    static final BlockPos LONE_FURNACE = new BlockPos(3, 1, 3);
    static final ResourceLocation RAW_GOLD = ResourceLocation.withDefaultNamespace("gold_ingot_from_smelting_raw_gold");

    static ItemStack xpDisk(GameTestHelper helper, long points) {
        ItemStack disk = new ItemStack(PikoItems.EXPERIENCE_DISK_100K.get());
        if (points > 0) {
            DiskData data = DiskStore.data(helper.getLevel().getServer(), disk);
            data.setExperience(points);
            DiskStore.written(disk, data);
        }
        return disk;
    }

    static long stored(GameTestHelper helper) {
        StorageNetwork network = find(helper);
        return network == null ? -1 : network.experience();
    }

    /** Un four electrique alimente, rapide (8 cartes de vitesse), avec ces minerais en entree. */
    static ProcessingMachineBlockEntity electricFurnace(GameTestHelper helper, BlockPos pos, ItemStack input) {
        helper.setBlock(pos, PikoBlocks.ELECTRIC_FURNACE.get());
        ProcessingMachineBlockEntity furnace = helper.getBlockEntity(pos);
        furnace.getEnergy().setStored(ProcessingMachineBlockEntity.CAPACITY);
        furnace.guiItems().setStackInSlot(MachineKind.of(fr.piko.machine.PikoMachineTypes.ELECTRIC_FURNACE).speedSlot(), new ItemStack(PikoItems.SPEED_UPGRADE.get(), 8));
        furnace.guiItems().setStackInSlot(0, input);
        return furnace;
    }

    static int orbs(GameTestHelper helper, ServerPlayer player) {
        List<ExperienceOrb> orbs = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(player.blockPosition()).inflate(3));
        return orbs.stream().mapToInt(ExperienceOrb::getValue).sum();
    }

    /** Le four electrique garde l'XP de ses cuissons ; le joueur qui prend la sortie a la main recoit les points entiers, la fraction reste. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void electricFurnaceGivesItsExperienceByHand(GameTestHelper helper) {
        ProcessingMachineBlockEntity furnace = electricFurnace(helper, LONE_FURNACE, new ItemStack(Items.RAW_IRON, 2));
        ServerPlayer player = player(helper, "piko_xp_main");
        int output = MachineKind.of(fr.piko.machine.PikoMachineTypes.ELECTRIC_FURNACE).outputSlot();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(furnace.guiItems().getStackInSlot(output).getCount() == 2, "deux lingots cuits"))
                .thenExecute(() -> {
                    helper.assertTrue(Math.abs(furnace.storedExperience() - 1.4f) < 1e-3, "1,4 point garde : " + furnace.storedExperience());
                    MachineMenu menu = new MachineMenu(1, player.getInventory(), furnace);
                    menu.quickMoveStack(player, output);
                    helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 2, "le joueur a les lingots");
                    helper.assertTrue(orbs(helper, player) == 1, "un point d'XP pour le joueur : " + orbs(helper, player));
                    helper.assertTrue(Math.abs(furnace.storedExperience() - 0.4f) < 1e-3, "la fraction reste : " + furnace.storedExperience());
                    CompoundTag saved = furnace.saveWithoutMetadata(helper.getLevel().registryAccess());
                    helper.assertTrue(Math.abs(saved.getFloat("experience") - 0.4f) < 1e-3, "la fraction est sauvegardee");
                })
                .thenSucceed();
    }

    /** L'importeur vide un four de Minecraft : l'XP de ses cuissons part dans le disque, et le four n'en garde plus. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerSendsFurnaceExperienceToTheDisk(GameTestHelper helper) {
        network(helper, xpDisk(helper, 0), new ItemStack(PikoItems.DISK_1K.get()));
        helper.setBlock(IMPORTER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(FURNACE, Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE);
        furnace.setItem(2, new ItemStack(Items.GOLD_INGOT, 3));
        var recipe = helper.getLevel().getRecipeManager().byKey(RAW_GOLD).orElseThrow();
        for (int i = 0; i < 3; i++) {
            furnace.setRecipeUsed(recipe);
        }
        helper.assertTrue(FurnaceExperience.pending(helper.getLevel(), furnace) == 3.0, "le four doit 3 points");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(stored(helper) == 3, "3 points dans le disque : " + stored(helper)))
                .thenExecute(() -> {
                    helper.assertTrue(furnace.getItem(2).isEmpty(), "les lingots sont partis");
                    helper.assertTrue(FurnaceExperience.pending(helper.getLevel(), furnace) == 0.0, "le four ne doit plus rien");
                })
                .thenSucceed();
    }

    /** Le four electrique, vide par l'importeur : ses points entiers vont au disque, sa fraction reste dans la machine. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void importerAlsoEmptiesTheElectricFurnace(GameTestHelper helper) {
        network(helper, xpDisk(helper, 0), new ItemStack(PikoItems.DISK_1K.get()));
        helper.setBlock(IMPORTER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        ProcessingMachineBlockEntity furnace = electricFurnace(helper, FURNACE, new ItemStack(Items.RAW_IRON, 2));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(InventoryInterfaceGameTests.count(helper, Items.IRON_INGOT) == 2, "deux lingots au reseau"))
                .thenWaitUntil(() -> helper.assertTrue(stored(helper) == 1, "1 point dans le disque : " + stored(helper)))
                .thenExecute(() -> helper.assertTrue(Math.abs(furnace.storedExperience() - 0.4f) < 1e-3,
                        "la fraction reste dans le four : " + furnace.storedExperience()))
                .thenSucceed();
    }

    /** Sans disque d'experience, ou sans la place pour tout, l'XP reste dans le four : rien ne se perd. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void withoutRoomTheExperienceStaysInTheFurnace(GameTestHelper helper) {
        network(helper, xpDisk(helper, PikoItems.EXPERIENCE_DISK_100K.get().capacity() - 2), new ItemStack(PikoItems.DISK_1K.get()));
        helper.setBlock(IMPORTER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(FURNACE, Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE);
        furnace.setItem(2, new ItemStack(Items.GOLD_INGOT, 3));
        var recipe = helper.getLevel().getRecipeManager().byKey(RAW_GOLD).orElseThrow();
        for (int i = 0; i < 3; i++) {
            furnace.setRecipeUsed(recipe);
        }
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(InventoryInterfaceGameTests.count(helper, Items.GOLD_INGOT) == 3, "les lingots partent"))
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertTrue(FurnaceExperience.pending(helper.getLevel(), furnace) == 3.0, "les 3 points restent dans le four");
                    helper.assertTrue(stored(helper) == PikoItems.EXPERIENCE_DISK_100K.get().capacity() - 2,
                            "le disque n'a rien recu");
                })
                .thenSucceed();
    }

    /** Le terminal rend un niveau, dix niveaux, tout ; et reprend tous les niveaux du joueur. Les comptes sont exacts. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void terminalGivesAndTakesLevels(GameTestHelper helper) {
        network(helper, xpDisk(helper, 1_000));
        ServerPlayer player = player(helper, "piko_xp_terminal");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    TerminalMenu menu = terminal(helper, player);
                    menu.clickMenuButton(player, TerminalMenu.XP_TAKE_LEVEL);
                    helper.assertTrue(player.experienceLevel == 1 && PlayerExperience.points(player) == 7, "niveau 1 : " + player.experienceLevel);
                    helper.assertTrue(stored(helper) == 993, "7 points pris : " + stored(helper));
                    menu.clickMenuButton(player, TerminalMenu.XP_TAKE_TEN);
                    helper.assertTrue(player.experienceLevel == 11, "niveau 11 : " + player.experienceLevel);
                    helper.assertTrue(stored(helper) == 1_000 - ExperienceMath.pointsForLevel(11), "le disque paie les dix niveaux");
                    menu.clickMenuButton(player, TerminalMenu.XP_DEPOSIT);
                    helper.assertTrue(player.experienceLevel == 0 && PlayerExperience.points(player) == 0, "le joueur a tout depose");
                    helper.assertTrue(stored(helper) == 1_000, "le disque a retrouve ses 1 000 points");
                    menu.clickMenuButton(player, TerminalMenu.XP_TAKE_ALL);
                    helper.assertTrue(PlayerExperience.points(player) == 1_000, "le joueur a les 1 000 points : " + PlayerExperience.points(player));
                    helper.assertTrue(player.experienceLevel == ExperienceMath.levelFor(1_000), "et le niveau qui va avec");
                    helper.assertTrue(stored(helper) == 0, "le disque est vide");
                    helper.assertTrue(player.totalExperience == 1_000, "le total du joueur suit");
                })
                .thenSucceed();
    }

    /** Le terminal de fabrication a les memes boutons d'experience que le terminal : ses propres boutons (la grille) ne les avalent pas. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void craftingTerminalDepositsAndTakesLevels(GameTestHelper helper) {
        network(helper, xpDisk(helper, 0));
        helper.setBlock(INTERFACE, PikoBlocks.CRAFTING_TERMINAL.get());
        ServerPlayer player = player(helper, "piko_xp_fabrication");
        PlayerExperience.set(player, 100);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    CraftingTerminalMenu menu = new CraftingTerminalMenu(3, player.getInventory(), helper.absolutePos(INTERFACE));
                    helper.assertTrue(menu.clickMenuButton(player, TerminalMenu.XP_DEPOSIT), "le bouton Deposer est accepte");
                    helper.assertTrue(PlayerExperience.points(player) == 0, "le joueur a tout depose : " + PlayerExperience.points(player));
                    helper.assertTrue(stored(helper) == 100, "le disque a les 100 points : " + stored(helper));
                    helper.assertTrue(menu.clickMenuButton(player, TerminalMenu.XP_TAKE_ALL), "le bouton Tout prendre est accepte");
                    helper.assertTrue(PlayerExperience.points(player) == 100 && stored(helper) == 0, "le joueur a repris ses 100 points");
                })
                .thenSucceed();
    }

    /** Un joueur deja avance dans son niveau : « +1 niveau » ne prend que ce qui manque, et le laisse pile au niveau suivant. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void oneLevelTakesOnlyWhatIsMissing(GameTestHelper helper) {
        network(helper, xpDisk(helper, 50));
        ServerPlayer player = player(helper, "piko_xp_partiel");
        PlayerExperience.set(player, 10);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    terminal(helper, player).clickMenuButton(player, TerminalMenu.XP_TAKE_LEVEL);
                    helper.assertTrue(player.experienceLevel == 2 && PlayerExperience.points(player) == 16, "pile au niveau 2 : "
                            + player.experienceLevel + " / " + PlayerExperience.points(player));
                    helper.assertTrue(stored(helper) == 44, "6 points pris : " + stored(helper));
                })
                .thenSucceed();
    }

    /** Les liquides d'experience valent 20 mB le point : ils entrent et sortent par points entiers. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void experienceFluidCountsTwentyMillibucketsPerPoint(GameTestHelper helper) {
        network(helper, xpDisk(helper, 0), new ItemStack(PikoItems.FLUID_DISK_64.get()));
        // l'eau tient lieu de liquide d'experience : aucun liquide de l'environnement de test n'a l'etiquette c:experience
        FluidStack stand = new FluidStack(Fluids.WATER, 100);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    DriveStorageNetwork network = (DriveStorageNetwork) find(helper);
                    helper.assertTrue(network.insertExperienceFluid(stand, false) == 100, "100 mB acceptes");
                    helper.assertTrue(network.experience() == 5, "5 points : " + network.experience());
                    helper.assertTrue(network.insertExperienceFluid(stand.copyWithAmount(30), false) == 20, "30 mB : seuls 20 entrent");
                    helper.assertTrue(network.extractExperienceFluid(stand, 50, false).getAmount() == 40, "50 mB demandes : 40 sortent");
                    helper.assertTrue(network.experience() == 4, "4 points restent : " + network.experience());
                    helper.assertTrue(network.insertFluid(new FluidStack(Fluids.WATER, 1_000), false) == 1_000, "l'eau, elle, va au disque de liquides");
                    helper.assertTrue(network.experience() == 4, "et ne devient pas de l'XP");
                })
                .thenSucceed();
    }

    /** Deux disques : le reseau remplit l'un puis l'autre, et rend ce qui ne tient nulle part. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void disksFillOneAfterTheOther(GameTestHelper helper) {
        long capacity = PikoItems.EXPERIENCE_DISK_100K.get().capacity();
        network(helper, xpDisk(helper, capacity - 10), xpDisk(helper, 0));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    StorageNetwork network = find(helper);
                    helper.assertTrue(network.experienceCapacity() == 2 * capacity, "deux disques de capacite");
                    helper.assertTrue(network.insertExperience(30, false) == 30, "30 points entrent");
                    DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
                    var server = helper.getLevel().getServer();
                    helper.assertTrue(DiskStore.data(server, drive.disks().getStackInSlot(0)).experience() == capacity, "le premier est plein");
                    helper.assertTrue(DiskStore.data(server, drive.disks().getStackInSlot(1)).experience() == 20, "le second a le reste");
                    helper.assertTrue(network.insertExperience(2 * capacity, false) == capacity - 20, "le reseau rend ce qui ne tient pas");
                    helper.assertTrue(network.extractExperience(Long.MAX_VALUE, false) == 2 * capacity, "tout ressort");
                })
                .thenSucceed();
    }

    /** Le compte du disque se sauvegarde ; un disque d'avant n'a pas ce champ : 0. L'infobulle montre les points et le niveau. */
    @GameTest(template = "empty5")
    public static void experienceSurvivesSavingAndShowsInTheTooltip(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        DiskData data = new DiskData();
        data.setExperience(12_345);
        DiskData loaded = DiskData.load(data.save(new CompoundTag(), registries), registries);
        helper.assertTrue(loaded.experience() == 12_345, "le compte est relu");
        helper.assertTrue(DiskData.load(new CompoundTag(), registries).experience() == 0, "un ancien disque : 0");
        ItemStack disk = xpDisk(helper, 12_345);
        helper.assertTrue(DiskStore.summary(disk).total() == 12_345, "l'objet porte son total");
        List<Component> tooltip = new ArrayList<>();
        disk.getItem().appendHoverText(disk, net.minecraft.world.item.Item.TooltipContext.of(helper.getLevel()), tooltip, TooltipFlag.NORMAL);
        String text = tooltip.stream().map(Component::getString).reduce("", String::concat);
        helper.assertTrue(text.contains("12") && text.contains("345") && text.contains(String.valueOf(ExperienceMath.levelFor(12_345))),
                "l'infobulle dit les points et le niveau : " + text);
        helper.assertTrue(DiskDriveBlockEntity.isDisk(disk), "le lecteur l'accepte");
        helper.succeed();
    }
}
