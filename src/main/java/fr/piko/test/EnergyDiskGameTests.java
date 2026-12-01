package fr.piko.test;

import static fr.piko.test.InventoryInterfaceGameTests.CONTROLLER;
import static fr.piko.test.InventoryInterfaceGameTests.find;
import static fr.piko.test.InventoryInterfaceGameTests.network;
import static fr.piko.test.InventoryInterfaceGameTests.player;
import static fr.piko.test.InventoryInterfaceGameTests.terminal;

import fr.piko.Piko;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.network.TerminalResourcesPayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingCoreBlockEntity;
import fr.piko.storage.DiskData;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.DiskStore;
import fr.piko.storage.EnergyAccessBlock;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Disque d'energie (fiche 12) : le reseau, et l'acces d'energie au-dessus du cable, sa face de sortie vers le haut. Il range ce
 * qu'il recoit par ses autres faces ; l'ordinateur central et les coeurs de fabrication se servent dans les disques sans cable.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class EnergyDiskGameTests {
    static final BlockPos ACCESS = new BlockPos(1, 2, 1);
    static final BlockPos FRONT = new BlockPos(1, 3, 1);
    static final BlockPos SIDE = new BlockPos(0, 2, 1);
    static final BlockPos CORE = new BlockPos(1, 1, 2);

    static ItemStack energyDisk(GameTestHelper helper, Item disk, long energy) {
        ItemStack stack = new ItemStack(disk);
        if (energy > 0) {
            DiskData data = DiskStore.data(helper.getLevel().getServer(), stack);
            data.setEnergy(energy);
            DiskStore.written(stack, data);
        }
        return stack;
    }

    static ItemStack energyDisk(GameTestHelper helper, long energy) {
        return energyDisk(helper, PikoItems.ENERGY_DISK_4M.get(), energy);
    }

    static long stored(GameTestHelper helper) {
        StorageNetwork network = find(helper);
        return network == null ? -1 : network.energy();
    }

    static void access(GameTestHelper helper) {
        helper.setBlock(ACCESS, PikoBlocks.ENERGY_ACCESS.get().defaultBlockState().setValue(EnergyAccessBlock.FACING, Direction.UP));
    }

    /**
     * Une batterie pousse dans un cote de l'acces : l'energie va dans le disque. Deux reserves s'equilibrent : la batterie se vide jusqu'au
     * niveau des disques, ici presque rien (un disque vide de 2 048 MFE contre une batterie de 4 MFE : 98 FE restent).
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void sidesStoreEnergyInTheDisks(GameTestHelper helper) {
        network(helper, energyDisk(helper, PikoItems.ENERGY_DISK_2048M.get(), 0));
        access(helper);
        helper.setBlock(SIDE, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        BatteryBlockEntity battery = helper.getBlockEntity(SIDE);
        battery.getEnergy().setStored(50_000);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(battery.getEnergy().getEnergyStored() <= 100, "la batterie s'est videe : " + battery.getEnergy().getEnergyStored()))
                .thenExecute(() -> helper.assertTrue(stored(helper) >= 49_000, "le disque a recu l'energie : " + stored(helper)))
                .thenSucceed();
    }

    /** La face de sortie pousse l'energie des disques dans la machine qu'elle touche. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void frontFeedsTheMachine(GameTestHelper helper) {
        network(helper, energyDisk(helper, 1_000_000));
        access(helper);
        helper.setBlock(FRONT, PikoBlocks.ELECTRIC_FURNACE.get());
        ProcessingMachineBlockEntity furnace = helper.getBlockEntity(FRONT);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(furnace.getEnergy().getEnergyStored() == ProcessingMachineBlockEntity.CAPACITY,
                        "le four est plein : " + furnace.getEnergy().getEnergyStored()))
                .thenExecute(() -> helper.assertTrue(stored(helper) <= 1_000_000 - ProcessingMachineBlockEntity.CAPACITY,
                        "le disque a paye : " + stored(helper)))
                .thenSucceed();
    }

    /** La face de sortie ne recoit rien (pas de boucle acces, cable, acces) ; les autres rangent tout de suite. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void frontNeverReceives(GameTestHelper helper) {
        network(helper, energyDisk(helper, 0));
        access(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null, "reseau trouve"))
                .thenExecute(() -> {
                    IEnergyStorage front = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(ACCESS), Direction.UP);
                    IEnergyStorage side = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(ACCESS), Direction.WEST);
                    helper.assertTrue(front != null && side != null, "l'acces offre l'energie sur ses faces");
                    helper.assertTrue(front.receiveEnergy(1_000, false) == 0, "la sortie ne recoit pas");
                    long before = stored(helper);
                    helper.assertTrue(side.receiveEnergy(1_000, false) == 1_000, "un cote recoit");
                    helper.assertTrue(stored(helper) - before == 1_000, "et range dans le disque");
                    helper.assertTrue(side.extractEnergy(1_000, false) == 0, "un cote ne donne rien");
                })
                .thenSucceed();
    }

    /** L'ordinateur central sans energie se sert dans le disque : le reseau se rallume sans cable. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void controllerRunsOnDiskEnergy(GameTestHelper helper) {
        network(helper, energyDisk(helper, 100_000));
        StorageControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(controller.isOnline(), "l'ordinateur s'est rallume"))
                .thenExecute(() -> helper.assertTrue(stored(helper) < 100_000, "le disque a paye : " + stored(helper)))
                .thenSucceed();
    }

    /** Un coeur de fabrication sans energie se sert aussi dans les disques. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void craftingCoreDrawsFromTheDisks(GameTestHelper helper) {
        network(helper, energyDisk(helper, 1_000_000));
        helper.setBlock(CORE, PikoBlocks.CRAFTING_CORE.get());
        CraftingCoreBlockEntity core = helper.getBlockEntity(CORE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(core.getEnergy().getEnergyStored() == core.getEnergy().getMaxEnergyStored(),
                        "le coeur est plein : " + core.getEnergy().getEnergyStored()))
                .thenSucceed();
    }

    /** Deux disques de 2 048 MFE : plus que ce que compte un int. Le reseau compte en long. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void bigDisksCountBeyondAnInt(GameTestHelper helper) {
        network(helper, energyDisk(helper, PikoItems.ENERGY_DISK_2048M.get(), 0), energyDisk(helper, PikoItems.ENERGY_DISK_2048M.get(), 0));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null, "reseau trouve"))
                .thenExecute(() -> {
                    StorageNetwork network = find(helper);
                    helper.assertTrue(network.energyCapacity() == 4_096_000_000L, "4 096 MFE : " + network.energyCapacity());
                    helper.assertTrue(network.insertEnergy(3_000_000_000L, false) == 3_000_000_000L, "3 milliards entrent");
                    helper.assertTrue(network.energy() >= 2_999_000_000L, "et y sont : " + network.energy());
                })
                .thenSucceed();
    }

    /** Le compte du disque se sauvegarde (0 pour un ancien disque), l'infobulle le dit, le terminal montre l'energie du reseau. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void energySurvivesSavingAndShowsInTheTerminal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        DiskData data = new DiskData();
        data.setEnergy(3_000_000_000L);
        helper.assertTrue(DiskData.load(data.save(new CompoundTag(), registries), registries).energy() == 3_000_000_000L, "le compte est relu");
        helper.assertTrue(DiskData.load(new CompoundTag(), registries).energy() == 0, "un ancien disque : 0");
        ItemStack disk = energyDisk(helper, 1_500_000);
        helper.assertTrue(DiskDriveBlockEntity.isDisk(disk), "le lecteur l'accepte");
        List<Component> tooltip = new ArrayList<>();
        disk.getItem().appendHoverText(disk, Item.TooltipContext.of(helper.getLevel()), tooltip, TooltipFlag.NORMAL);
        String text = tooltip.stream().map(Component::getString).reduce("", String::concat);
        helper.assertTrue(text.contains(fr.piko.api.text.Grouping.grouped(1_500_000)) && text.contains(fr.piko.api.text.Grouping.grouped(4_000_000)),
                "l'infobulle dit 1 500 000 / 4 000 000 FE : " + text);
        network(helper, disk);
        var player = player(helper, "piko_energie_terminal");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    TerminalResourcesPayload resources = terminal(helper, player).resources();
                    helper.assertTrue(resources.energyCapacity() == 4_000_000, "le terminal voit la capacite : " + resources.energyCapacity());
                    helper.assertTrue(resources.energy() > 1_400_000 && resources.energy() <= 1_500_000, "et l'energie : " + resources.energy());
                })
                .thenSucceed();
    }
}
