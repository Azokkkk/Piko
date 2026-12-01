package fr.pikofarm.test;

import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.api.storage.NetworkStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/** Un petit reseau de Piko pour les tests, par les seuls identifiants de ses blocs (l'addon ne voit que l'API). */
final class FarmTestNetworks {
    static final BlockPos CONTROLLER = new BlockPos(0, 1, 1);
    static final BlockPos CABLE = new BlockPos(1, 1, 1);

    private FarmTestNetworks() {}

    static Block piko(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("piko", name));
    }

    /** L'ordinateur central alimente en (0,1,1) et un cable en (1,1,1) : les blocs poses contre le cable sont du reseau. */
    static void build(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, piko("storage_controller"));
        helper.setBlock(CABLE, piko("data_cable"));
        PoweredBlockEntity controller = (PoweredBlockEntity) helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(controller.getEnergy().getMaxEnergyStored());
    }

    /**
     * Le reseau reste actif mais n'a rien a donner : l'ordinateur central garde pour lui une minute de marche (20 FE/t x 1 200 ticks)
     * et ne partage que l'energie au-dela.
     */
    static void withoutSpareEnergy(GameTestHelper helper) {
        PoweredBlockEntity controller = (PoweredBlockEntity) helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(20 * 1_200);
    }

    /** Un lecteur de disques en (2,1,1) avec un disque de 1k : le reseau range alors des objets. */
    static void addDrive(GameTestHelper helper) {
        addDrive(helper, new BlockPos(2, 1, 1));
    }

    /** Le meme lecteur ailleurs contre le cable, quand une machine occupe (2,1,1). */
    static void addDrive(GameTestHelper helper, BlockPos drive) {
        helper.setBlock(drive, piko("disk_drive"));
        // le menu s'ouvre par un faux joueur hors de la liste des joueurs : un faux joueur du serveur declenche a sa connexion les
        // paquets de Create, qu'il refuse ; celui de NeoForge n'ouvre aucun menu, celui-ci l'ouvre sans rien envoyer
        MenuPlayer player = new MenuPlayer(helper.getLevel());
        player.setPos(helper.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(drive)));
        helper.useBlock(drive, player);
        player.containerMenu.getSlot(0).set(new net.minecraft.world.item.ItemStack(
                BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", "data_disk_1k"))));
        player.containerMenu = player.inventoryMenu;
    }

    /** Un faux joueur qui ouvre le menu d'un bloc sans paquet. */
    static final class MenuPlayer extends net.neoforged.neoforge.common.util.FakePlayer {
        MenuPlayer(net.minecraft.server.level.ServerLevel level) {
            super(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "pikofarm_test"));
        }

        @Override
        public java.util.OptionalInt openMenu(@javax.annotation.Nullable net.minecraft.world.MenuProvider provider,
                                              @javax.annotation.Nullable java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> extra) {
            if (provider == null) {
                return java.util.OptionalInt.empty();
            }
            containerMenu = provider.createMenu(1, getInventory(), this);
            return java.util.OptionalInt.of(1);
        }
    }

    static NetworkStorage network(GameTestHelper helper) {
        return helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(CABLE));
    }

    static boolean active(GameTestHelper helper) {
        NetworkStorage network = network(helper);
        return network != null && network.isActive();
    }
}
