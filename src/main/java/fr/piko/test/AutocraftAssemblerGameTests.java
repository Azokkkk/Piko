package fr.piko.test;

import fr.piko.Piko;
import fr.piko.machine.MachineKind;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.api.machine.UpgradeMath;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineMenu;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.MolecularAssemblerBlockEntity;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import fr.piko.storage.craft.PatternHolder.Readiness;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * L'assembleur moleculaire, seul : on lui donne une grille a la main ({@code accept(grille, Direction.WEST)}), comme le fera le fournisseur de
 * motifs. Il fabrique en 10 ticks pour 20 FE, garde la sortie dans son tampon, et ne la rend qu'au fournisseur de la face donnee.
 * <ul>
 * <li>l'assembleur est en {@link #ASSEMBLER} (4,1,1), un second en {@link #SECOND} (4,1,3) ;</li>
 * <li>le reseau est celui de {@link StorageGameTests} (ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1)) et le fournisseur est en
 * {@link #PROVIDER} (3,1,1), tourne vers l'est : il sert l'assembleur, qui lui rend sa sortie par la face ouest ;</li>
 * <li>les tests de bout en bout (fournisseur, assembleur et tache) ont pour unite de calcul un processeur sans motif en {@link #PROCESSOR} (1,1,2) :
 * les motifs d'etabli sont au fournisseur, que l'assembleur de devant fait travailler ;</li>
 * <li>pas de delai exact : l'ordre entre le tick de l'entite et l'etape du test decale d'un tick, les attentes sont bornees.</li>
 * </ul>
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AutocraftAssemblerGameTests {
    static final BlockPos ASSEMBLER = new BlockPos(4, 1, 1);
    static final BlockPos SECOND = new BlockPos(4, 1, 3);
    static final BlockPos PROVIDER = new BlockPos(3, 1, 1);
    private static final BlockPos PROCESSOR = new BlockPos(1, 1, 2);
    /** La face de l'assembleur qui touche le fournisseur. */
    private static final Direction TOWARDS_PROVIDER = Direction.WEST;
    private static final int FULL = 10_000;
    /** Ticks entre deux essais de retour du tampon quand le fournisseur est plein : celui de l'assembleur. */
    private static final int RETRY_TICKS = MolecularAssemblerBlockEntity.GIVE_BACK_RETRY_TICKS;
    /**
     * Ticks au plus entre le retour de la place chez le fournisseur et la sortie qui part : l'attente d'un essai, et un tick d'ordre entre
     * l'entite et l'etape du test.
     */
    private static final int MAX_RESUME_TICKS = RETRY_TICKS + 1;

    /** Pose un assembleur a pleine batterie. */
    private static MolecularAssemblerBlockEntity assembler(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(pos);
        assembler.getEnergy().setStored(FULL);
        return assembler;
    }

    /** La grille des batons : deux planches de chene en colonne (cases 0 et 3), qui font 4 batons. */
    private static List<ItemStack> sticksGrid() {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(i == 0 || i == 3 ? new ItemStack(Items.OAK_PLANKS) : ItemStack.EMPTY);
        }
        return cells;
    }

    private static List<ItemStack> gridOf(Item item) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(i == 0 ? new ItemStack(item) : ItemStack.EMPTY);
        }
        return cells;
    }

    /** La grille du gateau : trois seaux de lait, deux sucres autour d'un oeuf, trois bles ; {@code wheat} bles dans la case 6 (les autres en ont un). */
    private static List<ItemStack> cakeGrid(int wheat) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(switch (i) {
                case 0, 1, 2 -> new ItemStack(Items.MILK_BUCKET);
                case 3, 5 -> new ItemStack(Items.SUGAR);
                case 4 -> new ItemStack(Items.EGG);
                case 6 -> new ItemStack(Items.WHEAT, wheat);
                default -> new ItemStack(Items.WHEAT);
            });
        }
        return cells;
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Ce que le tampon garde : 4 batons, et rien d'autre. */
    private static boolean holdsFourSticks(MolecularAssemblerBlockEntity assembler) {
        List<ItemStack> buffer = assembler.buffer();
        return buffer.size() == 1 && buffer.getFirst().is(Items.STICK) && buffer.getFirst().getCount() == 4;
    }

    /** La cle de traduction de la raison de la tache, ou vide si elle n'en dit aucune. */
    private static String reasonKey(@Nullable CraftingJob job) {
        return job == null || job.reason() == null ? "" : AutocraftGameTests.messageKey(job.reason());
    }

    private static int totalOf(ServerPlayer player, Item item) {
        int total = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static int itemsOnTheGround(GameTestHelper helper, Item item) {
        return AutocraftGameTests.itemsOf(helper, item).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /**
     * Accepter une grille de batons au tick t : le tampon est vide a t + 9 et plein au plus tard a t + 11 (4 batons), et la fabrication
     * coute 20 FE. Tant que le tampon n'est pas rendu (il n'y a pas de fournisseur), l'assembleur reste occupe.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void assemblerCraftsInTenTicks(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.assertTrue(!assembler.isBusy(), "libre avant la grille");
        helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        helper.assertTrue(assembler.isBusy(), "occupe des l'acceptation");
        helper.assertTrue(assembler.craftTicks() == 10 && assembler.energyPerCraft() == 20, "10 ticks et 20 FE sans amelioration");
        helper.assertTrue(assembler.preview().is(Items.STICK) && assembler.preview().getCount() == 4, "l'apercu est le resultat : " + assembler.preview());
        helper.runAfterDelay(9, () -> {
            helper.assertTrue(assembler.buffer().isEmpty(), "pas encore de sortie a t + 9 : " + assembler.buffer());
            helper.assertTrue(assembler.isBusy(), "toujours occupe");
            helper.assertTrue(assembler.getEnergy().getEnergyStored() == FULL, "l'energie n'est prise qu'a la fin");
        });
        helper.runAfterDelay(11, () -> {
            helper.assertTrue(holdsFourSticks(assembler), "4 batons au plus tard a t + 11 : " + assembler.buffer());
            helper.assertTrue(assembler.getEnergy().getEnergyStored() == FULL - 20, "20 FE pris : " + assembler.getEnergy().getEnergyStored());
            helper.assertTrue(assembler.isBusy(), "occupe tant que le tampon n'est pas vide");
            helper.assertTrue(assembler.grid().isEmpty() && assembler.progress() == 0, "la grille est vide et la progression revenue a 0");
            helper.assertTrue(assembler.preview().isEmpty(), "plus d'apercu quand la fabrication est finie");
            helper.succeed();
        });
    }

    /** Une grille en cours : une seconde est refusee, et la premiere reste intacte. */
    @GameTest(template = "empty5")
    public static void assemblerRefusesWhileBusy(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la premiere grille est acceptee");
        helper.assertTrue(!assembler.accept(gridOf(Items.STONE), Direction.NORTH), "la seconde est refusee");
        helper.assertTrue(assembler.returnSide() == TOWARDS_PROVIDER, "la face de la premiere : " + assembler.returnSide());
        List<ItemStack> grid = assembler.grid();
        helper.assertTrue(grid.size() == 9 && grid.get(0).is(Items.OAK_PLANKS) && grid.get(3).is(Items.OAK_PLANKS) && count(grid, Items.STONE) == 0,
                "la grille de la premiere est intacte : " + grid);
        helper.assertTrue(!assembler.accept(List.of(), TOWARDS_PROVIDER), "une grille sans aucun objet n'est jamais acceptee, meme libre");
        helper.succeed();
    }

    /** Sans recette, la grille revient telle quelle au tampon et l'energie n'est pas touchee. */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void noRecipeGivesTheGridBack(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.assertTrue(assembler.accept(gridOf(Items.DIRT), TOWARDS_PROVIDER), "la grille est acceptee");
        helper.assertTrue(assembler.preview().isEmpty(), "pas de recette, pas d'apercu");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(assembler.buffer().size() == 1 && assembler.buffer().getFirst().is(Items.DIRT) && assembler.buffer().getFirst().getCount() == 1,
                    "la terre est revenue : " + assembler.buffer());
            helper.assertTrue(assembler.getEnergy().getEnergyStored() == FULL, "l'energie est inchangee : " + assembler.getEnergy().getEnergyStored());
            helper.assertTrue(assembler.grid().isEmpty(), "la grille est vide");
            helper.succeed();
        });
    }

    /**
     * Quatre ameliorations de vitesse : {@code craftTicks()} et {@code energyPerCraft()} suivent {@link UpgradeMath}, le tampon est vide a
     * t + craftTicks() - 1 et plein au plus tard a t + craftTicks() + 1, et la fabrication coute son energie. Une neuvieme amelioration est
     * refusee, comme une amelioration d'un autre type.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void speedUpgradesShortenTheCraft(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        IItemHandlerModifiable items = assembler.guiItems();
        helper.assertTrue(items.insertItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 4), false).isEmpty(),
                "quatre ameliorations de vitesse entrent");
        int ticks = UpgradeMath.ticks(10, 4);
        int energy = UpgradeMath.energyPerTick(20, 4, 0);
        helper.assertTrue(assembler.craftTicks() == ticks && assembler.craftTicks() < 10, "craftTicks : " + assembler.craftTicks() + " au lieu de " + ticks);
        helper.assertTrue(assembler.energyPerCraft() == energy && energy > 20, "energyPerCraft : " + assembler.energyPerCraft() + " au lieu de " + energy);
        helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        helper.runAfterDelay(ticks - 1, () -> helper.assertTrue(assembler.buffer().isEmpty(), "pas encore de sortie : " + assembler.buffer()));
        helper.runAfterDelay(ticks + 1, () -> {
            helper.assertTrue(holdsFourSticks(assembler), "4 batons au plus tard a t + " + (ticks + 1) + " : " + assembler.buffer());
            helper.assertTrue(assembler.getEnergy().getEnergyStored() == FULL - energy, "la fabrication a coute " + energy + " FE : "
                    + assembler.getEnergy().getEnergyStored());
            // huit ameliorations au plus : 4 de plus entrent, le reste est rendu ; une autre amelioration que la vitesse est refusee
            ItemStack left = items.insertItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 6), false);
            helper.assertTrue(left.getCount() == 2, "6 ameliorations : 4 entrent, 2 sont rendues : " + left);
            ItemStack ninth = items.insertItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get()), false);
            helper.assertTrue(ninth.getCount() == 1, "une neuvieme amelioration est refusee : " + ninth);
            helper.assertTrue(items.getStackInSlot(MolecularAssemblerBlockEntity.UPGRADE_SLOT).getCount() == 8, "huit ameliorations");
            helper.assertTrue(assembler.craftTicks() == UpgradeMath.ticks(10, 8), "craftTicks avec huit ameliorations : " + assembler.craftTicks());
            ItemStack efficiency = new ItemStack(PikoItems.EFFICIENCY_UPGRADE.get());
            helper.assertTrue(items.extractItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, 8, false).getCount() == 8, "on peut les reprendre");
            helper.assertTrue(items.insertItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, efficiency, false) == efficiency,
                    "l'amelioration d'efficacite n'a pas de place ici");
            helper.succeed();
        });
    }

    /**
     * Une sauvegarde en pleine fabrication : un second assembleur, pose dans le monde (un assembleur detache ne tique pas), charge le tag.
     * Il a la meme progression, la meme grille et la meme face, puis il finit : le tampon est vide 4 ticks plus tard, plein au plus tard 6
     * ticks plus tard.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void assemblerSurvivesSaveMidCraft(GameTestHelper helper) {
        MolecularAssemblerBlockEntity first = assembler(helper, ASSEMBLER);
        helper.assertTrue(first.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(first.progress() >= 4 && first.progress() <= 5, "au 5e tick : " + first.progress());
            CompoundTag tag = first.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.setBlock(SECOND, PikoBlocks.MOLECULAR_ASSEMBLER.get());
            MolecularAssemblerBlockEntity second = helper.getBlockEntity(SECOND);
            second.loadWithComponents(tag, helper.getLevel().registryAccess());
            helper.assertTrue(second.progress() == first.progress(), "meme progression : " + second.progress() + " et " + first.progress());
            helper.assertTrue(second.returnSide() == TOWARDS_PROVIDER, "meme face : " + second.returnSide());
            helper.assertTrue(second.grid().size() == first.grid().size(), "meme nombre de cases");
            for (int i = 0; i < first.grid().size(); i++) {
                helper.assertTrue(ItemStack.matches(first.grid().get(i), second.grid().get(i)), "meme case " + i + " : " + second.grid().get(i));
            }
            helper.assertTrue(second.getEnergy().getEnergyStored() == first.getEnergy().getEnergyStored(), "meme energie");
            helper.assertTrue(second.buffer().isEmpty(), "pas encore de sortie");
            helper.runAfterDelay(4, () -> {
                helper.assertTrue(second.buffer().isEmpty() && second.isBusy(), "pas fini 4 ticks plus tard : " + second.buffer());
                helper.assertTrue(second.preview().is(Items.STICK), "l'apercu est recalcule au chargement : " + second.preview());
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(holdsFourSticks(second), "4 batons au plus tard 6 ticks plus tard : " + second.buffer());
                    helper.succeed();
                });
            });
        });
    }

    /** Une sauvegarde avec un tampon plein, une amelioration et une grille illisible : rien ne se perd, la grille entiere n'est pas fabriquee. */
    @GameTest(template = "empty5")
    public static void assemblerKeepsItsBufferAndToleratesBadStacks(GameTestHelper helper) {
        MolecularAssemblerBlockEntity first = assembler(helper, ASSEMBLER);
        first.guiItems().setStackInSlot(MolecularAssemblerBlockEntity.BUFFER_VIEW, new ItemStack(Items.STICK, 4));
        first.guiItems().insertItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 3), false);
        CompoundTag tag = first.saveWithoutMetadata(helper.getLevel().registryAccess());
        helper.setBlock(SECOND, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity second = helper.getBlockEntity(SECOND);
        second.loadWithComponents(tag, helper.getLevel().registryAccess());
        helper.assertTrue(holdsFourSticks(second), "le tampon revient : " + second.buffer());
        helper.assertTrue(second.guiItems().getStackInSlot(MolecularAssemblerBlockEntity.UPGRADE_SLOT).getCount() == 3, "l'amelioration revient");
        helper.assertTrue(second.isBusy(), "occupe : le tampon n'est pas vide");

        // une grille dont une case n'est plus lisible n'est pas fabriquee (une case en moins pourrait donner une autre recette) : ce qu'on en
        // lit va au tampon, rien d'autre ne se perd
        MolecularAssemblerBlockEntity working = assembler(helper, new BlockPos(2, 1, 3));
        helper.assertTrue(working.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        CompoundTag damaged = working.saveWithoutMetadata(helper.getLevel().registryAccess());
        // une case qui ne se lit plus (un objet d'un mod disparu) : la lecture le signale une fois au journal, c'est attendu ici
        CompoundTag unknown = new CompoundTag();
        unknown.putString("id", "piko:objet_qui_n_existe_pas");
        unknown.putInt("count", 1);
        damaged.getList("grid", net.minecraft.nbt.Tag.TAG_COMPOUND).set(1, unknown);
        helper.setBlock(new BlockPos(0, 1, 3), PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity reloaded = helper.getBlockEntity(new BlockPos(0, 1, 3));
        reloaded.loadWithComponents(damaged, helper.getLevel().registryAccess());
        helper.assertTrue(reloaded.grid().isEmpty() && reloaded.progress() == 0, "la grille abimee n'est pas fabriquee");
        helper.assertTrue(count(reloaded.buffer(), Items.OAK_PLANKS) == 2, "les deux planches lisibles sont au tampon : " + reloaded.buffer());
        helper.succeed();
    }

    /**
     * Casser un assembleur laisse tomber ce qu'il garde, et rien d'autre : la grille d'une fabrication en cours (2 planches) et son
     * amelioration, ou le tampon plein d'un autre (4 batons), avec chacun l'objet assembleur. Rien ne tombe deux fois.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void brokenAssemblerDropsGridAndBuffer(GameTestHelper helper) {
        MolecularAssemblerBlockEntity working = assembler(helper, ASSEMBLER);
        helper.assertTrue(working.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        working.guiItems().insertItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 3), false);
        MolecularAssemblerBlockEntity full = assembler(helper, SECOND);
        full.guiItems().setStackInSlot(MolecularAssemblerBlockEntity.BUFFER_VIEW, new ItemStack(Items.STICK, 4));
        helper.getLevel().destroyBlock(helper.absolutePos(ASSEMBLER), true);
        helper.getLevel().destroyBlock(helper.absolutePos(SECOND), true);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(itemsOnTheGround(helper, Items.OAK_PLANKS) == 2, "les 2 planches de la grille : " + itemsOnTheGround(helper, Items.OAK_PLANKS));
            helper.assertTrue(itemsOnTheGround(helper, Items.STICK) == 4, "les 4 batons du tampon : " + itemsOnTheGround(helper, Items.STICK));
            helper.assertTrue(itemsOnTheGround(helper, PikoItems.SPEED_UPGRADE.get()) == 3, "les 3 ameliorations : "
                    + itemsOnTheGround(helper, PikoItems.SPEED_UPGRADE.get()));
            helper.assertTrue(itemsOnTheGround(helper, PikoItems.MOLECULAR_ASSEMBLER.get()) == 2, "les deux assembleurs : "
                    + itemsOnTheGround(helper, PikoItems.MOLECULAR_ASSEMBLER.get()));
            int others = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).size();
            helper.assertTrue(others == AutocraftGameTests.itemsOf(helper, Items.OAK_PLANKS).size() + AutocraftGameTests.itemsOf(helper, Items.STICK).size()
                    + AutocraftGameTests.itemsOf(helper, PikoItems.SPEED_UPGRADE.get()).size() + 2, "rien d'autre ne tombe : " + others + " objets");
            helper.succeed();
        });
    }

    /**
     * Les cases de l'ecran : la grille se lit seulement (rien n'en sort, rien n'y entre, ce qu'on y ecrit est ignore cote serveur), le
     * tampon ne laisse que sortir (ses piles sont les vraies), l'amelioration est celle de la vitesse.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void assemblerSlotsAreReadOnlyOrExtractOnly(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        IItemHandlerModifiable items = assembler.guiItems();
        helper.assertTrue(items.getSlots() == 19, "dix-neuf cases : " + items.getSlots());
        helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        helper.assertTrue(items.getStackInSlot(0).is(Items.OAK_PLANKS), "la grille se voit dans les cases 0 a 8");
        helper.assertTrue(items.extractItem(0, 1, false).isEmpty() && items.extractItem(0, 1, true).isEmpty(), "rien ne sort de la grille");
        helper.assertTrue(items.insertItem(0, new ItemStack(Items.STONE), false).is(Items.STONE), "rien n'entre dans la grille");
        items.getStackInSlot(0).setCount(5);
        helper.assertTrue(assembler.grid().getFirst().getCount() == 1, "la case de la grille est une copie : l'ecran ne change pas la grille");
        assembler.grid().getFirst().setCount(7);
        helper.assertTrue(assembler.grid().getFirst().getCount() == 1, "grid() rend des copies : la changer ne change pas la grille");
        items.setStackInSlot(1, new ItemStack(Items.STONE));
        helper.assertTrue(count(assembler.grid(), Items.STONE) == 0, "le serveur ignore ce qu'on ecrit dans la grille");

        items.setStackInSlot(9, new ItemStack(Items.STICK, 4));
        helper.assertTrue(items.getStackInSlot(9).is(Items.STICK), "le tampon se voit dans les cases 9 a 17");
        assembler.buffer().getFirst().setCount(1);
        helper.assertTrue(items.getStackInSlot(9).getCount() == 4, "buffer() rend des copies : la changer ne change pas le tampon");
        helper.assertTrue(items.insertItem(9, new ItemStack(Items.STONE), false).is(Items.STONE), "rien n'entre dans le tampon");
        helper.assertTrue(items.insertItem(10, new ItemStack(Items.STONE), false).is(Items.STONE), "rien n'entre dans une case vide du tampon");
        helper.assertTrue(items.extractItem(9, 1, true).getCount() == 1 && items.getStackInSlot(9).getCount() == 4, "une extraction simulee ne retire rien");
        ItemStack taken = items.extractItem(9, 4, false);
        helper.assertTrue(taken.is(Items.STICK) && taken.getCount() == 4, "4 batons sortent : " + taken);
        helper.assertTrue(assembler.buffer().isEmpty() && items.getStackInSlot(9).isEmpty(), "le tampon est vide");
        helper.assertTrue(items.extractItem(MolecularAssemblerBlockEntity.UPGRADE_SLOT, 1, false).isEmpty(), "pas d'amelioration a reprendre");
        helper.assertTrue(items.getStackInSlot(-1).isEmpty() && items.getStackInSlot(19).isEmpty(), "une case hors des bornes est vide");
        helper.succeed();
    }

    /**
     * Le garde-fou contre la duplication : un maj-clic sur le tampon deplace la pile <em>vivante</em>, en place, sans passer par
     * {@code extractItem}. Tampon : 4 batons et 3 planches.
     * <ul>
     * <li>inventaire presque plein (une seule case, de 62 batons, a de la place pour 2) : deux batons passent, deux restent dans le tampon ;
     * un deuxieme maj-clic ne deplace rien. (tampon + inventaire) garde son total ;</li>
     * <li>inventaire vide : les batons restants passent, la pile videe n'est plus dans le tampon, les planches y sont toujours ;</li>
     * <li>la grille d'une fabrication en cours : {@code clicked(0, ..., QUICK_MOVE)} ne deplace rien (un appel direct a
     * {@code quickMoveStack(0)} court-circuiterait {@code mayPickup}, ce qu'un client ne peut pas faire) ;</li>
     * <li>des batons dans l'inventaire, un maj-clic dessus avec des batons au tampon : le tampon ne perd rien (la case est sondee).</li>
     * </ul>
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void assemblerBufferQuickMoveKeepsTotal(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_assembleur_maj_clic", GameType.SURVIVAL);
        player.getInventory().clearContent();
        MachineMenu menu = new MachineMenu(1, player.getInventory(), assembler);
        int machineSlots = menu.layout().slots().size();
        helper.assertTrue(machineSlots == 19, "le menu a les 19 cases de l'assembleur : " + machineSlots);
        assembler.guiItems().setStackInSlot(9, new ItemStack(Items.STICK, 4));
        assembler.guiItems().setStackInSlot(10, new ItemStack(Items.OAK_PLANKS, 3));
        helper.assertTrue(count(assembler.buffer(), Items.STICK) == 4 && count(assembler.buffer(), Items.OAK_PLANKS) == 3, "le tampon est garni");

        // inventaire presque plein : 35 piles pleines de pave, et une case de 62 batons qui peut en prendre 2
        for (int i = 0; i < 35; i++) {
            player.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        player.getInventory().items.set(35, new ItemStack(Items.STICK, 62));
        menu.quickMoveStack(player, 9);
        helper.assertTrue(count(assembler.buffer(), Items.STICK) + totalOf(player, Items.STICK) == 66,
                "total de batons garde : tampon " + count(assembler.buffer(), Items.STICK) + " + inventaire " + totalOf(player, Items.STICK));
        helper.assertTrue(count(assembler.buffer(), Items.STICK) == 2 && totalOf(player, Items.STICK) == 64,
                "deux batons sont passes dans l'inventaire, deux restent dans le tampon");
        helper.assertTrue(menu.quickMoveStack(player, 9).isEmpty(), "inventaire plein : un second maj-clic ne deplace rien");
        helper.assertTrue(count(assembler.buffer(), Items.STICK) + totalOf(player, Items.STICK) == 66, "total toujours garde");

        // inventaire vide : ce qui reste passe, et la pile videe n'est plus dans le tampon
        player.getInventory().clearContent();
        menu.quickMoveStack(player, 9);
        helper.assertTrue(totalOf(player, Items.STICK) == 2 && count(assembler.buffer(), Items.STICK) == 0, "les 2 batons restants sont passes : tampon "
                + assembler.buffer() + ", inventaire " + totalOf(player, Items.STICK));
        helper.assertTrue(assembler.buffer().size() == 1 && assembler.buffer().getFirst().is(Items.OAK_PLANKS) && assembler.buffer().getFirst().getCount() == 3,
                "les planches sont toujours au tampon : " + assembler.buffer());
        helper.assertTrue(menu.quickMoveStack(player, 9).isEmpty(), "une case videe ne donne plus rien");
        helper.assertTrue(count(assembler.buffer(), Items.STICK) + totalOf(player, Items.STICK) == 2, "toujours 2 batons en tout");

        // des batons dans l'inventaire et des batons au tampon : le maj-clic sur l'inventaire sonde la case du tampon (le meme objet), sans rien lui prendre
        player.getInventory().clearContent();
        player.getInventory().items.set(0, new ItemStack(Items.STICK, 3));
        assembler.guiItems().setStackInSlot(11, new ItemStack(Items.STICK, 5));
        int slotOfHotbarZero = machineSlots + 27;
        menu.clicked(slotOfHotbarZero, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(count(assembler.buffer(), Items.STICK) == 5, "le tampon garde ses 5 batons : " + assembler.buffer());
        helper.assertTrue(totalOf(player, Items.STICK) == 3 && assembler.buffer().size() == 2 && count(assembler.buffer(), Items.OAK_PLANKS) == 3,
                "l'inventaire garde ses 3 batons, les planches sont toujours la : " + assembler.buffer());

        // la grille d'une fabrication en cours : un maj-clic la laisse ou elle est
        MolecularAssemblerBlockEntity working = assembler(helper, SECOND);
        helper.assertTrue(working.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        MachineMenu gridMenu = new MachineMenu(2, player.getInventory(), working);
        int held = totalOf(player, Items.OAK_PLANKS);
        gridMenu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        gridMenu.clicked(3, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(count(working.grid(), Items.OAK_PLANKS) == 2 && totalOf(player, Items.OAK_PLANKS) == held,
                "la grille et l'inventaire sont inchanges : " + working.grid());
        helper.assertTrue(!gridMenu.getSlot(0).mayPickup(player), "on ne reprend rien de la grille");

        // et des planches de l'inventaire, avec des planches dans la grille : le Maj-clic fusionne dans une case qui a deja le meme objet, sans
        // demander si elle accepte ; la grille n'est qu'une copie, les planches du joueur disparaitraient. Elles restent dans l'inventaire
        player.getInventory().items.set(2, new ItemStack(Items.OAK_PLANKS, 5));
        gridMenu.clicked(machineSlots + 27 + 2, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(totalOf(player, Items.OAK_PLANKS) == held + 5, "les 5 planches du joueur sont toujours la : " + totalOf(player, Items.OAK_PLANKS));
        helper.assertTrue(count(working.grid(), Items.OAK_PLANKS) == 2, "la grille ne change pas : " + working.grid());
        helper.succeed();
    }

    /**
     * L'ordre de la sortie, comme dans AE2 : le resultat, puis les restes de la recette, puis le surplus des cases. Un gateau (3 seaux de lait, 2
     * sucres, 1 oeuf, 3 bles) donne [gateau, seau, seau, seau], dans cet ordre ; avec 3 bles dans une case, 2 bles de surplus viennent apres les
     * seaux, sans aucune pile vide entre eux (les cases 9 a 13 de l'ecran se suivent).
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void bufferOrdersResultThenRemaindersThenSurplus(GameTestHelper helper) {
        MolecularAssemblerBlockEntity plain = assembler(helper, ASSEMBLER);
        MolecularAssemblerBlockEntity surplus = assembler(helper, SECOND);
        helper.assertTrue(plain.accept(cakeGrid(1), TOWARDS_PROVIDER) && surplus.accept(cakeGrid(3), TOWARDS_PROVIDER), "les deux grilles sont acceptees");
        helper.assertTrue(plain.preview().is(Items.CAKE), "l'apercu est le gateau : " + plain.preview());
        helper.runAfterDelay(12, () -> {
            List<ItemStack> buffer = plain.buffer();
            helper.assertTrue(buffer.size() == 4 && buffer.get(0).is(Items.CAKE) && buffer.get(0).getCount() == 1, "le gateau d'abord : " + buffer);
            helper.assertTrue(buffer.stream().skip(1).allMatch(stack -> stack.is(Items.BUCKET) && stack.getCount() == 1), "puis les 3 seaux vides : " + buffer);
            helper.assertTrue(plain.getEnergy().getEnergyStored() == FULL - 20, "20 FE : " + plain.getEnergy().getEnergyStored());

            List<ItemStack> more = surplus.buffer();
            helper.assertTrue(more.size() == 5 && more.get(0).is(Items.CAKE), "le gateau d'abord, puis 3 seaux et le surplus : " + more);
            helper.assertTrue(more.subList(1, 4).stream().allMatch(stack -> stack.is(Items.BUCKET)), "les seaux avant le surplus : " + more);
            helper.assertTrue(more.get(4).is(Items.WHEAT) && more.get(4).getCount() == 2, "2 bles de surplus en dernier : " + more);
            IItemHandlerModifiable items = surplus.guiItems();
            helper.assertTrue(items.getStackInSlot(9).is(Items.CAKE) && items.getStackInSlot(12).is(Items.BUCKET) && items.getStackInSlot(13).is(Items.WHEAT),
                    "les cases de l'ecran se suivent, sans pile vide entre les restes et le surplus");
            helper.succeed();
        });
    }

    /**
     * Le correctif des cases de sortie vaut pour toutes les machines : un Maj-clic d'un objet de l'inventaire ne fusionne jamais dans leur sortie.
     * Le broyeur a 5 etoiles du Nether dans sa sortie (aucune recette n'en broie, meme avec Mekanism qui broie les diamants), le joueur en a
     * 3 : elles restent a lui, la sortie garde ses 5.
     */
    @GameTest(template = "empty5")
    public static void outputSlotsTakeNothingFromAShiftClick(GameTestHelper helper) {
        helper.setBlock(ASSEMBLER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(ASSEMBLER);
        int output = MachineKind.of(fr.piko.machine.PikoMachineTypes.CRUSHER).outputSlot();
        crusher.guiItems().setStackInSlot(output, new ItemStack(Items.NETHER_STAR, 5));
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_sortie_maj_clic", GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().items.set(0, new ItemStack(Items.NETHER_STAR, 3));
        MachineMenu menu = new MachineMenu(1, player.getInventory(), crusher);
        menu.clicked(menu.layout().slots().size() + 27, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(crusher.guiItems().getStackInSlot(output).getCount() == 5, "la sortie garde ses 5 etoiles : " + crusher.guiItems().getStackInSlot(output));
        int total = totalOf(player, Items.NETHER_STAR);
        for (int slot = 0; slot < crusher.guiItems().getSlots(); slot++) {
            total += crusher.guiItems().getStackInSlot(slot).is(Items.NETHER_STAR) ? crusher.guiItems().getStackInSlot(slot).getCount() : 0;
        }
        helper.assertTrue(total == 8 && totalOf(player, Items.NETHER_STAR) == 3, "rien ne s'est ajoute a la sortie, rien n'a disparu : " + total);
        helper.succeed();
    }

    /** Maj-clic sur douze ameliorations de vitesse de l'inventaire : huit entrent dans la case, quatre restent, rien ne se perd. */
    @GameTest(template = "empty5")
    public static void shiftClickFillsTheUpgradeSlotUpToEight(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_assembleur_ameliorations", GameType.SURVIVAL);
        player.getInventory().clearContent();
        MachineMenu menu = new MachineMenu(1, player.getInventory(), assembler);
        player.getInventory().items.set(0, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 12));
        player.getInventory().items.set(1, new ItemStack(Items.STICK, 5));
        // la barre rapide vient apres les trois rangees du sac : la case 0 de l'inventaire est la 28e case de l'inventaire du menu
        menu.clicked(19 + 27, 0, ClickType.QUICK_MOVE, player);
        menu.clicked(19 + 28, 0, ClickType.QUICK_MOVE, player);
        ItemStack upgrades = assembler.guiItems().getStackInSlot(MolecularAssemblerBlockEntity.UPGRADE_SLOT);
        helper.assertTrue(upgrades.is(PikoItems.SPEED_UPGRADE.get()) && upgrades.getCount() == 8, "huit ameliorations dans la case : " + upgrades);
        helper.assertTrue(totalOf(player, PikoItems.SPEED_UPGRADE.get()) == 4, "quatre restent dans l'inventaire : " + totalOf(player, PikoItems.SPEED_UPGRADE.get()));
        helper.assertTrue(totalOf(player, Items.STICK) == 5 && assembler.buffer().isEmpty(), "les batons ne vont nulle part");
        helper.succeed();
    }

    /** Sans energie, rien ne bouge : la progression reste a 0, la grille est intacte et le tampon vide. L'energie revenue, la fabrication part. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void withoutEnergyNothingMoves(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        assembler.getEnergy().setStored(0);
        helper.assertTrue(!assembler.hasEnergyForCraft(), "pas d'energie pour une fabrication");
        helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee meme sans energie");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(assembler.progress() == 0, "la progression n'avance pas : " + assembler.progress());
            helper.assertTrue(count(assembler.grid(), Items.OAK_PLANKS) == 2, "la grille est intacte : " + assembler.grid());
            helper.assertTrue(assembler.buffer().isEmpty(), "le tampon est vide");
            helper.assertTrue(!helper.getBlockState(ASSEMBLER).getValue(fr.piko.block.MachineBlock.LIT), "le bloc n'est pas allume : rien ne progresse");
            assembler.getEnergy().setStored(FULL);
            helper.runAfterDelay(14, () -> {
                helper.assertTrue(holdsFourSticks(assembler), "l'energie revenue, la fabrication a lieu : " + assembler.buffer());
                helper.succeed();
            });
        });
    }

    /** La progression et son maximum vont a l'ecran ; le bloc est allume tant qu'une grille progresse, puis s'eteint. */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void progressAndLightFollowTheCraft(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.assertTrue(assembler.guiValue(GuiValue.MAX_PROGRESS) == 10 && assembler.guiValue(GuiValue.PROGRESS) == 0, "avant la grille : 0 sur 10");
        helper.assertTrue(assembler.guiValue(GuiValue.ENERGY) == FULL && assembler.guiValue(GuiValue.MAX_ENERGY) == FULL, "la batterie : 10 000 FE");
        helper.assertTrue(!helper.getBlockState(ASSEMBLER).getValue(fr.piko.block.MachineBlock.LIT), "eteint avant la grille");
        helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(assembler.guiValue(GuiValue.PROGRESS) >= 4 && assembler.guiValue(GuiValue.PROGRESS) <= 5, "au milieu : " + assembler.guiValue(GuiValue.PROGRESS));
            helper.assertTrue(helper.getBlockState(ASSEMBLER).getValue(fr.piko.block.MachineBlock.LIT), "allume pendant la fabrication");
        });
        helper.runAfterDelay(13, () -> {
            helper.assertTrue(holdsFourSticks(assembler) && assembler.guiValue(GuiValue.PROGRESS) == 0, "fini : la progression revient a 0");
            helper.assertTrue(!helper.getBlockState(ASSEMBLER).getValue(fr.piko.block.MachineBlock.LIT), "eteint une fois la fabrication finie");
            helper.succeed();
        });
    }

    /** Le client n'est prevenu qu'a l'acceptation et a la fin d'une fabrication, pas a chaque tick de progression. */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void updatesGoOutOnlyAtTheEnds(GameTestHelper helper) {
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        int start = assembler.updatesSent();
        helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        helper.assertTrue(assembler.updatesSent() == start + 1, "un envoi a l'acceptation : " + (assembler.updatesSent() - start));
        helper.runAfterDelay(6, () -> helper.assertTrue(assembler.updatesSent() == start + 1, "aucun envoi pendant la progression : " + (assembler.updatesSent() - start)));
        helper.runAfterDelay(13, () -> {
            helper.assertTrue(holdsFourSticks(assembler), "fini");
            helper.assertTrue(assembler.updatesSent() == start + 2, "un envoi a la fin : " + (assembler.updatesSent() - start));
            CompoundTag tag = assembler.getUpdateTag(helper.getLevel().registryAccess());
            helper.assertTrue(!tag.isEmpty() && tag.contains("preview"), "le paquet porte l'apercu, meme vide : " + tag);
            helper.assertTrue(!tag.contains("grid") && !tag.contains("buffer") && !tag.contains("energy"), "et rien d'autre : " + tag);
            helper.succeed();
        });
    }

    /**
     * Un fournisseur devant l'assembleur (a l'ouest) lui reprend sa sortie : elle part dans le reseau, le tampon se vide, et l'assembleur est
     * libre. Un assembleur dont la face de retour ne touche aucun fournisseur (au nord) garde la sienne : il ne rend qu'a un fournisseur.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void assemblerGivesBackToItsProviderOnly(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST);
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        MolecularAssemblerBlockEntity lost = assembler(helper, SECOND);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
            helper.assertTrue(lost.accept(sticksGrid(), Direction.NORTH), "l'autre aussi, mais sa face ne touche aucun fournisseur");
        }).thenWaitUntil(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 4, "les 4 batons du premier sont dans le reseau : " + StorageGameTests.stock(network, Items.STICK));
        }).thenExecute(() -> {
            helper.assertTrue(assembler.buffer().isEmpty() && !assembler.isBusy(), "son tampon est vide : il est libre");
            helper.assertTrue(holdsFourSticks(lost), "le second garde sa sortie : " + lost.buffer());
        }).thenIdle(5).thenExecute(() -> {
            helper.assertTrue(holdsFourSticks(lost) && StorageGameTests.stock(AutocraftGameTests.live(helper), Items.STICK) == 4, "toujours : rien ne part de lui");
            helper.assertTrue(assembler.returnSide() == null, "libre, il n'a plus de face de retour : " + assembler.returnSide());
            helper.assertTrue(lost.returnSide() == Direction.NORTH, "le second, occupe, garde la sienne : " + lost.returnSide());
        }).thenSucceed();
    }

    /**
     * Le reseau n'a pas de place (les disques sont retires) : le tampon garde sa sortie, entiere, et l'assembleur reste occupe. Les disques
     * revenus, la sortie part. Rien ne tombe au sol.
     */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void bufferStaysWhileTheProviderRefuses(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST);
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        List<ItemStack> disks = new ArrayList<>();
        long[] placeBack = new long[2];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            disks.addAll(AutocraftGameTests.removeDisks(helper));
            helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        }).thenWaitUntil(() -> helper.assertTrue(holdsFourSticks(assembler), "la sortie est au tampon : " + assembler.buffer())).thenIdle(10).thenExecute(() -> {
            helper.assertTrue(holdsFourSticks(assembler) && assembler.isBusy(), "sans place, le tampon garde ses 4 batons : " + assembler.buffer());
            helper.assertTrue(itemsOnTheGround(helper, Items.STICK) == 0, "rien ne tombe");
            AutocraftGameTests.putDisksBack(helper, disks);
            placeBack[0] = helper.getTick();
        }).thenWaitUntil(() -> {
            helper.assertTrue(assembler.buffer().isEmpty(), "les disques revenus, la sortie part : " + assembler.buffer());
            placeBack[1] = helper.getTick();
        }).thenExecute(() -> {
            helper.assertTrue(placeBack[1] - placeBack[0] <= MAX_RESUME_TICKS, "le retour reprend vite : " + (placeBack[1] - placeBack[0]) + " ticks apres le retour de la place");
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.STICK) == 4, "les 4 batons sont dans le reseau");
            helper.assertTrue(!assembler.isBusy(), "libre");
        }).thenSucceed();
    }

    /**
     * Un fournisseur plein n'est pas relance a chaque tick : une insertion par la poignee du fournisseur retrouve le reseau actif, une
     * construction de reseau par essai, et une usine compte souvent plusieurs assembleurs bloques. Apres un essai ou rien n'est entre,
     * l'assembleur attend {@code GIVE_BACK_RETRY_TICKS} ticks, mais il reessaie : 30 ticks de blocage donnent quelques essais, pas 30.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void blockedBufferIsNotRetriedEveryTick(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST);
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        List<ItemStack> disks = new ArrayList<>();
        int[] attempts = new int[1];
        int blocked = 30;
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            disks.addAll(AutocraftGameTests.removeDisks(helper));
            helper.assertTrue(assembler.accept(sticksGrid(), TOWARDS_PROVIDER), "la grille est acceptee");
        }).thenWaitUntil(() -> helper.assertTrue(holdsFourSticks(assembler), "la sortie est au tampon : " + assembler.buffer())).thenExecute(() -> {
            attempts[0] = assembler.giveBackAttempts();
        }).thenIdle(blocked).thenExecute(() -> {
            int tried = assembler.giveBackAttempts() - attempts[0];
            helper.assertTrue(tried >= blocked / (RETRY_TICKS + 1) - 1 && tried <= blocked / RETRY_TICKS + 1,
                    "un essai tous les " + RETRY_TICKS + " ticks, pas a chaque tick : " + tried + " essais en " + blocked + " ticks");
            helper.assertTrue(holdsFourSticks(assembler), "le tampon garde ses 4 batons : " + assembler.buffer());
            AutocraftGameTests.putDisksBack(helper, disks);
        }).thenWaitUntil(() -> helper.assertTrue(assembler.buffer().isEmpty(), "la place revenue, la sortie part : " + assembler.buffer()))
                .thenExecute(() -> helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.STICK) == 4, "les 4 batons sont dans le reseau"))
                .thenSucceed();
    }

    // --- Le fournisseur de motifs fait travailler l'assembleur ---

    /** Le reseau et son processeur sans aucun motif : l'unite de calcul des taches, qui ne fabrique rien elle-meme. */
    private static CraftingProcessorBlockEntity networkWithBareProcessor(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(PROCESSOR, PikoBlocks.CRAFTING_PROCESSOR.get());
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        processor.getEnergy().setStored(processor.getEnergy().getMaxEnergyStored());
        return processor;
    }

    /** Le motif d'etabli des batons : deux planches de chene (cases 0 et 3) font quatre batons. */
    private static ItemStack sticksPattern(GameTestHelper helper) {
        return StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
    }

    /** Lance {@code amount} exemplaires (l'unite est choisie seule : le processeur est la seule) et rend la tache, que le processeur porte. */
    private static CraftingJob launch(GameTestHelper helper, CraftingProcessorBlockEntity processor, Item item, long amount) {
        Launch launch = CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(item), amount, null, null);
        helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
        helper.assertTrue(processor.job() != null, "le processeur porte la tache");
        return processor.job();
    }

    /** Rien ne reste : ni dans le tampon, ni par terre, ni dans la tache, et l'assembleur est libre. */
    private static void assertSettled(GameTestHelper helper, MolecularAssemblerBlockEntity assembler, CraftingProcessorBlockEntity processor) {
        helper.assertTrue(processor.isIdle(), "la tache est finie");
        helper.assertTrue(assembler.buffer().isEmpty() && !assembler.isBusy(), "le tampon est vide, l'assembleur libre : " + assembler.buffer());
        helper.assertEntityNotPresent(EntityType.ITEM);
    }

    /**
     * Un fournisseur dont le motif est un motif d'etabli, avec un assembleur devant lui : la tache de 4 batons fait fabriquer la grille par
     * l'assembleur (2 planches, une operation), qui rend les 4 batons au fournisseur, donc au reseau. Rien ne tombe, rien ne reste. Le reseau
     * n'a pas d'energie a donner : les 20 FE de la grille se lisent sur la batterie de l'assembleur.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void providerWithAssemblerMakesSticks(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithBareProcessor(helper);
        StorageGameTests.withoutNetworkEnergy(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST, sticksPattern(helper));
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.OAK_PLANKS, 2), false).isEmpty(), "2 planches en stock");
            launch(helper, processor, Items.STICK, 4);
        }).thenWaitUntil(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 4, "les 4 batons ne sont pas au stock : " + StorageGameTests.stock(network, Items.STICK));
            helper.assertTrue(processor.isIdle(), "la tache n'est pas finie");
        }).thenExecute(() -> {
            assertSettled(helper, assembler, processor);
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.OAK_PLANKS) == 0, "les 2 planches ont ete consommees");
            helper.assertTrue(assembler.getEnergy().getEnergyStored() == FULL - 20, "20 FE pris sur la batterie de l'assembleur : " + assembler.getEnergy().getEnergyStored());
        }).thenSucceed();
    }

    /**
     * Les restes suivent le resultat : un pot de miel donne 3 sucres et laisse une fiole vide. La fiole n'est attendue par personne : elle part
     * au stockage avec le reste, et le tampon se vide.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void remaindersFollowTheResult(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithBareProcessor(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST, StorageGameTests.pattern(helper, Map.of(0, Items.HONEY_BOTTLE)));
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.HONEY_BOTTLE), false).isEmpty(), "1 bouteille de miel en stock");
            launch(helper, processor, Items.SUGAR, 3);
        }).thenWaitUntil(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.SUGAR) == 3, "les 3 sucres ne sont pas au stock : " + StorageGameTests.stock(network, Items.SUGAR));
            helper.assertTrue(StorageGameTests.stock(network, Items.GLASS_BOTTLE) == 1, "la fiole vide n'est pas au stock : " + StorageGameTests.stock(network, Items.GLASS_BOTTLE));
            helper.assertTrue(processor.isIdle() && assembler.buffer().isEmpty(), "la tache est finie et le tampon vide");
        }).thenExecute(() -> {
            assertSettled(helper, assembler, processor);
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.HONEY_BOTTLE) == 0, "la bouteille de miel est consommee");
        }).thenSucceed();
    }

    /**
     * Le reseau n'a plus de place (disques retires) pendant que l'assembleur fabrique, et la tache est annulee : la sortie reste dans le tampon,
     * entiere, rien ne tombe ; l'assembleur reste occupe. Les disques revenus, elle part au stockage.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void assemblerKeepsBufferWhenNetworkFull(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithBareProcessor(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST, sticksPattern(helper));
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        List<ItemStack> disks = new ArrayList<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.OAK_PLANKS, 2), false).isEmpty(), "2 planches en stock");
            launch(helper, processor, Items.STICK, 4);
        }).thenWaitUntil(() -> helper.assertTrue(assembler.isBusy(), "l'assembleur n'a pas encore sa grille")).thenExecute(() -> {
            processor.cancel(null);
            disks.addAll(AutocraftGameTests.removeDisks(helper));
        }).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(holdsFourSticks(assembler), "le tampon garde les 4 batons : " + assembler.buffer());
            helper.assertTrue(assembler.isBusy() && assembler.grid().isEmpty(), "occupe par son tampon seul");
            helper.assertTrue(itemsOnTheGround(helper, Items.STICK) == 0 && itemsOnTheGround(helper, Items.OAK_PLANKS) == 0, "rien ne tombe");
            AutocraftGameTests.putDisksBack(helper, disks);
        }).thenWaitUntil(() -> {
            helper.assertTrue(assembler.buffer().isEmpty(), "les disques revenus, le tampon n'est pas encore vide : " + assembler.buffer());
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.STICK) == 4, "les 4 batons ne sont pas au stock");
        }).thenExecute(() -> assertSettled(helper, assembler, processor)).thenSucceed();
    }

    /**
     * L'assembleur est casse pendant qu'il fabrique, au milieu d'une tache de 8 batons (deux operations de 2 planches). Par terre : exactement
     * la grille en cours (2 planches), avec l'assembleur ; rien n'est en double dans le stock (les 4 planches de la tache sont reparties entre
     * la grille et la memoire de la tache). La tache ne cherche pas un porteur absent : elle dit qu'il manque l'assembleur. Annulee, elle rend sa
     * memoire (2 planches) au stock : rien ne se perd, rien ne se cree, et la sortie de la premiere operation, qui ne viendra jamais, n'est plus
     * attendue.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void brokenAssemblerMidJobKeepsEverythingOnce(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithBareProcessor(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST, sticksPattern(helper));
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        CraftingJob[] job = new CraftingJob[1];
        String noAssembler = "gui.piko.craft.reason.no_assembler";
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.OAK_PLANKS, 4), false).isEmpty(), "4 planches en stock");
            job[0] = launch(helper, processor, Items.STICK, 8);
        }).thenWaitUntil(() -> helper.assertTrue(!assembler.grid().isEmpty(), "l'assembleur n'a pas encore sa grille")).thenExecute(() -> {
            helper.assertTrue(count(assembler.grid(), Items.OAK_PLANKS) == 2 && assembler.progress() < assembler.craftTicks() - 1,
                    "il travaille : sa grille a 2 planches, la fabrication n'est pas finie : " + assembler.grid() + " " + assembler.progress());
            helper.assertTrue(job[0].memory().get(AutocraftGameTests.key(Items.OAK_PLANKS)) == 2, "la tache garde les 2 autres planches : " + job[0].memory().view());
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.OAK_PLANKS) == 0, "le stock n'a plus rien : tout est reparti");
            helper.getLevel().destroyBlock(helper.absolutePos(ASSEMBLER), true);
        }).thenWaitUntil(() -> helper.assertTrue(reasonKey(job[0]).equals(noAssembler), "la raison : " + reasonKey(job[0]))).thenExecute(() -> {
            helper.assertTrue(itemsOnTheGround(helper, Items.OAK_PLANKS) == 2, "par terre : la grille, 2 planches : " + itemsOnTheGround(helper, Items.OAK_PLANKS));
            helper.assertTrue(itemsOnTheGround(helper, PikoItems.MOLECULAR_ASSEMBLER.get()) == 1, "et l'assembleur");
            helper.assertTrue(itemsOnTheGround(helper, Items.STICK) == 0, "pas un baton : la fabrication etait en cours");
            int others = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).size();
            helper.assertTrue(others == AutocraftGameTests.itemsOf(helper, Items.OAK_PLANKS).size() + 1, "rien d'autre ne tombe : " + others + " objets");
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_PLANKS) == 0 && StorageGameTests.stock(network, Items.STICK) == 0, "rien n'est apparu au stock");
            helper.assertTrue(processor.job() == job[0] && job[0].memory().get(AutocraftGameTests.key(Items.OAK_PLANKS)) == 2, "la tache garde sa memoire");
            processor.cancel(null);
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle(), "la tache annulee rend sa memoire")).thenExecute(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_PLANKS) == 2, "la memoire est au stock : " + StorageGameTests.stock(network, Items.OAK_PLANKS));
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 0, "aucun baton");
            helper.assertTrue(itemsOnTheGround(helper, Items.OAK_PLANKS) == 2, "et les 2 planches de la grille sont toujours les seules par terre");
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_PLANKS) + itemsOnTheGround(helper, Items.OAK_PLANKS) == 4, "les 4 planches du depart, ni plus ni moins");
        }).thenSucceed();
    }

    /**
     * Un motif d'etabli que rien ne fait travailler est ignore, et l'ecran le dit ({@code IGNORED_PATTERNS}). Un assembleur devant le
     * fournisseur le fait porter, et la note disparait ; l'assembleur casse, le motif est de nouveau ignore.
     */
    @GameTest(template = "empty5")
    public static void ignoredNoteDisappearsWithAssembler(GameTestHelper helper) {
        PatternProviderBlockEntity provider = AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST, sticksPattern(helper));
        helper.assertTrue(provider.guiValue(GuiValue.IGNORED_PATTERNS) == 1, "rien devant : un motif ignore : " + provider.guiValue(GuiValue.IGNORED_PATTERNS));
        helper.assertTrue(provider.heldPatterns().isEmpty(), "et il n'est pas porte : " + provider.heldPatterns());
        helper.assertTrue(provider.dormantPatterns().size() == 1 && provider.dormantPatterns().getFirst() instanceof CraftingPattern,
                "mais le fournisseur l'a, en dormant : " + provider.dormantPatterns());
        helper.setBlock(ASSEMBLER, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        helper.assertTrue(provider.guiValue(GuiValue.IGNORED_PATTERNS) == 0, "un assembleur devant : plus de note : " + provider.guiValue(GuiValue.IGNORED_PATTERNS));
        helper.assertTrue(provider.heldPatterns().size() == 1 && provider.heldPatterns().getFirst() instanceof CraftingPattern, "le motif est porte : " + provider.heldPatterns());
        helper.assertTrue(provider.dormantPatterns().isEmpty(), "plus rien ne dort : " + provider.dormantPatterns());
        helper.setBlock(ASSEMBLER, Blocks.AIR);
        helper.assertTrue(provider.guiValue(GuiValue.IGNORED_PATTERNS) == 1 && provider.heldPatterns().isEmpty(), "l'assembleur casse : de nouveau ignore");
        helper.assertTrue(provider.dormantPatterns().size() == 1, "et de nouveau dormant : " + provider.dormantPatterns());
        helper.succeed();
    }

    /**
     * Ce que le fournisseur dit de l'assembleur, dans l'ordre de la regle : un motif de traitement reste sans machine (l'assembleur n'a pas de
     * poignee d'objets) ; un motif d'etabli est pret, sans energie, ou occupe ; l'operation envoyee donne la grille a l'assembleur (face de
     * retour : celle qui touche le fournisseur), puis le fournisseur est occupe tant que son seul assembleur l'est. Un assembleur occupe rend
     * toutes les entrees.
     * Un seul tick : le test n'attend rien.
     */
    @GameTest(template = "empty5")
    public static void providerReadinessFollowsTheAssembler(GameTestHelper helper) {
        ItemStack sticksItem = sticksPattern(helper);
        CraftingPattern sticks = sticksItem.get(PikoDataComponents.CRAFTING_PATTERN.get());
        ProcessingPattern ore = new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(Items.IRON_ORE, 1)),
                List.of(AutocraftMachineGameTests.entry(Items.RAW_IRON, 2)));
        PatternProviderBlockEntity provider = AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST, sticksItem,
                AutocraftMachineGameTests.processingStack(ore));
        helper.assertTrue(provider.readiness(sticks) == Readiness.NO_MACHINE, "rien devant : pas de machine : " + provider.readiness(sticks));
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.assertTrue(provider.heldPatterns().equals(List.of(sticks, ore)), "les deux motifs sont portes, dans l'ordre des cases : " + provider.heldPatterns());
        helper.assertTrue(provider.readiness(sticks) == Readiness.READY, "libre et alimente : pret : " + provider.readiness(sticks));
        helper.assertTrue(provider.readiness(ore) == Readiness.NO_MACHINE, "un motif de traitement reste sans machine : " + provider.readiness(ore));
        assembler.getEnergy().setStored(0);
        helper.assertTrue(provider.readiness(sticks) == Readiness.NO_ENERGY, "sans energie : " + provider.readiness(sticks));
        assembler.getEnergy().setStored(FULL);

        helper.assertTrue(provider.run(sticks).isEmpty(), "l'assembleur prend tout : rien n'est rendu");
        helper.assertTrue(assembler.isBusy(), "il a la grille");
        helper.assertTrue(count(assembler.grid(), Items.OAK_PLANKS) == 2, "la grille du motif : 2 planches : " + assembler.grid());
        helper.assertTrue(assembler.returnSide() == TOWARDS_PROVIDER, "il rendra par la face du fournisseur : " + assembler.returnSide());
        helper.assertTrue(provider.readiness(sticks) == Readiness.BUSY, "son seul assembleur a la grille : occupe : " + provider.readiness(sticks));
        helper.assertTrue(provider.run(sticks).equals(sticks.inputs()), "l'assembleur occupe refuse : toutes les entrees sont rendues");
        helper.assertTrue(count(assembler.grid(), Items.OAK_PLANKS) == 2, "sa grille n'a pas change");
        helper.succeed();
    }

    /**
     * Le motif qui substitue : le stock n'a que des planches de bouleau, la tache tire de sa memoire la grille reelle (que la recette
     * confirme), et c'est elle, pas celle du motif, que le fournisseur donne a l'assembleur. Les planches de bouleau sont consommees.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void assemblerCraftsTheRealGridOfASubstitutingPattern(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = networkWithBareProcessor(helper);
        AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.EAST, AutocraftMachineGameTests.substituting(sticksPattern(helper)));
        MolecularAssemblerBlockEntity assembler = assembler(helper, ASSEMBLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.BIRCH_PLANKS, 2), false).isEmpty(), "2 planches de bouleau en stock");
            launch(helper, processor, Items.STICK, 4);
        }).thenWaitUntil(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 4, "les 4 batons ne sont pas au stock : " + StorageGameTests.stock(network, Items.STICK));
            helper.assertTrue(processor.isIdle(), "la tache n'est pas finie");
        }).thenExecute(() -> {
            assertSettled(helper, assembler, processor);
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.BIRCH_PLANKS) == 0, "les planches de bouleau sont consommees");
        }).thenSucceed();
    }
}
