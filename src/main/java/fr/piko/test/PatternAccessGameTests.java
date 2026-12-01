package fr.piko.test;

import static fr.piko.test.AutocraftGameTests.fakePlayer;
import static fr.piko.test.AutocraftGameTests.itemsOf;
import static fr.piko.test.AutocraftGameTests.key;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.menu.GuiValue;
import fr.piko.network.PatternAccessClickPayload;
import fr.piko.network.PatternAccessHoldersPayload;
import fr.piko.network.PatternAccessHoldersPayload.Holder;
import fr.piko.network.PatternAccessQuickMovePayload;
import fr.piko.network.PatternAccessSlotsPayload;
import fr.piko.network.PatternAccessSlotsPayload.SlotUpdate;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.HolderSettings;
import fr.piko.storage.Pattern;
import fr.piko.storage.PatternAccessGroup;
import fr.piko.storage.PatternAccessHost;
import fr.piko.storage.PatternAccessMenu;
import fr.piko.storage.PatternAccessView;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StorageNetworkManager;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Le terminal d'acces aux motifs, cote serveur : le reglage de visibilite des porteurs, leurs groupes, la liste complete puis les cases qui
 * changent, les gestes du joueur (prendre, poser, echanger, ranger dans l'inventaire, Maj + clic depuis l'inventaire) et les paquets, dont
 * les gardes et les bornes. Meme reseau que {@link StorageGameTests#buildNetwork} : ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1),
 * processeur (1,1,2), et le terminal d'acces sur le lecteur.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PatternAccessGameTests {
    /** Le terminal d'acces, au-dessus du lecteur. */
    static final BlockPos ACCESS = new BlockPos(2, 2, 1);
    /** Fournisseur A, au-dessus du cable : il sert le coffre en (1,3,1). */
    static final BlockPos PROVIDER_A = AutocraftMachineGameTests.PROVIDER_A;
    static final BlockPos CHEST = new BlockPos(1, 3, 1);
    /** Fournisseurs B et C, tournes vers l'est, devant deux broyeurs : un seul groupe. */
    static final BlockPos PROVIDER_B = AutocraftMachineGameTests.PROVIDER_B;
    static final BlockPos PROVIDER_C = new BlockPos(3, 1, 2);
    static final BlockPos MACHINE_B = AutocraftMachineGameTests.MACHINE_B;
    static final BlockPos MACHINE_C = new BlockPos(4, 1, 2);
    /** Le processeur de {@link StorageGameTests#processor} et un second, sans nom. */
    static final BlockPos PROCESSOR = new BlockPos(1, 1, 2);
    static final BlockPos PROCESSOR_2 = new BlockPos(2, 1, 2);
    /** Fournisseur D, au-dessus de B, tourne vers un cable de donnees. */
    static final BlockPos PROVIDER_D = new BlockPos(3, 2, 1);
    static final BlockPos CABLE_D = new BlockPos(3, 3, 1);

    record AccessBench(ServerPlayer player, PatternAccessMenu menu) {}

    /**
     * Le reseau, le terminal d'acces, les fournisseurs A, B et C (chacun avec en case 0 un motif de traitement a lui, qui le distingue des
     * autres dans la liste : fer brut, cuivre brut, or brut), le processeur, un joueur factice a 2 blocs et son menu (identifiant 7).
     */
    static AccessBench access(GameTestHelper helper, String name) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(ACCESS, PikoBlocks.PATTERN_ACCESS_TERMINAL.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        helper.setBlock(MACHINE_B, PikoBlocks.CRUSHER.get());
        helper.setBlock(MACHINE_C, PikoBlocks.CRUSHER.get());
        AutocraftMachineGameTests.provider(helper, PROVIDER_A, Direction.UP, marker(Items.GOLD_ORE, Items.RAW_GOLD));
        AutocraftMachineGameTests.provider(helper, PROVIDER_B, Direction.EAST, marker(Items.IRON_ORE, Items.RAW_IRON));
        AutocraftMachineGameTests.provider(helper, PROVIDER_C, Direction.EAST, marker(Items.COPPER_ORE, Items.RAW_COPPER));
        StorageGameTests.processor(helper);
        ServerPlayer player = fakePlayer(helper, name, GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 3.5));
        player.moveTo(near.x, near.y, near.z);
        PatternAccessMenu menu = new PatternAccessMenu(7, player.getInventory(), helper.absolutePos(ACCESS));
        player.containerMenu = menu;
        return new AccessBench(player, menu);
    }

    /** Un motif de traitement qui fait {@code output} depuis {@code input}. */
    private static ItemStack marker(Item input, Item output) {
        return AutocraftMachineGameTests.processingStack(new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(input, 1)),
                List.of(AutocraftMachineGameTests.entry(output, 1))));
    }

    /** Un autre motif de traitement : du charbon de bois depuis du bois. */
    private static ItemStack processingPattern() {
        return marker(Items.OAK_LOG, Items.CHARCOAL);
    }

    /** Un motif d'etabli : 4 batons depuis des planches. */
    private static ItemStack craftingPattern(GameTestHelper helper) {
        return StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
    }

    /** L'identifiant du porteur de la liste dont la case 0 porte le motif qui fait {@code output}. */
    static int idOf(PatternAccessHoldersPayload full, Item output) {
        for (Holder holder : full.holders()) {
            if (Pattern.of(holder.slots().get(0)).map(pattern -> pattern.outputs().containsKey(key(output))).orElse(false)) {
                return holder.id();
            }
        }
        throw new IllegalStateException("aucun porteur ne porte un motif qui fait " + output + " en case 0");
    }

    /** La liste en une ligne, pour un message d'echec. */
    private static String describe(@Nullable PatternAccessHoldersPayload full) {
        return full == null ? "rien" : full.holders().stream().map(h -> h.id() + ":" + h.icon().getItem() + ":" + h.group().getString() + (h.visible() ? "" : ":cache")).toList().toString();
    }

    private static void click(AccessBench b, int holderId, int slot, int action) {
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(b.menu().containerId, holderId, slot, action));
    }

    private static int patternsInInventory(ServerPlayer player) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            count += stack.is(PikoItems.PROCESSING_PATTERN.get()) || stack.is(PikoItems.CRAFTING_PATTERN.get()) ? 1 : 0;
        }
        return count;
    }

    private static int groundPatterns(GameTestHelper helper) {
        return itemsOf(helper, PikoItems.PROCESSING_PATTERN.get()).size() + itemsOf(helper, PikoItems.CRAFTING_PATTERN.get()).size();
    }

    private static PatternProviderBlockEntity provider(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    /**
     * Le processeur et le fournisseur : {@code guiValue(ACCESS_VISIBLE)} vaut 1 ; le bouton 5 le cache (0), la sauvegarde le garde (la cle
     * {@code "access_hidden"} n'est ecrite que pour un porteur cache), le bouton 5 le remontre et la cle disparait. Le numero 7 n'est pas
     * un bouton (le 6 est la face du fournisseur).
     */
    @GameTest(template = "empty5")
    public static void holderAccessVisibilityButton(GameTestHelper helper) {
        PatternProviderBlockEntity provider = AutocraftMachineGameTests.provider(helper, PROVIDER_A, Direction.UP);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_acces_bouton", GameType.SURVIVAL);
        var registries = helper.getLevel().registryAccess();
        for (BlockEntity host : List.of(provider, processor)) {
            String name = host.getClass().getSimpleName();
            fr.piko.menu.MachineGuiHost gui = (fr.piko.menu.MachineGuiHost) host;
            fr.piko.api.menu.MenuButtonHost buttons = (fr.piko.api.menu.MenuButtonHost) host;
            helper.assertTrue(HolderSettings.TOGGLE_ACCESS_VISIBLE == 5, "le bouton de visibilite est le numero 5");
            helper.assertTrue(gui.guiValue(GuiValue.ACCESS_VISIBLE) == 1 && ((PatternAccessHost) host).accessVisible(), name + " : visible au depart");
            helper.assertFalse(host.saveWithoutMetadata(registries).contains("access_hidden"), name + " : un porteur visible n'ecrit pas la cle");
            helper.assertTrue(buttons.menuButton(player, HolderSettings.TOGGLE_ACCESS_VISIBLE), name + " : le bouton 5 est un bouton");
            helper.assertTrue(gui.guiValue(GuiValue.ACCESS_VISIBLE) == 0 && !((PatternAccessHost) host).accessVisible(), name + " : cache");
            CompoundTag tag = host.saveWithoutMetadata(registries);
            helper.assertTrue(tag.getBoolean("access_hidden"), name + " : la cle est ecrite a vrai : " + tag.getAllKeys());
            // sauvegarde et relecture : toujours cache
            BlockEntity fresh = host instanceof PatternProviderBlockEntity
                    ? new PatternProviderBlockEntity(host.getBlockPos(), host.getBlockState())
                    : new CraftingProcessorBlockEntity(host.getBlockPos(), host.getBlockState());
            fresh.setLevel(helper.getLevel());
            fresh.loadWithComponents(tag, registries);
            helper.assertFalse(((PatternAccessHost) fresh).accessVisible(), name + " : relu cache");
            helper.assertTrue(buttons.menuButton(player, HolderSettings.TOGGLE_ACCESS_VISIBLE), name + " : le bouton 5 remontre");
            helper.assertTrue(gui.guiValue(GuiValue.ACCESS_VISIBLE) == 1, name + " : visible de nouveau");
            helper.assertFalse(host.saveWithoutMetadata(registries).contains("access_hidden"), name + " : la cle disparait");
            helper.assertFalse(buttons.menuButton(player, 7), name + " : le numero 7 n'est pas un bouton");
        }
        helper.succeed();
    }

    /** Un porteur d'avant le reglage (un NBT sans la cle) est visible : processeur et fournisseur. */
    @GameTest(template = "empty5")
    public static void oldHoldersAreVisible(GameTestHelper helper) {
        PatternProviderBlockEntity provider = AutocraftMachineGameTests.provider(helper, PROVIDER_A, Direction.UP);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        var registries = helper.getLevel().registryAccess();
        // le NBT de la phase 2 : les motifs seuls, sans priorite, mode bloquant ni reglage d'acces
        CompoundTag oldProvider = new CompoundTag();
        oldProvider.put("patterns", ((ItemStackHandler) provider.guiItems()).serializeNBT(registries));
        PatternProviderBlockEntity oldProviderBlock = new PatternProviderBlockEntity(provider.getBlockPos(), provider.getBlockState());
        oldProviderBlock.setLevel(helper.getLevel());
        oldProviderBlock.loadWithComponents(oldProvider, registries);
        helper.assertTrue(oldProviderBlock.accessVisible(), "un fournisseur d'avant le reglage est visible");
        CompoundTag oldProcessor = new CompoundTag();
        oldProcessor.put("patterns", ((ItemStackHandler) processor.guiItems()).serializeNBT(registries));
        CraftingProcessorBlockEntity oldProcessorBlock = new CraftingProcessorBlockEntity(processor.getBlockPos(), processor.getBlockState());
        oldProcessorBlock.setLevel(helper.getLevel());
        oldProcessorBlock.loadWithComponents(oldProcessor, registries);
        helper.assertTrue(oldProcessorBlock.accessVisible(), "un processeur d'avant le reglage est visible");
        helper.succeed();
    }

    /**
     * Les groupes : B et C devant des broyeurs sont un groupe (l'objet du broyeur et son nom), C cache ; A devant un coffre est dans celui du
     * coffre, et le nom donne a un coffre est son nom ; D, tourne vers un cable de donnees, est dans son propre groupe, pas dans celui du
     * cable ; un processeur est son objet et le nom de son bloc, jamais {@code cpuName()}, et deux processeurs sans nom sont un seul groupe
     * (un processeur nomme est a part). La liste a 6 porteurs, et une seconde lecture juste apres ne rend rien.
     */
    @GameTest(template = "empty5")
    public static void accessMenuGroupsHolders(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_groupes");
        helper.setBlock(PROCESSOR_2, PikoBlocks.CRAFTING_PROCESSOR.get());
        helper.setBlock(CABLE_D, PikoBlocks.DATA_CABLE.get());
        PatternProviderBlockEntity providerD = AutocraftMachineGameTests.provider(helper, PROVIDER_D, Direction.UP);
        provider(helper, PROVIDER_C).setAccessVisible(false);
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        CraftingProcessorBlockEntity processor2 = helper.getBlockEntity(PROCESSOR_2);

        PatternAccessHoldersPayload full = b.menu().fullUpdate();
        helper.assertTrue(full != null && full.containerId() == 7, "la liste complete part au premier appel");
        helper.assertTrue(full.holders().size() == 6, "6 porteurs : A, B, C, D et deux processeurs : " + full.holders().size());
        Component crusher = PikoBlocks.CRUSHER.get().getName();
        Holder holderB = full.holders().stream().filter(h -> h.id() == idOf(full, Items.RAW_IRON)).findFirst().orElseThrow();
        Holder holderC = full.holders().stream().filter(h -> h.id() == idOf(full, Items.RAW_COPPER)).findFirst().orElseThrow();
        Holder holderA = full.holders().stream().filter(h -> h.id() == idOf(full, Items.RAW_GOLD)).findFirst().orElseThrow();
        helper.assertTrue(holderB.icon().is(PikoItems.CRUSHER.get()) && holderB.group().equals(crusher) && holderB.visible(),
                "B : le broyeur, visible : " + holderB.icon() + " " + holderB.group());
        helper.assertTrue(holderC.icon().is(PikoItems.CRUSHER.get()) && holderC.group().equals(crusher) && !holderC.visible(),
                "C : le broyeur, cache : " + holderC.icon() + " " + holderC.group());
        helper.assertTrue(holderA.icon().is(Items.CHEST) && holderA.group().equals(Blocks.CHEST.getName()), "A : le coffre : " + holderA.icon() + " " + holderA.group());
        PatternAccessGroup groupD = providerD.accessGroup();
        helper.assertTrue(groupD.icon().is(PikoItems.PATTERN_PROVIDER.get()) && groupD.name().equals(PikoBlocks.PATTERN_PROVIDER.get().getName()),
                "D : son objet et son nom, jamais le cable de donnees : " + groupD);
        helper.assertTrue(full.holders().stream().noneMatch(h -> h.icon().is(PikoItems.DATA_CABLE.get())), "aucun groupe du cable de donnees");
        PatternAccessGroup groupP = processor.accessGroup();
        helper.assertTrue(groupP.icon().is(PikoItems.CRAFTING_PROCESSOR.get()) && groupP.name().equals(PikoBlocks.CRAFTING_PROCESSOR.get().getName()),
                "un processeur : son objet et le nom de son bloc : " + groupP);
        helper.assertFalse(groupP.name().equals(processor.cpuName()), "jamais cpuName(), qui porte les coordonnees");
        helper.assertTrue(groupP.sameAs(processor2.accessGroup()) && processor2.accessGroup().sameAs(groupP), "deux processeurs sans nom : un seul groupe");
        helper.assertTrue(full.holders().stream().filter(h -> h.group().equals(groupP.name())).count() == 2, "deux porteurs sous « processeur » dans la liste");
        helper.assertFalse(groupP.sameAs(providerD.accessGroup()) || holderA.group().equals(crusher), "un processeur, un fournisseur et un coffre sont des groupes a part");

        // le nom donne : celui d'un processeur nomme, celui d'un coffre nomme (Nameable)
        ItemStack named = new ItemStack(PikoItems.CRAFTING_PROCESSOR.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Atelier"));
        processor2.applyComponentsFromItemStack(named);
        helper.assertTrue(processor2.accessGroup().name().getString().equals("Atelier") && !processor2.accessGroup().sameAs(groupP),
                "un processeur nomme est dans son groupe : " + processor2.accessGroup());
        ItemStack namedChest = new ItemStack(Items.CHEST);
        namedChest.set(DataComponents.CUSTOM_NAME, Component.literal("Coffre a outils"));
        helper.getBlockEntity(CHEST).applyComponentsFromItemStack(namedChest);
        helper.assertTrue(provider(helper, PROVIDER_A).accessGroup().name().getString().equals("Coffre a outils"), "le coffre nomme donne son nom au groupe");

        helper.assertTrue(b.menu().fullUpdate() == null, "une seconde lecture juste apres ne rend rien");
        helper.succeed();
    }

    /**
     * Un motif au curseur entre dans une case vide d'un porteur distant (B, case 4) : le curseur est vide et le reseau voit le motif. Cliquer
     * la case, curseur vide, le rend au curseur ; la case est vide et le reseau ne le voit plus. Un motif d'etabli au curseur echange avec
     * celui d'une case pleine (le curseur n'en porte qu'un, la case l'accepte) ; avec deux, rien ne bouge.
     */
    @GameTest(template = "empty5")
    public static void remoteInsertAndExtract(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_inserer");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        PatternAccessHoldersPayload full = b.menu().fullUpdate();
        int idB = idOf(full, Items.RAW_IRON);
        int idP = idOfProcessor(full);
        helper.assertTrue(providerB.heldPatterns().size() == 1, "B porte son motif repere");
        ItemStack pattern = processingPattern();
        b.menu().setCarried(pattern.copy());
        click(b, idB, 4, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(b.menu().getCarried().isEmpty(), "le curseur est vide : " + b.menu().getCarried());
        helper.assertTrue(ItemStack.matches(providerB.guiItems().getStackInSlot(4), pattern), "B porte le motif en case 4");
        helper.assertTrue(providerB.heldPatterns().size() == 2 && StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(ACCESS)).holders()
                .contains(helper.absolutePos(PROVIDER_B)), "le reseau voit le changement : " + providerB.heldPatterns().size() + " motifs portes");

        click(b, idB, 4, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(ItemStack.matches(b.menu().getCarried(), pattern), "le motif est au curseur : " + b.menu().getCarried());
        helper.assertTrue(providerB.guiItems().getStackInSlot(4).isEmpty() && providerB.heldPatterns().size() == 1, "la case est vide, le reseau ne le voit plus");

        // deux motifs au curseur sur une case pleine : rien ne bouge ; avec un seul : echange
        ItemStack crafting = craftingPattern(helper);
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        ItemStack before = processor.guiItems().getStackInSlot(0).copy();
        b.menu().setCarried(new ItemStack(PikoItems.CRAFTING_PATTERN.get(), 2));
        click(b, idP, 0, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(b.menu().getCarried().getCount() == 2 && ItemStack.matches(processor.guiItems().getStackInSlot(0), before), "deux motifs : pas d'echange");
        b.menu().setCarried(crafting.copy());
        click(b, idP, 0, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(ItemStack.matches(b.menu().getCarried(), before) && ItemStack.matches(processor.guiItems().getStackInSlot(0), crafting),
                "un seul motif : la case et le curseur s'echangent");
        helper.succeed();
    }

    /** L'identifiant du processeur de la liste : celui dont la case 0 porte un motif d'etabli. */
    private static int idOfProcessor(PatternAccessHoldersPayload full) {
        for (Holder holder : full.holders()) {
            if (holder.slots().get(0).is(PikoItems.CRAFTING_PATTERN.get())) {
                return holder.id();
            }
        }
        throw new IllegalStateException("pas de processeur dans la liste");
    }

    /** Trois pierres au curseur ne vont ni dans une case vide, ni dans une case pleine, ni a la place d'un motif ; les motifs sont les seuls objets acceptes. */
    @GameTest(template = "empty5")
    public static void nonPatternIsRefused(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_refus");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        int idB = idOf(b.menu().fullUpdate(), Items.RAW_IRON);
        for (int slot : new int[] {4, 0}) {
            ItemStack before = providerB.guiItems().getStackInSlot(slot).copy();
            b.menu().setCarried(new ItemStack(Items.STONE, 3));
            click(b, idB, slot, PatternAccessClickPayload.PICKUP);
            helper.assertTrue(b.menu().getCarried().is(Items.STONE) && b.menu().getCarried().getCount() == 3, "case " + slot + " : le curseur garde ses 3 pierres");
            helper.assertTrue(ItemStack.matches(providerB.guiItems().getStackInSlot(slot), before), "case " + slot + " : la case n'a pas bouge");
        }
        // un motif vierge n'est pas un motif encode : refuse aussi
        b.menu().setCarried(new ItemStack(PikoItems.BLANK_PATTERN.get()));
        click(b, idB, 4, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(b.menu().getCarried().is(PikoItems.BLANK_PATTERN.get()) && providerB.guiItems().getStackInSlot(4).isEmpty(), "un motif vierge ne va pas non plus");
        helper.succeed();
    }

    /** Le processeur refuse un motif de traitement dans une case vide (sa case ne prend que les motifs d'etabli), et accepte celui d'etabli. */
    @GameTest(template = "empty5")
    public static void processorRefusesProcessingPattern(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_processeur");
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        int idP = idOfProcessor(b.menu().fullUpdate());
        ItemStack processing = processingPattern();
        b.menu().setCarried(processing.copy());
        click(b, idP, 2, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(ItemStack.matches(b.menu().getCarried(), processing) && processor.guiItems().getStackInSlot(2).isEmpty(),
                "le motif de traitement reste au curseur, la case reste vide");
        ItemStack crafting = craftingPattern(helper);
        b.menu().setCarried(crafting.copy());
        click(b, idP, 2, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(b.menu().getCarried().isEmpty() && ItemStack.matches(processor.guiItems().getStackInSlot(2), crafting), "le motif d'etabli entre");
        helper.assertTrue(processor.heldPatterns().size() == 3, "le processeur porte trois motifs : " + processor.heldPatterns().size());
        helper.succeed();
    }

    /**
     * Maj + clic d'un motif de l'inventaire : il entre dans la premiere case libre des porteurs affiches, dans l'ordre, mais seulement s'ils
     * sont tous dans un meme groupe. B et C (un groupe) : la case 1 de B ; [C, B] : la case 1 de C ; B plein : C. [A, B] (deux groupes), un
     * identifiant inconnu, une case d'inventaire hors de l'inventaire, une case sans motif : rien ne bouge. Le motif est pris dans l'inventaire.
     */
    @GameTest(template = "empty5")
    public static void quickMoveOnlyIntoASingleGroup(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_ranger");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        PatternProviderBlockEntity providerC = provider(helper, PROVIDER_C);
        PatternProviderBlockEntity providerA = provider(helper, PROVIDER_A);
        PatternAccessHoldersPayload full = b.menu().fullUpdate();
        int idA = idOf(full, Items.RAW_GOLD);
        int idB = idOf(full, Items.RAW_IRON);
        int idC = idOf(full, Items.RAW_COPPER);
        ItemStack pattern = processingPattern();
        b.player().getInventory().setItem(9, pattern.copy());

        b.menu().quickMovePattern(9, List.of(idA, idB));
        b.menu().quickMovePattern(9, List.of(idB, 999));
        b.menu().quickMovePattern(40, List.of(idB, idC));
        b.menu().quickMovePattern(-1, List.of(idB, idC));
        b.menu().quickMovePattern(9, List.of());
        b.menu().quickMovePattern(10, List.of(idB, idC));
        helper.assertTrue(ItemStack.matches(b.player().getInventory().getItem(9), pattern), "deux groupes, id inconnu, case hors inventaire ou sans motif : rien ne bouge");
        helper.assertTrue(providerA.heldPatterns().size() == 1 && providerB.heldPatterns().size() == 1 && providerC.heldPatterns().size() == 1,
                "aucun porteur n'a rien recu");

        b.menu().quickMovePattern(9, List.of(idB, idC));
        helper.assertTrue(b.player().getInventory().getItem(9).isEmpty(), "le motif quitte l'inventaire");
        helper.assertTrue(ItemStack.matches(providerB.guiItems().getStackInSlot(1), pattern) && providerC.guiItems().getStackInSlot(1).isEmpty(),
                "un motif dans la premiere case libre de B (la case 1 : la 0 porte le motif repere)");

        b.player().getInventory().setItem(9, pattern.copy());
        b.menu().quickMovePattern(9, List.of(idC, idB));
        helper.assertTrue(ItemStack.matches(providerC.guiItems().getStackInSlot(1), pattern), "dans l'ordre de la liste : C d'abord");

        // B plein : le suivant des porteurs affiches
        for (int slot = 1; slot < PatternAccessMenu.SLOTS_PER_HOLDER; slot++) {
            providerB.guiItems().setStackInSlot(slot, pattern.copy());
        }
        b.player().getInventory().setItem(9, pattern.copy());
        b.menu().quickMovePattern(9, List.of(idB, idC));
        helper.assertTrue(ItemStack.matches(providerC.guiItems().getStackInSlot(2), pattern), "B est plein : le motif va dans C, case 2");
        helper.assertTrue(patternsInInventory(b.player()) == 0, "un seul motif a bouge a chaque geste");

        // un objet qui n'est pas un motif ne bouge pas
        b.player().getInventory().setItem(9, new ItemStack(Items.STONE));
        b.menu().quickMovePattern(9, List.of(idC));
        helper.assertTrue(b.player().getInventory().getItem(9).is(Items.STONE), "une pierre ne se range pas");
        helper.succeed();
    }

    /**
     * Les porteurs d'un groupe d'assembleur moleculaire (des fournisseurs devant un assembleur) n'acceptent par Maj + clic que les motifs
     * d'etabli, comme dans AE2 : un motif de traitement ne bouge pas, un motif d'etabli entre.
     */
    @GameTest(template = "empty5")
    public static void quickMoveIntoAssemblerGroupTakesOnlyCraftingPatterns(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_assembleur");
        helper.setBlock(MACHINE_B, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        helper.setBlock(MACHINE_C, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        PatternProviderBlockEntity providerC = provider(helper, PROVIDER_C);
        PatternAccessHoldersPayload full = b.menu().fullUpdate();
        int idB = idOf(full, Items.RAW_IRON);
        int idC = idOf(full, Items.RAW_COPPER);
        helper.assertTrue(providerB.accessGroup().icon().is(PikoItems.MOLECULAR_ASSEMBLER.get()) && providerB.accessGroup().sameAs(providerC.accessGroup()),
                "B et C : un groupe, celui de l'assembleur : " + providerB.accessGroup());

        ItemStack processing = processingPattern();
        b.player().getInventory().setItem(9, processing.copy());
        b.menu().quickMovePattern(9, List.of(idB, idC));
        helper.assertTrue(ItemStack.matches(b.player().getInventory().getItem(9), processing) && providerB.guiItems().getStackInSlot(1).isEmpty()
                && providerC.guiItems().getStackInSlot(1).isEmpty(), "un motif de traitement ne bouge pas");

        ItemStack crafting = craftingPattern(helper);
        b.player().getInventory().setItem(10, crafting.copy());
        b.menu().quickMovePattern(10, List.of(idB, idC));
        helper.assertTrue(b.player().getInventory().getItem(10).isEmpty() && ItemStack.matches(providerB.guiItems().getStackInSlot(1), crafting),
                "un motif d'etabli entre dans la premiere case libre de B");
        helper.succeed();
    }

    /**
     * Le Maj + clic donne l'index d'{@code Inventory} de la case ({@code slot.getContainerSlot()}), jamais l'index de la case du menu : la
     * case 0 du menu est l'index 9, la barre (index 0 a 8) est aux cases 27 a 35 du menu. Deux motifs, un dans la case 0 du menu et un dans la
     * premiere case de la barre : l'index de conteneur de chaque case range son motif, et celui-la seulement.
     */
    @GameTest(template = "empty5")
    public static void quickMoveTakesInventoryIndexesNotMenuSlots(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_index");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        int idB = idOf(b.menu().fullUpdate(), Items.RAW_IRON);
        ItemStack inMain = processingPattern();
        ItemStack inHotbar = marker(Items.OAK_LOG, Items.RAW_GOLD);
        b.player().getInventory().setItem(9, inMain.copy());
        b.player().getInventory().setItem(0, inHotbar.copy());
        Slot first = b.menu().slots.get(0);
        Slot hotbar = b.menu().slots.get(27);
        helper.assertTrue(first.index == 0 && first.getContainerSlot() == 9 && hotbar.index == 27 && hotbar.getContainerSlot() == 0,
                "case 0 du menu = index 9, case 27 du menu = index 0 : " + first.getContainerSlot() + " et " + hotbar.getContainerSlot());
        b.menu().quickMovePattern(hotbar.getContainerSlot(), List.of(idB));
        helper.assertTrue(b.player().getInventory().getItem(0).isEmpty() && ItemStack.matches(providerB.guiItems().getStackInSlot(1), inHotbar)
                && ItemStack.matches(b.player().getInventory().getItem(9), inMain), "l'index 0 range le motif de la barre, pas celui de la case 0 du menu");
        b.menu().quickMovePattern(first.getContainerSlot(), List.of(idB));
        helper.assertTrue(b.player().getInventory().getItem(9).isEmpty() && ItemStack.matches(providerB.guiItems().getStackInSlot(2), inMain),
                "l'index 9 range celui de la case 0 du menu");
        helper.succeed();
    }

    /**
     * Un porteur qui rend son motif a l'inventaire : QUICK_MOVE le fait passer. Avec un inventaire plein (de terre, jusqu'a la barre), le motif
     * reste dans sa case, et rien ne tombe par terre ni ne se perd.
     */
    @GameTest(template = "empty5")
    public static void quickMoveBackToFullInventoryKeepsPattern(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_inventaire_plein");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        int idB = idOf(b.menu().fullUpdate(), Items.RAW_IRON);
        ItemStack marker = providerB.guiItems().getStackInSlot(0).copy();
        for (int i = 0; i < 36; i++) {
            b.player().getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        click(b, idB, 0, PatternAccessClickPayload.QUICK_MOVE);
        helper.assertTrue(ItemStack.matches(providerB.guiItems().getStackInSlot(0), marker), "le motif reste dans B");
        helper.assertTrue(patternsInInventory(b.player()) == 0 && groundPatterns(helper) == 0, "rien dans l'inventaire ni par terre");
        helper.assertTrue(b.menu().getCarried().isEmpty(), "rien au curseur");

        // de la place : le motif passe, une seule fois
        b.player().getInventory().setItem(20, ItemStack.EMPTY);
        click(b, idB, 0, PatternAccessClickPayload.QUICK_MOVE);
        helper.assertTrue(providerB.guiItems().getStackInSlot(0).isEmpty(), "la case est vide");
        helper.assertTrue(ItemStack.matches(b.player().getInventory().getItem(20), marker) && patternsInInventory(b.player()) == 1 && groundPatterns(helper) == 0,
                "le motif est dans l'inventaire, une fois");
        click(b, idB, 0, PatternAccessClickPayload.QUICK_MOVE);
        helper.assertTrue(patternsInInventory(b.player()) == 1, "une case vide ne donne rien");
        helper.succeed();
    }

    /**
     * Un porteur casse menu ouvert n'est plus touche : B est casse (son motif tombe, comme avant) et C, qui n'etait relie au reseau que par
     * B, n'en fait plus partie. Un clic sur l'un ou l'autre ne fait rien et ne plante pas : le curseur garde son motif, C ne prend rien, et le
     * motif de B tombe une seule fois.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void clickOnRemovedHolderIsIgnored(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_casse");
        PatternProviderBlockEntity providerC = provider(helper, PROVIDER_C);
        PatternAccessHoldersPayload full = b.menu().fullUpdate();
        int idB = idOf(full, Items.RAW_IRON);
        int idC = idOf(full, Items.RAW_COPPER);
        helper.destroyBlock(PROVIDER_B);
        helper.assertTrue(groundPatterns(helper) == 1, "le motif de B est tombe : " + groundPatterns(helper));
        ItemStack pattern = processingPattern();
        b.menu().setCarried(pattern.copy());
        click(b, idB, 0, PatternAccessClickPayload.PICKUP);
        click(b, idB, 4, PatternAccessClickPayload.PICKUP);
        click(b, idB, 0, PatternAccessClickPayload.QUICK_MOVE);
        click(b, idC, 4, PatternAccessClickPayload.PICKUP);
        b.menu().quickMovePattern(9, List.of(idB));
        b.player().getInventory().setItem(9, pattern.copy());
        b.menu().quickMovePattern(9, List.of(idB));
        b.menu().quickMovePattern(9, List.of(idC));
        b.menu().quickMovePattern(9, List.of(idB, idC));
        helper.assertTrue(ItemStack.matches(b.menu().getCarried(), pattern), "le curseur garde son motif");
        helper.assertTrue(providerC.guiItems().getStackInSlot(4).isEmpty() && providerC.guiItems().getStackInSlot(1).isEmpty(), "C, hors du reseau, ne recoit rien");
        helper.assertTrue(ItemStack.matches(b.player().getInventory().getItem(9), pattern), "le motif de l'inventaire n'a pas bouge");
        helper.assertTrue(groundPatterns(helper) == 1, "rien n'a ete duplique : " + groundPatterns(helper));
        helper.succeed();
    }

    /** Un joueur de plus devant le meme terminal d'acces, avec son propre menu (identifiant 8) : le reseau est celui de {@link #access}. */
    private static AccessBench anotherViewer(GameTestHelper helper, String name) {
        ServerPlayer player = fakePlayer(helper, name, GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 3.5));
        player.moveTo(near.x, near.y, near.z);
        PatternAccessMenu menu = new PatternAccessMenu(8, player.getInventory(), helper.absolutePos(ACCESS));
        player.containerMenu = menu;
        return new AccessBench(player, menu);
    }

    /**
     * Deux joueurs devant le meme terminal prennent le meme motif : un seul l'obtient, le clic de l'autre ne fait rien, et rien n'est duplique
     * ni perdu. Les identifiants de porteur sont ceux de chaque menu. Au clic (le curseur) comme en Maj + clic (l'inventaire) ; puis chacun
     * pose un motif dans la meme case vide : le premier y entre, le second l'echange (les deux motifs existent toujours, un dans la case,
     * l'autre au curseur du second).
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void twoPlayersTakingTheSamePatternGetItOnce(GameTestHelper helper) {
        AccessBench first = access(helper, "piko_acces_deux_a");
        AccessBench second = anotherViewer(helper, "piko_acces_deux_b");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        PatternProviderBlockEntity providerC = provider(helper, PROVIDER_C);
        PatternAccessHoldersPayload firstList = first.menu().fullUpdate();
        PatternAccessHoldersPayload secondList = second.menu().fullUpdate();
        int bForFirst = idOf(firstList, Items.RAW_IRON);
        int bForSecond = idOf(secondList, Items.RAW_IRON);
        int cForFirst = idOf(firstList, Items.RAW_COPPER);
        int cForSecond = idOf(secondList, Items.RAW_COPPER);
        ItemStack patternB = providerB.accessSlots().getStackInSlot(0).copy();
        helper.assertFalse(patternB.isEmpty(), "B porte son motif en case 0");

        // au clic : les deux visent la case 0 de B ; le premier la vide au curseur, le second ne trouve plus rien
        click(first, bForFirst, 0, PatternAccessClickPayload.PICKUP);
        click(second, bForSecond, 0, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(ItemStack.matches(first.menu().getCarried(), patternB), "le premier a le motif au curseur : " + first.menu().getCarried());
        helper.assertTrue(second.menu().getCarried().isEmpty() && providerB.accessSlots().getStackInSlot(0).isEmpty(), "le second n'a rien, la case est vide");

        // en Maj + clic : les deux visent la case 0 de C ; le premier la recoit dans son inventaire, le second rien
        ItemStack patternC = providerC.accessSlots().getStackInSlot(0).copy();
        click(first, cForFirst, 0, PatternAccessClickPayload.QUICK_MOVE);
        click(second, cForSecond, 0, PatternAccessClickPayload.QUICK_MOVE);
        helper.assertTrue(patternsInInventory(first.player()) == 1 && patternsInInventory(second.player()) == 0,
                "le motif de C est chez le premier, une seule fois : " + patternsInInventory(first.player()) + " et " + patternsInInventory(second.player()));
        helper.assertTrue(ItemStack.matches(findPattern(first.player()), patternC) && providerC.accessSlots().getStackInSlot(0).isEmpty(), "c'est bien le motif de C, sa case est vide");
        helper.assertTrue(groundPatterns(helper) == 0, "rien par terre");

        // la meme case vide recoit un motif de chacun : le premier y entre, le second echange avec lui
        ItemStack firstOwn = processingPattern();
        ItemStack secondOwn = marker(Items.OAK_LOG, Items.OAK_PLANKS);
        first.menu().setCarried(firstOwn.copy());
        second.menu().setCarried(secondOwn.copy());
        click(first, bForFirst, 4, PatternAccessClickPayload.PICKUP);
        click(second, bForSecond, 4, PatternAccessClickPayload.PICKUP);
        helper.assertTrue(first.menu().getCarried().isEmpty(), "le motif du premier est dans la case");
        helper.assertTrue(ItemStack.matches(providerB.accessSlots().getStackInSlot(4), secondOwn) && ItemStack.matches(second.menu().getCarried(), firstOwn),
                "le second a echange : sa case, le motif du premier au curseur : " + providerB.accessSlots().getStackInSlot(4) + " / " + second.menu().getCarried());
        helper.assertTrue(groundPatterns(helper) == 0, "toujours rien par terre : " + groundPatterns(helper));
        helper.succeed();
    }

    /** Le premier motif de l'inventaire du joueur ({@link ItemStack#EMPTY} s'il n'en a pas). */
    private static ItemStack findPattern(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(PikoItems.PROCESSING_PATTERN.get()) || stack.is(PikoItems.CRAFTING_PATTERN.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * La liste complete part une fois, puis seules les cases changees : un motif pose dans B par sa case donne une mise a jour (B, case, motif),
     * une seule fois ; le retirer en donne une avec une pile vide. Un autre porteur qui change sa visibilite attend la lecture suivante (20
     * ticks) : alors la liste repart, avec la visibilite, et les identifiants n'ont pas change ; une lecture sans changement ne rend rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void accessUpdatesAreIncremental(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_incremental");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        PatternAccessHoldersPayload full = b.menu().fullUpdate();
        int idB = idOf(full, Items.RAW_IRON);
        helper.assertTrue(b.menu().slotUpdates().isEmpty(), "rien n'a change depuis la liste complete");
        ItemStack pattern = processingPattern();
        helper.assertTrue(providerB.accessSlots().insertItem(3, pattern.copy(), false).isEmpty(), "le motif entre dans B par sa case");
        List<SlotUpdate> updates = b.menu().slotUpdates();
        helper.assertTrue(updates.size() == 1 && updates.getFirst().holderId() == idB && updates.getFirst().slot() == 3
                && ItemStack.matches(updates.getFirst().stack(), pattern), "une mise a jour (B, case 3, motif) : " + updates);
        helper.assertTrue(b.menu().slotUpdates().isEmpty(), "le meme changement n'est envoye qu'une fois");
        providerB.accessSlots().extractItem(3, 1, false);
        updates = b.menu().slotUpdates();
        helper.assertTrue(updates.size() == 1 && updates.getFirst().slot() == 3 && updates.getFirst().stack().isEmpty(), "la case videe : une pile vide : " + updates);

        // la visibilite change : la liste ne se relit qu'apres REFRESH_TICKS
        provider(helper, PROVIDER_C).setAccessVisible(false);
        helper.assertTrue(b.menu().fullUpdate() == null, "la liste n'est pas relue avant " + PatternAccessMenu.REFRESH_TICKS + " ticks");
        helper.runAfterDelay(PatternAccessMenu.REFRESH_TICKS + 1, () -> {
            PatternAccessHoldersPayload again = b.menu().fullUpdate();
            helper.assertTrue(again != null && again.holders().stream().filter(h -> !h.visible()).count() == 1, "la liste repart avec C cache");
            helper.assertTrue(idOf(again, Items.RAW_IRON) == idB, "l'identifiant de B n'a pas change");
            helper.assertTrue(b.menu().fullUpdate() == null, "puis plus rien tout de suite");
            // la lecture suivante a lieu, rien n'a change depuis : rien ne part
            helper.runAfterDelay(PatternAccessMenu.REFRESH_TICKS + 1, () -> {
                PatternAccessHoldersPayload third = b.menu().fullUpdate();
                helper.assertTrue(third == null, "rien n'a change : la lecture suivante ne renvoie rien, mais : " + describe(again) + " puis " + describe(third));
                helper.succeed();
            });
        });
    }

    /**
     * Un porteur qui disparait un instant garde son identifiant quand il revient : B est casse (C, que B seul relie au reseau, part avec lui),
     * la liste repart sans eux, puis B est repose a la meme place : la liste repart avec eux, sous leurs identifiants d'avant. L'ecran epingle
     * ses porteurs par identifiant : un epingle ne doit pas perdre sa place parce qu'un chunk s'est decharge ou un cable a ete casse puis repose.
     */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void accessIdsSurviveADisappearance(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_retour");
        PatternAccessHoldersPayload first = b.menu().fullUpdate();
        int idB = idOf(first, Items.RAW_IRON);
        int idC = idOf(first, Items.RAW_COPPER);
        helper.destroyBlock(PROVIDER_B);
        helper.runAfterDelay(PatternAccessMenu.REFRESH_TICKS + 1, () -> {
            PatternAccessHoldersPayload gone = b.menu().fullUpdate();
            helper.assertTrue(gone != null && gone.holders().size() == first.holders().size() - 2
                    && gone.holders().stream().noneMatch(h -> h.id() == idB || h.id() == idC), "B et C ne sont plus dans la liste : " + describe(gone));
            AutocraftMachineGameTests.provider(helper, PROVIDER_B, Direction.EAST, marker(Items.IRON_ORE, Items.RAW_IRON));
            helper.runAfterDelay(PatternAccessMenu.REFRESH_TICKS + 1, () -> {
                PatternAccessHoldersPayload back = b.menu().fullUpdate();
                helper.assertTrue(back != null && back.holders().size() == first.holders().size(), "B et C sont revenus : " + describe(back));
                helper.assertTrue(idOf(back, Items.RAW_IRON) == idB && idOf(back, Items.RAW_COPPER) == idC,
                        "avec leurs identifiants d'avant (" + idB + " et " + idC + ") : " + describe(back));
                helper.succeed();
            });
        });
    }

    /**
     * Le graphe du reseau est calcule depuis le bloc qui le demande, et garde pour tous ses membres : ses porteurs sont dans l'ordre de ce
     * parcours, qui n'est pas toujours le meme. La liste du terminal d'acces suit ses identifiants, pas l'ordre du graphe : un graphe recalcule
     * depuis un autre bloc ne la fait pas repartir.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void accessListKeepsItsOrderWhoeverComputedTheGraph(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_ordre");
        PatternAccessHoldersPayload first = b.menu().fullUpdate();
        List<BlockPos> fromAccess = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(ACCESS)).holders();
        StorageNetworkManager.invalidate(helper.getLevel());
        List<BlockPos> fromC = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(PROVIDER_C)).holders();
        helper.assertTrue(first != null && !fromAccess.equals(fromC), "le graphe donne ses porteurs dans un autre ordre selon le bloc qui le calcule : " + fromAccess + " et " + fromC);
        helper.assertTrue(StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(ACCESS)).holders().equals(fromC), "et le terminal recoit celui de C");
        helper.runAfterDelay(PatternAccessMenu.REFRESH_TICKS + 1, () -> {
            helper.assertTrue(b.menu().fullUpdate() == null, "le meme reseau, dans un autre ordre : la liste ne repart pas");
            helper.succeed();
        });
    }

    /**
     * Les paquets : un autre identifiant de menu, un spectateur, un joueur trop loin, un porteur inconnu, une case 9, une action 7 ne font
     * rien. Les listes sont bornees au decodage (257 identifiants, 257 porteurs, 2 305 mises a jour, 10 cases : exceptions), et une pile vide
     * (porteur sans icone, case vide) fait l'aller-retour par le codec sans exception.
     */
    @GameTest(template = "empty5")
    public static void accessPayloadsIgnoreForeignMenuAndAreBounded(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_paquets");
        PatternProviderBlockEntity providerB = provider(helper, PROVIDER_B);
        int idB = idOf(b.menu().fullUpdate(), Items.RAW_IRON);
        ItemStack pattern = processingPattern();
        b.menu().setCarried(pattern.copy());
        b.player().getInventory().setItem(9, pattern.copy());
        ItemStack marker = providerB.guiItems().getStackInSlot(0).copy();

        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(8, idB, 4, PatternAccessClickPayload.PICKUP));
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, 999, 4, PatternAccessClickPayload.PICKUP));
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, idB, 9, PatternAccessClickPayload.PICKUP));
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, idB, -1, PatternAccessClickPayload.PICKUP));
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, idB, 4, 7));
        PatternAccessQuickMovePayload.apply(b.player(), new PatternAccessQuickMovePayload(8, 9, List.of(idB)));
        PatternAccessQuickMovePayload.apply(b.player(), new PatternAccessQuickMovePayload(7, 9, List.of(999)));
        helper.assertTrue(providerB.guiItems().getStackInSlot(4).isEmpty() && providerB.guiItems().getStackInSlot(1).isEmpty()
                && ItemStack.matches(providerB.guiItems().getStackInSlot(0), marker), "B n'a pas bouge");
        helper.assertTrue(ItemStack.matches(b.menu().getCarried(), pattern) && ItemStack.matches(b.player().getInventory().getItem(9), pattern),
                "le curseur et l'inventaire n'ont pas bouge");

        // un autre menu ouvert : le paquet d'un menu d'acces, avec le bon identifiant, ne trouve pas le menu
        b.player().containerMenu = b.player().inventoryMenu;
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, idB, 4, PatternAccessClickPayload.PICKUP));
        helper.assertTrue(providerB.guiItems().getStackInSlot(4).isEmpty(), "pas de menu d'acces ouvert : rien");
        b.player().containerMenu = b.menu();

        // un spectateur et un joueur trop loin ne s'en servent pas non plus
        b.player().setGameMode(GameType.SPECTATOR);
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, idB, 4, PatternAccessClickPayload.PICKUP));
        helper.assertTrue(providerB.guiItems().getStackInSlot(4).isEmpty(), "un spectateur n'agit pas");
        b.player().setGameMode(GameType.SURVIVAL);
        Vec3 near = b.player().position();
        Vec3 far = helper.absoluteVec(new Vec3(40.5, 2, 40.5));
        b.player().moveTo(far.x, far.y, far.z);
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, idB, 4, PatternAccessClickPayload.PICKUP));
        helper.assertTrue(providerB.guiItems().getStackInSlot(4).isEmpty(), "trop loin : rien");
        b.player().moveTo(near.x, near.y, near.z);
        PatternAccessClickPayload.apply(b.player(), new PatternAccessClickPayload(7, idB, 4, PatternAccessClickPayload.PICKUP));
        helper.assertTrue(ItemStack.matches(providerB.guiItems().getStackInSlot(4), pattern), "a portee, le meme paquet marche");

        // bornes de decodage : un paquet qui annonce plus que la borne est refuse
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i <= PatternAccessMenu.MAX_HOLDERS; i++) {
            ids.add(i);
        }
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        buf.writeVarInt(7);
        buf.writeVarInt(9);
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).encode(buf, ids);
        assertThrows(helper, () -> PatternAccessQuickMovePayload.STREAM_CODEC.decode(buf), "257 identifiants");

        List<Holder> holders = new ArrayList<>();
        for (int i = 0; i <= PatternAccessMenu.MAX_HOLDERS; i++) {
            holders.add(new Holder(i, ItemStack.EMPTY, Component.literal("g"), true, List.of()));
        }
        RegistryFriendlyByteBuf holdersBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        holdersBuf.writeVarInt(7);
        Holder.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(holdersBuf, holders);
        assertThrows(helper, () -> PatternAccessHoldersPayload.STREAM_CODEC.decode(holdersBuf), "257 porteurs");
        assertThrows(helper, () -> PatternAccessHoldersPayload.STREAM_CODEC.encode(new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess()),
                new PatternAccessHoldersPayload(7, holders, false)), "257 porteurs a l'ecriture");

        List<SlotUpdate> updates = new ArrayList<>();
        for (int i = 0; i <= PatternAccessSlotsPayload.MAX_UPDATES; i++) {
            updates.add(new SlotUpdate(0, 0, ItemStack.EMPTY));
        }
        RegistryFriendlyByteBuf updatesBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        updatesBuf.writeVarInt(7);
        SlotUpdate.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(updatesBuf, updates);
        assertThrows(helper, () -> PatternAccessSlotsPayload.STREAM_CODEC.decode(updatesBuf), PatternAccessSlotsPayload.MAX_UPDATES + 1 + " mises a jour");
        List<ItemStack> tooMany = new ArrayList<>();
        for (int i = 0; i <= PatternAccessMenu.SLOTS_PER_HOLDER; i++) {
            tooMany.add(ItemStack.EMPTY);
        }
        assertThrows(helper, () -> Holder.STREAM_CODEC.encode(new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess()),
                new Holder(0, ItemStack.EMPTY, Component.literal("g"), true, tooMany)), "10 cases");

        // une pile vide : un porteur sans icone ni motif, une case vide
        List<ItemStack> nine = new ArrayList<>();
        for (int i = 0; i < PatternAccessMenu.SLOTS_PER_HOLDER; i++) {
            nine.add(i == 4 ? pattern.copy() : ItemStack.EMPTY);
        }
        PatternAccessHoldersPayload payload = new PatternAccessHoldersPayload(7, List.of(new Holder(3, ItemStack.EMPTY, Component.literal("Sans objet"), false, nine)), true);
        RegistryFriendlyByteBuf round = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        PatternAccessHoldersPayload.STREAM_CODEC.encode(round, payload);
        PatternAccessHoldersPayload back = PatternAccessHoldersPayload.STREAM_CODEC.decode(round);
        Holder holder = back.holders().getFirst();
        helper.assertTrue(back.truncated(), "le drapeau « liste coupee » fait l'aller-retour");
        helper.assertTrue(back.containerId() == 7 && holder.id() == 3 && holder.icon().isEmpty() && !holder.visible() && holder.group().getString().equals("Sans objet")
                && holder.slots().size() == 9 && holder.slots().get(0).isEmpty() && ItemStack.matches(holder.slots().get(4), pattern),
                "le porteur sans icone fait l'aller-retour : " + holder);
        RegistryFriendlyByteBuf roundSlots = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        PatternAccessSlotsPayload.STREAM_CODEC.encode(roundSlots, new PatternAccessSlotsPayload(7, List.of(new SlotUpdate(3, 4, ItemStack.EMPTY), new SlotUpdate(3, 5, pattern))));
        PatternAccessSlotsPayload backSlots = PatternAccessSlotsPayload.STREAM_CODEC.decode(roundSlots);
        helper.assertTrue(backSlots.updates().size() == 2 && backSlots.updates().get(0).stack().isEmpty() && ItemStack.matches(backSlots.updates().get(1).stack(), pattern),
                "la case vide fait l'aller-retour : " + backSlots);
        helper.succeed();
    }

    private static void assertThrows(GameTestHelper helper, Runnable action, String what) {
        try {
            action.run();
        } catch (RuntimeException expected) {
            return;
        }
        helper.fail(what + " : une exception etait attendue");
    }

    /**
     * Le contour et la zone de clic suivent le modele : les cartes du rack montent a 16, alors que la forme du terminal s'arrete a 15. Les deux
     * orientations vont jusqu'en haut du bloc.
     */
    @GameTest(template = "empty5")
    public static void accessTerminalShapeReachesTheTopOfItsModel(GameTestHelper helper) {
        for (Direction facing : List.of(Direction.NORTH, Direction.EAST)) {
            helper.setBlock(ACCESS, PikoBlocks.PATTERN_ACCESS_TERMINAL.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing));
            double top = helper.getBlockState(ACCESS).getShape(helper.getLevel(), helper.absolutePos(ACCESS)).max(Direction.Axis.Y);
            helper.assertTrue(top == 1.0, "tourne vers " + facing + ", la forme monte a " + top * 16 + " sur 16");
        }
        helper.succeed();
    }

    /**
     * Un joueur factice qui note ce que le bloc lui fait ouvrir : NeoForge refuse {@code openMenu} a un {@code FakePlayer} (il rend toujours
     * vide), mais l'appel arrive jusqu'ici avec le fournisseur et le redacteur de donnees client.
     */
    private static final class RecordingPlayer extends FakePlayer {
        int opened;
        @Nullable
        MenuProvider provider;
        @Nullable
        Consumer<RegistryFriendlyByteBuf> clientData;

        RecordingPlayer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        }

        @Override
        public OptionalInt openMenu(MenuProvider menu, Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
            opened++;
            provider = menu;
            clientData = extraDataWriter;
            return OptionalInt.empty();
        }
    }

    /**
     * Un clic droit sur le bloc ouvre le menu d'acces aux motifs, et non celui du terminal de stockage que la methode heritee ouvrirait :
     * {@code useWithoutItem} consomme le clic et appelle {@code openMenu} une fois, avec un fournisseur au nom du bloc, qui cree un menu
     * d'acces a l'identifiant donne ; les donnees client portent la position du bloc, que le client lit pour creer son menu
     * ({@code fromNetwork}) : ce menu-la voit les porteurs du reseau, preuve que la position est celle du terminal. Le bloc n'a pas de
     * {@code getMenuProvider} : le vanilla l'ouvrirait a un spectateur sans position, et son client serait deconnecte ; un spectateur recoit
     * {@code PASS}. Le bloc est un bloc du reseau : le lecteur le voit.
     */
    @GameTest(template = "empty5")
    public static void accessTerminalOpensItsMenu(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(ACCESS, PikoBlocks.PATTERN_ACCESS_TERMINAL.get());
        AutocraftMachineGameTests.provider(helper, PROVIDER_A, Direction.UP, marker(Items.GOLD_ORE, Items.RAW_GOLD));
        RecordingPlayer player = new RecordingPlayer(helper.getLevel(), "piko_acces_bloc");
        BlockState state = helper.getBlockState(ACCESS);
        BlockPos pos = helper.absolutePos(ACCESS);
        helper.assertTrue(state.getMenuProvider(helper.getLevel(), pos) == null, "pas de fournisseur de menu pour le vanilla (un spectateur y serait deconnecte)");
        InteractionResult result = state.useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(result.consumesAction(), "le clic est consomme : " + result);
        helper.assertTrue(player.opened == 1 && player.provider != null && player.clientData != null, "le bloc a fait ouvrir un menu, une fois : " + player.opened);
        helper.assertTrue(player.provider.getDisplayName().equals(PikoBlocks.PATTERN_ACCESS_TERMINAL.get().getName()), "le fournisseur de menu porte le nom du bloc");
        AbstractContainerMenu created = player.provider.createMenu(9, player.getInventory(), player);
        helper.assertTrue(created instanceof PatternAccessMenu && created.containerId == 9, "il cree le menu d'acces : " + created);
        // ce que le client recoit : la position, avec laquelle il cree son menu
        RegistryFriendlyByteBuf data = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        player.clientData.accept(data);
        PatternAccessMenu client = PatternAccessMenu.fromNetwork(9, player.getInventory(), data);
        PatternAccessHoldersPayload full = client.fullUpdate();
        helper.assertTrue(full != null && full.containerId() == 9 && full.holders().size() == 1
                && full.holders().getFirst().slots().get(0).is(PikoItems.PROCESSING_PATTERN.get()), "son menu voit le fournisseur du reseau : " + describe(full));
        helper.assertTrue(StorageNetworkManager.graph(helper.getLevel(), pos).members().contains(helper.absolutePos(StorageGameTests.DRIVE)),
                "le terminal d'acces est un bloc du reseau");
        helper.succeed();
    }

    /**
     * Deux processeurs sans nom (le cas de D5) arrivent a la vue du client en un seul groupe de deux, par le vrai chemin : la liste du menu,
     * l'aller-retour du paquet par son codec, puis {@code PatternAccessView}. Le groupe des broyeurs fait deux aussi, le coffre un.
     */
    @GameTest(template = "empty5")
    public static void twoUnnamedProcessorsReachTheViewAsOneGroupOfTwo(GameTestHelper helper) {
        AccessBench b = access(helper, "piko_acces_vue");
        helper.setBlock(PROCESSOR_2, PikoBlocks.CRAFTING_PROCESSOR.get());
        PatternAccessHoldersPayload full = b.menu().fullUpdate();
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        PatternAccessHoldersPayload.STREAM_CODEC.encode(buf, full);
        PatternAccessView view = new PatternAccessView();
        view.apply(PatternAccessHoldersPayload.STREAM_CODEC.decode(buf));
        List<String> headers = new ArrayList<>();
        for (PatternAccessView.Row row : view.rows("", PatternAccessView.Filter.VISIBLE)) {
            if (row instanceof PatternAccessView.Header header) {
                headers.add(header.name().getString() + " " + header.count());
            }
        }
        List<String> expected = List.of(PikoBlocks.CRUSHER.get().getName().getString() + " 2", Blocks.CHEST.getName().getString() + " 1",
                PikoBlocks.CRAFTING_PROCESSOR.get().getName().getString() + " 2");
        helper.assertTrue(headers.size() == 3 && headers.containsAll(expected), "trois groupes, les broyeurs et les processeurs a deux : " + headers);
        helper.succeed();
    }

    /**
     * Un motif se lit s'il porte un motif, que celui de traitement est valide et que celui d'etabli a encore sa recette : un objet-motif sans
     * composant, un motif de traitement sans sortie et un motif d'etabli dont le resultat n'est plus celui de sa recette sont illisibles ; un
     * motif d'etabli des batons, un motif de traitement complet, lisibles. La vue juge une case une fois, puis suit ses mises a jour.
     */
    @GameTest(template = "empty5")
    public static void unreadablePatternsAreFlagged(GameTestHelper helper) {
        Level level = helper.getLevel();
        ItemStack sticks = craftingPattern(helper);
        helper.assertTrue(PatternAccessView.readable(sticks, level), "un motif d'etabli des batons se lit");
        helper.assertTrue(PatternAccessView.readable(processingPattern(), level), "un motif de traitement complet se lit");
        helper.assertFalse(PatternAccessView.readable(new ItemStack(PikoItems.CRAFTING_PATTERN.get()), level), "un objet motif sans composant ne se lit pas");
        helper.assertFalse(PatternAccessView.readable(new ItemStack(PikoItems.PROCESSING_PATTERN.get()), level), "un motif de traitement sans composant ne se lit pas");
        helper.assertFalse(PatternAccessView.readable(new ItemStack(Items.STICK), level), "un baton n'est pas un motif");
        ItemStack hollow = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        hollow.set(PikoDataComponents.PROCESSING_PATTERN.get(), new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(Items.OAK_LOG, 1)), List.of()));
        helper.assertFalse(PatternAccessView.readable(hollow, level), "un motif de traitement sans sortie ne se lit pas");
        // la recette de la grille ne donne plus ce resultat : deux planches ne font pas un diamant
        CraftingPattern wrong = new CraftingPattern(sticks.get(PikoDataComponents.CRAFTING_PATTERN.get()).grid(), new ItemStack(Items.DIAMOND));
        ItemStack wrongStack = new ItemStack(PikoItems.CRAFTING_PATTERN.get());
        wrongStack.set(PikoDataComponents.CRAFTING_PATTERN.get(), wrong);
        helper.assertFalse(PatternAccessView.readable(wrongStack, level), "un motif d'etabli dont la recette ne donne plus son resultat ne se lit pas");

        // la vue juge une case par son contenu : le meme verdict tant qu'elle ne change pas, un autre quand une mise a jour la remplace
        PatternAccessView view = new PatternAccessView();
        List<ItemStack> nine = new ArrayList<>();
        for (int i = 0; i < PatternAccessMenu.SLOTS_PER_HOLDER; i++) {
            nine.add(i == 0 ? sticks.copy() : ItemStack.EMPTY);
        }
        view.apply(new PatternAccessHoldersPayload(1, List.of(new Holder(0, ItemStack.EMPTY, Component.literal("g"), true, nine)), false));
        helper.assertTrue(view.readable(0, 0, level) && !view.readable(0, 1, level) && !view.readable(9, 0, level), "case 0 lisible, case vide et porteur inconnu non");
        view.apply(new PatternAccessSlotsPayload(1, List.of(new SlotUpdate(0, 0, wrongStack.copy()))));
        helper.assertFalse(view.readable(0, 0, level), "la case remplacee par un motif illisible n'est plus lue comme avant");
        helper.succeed();
    }
}
