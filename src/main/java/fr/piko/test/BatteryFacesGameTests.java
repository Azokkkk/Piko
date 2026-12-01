package fr.piko.test;

import fr.piko.Piko;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.api.PikoRegistries;
import fr.piko.api.energy.BatteryTier;
import fr.piko.api.energy.PikoEnergyTiers;
import fr.piko.cable.CableBlock;
import fr.piko.energy.FaceConfig;
import fr.piko.energy.FaceMode;
import fr.piko.energy.RelativeSide;
import fr.piko.generator.CombustionGeneratorBlockEntity;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les batteries : trois paliers (4, 32 et 256 MFE, debit d'un cinq-centieme de la capacite), et le reglage de chaque face, relatif a l'avant
 * comme la configuration des faces de Mekanism (entree, sortie, les deux, desactivee). Deux reserves de Piko ne se renvoient jamais l'energie :
 * de la plus pleine vers la moins pleine, jusqu'a l'equilibre, et rien ne se cree.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class BatteryFacesGameTests {
    private static final BlockPos CENTER = new BlockPos(2, 1, 2);

    private static BatteryBlockEntity battery(GameTestHelper helper, BlockPos pos, Block block, Direction facing) {
        helper.setBlock(pos, block.defaultBlockState().setValue(BatteryBlock.FACING, facing));
        return helper.getBlockEntity(pos);
    }

    private static IEnergyStorage face(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), side);
    }

    /** 4, 32 et 256 MFE ; chaque palier recoit et donne un cinq-centieme de sa capacite par tick. */
    @GameTest(template = "empty5")
    public static void tiersStoreMoreAndFlowFaster(GameTestHelper helper) {
        BatteryTier basic = PikoRegistries.BATTERY_TIERS.get(PikoEnergyTiers.BASIC_BATTERY);
        BatteryTier advanced = PikoRegistries.BATTERY_TIERS.get(PikoEnergyTiers.ADVANCED_BATTERY);
        BatteryTier cosmic = PikoRegistries.BATTERY_TIERS.get(PikoEnergyTiers.COSMIC_BATTERY);
        Map<Block, BatteryTier> tiers = Map.of(PikoBlocks.BASIC_BATTERY.get(), basic, PikoBlocks.ADVANCED_BATTERY.get(), advanced,
                PikoBlocks.COSMIC_BATTERY.get(), cosmic);
        helper.assertTrue(basic.capacity() == 4_000_000 && advanced.capacity() == 32_000_000 && cosmic.capacity() == 256_000_000,
                "4, 32 et 256 MFE");
        int x = 0;
        for (var entry : tiers.entrySet()) {
            BlockPos pos = new BlockPos(x, 1, 0);
            x += 2;
            BatteryBlockEntity battery = battery(helper, pos, entry.getKey(), Direction.SOUTH);
            BatteryTier tier = entry.getValue();
            helper.assertTrue(battery.tier() == tier, "palier " + battery.tier());
            helper.assertTrue(battery.getEnergy().getMaxEnergyStored() == tier.capacity(), "capacite " + battery.getEnergy().getMaxEnergyStored());
            helper.assertTrue(tier.rate() == tier.capacity() / 500, "debit " + tier.rate());
            IEnergyStorage back = face(helper, pos, Direction.NORTH);
            helper.assertTrue(back.receiveEnergy(Integer.MAX_VALUE, false) == tier.rate(), tier + " recoit son debit par tick");
            battery.getEnergy().setStored(tier.capacity());
            IEnergyStorage front = face(helper, pos, Direction.SOUTH);
            helper.assertTrue(front.extractEnergy(Integer.MAX_VALUE, true) == tier.rate(), tier + " donne son debit par tick");
        }
        helper.succeed();
    }

    /**
     * Les quatre modes, face par face : la batterie regarde l'est. Avant en sortie, gauche dans les deux sens, droite desactivee, arriere en
     * entree (le reglage d'avant), dessus en sortie. Les capacites d'energie de chaque face suivent le mode ; la face desactivee n'en a pas.
     */
    @GameTest(template = "empty5")
    public static void eachFaceFollowsItsMode(GameTestHelper helper) {
        BatteryBlockEntity battery = battery(helper, CENTER, PikoBlocks.BASIC_BATTERY.get(), Direction.EAST);
        battery.getEnergy().setStored(100_000);
        battery.setFaces(FaceConfig.DEFAULT.with(RelativeSide.LEFT, FaceMode.BOTH).with(RelativeSide.RIGHT, FaceMode.OFF)
                .with(RelativeSide.TOP, FaceMode.OUTPUT));
        Direction left = RelativeSide.LEFT.direction(Direction.EAST), right = RelativeSide.RIGHT.direction(Direction.EAST);
        helper.assertTrue(battery.mode(Direction.EAST) == FaceMode.OUTPUT && battery.mode(Direction.WEST) == FaceMode.INPUT
                && battery.mode(left) == FaceMode.BOTH && battery.mode(right) == FaceMode.OFF && battery.mode(Direction.UP) == FaceMode.OUTPUT
                && battery.mode(Direction.DOWN) == FaceMode.INPUT, "les modes vus du monde : " + battery.faces().modes());

        IEnergyStorage output = face(helper, CENTER, Direction.EAST);
        helper.assertTrue(output.canExtract() && !output.canReceive(), "sortie : donne seulement");
        helper.assertTrue(output.receiveEnergy(1_000, true) == 0 && output.extractEnergy(1_000, true) == 1_000, "sortie : rien n'entre, 1 000 sortent");
        IEnergyStorage input = face(helper, CENTER, Direction.WEST);
        helper.assertTrue(input.canReceive() && !input.canExtract(), "entree : recoit seulement");
        helper.assertTrue(input.receiveEnergy(1_000, true) == 1_000 && input.extractEnergy(1_000, true) == 0, "entree : 1 000 entrent, rien ne sort");
        IEnergyStorage both = face(helper, CENTER, left);
        helper.assertTrue(both.canReceive() && both.canExtract(), "les deux sens");
        helper.assertTrue(both.receiveEnergy(1_000, true) == 1_000 && both.extractEnergy(1_000, true) == 1_000, "les deux sens : 1 000 et 1 000");
        helper.assertTrue(face(helper, CENTER, right) == null, "desactivee : aucune capacite d'energie");
        helper.assertTrue(face(helper, CENTER, null) != null, "sans face (une sonde, Jade) : la reserve entiere");
        helper.succeed();
    }

    /** Les faces qui donnent poussent dans la machine qu'elles touchent ; celles qui ne donnent pas, non. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void givingFacesPushIntoMachines(GameTestHelper helper) {
        BatteryBlockEntity battery = battery(helper, CENTER, PikoBlocks.BASIC_BATTERY.get(), Direction.EAST);
        battery.getEnergy().setStored(1_000_000);
        battery.setFaces(FaceConfig.DEFAULT.with(RelativeSide.LEFT, FaceMode.BOTH).with(RelativeSide.RIGHT, FaceMode.OFF)
                .with(RelativeSide.TOP, FaceMode.OUTPUT));
        Direction left = RelativeSide.LEFT.direction(Direction.EAST), right = RelativeSide.RIGHT.direction(Direction.EAST);
        Map<Direction, Boolean> fed = Map.of(Direction.EAST, true, left, true, Direction.UP, true, Direction.WEST, false, right, false);
        Map<Direction, ProcessingMachineBlockEntity> machines = new java.util.EnumMap<>(Direction.class);
        for (Direction side : fed.keySet()) {
            helper.setBlock(CENTER.relative(side), PikoBlocks.CRUSHER.get());
            machines.put(side, helper.getBlockEntity(CENTER.relative(side)));
        }
        helper.startSequence().thenWaitUntil(() -> {
            for (var entry : fed.entrySet()) {
                if (entry.getValue()) {
                    helper.assertTrue(machines.get(entry.getKey()).getEnergy().getEnergyStored() == ProcessingMachineBlockEntity.CAPACITY,
                            "la machine " + entry.getKey() + " se remplit");
                }
            }
        }).thenExecute(() -> {
            for (var entry : fed.entrySet()) {
                if (!entry.getValue()) {
                    helper.assertTrue(machines.get(entry.getKey()).getEnergy().getEnergyStored() == 0, "la machine " + entry.getKey() + " ne recoit rien");
                }
            }
            helper.assertTrue(battery.getEnergy().getEnergyStored() == 1_000_000 - 3 * ProcessingMachineBlockEntity.CAPACITY,
                    "la batterie a paye les trois machines, rien de plus : " + battery.getEnergy().getEnergyStored());
        }).thenSucceed();
    }

    /**
     * Une face desactivee coupe le cable d'energie qui la touche : il ne s'y relie pas et n'y pousse rien. Remise en entree, le cable s'y
     * relie de nouveau et la batterie se charge (le reglage invalide les capacites et previent les voisins).
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void offFaceCutsTheCable(GameTestHelper helper) {
        BlockPos generatorPos = new BlockPos(0, 1, 2);
        BlockPos cable = new BlockPos(1, 1, 2);
        BatteryBlockEntity battery = battery(helper, CENTER, PikoBlocks.BASIC_BATTERY.get(), Direction.EAST);
        battery.setFaces(FaceConfig.DEFAULT.with(RelativeSide.BACK, FaceMode.OFF));
        helper.setBlock(cable, PikoBlocks.COPPER_CABLE.get());
        helper.setBlock(generatorPos, PikoBlocks.COMBUSTION_GENERATOR.get());
        CombustionGeneratorBlockEntity generator = helper.getBlockEntity(generatorPos);
        generator.getEnergy().setStored(generator.getEnergy().getMaxEnergyStored());
        helper.startSequence().thenIdle(30).thenExecute(() -> {
            helper.assertFalse(helper.getBlockState(cable).getValue(CableBlock.CONNECTIONS.get(Direction.EAST)), "le cable ne se relie pas a la face coupee");
            helper.assertTrue(battery.getEnergy().getEnergyStored() == 0, "la face coupee ne recoit rien : " + battery.getEnergy().getEnergyStored());
            battery.setFaces(FaceConfig.DEFAULT);
        }).thenWaitUntil(() -> {
            helper.assertTrue(helper.getBlockState(cable).getValue(CableBlock.CONNECTIONS.get(Direction.EAST)), "le cable se relie de nouveau");
            helper.assertTrue(battery.getEnergy().getEnergyStored() > 0, "et la batterie se charge");
        }).thenSucceed();
    }

    /**
     * Pas de boucle : deux batteries collees, chacune dans les deux sens vers l'autre (et sortie vers l'autre). La plus pleine donne a la
     * moins pleine jusqu'a l'equilibre, puis plus rien ne bouge ; le total ne change jamais (rien ne se cree, rien ne se perd).
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void facingBatteriesBalanceThenStop(GameTestHelper helper) {
        BlockPos west = new BlockPos(1, 1, 2), east = new BlockPos(2, 1, 2);
        BatteryBlockEntity a = battery(helper, west, PikoBlocks.BASIC_BATTERY.get(), Direction.EAST);
        BatteryBlockEntity b = battery(helper, east, PikoBlocks.BASIC_BATTERY.get(), Direction.WEST);
        a.setFaces(FaceConfig.DEFAULT.with(RelativeSide.FRONT, FaceMode.BOTH));
        b.setFaces(FaceConfig.DEFAULT.with(RelativeSide.FRONT, FaceMode.BOTH));
        a.getEnergy().setStored(100_000);
        assertBalances(helper, a::getEnergy, b::getEnergy, 100_000);
    }

    /** La meme chose par un cable de cuivre : les deux batteries poussent dans le cable, l'energie ne fait pas d'aller-retour. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void batteriesOnACableBalanceThenStop(GameTestHelper helper) {
        BlockPos west = new BlockPos(1, 1, 2), cable = new BlockPos(2, 1, 2), east = new BlockPos(3, 1, 2);
        BatteryBlockEntity a = battery(helper, west, PikoBlocks.BASIC_BATTERY.get(), Direction.EAST);
        helper.setBlock(cable, PikoBlocks.COPPER_CABLE.get());
        BatteryBlockEntity b = battery(helper, east, PikoBlocks.BASIC_BATTERY.get(), Direction.WEST);
        a.setFaces(FaceConfig.DEFAULT.with(RelativeSide.FRONT, FaceMode.BOTH));
        b.setFaces(FaceConfig.DEFAULT.with(RelativeSide.FRONT, FaceMode.BOTH));
        a.getEnergy().setStored(40_000);
        assertBalances(helper, a::getEnergy, b::getEnergy, 40_000);
    }

    /** Attend l'equilibre des deux reserves en verifiant chaque tick que le total reste {@code total}, puis verifie que plus rien ne bouge. */
    private static void assertBalances(GameTestHelper helper, Supplier<IEnergyStorage> a, Supplier<IEnergyStorage> b, int total) {
        int[] worst = {total};
        int[] settled = new int[2];
        helper.startSequence().thenWaitUntil(() -> {
            int sum = a.get().getEnergyStored() + b.get().getEnergyStored();
            if (sum != total) {
                worst[0] = sum;
            }
            helper.assertTrue(Math.abs(a.get().getEnergyStored() - b.get().getEnergyStored()) <= 1,
                    "equilibre attendu : " + a.get().getEnergyStored() + " / " + b.get().getEnergyStored());
        }).thenExecute(() -> {
            helper.assertTrue(worst[0] == total, "le total a change en route : " + worst[0]);
            settled[0] = a.get().getEnergyStored();
            settled[1] = b.get().getEnergyStored();
        }).thenIdle(40).thenExecute(() -> {
            helper.assertTrue(a.get().getEnergyStored() == settled[0] && b.get().getEnergyStored() == settled[1],
                    "plus rien ne bouge : " + a.get().getEnergyStored() + " / " + b.get().getEnergyStored());
            helper.assertTrue(a.get().getEnergyStored() + b.get().getEnergyStored() == total, "rien ne se cree");
        }).thenSucceed();
    }

    /**
     * Demontee a la cle (accroupi), la batterie garde son energie et ses faces ; reposee tournee ailleurs, ses regles suivent l'avant. Une
     * batterie d'un ancien monde (sans reglage) prend le reglage d'avant : sortie par l'avant, entree partout ailleurs.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void wrenchKeepsEnergyAndFaces(GameTestHelper helper) {
        BatteryBlockEntity battery = battery(helper, CENTER, PikoBlocks.ADVANCED_BATTERY.get(), Direction.EAST);
        FaceConfig faces = FaceConfig.DEFAULT.with(RelativeSide.LEFT, FaceMode.OUTPUT).with(RelativeSide.TOP, FaceMode.OFF);
        battery.setFaces(faces);
        battery.getEnergy().setStored(12_345_678);

        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_cle_batterie", GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.WRENCH.get()));
        player.setShiftKeyDown(true);
        BlockPos absolute = helper.absolutePos(CENTER);
        PikoItems.WRENCH.get().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false)));
        player.setShiftKeyDown(false);
        helper.assertBlockNotPresent(PikoBlocks.ADVANCED_BATTERY.get(), CENTER);
        List<ItemStack> drops = helper.getEntities(EntityType.ITEM, CENTER, 2.0).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(PikoItems.ADVANCED_BATTERY.get())).toList();
        helper.assertTrue(drops.size() == 1 && drops.get(0).getCount() == 1, "une batterie tombe : " + drops);
        ItemStack stack = drops.get(0);
        helper.assertTrue(stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0) == 12_345_678, "elle garde son energie");
        helper.assertTrue(faces.equals(stack.get(PikoDataComponents.ENERGY_FACES.get())), "et ses faces : " + stack.get(PikoDataComponents.ENERGY_FACES.get()));

        BatteryBlockEntity placed = battery(helper, CENTER, PikoBlocks.ADVANCED_BATTERY.get(), Direction.NORTH);
        placed.applyComponentsFromItemStack(stack);
        helper.assertTrue(placed.getEnergy().getEnergyStored() == 12_345_678, "reposee, elle a son energie : " + placed.getEnergy().getEnergyStored());
        helper.assertTrue(placed.faces().equals(faces), "et ses faces");
        helper.assertTrue(placed.mode(RelativeSide.LEFT.direction(Direction.NORTH)) == FaceMode.OUTPUT && placed.mode(Direction.UP) == FaceMode.OFF,
                "les regles suivent l'avant : la gauche d'une batterie tournee vers le nord est a l'est");

        // une batterie d'un ancien monde : pas de cle « faces »
        var registries = helper.getLevel().registryAccess();
        CompoundTag old = placed.saveWithFullMetadata(registries);
        old.remove("faces");
        placed.loadWithComponents(old, registries);
        helper.assertTrue(placed.faces().equals(FaceConfig.DEFAULT), "ancien monde : sortie par l'avant, entree ailleurs");
        helper.assertTrue(placed.getEnergy().getEnergyStored() == 12_345_678, "et son energie reste");
        // l'objet d'une batterie au reglage d'avant n'a pas la donnee des faces (il s'empile avec une batterie neuve)
        helper.assertTrue(placed.collectComponents().get(PikoDataComponents.ENERGY_FACES.get()) == null,
                "pas de donnee de faces pour le reglage d'avant");
        helper.succeed();
    }
}
