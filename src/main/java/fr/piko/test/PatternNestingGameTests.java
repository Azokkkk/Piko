package fr.piko.test;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import fr.piko.Piko;
import fr.piko.armor.ModuleType;
import fr.piko.armor.NovaModules;
import fr.piko.network.PatternEncoderFillPayload;
import fr.piko.network.PatternEncoderGhostPayload;
import fr.piko.network.PatternEncoderSlotPayload;
import fr.piko.pipe.ItemPipeBlockEntity;
import fr.piko.filter.PikoFilter;
import fr.piko.filter.PikoFilterItem;
import fr.piko.filter.PikoFilterMenu;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.Pattern;
import fr.piko.storage.PatternAccessView;
import fr.piko.storage.PatternEncoderBlockEntity;
import fr.piko.storage.PatternEncoderBlockEntity.Mode;
import fr.piko.storage.PatternEncoderMenu;
import fr.piko.storage.PatternEncoderMenu.SlotAction;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.PatternStacks;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.tool.Infusion;
import fr.piko.tool.Infusions;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Pas d'objet qui bannit : une pile qu'un objet garde en copie (motif, filtre de tuyau) ne peut pas porter elle-meme un contenu. Sans cela,
 * motif -> boite de Shulker pleine -> motif -> boite... (ou filtre -> boite -> filtre...) n'a pas de fin, et une pile dont l'encodage depasse la
 * limite des paquets deconnecte tous ceux qui la voient. Ces tests suivent chaque chemin par lequel une copie arrive dans un objet : les
 * gestes du joueur, les paquets de JEI (le serveur ne fait confiance a rien), la gravure, la lecture d'un monde. Le joueur est un joueur
 * factice qui note ce qu'on lui dit : le refus se voit.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PatternNestingGameTests {
    private static final BlockPos ENCODER = new BlockPos(1, 1, 1);
    private static final String ENCODER_REFUSED = "message.piko.encoder.refused";

    /** Un joueur factice qui garde les messages de la barre d'action (un FakePlayer normal les jette). */
    private static final class MessagePlayer extends FakePlayer {
        final List<Component> messages = new ArrayList<>();

        MessagePlayer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        }

        @Override
        public void displayClientMessage(Component message, boolean overlay) {
            messages.add(message);
        }

        long said(String key) {
            return messages.stream().filter(message -> message.getContents() instanceof TranslatableContents contents && contents.getKey().equals(key)).count();
        }
    }

    private static MessagePlayer player(GameTestHelper helper, String name) {
        MessagePlayer player = new MessagePlayer(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        return player;
    }

    private static ItemStack fullBox() {
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 3))));
        return box;
    }

    private static ItemStack fullBundle() {
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.DIRT, 4))));
        return bundle;
    }

    private static ItemStack loadedTerminal() {
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        terminal.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(List.of(new ItemStack(Items.OAK_PLANKS))));
        return terminal;
    }

    private static ItemStack sticksPattern(GameTestHelper helper) {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i == 0 || i == 3 ? new ItemStack(Items.OAK_PLANKS) : ItemStack.EMPTY);
        }
        CraftingPattern pattern = PatternEncoderBlockEntity.preview(helper.getLevel(), grid);
        helper.assertTrue(pattern != null, "la grille correspond a une recette");
        ItemStack stack = new ItemStack(PikoItems.CRAFTING_PATTERN.get());
        stack.set(PikoDataComponents.CRAFTING_PATTERN.get(), pattern);
        return stack;
    }

    private static ItemStack processingPattern() {
        ItemStack stack = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        stack.set(PikoDataComponents.PROCESSING_PATTERN.get(), entries(new ItemStack(Items.IRON_ORE, 2), new ItemStack(Items.IRON_INGOT)));
        return stack;
    }

    private static ProcessingPattern entries(ItemStack input, ItemStack output) {
        return new ProcessingPattern(List.of(new CraftingMemory.Contents.Entry(CraftKey.of(input), input.getCount())),
                List.of(new CraftingMemory.Contents.Entry(CraftKey.of(output), output.getCount())));
    }

    private static CraftingMemory.Contents.Entry entry(ItemStack stack) {
        return new CraftingMemory.Contents.Entry(CraftKey.of(stack), stack.getCount());
    }

    private static CraftingMemory.Contents.Entry entry(FluidStack fluid) {
        return new CraftingMemory.Contents.Entry(CraftKey.of(fluid), fluid.getAmount());
    }

    /** Un liquide qui porte une boite de Shulker pleine : un FluidStack porte n'importe quel composant, un client modifie peut l'envoyer. */
    private static FluidStack fluidWithContents() {
        FluidStack fluid = new FluidStack(Fluids.WATER, 1000);
        fluid.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(fullBox())));
        return fluid;
    }

    /** Un liquide qui porte des donnees sans borne (ici 4 Kio ; un client modifie en enverrait des millions). */
    private static FluidStack heavyFluid() {
        CompoundTag data = new CompoundTag();
        data.putString("note", "x".repeat(2 * PatternStacks.MAX_BYTES));
        FluidStack fluid = new FluidStack(Fluids.WATER, 1000);
        fluid.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return fluid;
    }

    // -- l'encodeur ---------------------------------------------------------------------------------------------------------------

    private record Bench(PatternEncoderBlockEntity encoder, MessagePlayer player, PatternEncoderMenu menu) {}

    private static Bench bench(GameTestHelper helper, String name) {
        helper.setBlock(ENCODER, PikoBlocks.PATTERN_ENCODER.get());
        PatternEncoderBlockEntity encoder = helper.getBlockEntity(ENCODER);
        MessagePlayer player = player(helper, name);
        PatternEncoderMenu menu = new PatternEncoderMenu(7, player.getInventory(), helper.absolutePos(ENCODER));
        player.containerMenu = menu;
        return new Bench(encoder, player, menu);
    }

    /** Le clic d'une case de l'etabli, avec cette pile au curseur. */
    private static void clickGrid(Bench b, int slot, ItemStack carried) {
        b.menu().setCarried(carried);
        b.menu().clicked(slot, 0, ClickType.PICKUP, b.player());
    }

    /** Le clic d'une case du traitement (le paquet reel), avec cette pile au curseur. */
    private static void clickProcessing(Bench b, int slot, SlotAction action, ItemStack carried) {
        b.menu().setCarried(carried);
        PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(b.menu().containerId, slot, action.ordinal()));
    }

    private static void ghostFluid(Bench b, int slot, FluidStack dropped) {
        PatternEncoderGhostPayload.apply(b.player(), new PatternEncoderGhostPayload(b.menu().containerId, b.encoder().mode().ordinal(), slot,
                Optional.empty(), Optional.of(dropped)));
    }

    private static void ghost(Bench b, int slot, ItemStack dropped) {
        PatternEncoderGhostPayload.apply(b.player(), new PatternEncoderGhostPayload(b.menu().containerId, b.encoder().mode().ordinal(), slot,
                Optional.of(dropped), Optional.empty()));
    }

    /**
     * L'encodeur ne grave pas ce qui ne peut pas entrer dans un motif : une boite de Shulker pleine, un sac garni, un terminal sans fil a grille
     * chargee, un motif deja grave. Par chaque chemin : le clic de l'etabli, le clic du traitement (gauche et droit), la pile glissee depuis JEI, le
     * transfert de JEI (paquet : la case refusee est sautee, le reste est garde), puis la gravure elle-meme (une case deja la, d'avant la regle,
     * ne se grave pas non plus). Le joueur le voit : un message a chaque refus. Une boite de Shulker vide, elle, se grave et se fabrique.
     */
    @GameTest(template = "empty")
    public static void patternEncoderRefusesStacksThatHoldContents(GameTestHelper helper) {
        Bench b = bench(helper, "piko_nid_encodeur");
        List<ItemStack> refused = List.of(fullBox(), fullBundle(), loadedTerminal(), sticksPattern(helper), processingPattern());

        // l'etabli : le clic
        for (ItemStack stack : refused) {
            clickGrid(b, 0, stack);
            helper.assertTrue(b.encoder().grid().get(0).isEmpty(), "l'etabli refuse " + stack + " : " + b.encoder().grid().get(0));
        }
        helper.assertTrue(b.player().said(ENCODER_REFUSED) == refused.size(), "un message par refus : " + b.player().messages);
        clickGrid(b, 0, new ItemStack(Items.SHULKER_BOX));
        helper.assertTrue(b.encoder().grid().get(0).is(Items.SHULKER_BOX), "une boite de Shulker vide est acceptee : " + b.encoder().grid().get(0));
        clickGrid(b, 0, ItemStack.EMPTY);
        helper.assertTrue(b.encoder().grid().get(0).isEmpty(), "main vide : la case se vide");

        // l'etabli : la pile glissee depuis JEI
        for (ItemStack stack : refused) {
            ghost(b, 1, stack);
            helper.assertTrue(b.encoder().grid().get(1).isEmpty(), "la pile glissee " + stack + " est refusee par le serveur : " + b.encoder().grid().get(1));
        }
        ghost(b, 1, new ItemStack(Items.SHULKER_BOX));
        helper.assertTrue(b.encoder().grid().get(1).is(Items.SHULKER_BOX), "la boite vide glissee est acceptee");
        b.encoder().clear();

        // l'etabli : le transfert de JEI saute la case refusee, garde le reste
        List<ItemStack> sent = new ArrayList<>(List.of(fullBox(), new ItemStack(Items.OAK_PLANKS), ItemStack.EMPTY, new ItemStack(Items.OAK_PLANKS)));
        PatternEncoderFillPayload.apply(b.player(), PatternEncoderFillPayload.chosen(b.menu().containerId, false, sent, List.of(), List.of()));
        helper.assertTrue(b.encoder().grid().get(0).isEmpty() && b.encoder().grid().get(1).is(Items.OAK_PLANKS) && b.encoder().grid().get(3).is(Items.OAK_PLANKS),
                "le transfert saute la boite pleine et garde les planches : " + b.encoder().grid());
        b.encoder().clear();

        // le traitement : le clic gauche et le clic droit, sur une entree et sur une sortie
        helper.assertTrue(b.menu().clickMenuButton(b.player(), PatternEncoderMenu.MODE_PROCESSING) && b.encoder().mode() == Mode.PROCESSING, "onglet traitement");
        for (ItemStack stack : refused) {
            for (int slot : new int[] {0, 9}) {
                clickProcessing(b, slot, SlotAction.LEFT, stack);
                helper.assertTrue(b.encoder().processing(slot).isEmpty(), "clic gauche : la case " + slot + " refuse " + stack + " : " + b.encoder().processing(slot));
                clickProcessing(b, slot, SlotAction.RIGHT, stack);
                helper.assertTrue(b.encoder().processing(slot).isEmpty(), "clic droit : la case " + slot + " refuse " + stack);
            }
            ghost(b, 2, stack);
            helper.assertTrue(b.encoder().processing(2).isEmpty(), "la pile glissee " + stack + " est refusee dans le traitement");
        }
        clickProcessing(b, 0, SlotAction.LEFT, new ItemStack(Items.SHULKER_BOX));
        helper.assertTrue(b.encoder().processing(0).isPresent(), "une boite de Shulker vide est acceptee dans le traitement");
        b.encoder().clear();

        // le traitement : le transfert de JEI
        PatternEncoderFillPayload.apply(b.player(), PatternEncoderFillPayload.chosen(b.menu().containerId, true, List.of(),
                List.of(entry(fullBox()), entry(new ItemStack(Items.IRON_ORE, 2)), entry(processingPattern())),
                List.of(entry(new ItemStack(Items.IRON_INGOT)), entry(fullBundle()))));
        helper.assertTrue(b.encoder().processingInputs().stream().filter(Optional::isPresent).count() == 1 && b.encoder().processing(0).get().amount() == 2,
                "une seule entree reste, le minerai : " + b.encoder().processingInputs());
        helper.assertTrue(b.encoder().processingOutputs().stream().filter(Optional::isPresent).count() == 1 && b.encoder().processing(9).isPresent(),
                "une seule sortie reste, le lingot : " + b.encoder().processingOutputs());
        b.encoder().clear();

        // les liquides : un FluidStack porte, lui aussi, n'importe quel composant (un client modifie envoie ce qu'il veut) : meme regle, sur le
        // serveur, pour la pile glissee depuis JEI et pour le transfert
        FluidStack boxed = fluidWithContents();
        FluidStack heavy = heavyFluid();
        long beforeFluids = b.player().said(ENCODER_REFUSED);
        ghostFluid(b, 3, boxed);
        helper.assertTrue(b.encoder().processing(3).isEmpty(), "le liquide qui porte une boite pleine est refuse : " + b.encoder().processing(3));
        ghostFluid(b, 3, heavy);
        helper.assertTrue(b.encoder().processing(3).isEmpty(), "le liquide a 4 Kio de donnees est refuse : " + b.encoder().processing(3));
        helper.assertTrue(b.player().said(ENCODER_REFUSED) == beforeFluids + 2, "un message par refus de liquide : " + b.player().messages);
        ghostFluid(b, 3, new FluidStack(Fluids.WATER, 1000));
        helper.assertTrue(b.encoder().processing(3).isPresent() && b.encoder().processing(3).get().key() instanceof CraftKey.FluidKey, "l'eau ordinaire passe");
        b.encoder().clear();
        PatternEncoderFillPayload.apply(b.player(), PatternEncoderFillPayload.chosen(b.menu().containerId, true, List.of(),
                List.of(entry(boxed), entry(new ItemStack(Items.IRON_ORE, 2))), List.of(entry(heavy), entry(new ItemStack(Items.IRON_INGOT)),
                        entry(new FluidStack(Fluids.LAVA, 500)))));
        helper.assertTrue(b.encoder().processingInputs().stream().filter(Optional::isPresent).count() == 1 && b.encoder().processing(0).get().amount() == 2,
                "le transfert saute le liquide a contenu, garde le minerai : " + b.encoder().processingInputs());
        helper.assertTrue(b.encoder().processingOutputs().stream().filter(Optional::isPresent).count() == 2 && b.encoder().processing(9).get().key() instanceof CraftKey.ItemKey
                && b.encoder().processing(10).get().key() instanceof CraftKey.FluidKey, "le transfert saute le liquide lourd, garde le lingot et la lave : " + b.encoder().processingOutputs());
        b.encoder().clear();

        // la gravure : des cases deja la (ancien monde, commande) ne se gravent pas, et « Encoder » dit pourquoi ; la boite vide, si
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 3));
        long said = b.player().said(ENCODER_REFUSED);
        b.encoder().setProcessing(0, entry(fullBox()));
        b.encoder().setProcessing(9, entry(new ItemStack(Items.IRON_INGOT)));
        helper.assertFalse(b.menu().clickMenuButton(b.player(), PatternEncoderMenu.ENCODE), "un motif de traitement a boite pleine ne se grave pas");
        helper.assertTrue(b.player().said(ENCODER_REFUSED) == ++said, "« Encoder » dit pourquoi : " + b.player().messages);
        b.encoder().clear();
        b.encoder().setProcessing(0, entry(new ItemStack(Items.IRON_ORE)));
        b.encoder().setProcessing(9, entry(fullBox()));
        helper.assertFalse(b.menu().clickMenuButton(b.player(), PatternEncoderMenu.ENCODE), "ni avec la boite pleine en sortie");
        helper.assertTrue(b.player().said(ENCODER_REFUSED) == ++said, "« Encoder » le dit aussi : " + b.player().messages);
        b.encoder().clear();
        b.encoder().setProcessing(0, entry(new ItemStack(Items.IRON_ORE)));
        b.encoder().setProcessing(9, entry(boxed));
        helper.assertFalse(b.menu().clickMenuButton(b.player(), PatternEncoderMenu.ENCODE), "ni avec un liquide a contenu en sortie");
        helper.assertTrue(b.player().said(ENCODER_REFUSED) == ++said, "« Encoder » dit aussi le liquide : " + b.player().messages);
        b.encoder().clear();
        b.encoder().setMode(Mode.CRAFTING);
        b.encoder().grid().set(0, fullBox());
        b.encoder().grid().set(1, new ItemStack(Items.RED_DYE));
        helper.assertTrue(PatternEncoderBlockEntity.preview(helper.getLevel(), b.encoder().grid()) != null, "la teinture d'une boite de Shulker est une recette : elle recopie son contenu");
        helper.assertFalse(b.menu().clickMenuButton(b.player(), PatternEncoderMenu.ENCODE), "le motif d'etabli qui produirait une boite pleine ne se grave pas");
        helper.assertTrue(b.player().said(ENCODER_REFUSED) == ++said, "« Encoder » le dit pour l'etabli aussi : " + b.player().messages);
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT).isEmpty()
                && b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 3, "aucun vierge consomme, rien en sortie");
        b.encoder().grid().set(0, new ItemStack(Items.SHULKER_BOX));
        helper.assertTrue(b.encoder().encode(), "la boite vide teinte, elle, se grave : l'autocraft des boites marche");
        ItemStack made = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT);
        helper.assertTrue(Pattern.of(made).orElseThrow() instanceof CraftingPattern crafting && crafting.result().is(Items.RED_SHULKER_BOX), "le motif de la boite rouge vide : " + made);
        helper.assertTrue(b.player().said(ENCODER_REFUSED) == said, "une gravure permise ne dit rien");

        // un motif illisible (une pile refusee a la lecture, un monde d'avant la regle) se re-grave : la sortie l'accepte, rien n'est perdu
        ItemStack unreadable = ItemStack.parse(helper.getLevel().registryAccess(), saved(helper, craftingPatternWith(fullBox()))).orElseThrow();
        helper.assertTrue(Pattern.of(unreadable).isEmpty(), "le motif est illisible");
        helper.assertTrue(b.encoder().items().isItemValid(PatternEncoderBlockEntity.OUTPUT, unreadable) && b.menu().getSlot(10).mayPlace(unreadable),
                "la sortie de l'encodeur accepte un motif illisible, pour le re-graver");
        helper.assertTrue(PatternEncoderBlockEntity.isEngraved(new ItemStack(PikoItems.PROCESSING_PATTERN.get())), "de l'un ou l'autre type");
        helper.assertFalse(b.encoder().items().isItemValid(PatternEncoderBlockEntity.OUTPUT, new ItemStack(Items.DIRT)), "mais pas n'importe quoi");
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.OUTPUT, unreadable);
        int blanks = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount();
        b.encoder().clear();
        sticksGridOf(b.encoder());
        helper.assertTrue(b.menu().clickMenuButton(b.player(), PatternEncoderMenu.ENCODE), "le re-gravage remplace l'objet illisible");
        helper.assertTrue(Pattern.of(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT)).isPresent()
                && b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == blanks, "un motif lisible, et aucun vierge consomme");
        helper.succeed();
    }

    /** Planches en case 0 et 3 : 4 batons. */
    private static void sticksGridOf(PatternEncoderBlockEntity encoder) {
        encoder.grid().set(0, new ItemStack(Items.OAK_PLANKS));
        encoder.grid().set(3, new ItemStack(Items.OAK_PLANKS));
    }

    // -- la lecture d'un motif ----------------------------------------------------------------------------------------------------

    private static Tag saved(GameTestHelper helper, ItemStack stack) {
        // l'ecriture ne refuse jamais : c'est ce qu'un monde d'avant la regle (ou une commande) a pu laisser
        return ItemStack.CODEC.encodeStart(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    private static ItemStack craftingPatternWith(ItemStack first) {
        List<ItemStack> grid = new ArrayList<>(List.of(first));
        while (grid.size() < 9) {
            grid.add(ItemStack.EMPTY);
        }
        ItemStack stack = new ItemStack(PikoItems.CRAFTING_PATTERN.get());
        stack.set(PikoDataComponents.CRAFTING_PATTERN.get(), new CraftingPattern(grid, new ItemStack(Items.STICK, 4)));
        return stack;
    }

    private static ItemStack processingPatternWith(ItemStack input) {
        ItemStack stack = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        stack.set(PikoDataComponents.PROCESSING_PATTERN.get(), entries(input, new ItemStack(Items.IRON_INGOT)));
        return stack;
    }

    /**
     * Un motif lu d'un monde avec une pile refusee est illisible, sans plantage : l'objet se charge (rien ne disparait), il n'a plus de motif
     * ({@code Pattern.of} vide, l'ecran d'acces le voile en rouge), et ses voisins ne sont pas touches. Meme chose dans un fournisseur sauvegarde puis relu. Un
     * motif d'une boite de Shulker vide se relit tel quel.
     */
    @GameTest(template = "empty")
    public static void aPatternWithARefusedStackIsUnreadableWithoutCrashing(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        List<ItemStack> tampered = List.of(craftingPatternWith(fullBox()), craftingPatternWith(sticksPattern(helper)), processingPatternWith(fullBox()),
                processingPatternWith(processingPattern()));
        for (ItemStack stack : tampered) {
            Optional<ItemStack> read = ItemStack.parse(registries, saved(helper, stack));
            helper.assertTrue(read.isPresent() && read.get().getItem() == stack.getItem(), "l'objet se charge, rien ne disparait : " + read);
            helper.assertTrue(Pattern.of(read.get()).isEmpty(), "mais il n'a plus de motif : " + read.get().getComponentsPatch());
            helper.assertFalse(PatternAccessView.readable(read.get(), helper.getLevel()), "l'ecran d'acces ne le lit pas non plus");
        }
        ItemStack hollowBox = craftingPatternWith(new ItemStack(Items.SHULKER_BOX));
        Optional<ItemStack> hollow = ItemStack.parse(registries, saved(helper, hollowBox));
        helper.assertTrue(hollow.isPresent() && Pattern.of(hollow.get()).isPresent(), "une boite vide se relit : " + hollow);

        // dans un fournisseur : ecrit puis relu par le bloc
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, PikoBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity provider = helper.getBlockEntity(pos);
        IItemHandlerModifiable slots = (IItemHandlerModifiable) provider.accessSlots();
        slots.setStackInSlot(0, tampered.get(0));
        slots.setStackInSlot(1, tampered.get(3));
        slots.setStackInSlot(2, sticksPattern(helper));
        slots.setStackInSlot(3, hollowBox);
        CompoundTag tag = provider.saveWithFullMetadata(registries);
        BlockState state = helper.getBlockState(pos);
        BlockEntity loaded = BlockEntity.loadStatic(helper.absolutePos(pos), state, tag, registries);
        helper.assertTrue(loaded instanceof PatternProviderBlockEntity, "le fournisseur se relit sans plantage");
        IItemHandlerModifiable back = (IItemHandlerModifiable) ((PatternProviderBlockEntity) loaded).accessSlots();
        helper.assertTrue(back.getStackInSlot(0).is(PikoItems.CRAFTING_PATTERN.get()) && back.getStackInSlot(1).is(PikoItems.PROCESSING_PATTERN.get()),
                "ses deux objets sont toujours la");
        helper.assertTrue(Pattern.of(back.getStackInSlot(0)).isEmpty() && Pattern.of(back.getStackInSlot(1)).isEmpty(), "mais leurs motifs refuses sont illisibles");
        helper.assertTrue(Pattern.of(back.getStackInSlot(2)).isPresent() && Pattern.of(back.getStackInSlot(3)).isPresent(), "les deux autres sont intacts");
        helper.succeed();
    }

    // -- le filtre de tuyau (deja en service : un modele refuse devient l'objet nu) ----------------------------------------------------------

    private static ItemStack filterWith(PikoFilter filter) {
        return PikoFilterItem.stackOf(filter);
    }

    /**
     * Le filtre ne garde pas, comme modele, une pile qui en porte d'autres ou qui pese trop : le clic et le Maj + clic y rangent l'objet nu (il ne
     * compare que l'objet, rien ne change pour le joueur, et rien ne se refuse). Un modele ordinaire garde ses composants. Et un filtre deja en
     * service (monde d'avant la regle) se relit sans que le filtre ne disparaisse : le modele refuse devient l'objet nu aussi, les autres restent a leur
     * place, par l'objet comme par le tuyau qui le porte.
     */
    @GameTest(template = "empty")
    public static void pipeFilterStoresTheBareItemOfModelsThatHoldContents(GameTestHelper helper) {
        MessagePlayer player = player(helper, "piko_nid_filtre");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.PIPE_FILTER.get()));
        PikoFilterMenu menu = new PikoFilterMenu(7, player.getInventory(), InteractionHand.MAIN_HAND);
        player.containerMenu = menu;
        CompoundTag data = new CompoundTag();
        data.putString("note", "x".repeat(2 * PatternStacks.MAX_BYTES));
        ItemStack heavyPaper = new ItemStack(Items.PAPER);
        heavyPaper.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        List<ItemStack> refused = List.of(fullBox(), fullBundle(), loadedTerminal(), sticksPattern(helper), processingPattern(), heavyPaper,
                filterWith(PikoFilter.EMPTY.with(0, new ItemStack(Items.DIAMOND))));
        for (ItemStack stack : refused) {
            menu.setCarried(stack);
            menu.clicked(0, 0, ClickType.PICKUP, player);
            ItemStack model = PikoFilterItem.filter(player.getMainHandItem()).get(0);
            helper.assertTrue(model.is(stack.getItem()) && model.getCount() == 1 && model.getComponentsPatch().isEmpty(),
                    "le clic range l'objet nu de " + stack + " : " + model + " " + model.getComponentsPatch());
            helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).count() == 1, "un seul modele");
        }
        helper.assertTrue(player.messages.isEmpty(), "le filtre ne refuse rien : aucun message : " + player.messages);
        ItemStack named = new ItemStack(Items.DIAMOND_PICKAXE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Ma pioche"));
        menu.setCarried(named);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(ItemStack.matches(PikoFilterItem.filter(player.getMainHandItem()).get(0), named), "un modele ordinaire garde ses composants");
        menu.setCarried(new ItemStack(Items.SHULKER_BOX));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).get(0).is(Items.SHULKER_BOX), "une boite vide est un modele permis");
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).count() == 0, "main vide : la case se vide");

        // Maj + clic dans l'inventaire (ses cases suivent les cases fantomes du filtre : la case 10 de l'inventaire est la case 1 de sa grille)
        player.getInventory().setItem(10, fullBox());
        player.getInventory().setItem(11, new ItemStack(Items.DIAMOND));
        menu.quickMoveStack(player, PikoFilter.SIZE + 1);
        ItemStack shifted = PikoFilterItem.filter(player.getMainHandItem()).get(0);
        helper.assertTrue(shifted.is(Items.SHULKER_BOX) && shifted.getComponentsPatch().isEmpty(), "Maj + clic range la boite nue : " + shifted);
        menu.quickMoveStack(player, PikoFilter.SIZE + 2);
        helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).get(1).is(Items.DIAMOND), "et copie un objet ordinaire dans la case libre suivante");
        helper.assertTrue(player.messages.isEmpty(), "toujours aucun message : " + player.messages);

        // un filtre deja en service : liste noire, quatre modeles dont deux refuses (le modele refuse devient l'objet nu)
        PikoFilter deployed = new PikoFilter(List.of(new ItemStack(Items.DIRT), fullBox(), new ItemStack(Items.STONE), sticksPattern(helper)), true);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        Optional<ItemStack> readItem = ItemStack.parse(registries, saved(helper, filterWith(deployed)));
        helper.assertTrue(readItem.isPresent() && readItem.get().is(PikoItems.PIPE_FILTER.get()), "l'objet filtre se relit : " + readItem);
        PikoFilter read = PikoFilterItem.filter(readItem.get());
        helper.assertTrue(read.blacklist() && read.get(0).is(Items.DIRT) && read.get(2).is(Items.STONE), "la liste noire et les bons modeles restent : " + read.items());
        helper.assertTrue(read.get(1).is(Items.SHULKER_BOX) && read.get(1).getComponentsPatch().isEmpty() && read.get(1).getCount() == 1
                && read.get(3).is(PikoItems.CRAFTING_PATTERN.get()) && read.get(3).getComponentsPatch().isEmpty(),
                "les deux modeles refuses deviennent l'objet nu, sans decaler : " + read.items());
        List<ItemStack> probes = List.of(fullBox(), new ItemStack(Items.SHULKER_BOX), new ItemStack(Items.DIRT), new ItemStack(Items.STONE), new ItemStack(Items.DIAMOND),
                sticksPattern(helper), processingPattern());
        for (ItemStack probe : probes) {
            helper.assertTrue(deployed.allows(probe) == read.allows(probe), "l'objet relu filtre comme avant : " + probe);
        }
        BlockPos pipePos = new BlockPos(1, 1, 1);
        helper.setBlock(pipePos, PikoBlocks.COPPER_ITEM_PIPE.get());
        ItemPipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        pipe.setFilter(Direction.NORTH, deployed);
        CompoundTag tag = pipe.saveWithFullMetadata(registries);
        BlockEntity loaded = BlockEntity.loadStatic(helper.absolutePos(pipePos), helper.getBlockState(pipePos), tag, registries);
        PikoFilter onThePipe = ((ItemPipeBlockEntity) loaded).filter(Direction.NORTH);
        helper.assertTrue(onThePipe != null && onThePipe.blacklist() && onThePipe.count() == 4 && onThePipe.get(1).getComponentsPatch().isEmpty(),
                "le tuyau garde son filtre en entier, modeles nus : " + (onThePipe == null ? null : onThePipe.items()));
        for (ItemStack probe : probes) {
            helper.assertTrue(deployed.allows(probe) == onThePipe.allows(probe), "le cote du tuyau filtre comme avant : " + probe);
        }
        helper.succeed();
    }

    // -- la borne ---------------------------------------------------------------------------------------------------------------

    private record Sample(String what, ItemStack stack) {}

    private static List<Sample> ordinaryItems(HolderLookup.Provider registries) {
        var enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        List<Sample> out = new ArrayList<>();

        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (var enchantment : List.of(Enchantments.SHARPNESS, Enchantments.UNBREAKING, Enchantments.LOOTING, Enchantments.FIRE_ASPECT, Enchantments.MENDING,
                Enchantments.SWEEPING_EDGE, Enchantments.KNOCKBACK, Enchantments.BANE_OF_ARTHROPODS)) {
            stored.set(enchantments.getOrThrow(enchantment), 3);
        }
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        out.add(new Sample("livre enchante, 8 enchantements", book));

        List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 9600, 1), new MobEffectInstance(MobEffects.DAMAGE_BOOST, 9600, 1),
                new MobEffectInstance(MobEffects.REGENERATION, 900, 1), new MobEffectInstance(MobEffects.NIGHT_VISION, 9600, 0), new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 9600, 0));
        PotionContents contents = new PotionContents(Optional.of(Potions.AWKWARD), Optional.of(0xA050FF), effects);
        for (var item : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW)) {
            ItemStack potion = new ItemStack(item);
            potion.set(DataComponents.POTION_CONTENTS, contents);
            out.add(new Sample(BuiltInRegistries.ITEM.getKey(item).getPath() + " a 5 effets", potion));
        }
        out.add(new Sample("potion vanilla", PotionContents.createItemStack(Items.POTION, Potions.STRONG_HEALING)));

        // la fusee la plus chargee que l'etabli sache faire : 7 etoiles, chacune de 8 couleurs et de 8 fondus (les etoiles et leurs fondus se
        // font avec 8 teintures au plus), toutes a traine et a scintillement ; puis une fusee ordinaire de 3 etoiles
        for (int count : new int[] {7, 3}) {
            List<FireworkExplosion> stars = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                stars.add(new FireworkExplosion(FireworkExplosion.Shape.values()[i % 5],
                        IntList.of(0xB3312C, 0x3B511A, 0x253192, 0x7B2FBE, 0xF9801D, 0x3AB3DA, 0xFED83D, 0x1D1D21),
                        IntList.of(0xF9FFFE, 0xF38BAA, 0x3AB3DA, 0xFED83D, 0x80C71F, 0x169C9C, 0x8932B8, 0x835432), true, true));
            }
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            rocket.set(DataComponents.FIREWORKS, new Fireworks(3, stars));
            out.add(new Sample(count == 7 ? "fusee la plus chargee : 7 etoiles de 8 couleurs et 8 fondus" : "fusee de 3 etoiles de 8 couleurs et 8 fondus", rocket));
        }
        ItemStack star = new ItemStack(Items.FIREWORK_STAR);
        star.set(DataComponents.FIREWORK_EXPLOSION, new FireworkExplosion(FireworkExplosion.Shape.STAR, IntList.of(0xB3312C, 0x3B511A, 0x253192, 0x7B2FBE, 0xF9801D,
                0x3AB3DA, 0xFED83D, 0x1D1D21), IntList.of(0xF9FFFE, 0xF38BAA, 0x3AB3DA, 0xFED83D, 0x80C71F, 0x169C9C, 0x8932B8, 0x835432), true, true));
        out.add(new Sample("etoile de feu d'artifice de 8 couleurs et 8 fondus", star));

        // une banniere a six motifs (le maximum du metier a tisser) et un ecu qui la porte
        var patterns = registries.lookupOrThrow(Registries.BANNER_PATTERN);
        List<BannerPatternLayers.Layer> layers = new ArrayList<>();
        for (var pattern : List.of(BannerPatterns.CIRCLE_MIDDLE, BannerPatterns.STRIPE_TOP, BannerPatterns.CROSS, BannerPatterns.BORDER, BannerPatterns.CURLY_BORDER,
                BannerPatterns.GRADIENT)) {
            layers.add(new BannerPatternLayers.Layer(patterns.getOrThrow(pattern), DyeColor.values()[layers.size() + 1]));
        }
        ItemStack banner = new ItemStack(Items.WHITE_BANNER);
        banner.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers(layers));
        out.add(new Sample("banniere a six motifs", banner));
        ItemStack shield = new ItemStack(Items.SHIELD);
        shield.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers(layers));
        shield.set(DataComponents.BASE_COLOR, DyeColor.RED);
        out.add(new Sample("ecu a six motifs", shield));

        // un livre signe de trois pages
        ItemStack written = new ItemStack(Items.WRITTEN_BOOK);
        written.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Journal de l'atelier"), "Piko", 0,
                List.of(Filterable.passThrough(Component.literal("a".repeat(250))), Filterable.passThrough(Component.literal("b".repeat(250))),
                        Filterable.passThrough(Component.literal("c".repeat(250)))), true));
        out.add(new Sample("livre signe de trois pages de 250 caracteres", written));

        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        tool.set(DataComponents.CUSTOM_NAME, Component.literal("Pioche du Grand Explorateur de Cavernes Profondes").withStyle(net.minecraft.ChatFormatting.GOLD,
                net.minecraft.ChatFormatting.BOLD, net.minecraft.ChatFormatting.ITALIC));
        ItemEnchantments.Mutable enchants = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (var enchantment : List.of(Enchantments.EFFICIENCY, Enchantments.UNBREAKING, Enchantments.FORTUNE, Enchantments.MENDING)) {
            enchants.set(enchantments.getOrThrow(enchantment), 5);
        }
        tool.set(DataComponents.ENCHANTMENTS, enchants.toImmutable());
        tool.set(DataComponents.DAMAGE, 120);
        tool.set(DataComponents.REPAIR_COST, 31);
        out.add(new Sample("pioche nommee et enchantee", tool));

        // les objets Piko qui portent des donnees : energie, liaison, modules, impregnations
        ItemStack battery = new ItemStack(PikoItems.ADVANCED_PORTABLE_BATTERY.get());
        battery.set(PikoDataComponents.ENERGY.get(), 2_000_000);
        battery.set(PikoDataComponents.ACTIVE.get(), true);
        out.add(new Sample("batterie portable chargee", battery));
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        terminal.set(PikoDataComponents.ENERGY.get(), 150_000);
        terminal.set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, new BlockPos(-123_456, 64, 234_567)));
        terminal.set(DataComponents.CUSTOM_NAME, Component.literal("Terminal de l'atelier"));
        out.add(new Sample("terminal sans fil relie, nomme", terminal));
        ItemStack armor = new ItemStack(PikoItems.NOVA_CHESTPLATE.get());
        NovaModules modules = NovaModules.EMPTY;
        for (ModuleType type : ModuleType.values()) {
            modules = modules.withLevel(type, 1);
        }
        armor.set(PikoDataComponents.MODULES.get(), modules);
        armor.set(PikoDataComponents.ENERGY.get(), 1_500_000);
        out.add(new Sample("plastron Nova a tous les modules", armor));
        ItemStack pickaxe = new ItemStack(PikoItems.PICKAXE.get());
        Infusions infusions = Infusions.EMPTY;
        for (Infusion infusion : Infusion.values()) {
            infusions = infusions.with(infusion);
        }
        pickaxe.set(PikoDataComponents.INFUSIONS.get(), infusions);
        pickaxe.set(PikoDataComponents.TOOL_TIER.get(), fr.piko.api.tool.PikoToolTiers.ASTRALIUM);
        pickaxe.set(PikoDataComponents.ENERGY.get(), 800_000);
        out.add(new Sample("pioche Piko a toutes les impregnations", pickaxe));
        ItemStack batteryBlock = new ItemStack(PikoBlocks.COSMIC_BATTERY.get());
        batteryBlock.set(PikoDataComponents.ENERGY.get(), 16_000_000);
        out.add(new Sample("batterie cosmique (bloc) pleine", batteryBlock));

        // vides, ils sont ordinaires aussi
        out.add(new Sample("boite de Shulker vide", new ItemStack(Items.SHULKER_BOX)));
        out.add(new Sample("sac vide", new ItemStack(Items.BUNDLE)));
        out.add(new Sample("motif vierge", new ItemStack(PikoItems.BLANK_PATTERN.get())));

        // Create, s'il est la : par le registre, aucune classe de Create n'est touchee ici
        if (ModList.get().isLoaded("create")) {
            for (String id : List.of("create:wrench", "create:goggles", "create:copper_backtank", "create:filter", "create:sand_paper", "create:brass_hand")) {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
                if (item != Items.AIR) {
                    out.add(new Sample(id, new ItemStack(item)));
                }
            }
        }
        return out;
    }

    /**
     * La borne est mesuree par le codec, et elle admet les objets ordinaires d'une recette : livre a huit enchantements, potions a cinq effets,
     * fleche, la fusee la plus chargee que l'etabli sache faire (1 114 octets : c'est elle qui a fait passer la borne de 1 a 2 Kio), banniere,
     * ecu, livre signe, outil nomme et enchante, objets Piko charges, objets de Create. Elle refuse ce qui la depasse. Les tailles mesurees sont
     * ecrites au journal (« Taille d'encodage »).
     */
    @GameTest(template = "empty")
    public static void ordinaryRecipeItemsFitTheBound(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        int biggest = 0;
        List<String> tooBig = new ArrayList<>();
        for (Sample sample : ordinaryItems(registries)) {
            int size = PatternStacks.size(sample.stack(), registries);
            biggest = Math.max(biggest, size);
            Piko.LOGGER.info("Taille d'encodage : {} octets ({})", size, sample.what());
            helper.assertTrue(size > 0, sample.what() + " : la mesure est faite (" + size + ")");
            if (!PatternStacks.encodable(sample.stack(), registries)) {
                tooBig.add(sample.what() + " : " + size + " octets");
            }
        }
        Piko.LOGGER.info("Taille d'encodage : le plus gros objet ordinaire fait {} octets, la borne est de {}", biggest, PatternStacks.MAX_BYTES);

        // pour le journal seulement : une tete de joueur a textures signees (la signature seule fait 684 caracteres) n'est pas un objet de recette
        PropertyMap properties = new PropertyMap();
        properties.put("textures", new Property("textures", "e".repeat(236), "s".repeat(684)));
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, new ResolvableProfile(Optional.of("Notch"), Optional.of(UUID.nameUUIDFromBytes("Notch".getBytes())), properties));
        Piko.LOGGER.info("Taille d'encodage : {} octets (tete de joueur a textures signees, hors des objets de recette)", PatternStacks.size(head, registries));

        helper.assertTrue(tooBig.isEmpty(), "ces objets ordinaires depassent la borne de " + PatternStacks.MAX_BYTES + " octets : " + tooBig);

        // ce qui depasse est refuse, quoi qu'il contienne
        CompoundTag data = new CompoundTag();
        data.putString("note", "x".repeat(2 * PatternStacks.MAX_BYTES));
        ItemStack heavy = new ItemStack(Items.PAPER);
        heavy.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        helper.assertTrue(PatternStacks.size(heavy, registries) > PatternStacks.MAX_BYTES, "la pile lourde depasse la borne");
        helper.assertFalse(PatternStacks.encodable(heavy, registries), "et elle est refusee");
        // le contenu, lui, est refuse meme sous la borne
        helper.assertFalse(PatternStacks.encodable(fullBox(), registries), "une boite pleine est refusee, petite ou non");
        helper.assertTrue(PatternStacks.encodable(new ItemStack(Items.SHULKER_BOX), registries), "une boite vide passe");
        helper.succeed();
    }
}
