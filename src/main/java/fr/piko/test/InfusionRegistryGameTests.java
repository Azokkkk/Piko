package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.infusion.InfusionCombo;
import fr.piko.api.infusion.InfusionType;
import fr.piko.tool.Combo;
import fr.piko.tool.Infusion;
import fr.piko.armor.StellarArmorStats;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusions;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Lot A7b de l'API : les registres piko:infusion et piko:infusion_combo, et les impregnations d'addon. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class InfusionRegistryGameTests {
    /** Les 18 impregnations et les 5 combinaisons de Piko sont dans les registres, avec les valeurs de leurs enumerations, dans cet ordre. */
    @GameTest(template = "empty")
    public static void pikoInfusionsAreRegistered(GameTestHelper helper) {
        for (Infusion infusion : Infusion.values()) {
            InfusionType type = PikoRegistries.INFUSIONS.get(infusion.key());
            helper.assertTrue(type != null, infusion.key() + " enregistree");
            helper.assertTrue(type.color() == infusion.color() && type.target() == infusion.target() && type.amount() == infusion.amount(),
                    infusion.key() + " : couleur, cible ou quantite");
            Fluid fluid = type.fluid() == null ? null : type.fluid().get();
            Item catalyst = type.catalyst() == null ? null : type.catalyst().get().asItem();
            helper.assertTrue(fluid == infusion.fluid() && catalyst == infusion.catalyst(), infusion.key() + " : liquide ou catalyseur");
            helper.assertTrue(type.enchantments().equals(infusion.enchantments()), infusion.key() + " : enchantements");
        }
        helper.assertTrue(Infusion.CELERITY.enchantments().get(Enchantments.EFFICIENCY) == 3, "Celerite : Efficacite III");
        helper.assertTrue(Infusion.BUBBLE.enchantments().get(Enchantments.AQUA_AFFINITY) == 1, "Bulle : Affinite aquatique");
        List<ResourceLocation> pikoOrder = PikoRegistries.INFUSIONS.keySet().stream().filter(id -> id.getNamespace().equals(Piko.MOD_ID))
                .sorted(java.util.Comparator.comparingInt(id -> PikoRegistries.INFUSIONS.getId(PikoRegistries.INFUSIONS.get(id)))).toList();
        helper.assertTrue(pikoOrder.equals(java.util.Arrays.stream(Infusion.values()).map(Infusion::key).toList()), "ordre du registre : " + pikoOrder);
        for (Combo combo : Combo.values()) {
            InfusionCombo entry = PikoRegistries.INFUSION_COMBOS.get(combo.key());
            helper.assertTrue(entry != null && entry.first().equals(combo.first().key()) && entry.second().equals(combo.second().key()),
                    combo.key() + " enregistree avec ses deux impregnations");
        }
        helper.succeed();
    }

    private static ItemStack parse(GameTestHelper helper, String snbt) {
        try {
            return ItemStack.parse(helper.getLevel().registryAccess(), TagParser.parseTag(snbt)).orElseThrow();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Les chaines du composant piko:infusions, telles que l'objet les ecrit. */
    private static List<String> written(GameTestHelper helper, ItemStack stack) {
        CompoundTag tag = (CompoundTag) stack.save(helper.getLevel().registryAccess());
        ListTag list = tag.getCompound("components").getList("piko:infusions", Tag.TAG_STRING);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            out.add(list.getString(i));
        }
        return out;
    }

    /** Une ligne de l'infobulle (ou une de ses parties) porte-t-elle cette cle de texte ? */
    private static boolean mentions(List<Component> lines, String key) {
        for (Component line : lines) {
            if (mentions(line, key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean mentions(Component component, String key) {
        if (component.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)) {
            return true;
        }
        return component.getSiblings().stream().anyMatch(sibling -> mentions(sibling, key));
    }

    private static List<Component> tooltip(GameTestHelper helper, ItemStack stack) {
        return stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.Default.NORMAL);
    }

    /** Une impregnation inconnue (addon retire) reste sur l'objet, occupe sa case, se reecrit sans changement et s'affiche comme inconnue. */
    @GameTest(template = "empty")
    public static void unknownInfusionIsKept(GameTestHelper helper) {
        ItemStack old = parse(helper, "{id:\"piko:pickaxe\",count:1,components:{\"piko:infusions\":[\"celerity\",\"exemple:futur\"]}}");
        Infusions infusions = PikoToolItem.infusions(old);
        helper.assertTrue(infusions.ids().equals(List.of(Infusion.CELERITY.key(), ResourceLocation.parse("exemple:futur"))), "relues : " + infusions);
        helper.assertTrue(infusions.size() == 2, "deux cases prises");
        helper.assertTrue(written(helper, old).equals(List.of("celerity", "exemple:futur")), "reecrites : " + written(helper, old));
        var efficiency = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(efficiency, old) == 3, "Celerite donne toujours Efficacite III");
        helper.assertTrue(mentions(tooltip(helper, old), "tooltip.piko.infusion.unknown"), "l'infobulle la dit inconnue");
        helper.succeed();
    }

    /** Celles de Piko s'ecrivent sans espace de noms, comme avant le lot : un jar plus ancien les relit ; celles d'addon en entier. */
    @GameTest(template = "empty")
    public static void pikoIdsAreWrittenBare(GameTestHelper helper) {
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM, Infusion.CELERITY);
        pickaxe.set(PikoDataComponents.INFUSIONS.get(), PikoToolItem.infusions(pickaxe).with(PikoTestContent.TEST_GLOW.getId()));
        helper.assertTrue(written(helper, pickaxe).equals(List.of("celerity", "piko_test:test_glow")), "ecrites : " + written(helper, pickaxe));
        helper.succeed();
    }

    /** L'autel applique une impregnation d'addon a catalyseur, posee a la main ; le catalyseur entre aussi par la face d'automatisation. */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void addonCatalystInfusion(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE));
        ItemStack sac = new ItemStack(Items.GLOW_INK_SAC);
        helper.assertTrue(altar.automationItems().isItemValid(InfusionAltarBlockEntity.CATALYST, sac), "le sac entre par automatisme");
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, sac);
        helper.startSequence().thenIdle(2 * InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack gear = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(PikoToolItem.infusions(gear).has(PikoTestContent.TEST_GLOW.getId()), "impregnee : " + PikoToolItem.infusions(gear));
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(), "le sac est pris");
        }).thenSucceed();
    }

    /** L'autel applique une impregnation d'addon au liquide (l'eau) sur une piece d'armure stellaire. */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void addonFluidInfusion(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.STELLARITE));
        int filled = altar.tank().fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 100, "l'autel prend l'eau : " + filled);
        helper.startSequence().thenIdle(2 * InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack gear = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(PikoToolItem.infusions(gear).has(PikoTestContent.TEST_WET.getId()), "impregne : " + PikoToolItem.infusions(gear));
            helper.assertTrue(altar.tank().isEmpty(), "le reservoir est vide");
        }).thenSucceed();
    }

    /** Une combinaison d'addon (Echo et l'impregnation d'essai) s'affiche dans l'infobulle quand les deux sont la. */
    @GameTest(template = "empty")
    public static void addonComboShowsInTooltip(GameTestHelper helper) {
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM, Infusion.ECHO);
        helper.assertTrue(!mentions(tooltip(helper, pickaxe), "combo.piko_test.test_pair"), "pas de combinaison avec Echo seul");
        pickaxe.set(PikoDataComponents.INFUSIONS.get(), PikoToolItem.infusions(pickaxe).with(PikoTestContent.TEST_GLOW.getId()));
        helper.assertTrue(mentions(tooltip(helper, pickaxe), "combo.piko_test.test_pair"), "la combinaison s'affiche");
        helper.assertTrue(mentions(tooltip(helper, pickaxe), "infusion.piko_test.test_glow"), "l'impregnation d'addon s'affiche");
        helper.succeed();
    }

    private static boolean hasModifier(ItemStack stack, String path) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(PikoTestContent.NAMESPACE, path);
        return stack.getAttributeModifiers().modifiers().stream().anyMatch(entry -> entry.modifier().id().equals(id));
    }

    /** Une impregnation d'addon donne son enchantement ; le plus haut niveau gagne (Moisson donne Butin II). */
    @GameTest(template = "empty")
    public static void addonEnchantmentLevel(GameTestHelper helper) {
        var looting = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
        Infusions glow = Infusions.EMPTY.with(PikoTestContent.TEST_GLOW.getId());
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ASTRALIUM, glow);
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(looting, sword) == 1, "Butin I : " + EnchantmentHelper.getItemEnchantmentLevel(looting, sword));
        helper.assertTrue(sword.getAllEnchantments(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)).getLevel(looting) == 1,
                "Butin I dans la liste des enchantements");
        ItemStack both = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ASTRALIUM, glow.with(Infusion.REAPING));
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(looting, both) == 2, "Moisson garde Butin II");
        helper.succeed();
    }

    /** Le rappel attributes d'une impregnation d'addon ajoute son modificateur aux attributs de l'outil. */
    @GameTest(template = "empty")
    public static void addonEffectAddsAttribute(GameTestHelper helper) {
        ItemStack plain = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM);
        helper.assertTrue(!hasModifier(plain, "glow"), "rien sans l'impregnation");
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM, Infusions.EMPTY.with(PikoTestContent.TEST_GLOW.getId()));
        helper.assertTrue(hasModifier(pickaxe, "glow"), "le modificateur de l'addon est la");
        helper.succeed();
    }

    /** Le rappel d'une combinaison d'addon n'agit qu'avec ses deux impregnations. */
    @GameTest(template = "empty")
    public static void addonComboEffect(GameTestHelper helper) {
        Infusions glow = Infusions.EMPTY.with(PikoTestContent.TEST_GLOW.getId());
        ItemStack alone = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM, glow);
        helper.assertTrue(!hasModifier(alone, "pair"), "pas de combinaison sans Echo");
        ItemStack pair = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM, glow.with(Infusion.ECHO));
        helper.assertTrue(hasModifier(pair, "pair") && hasModifier(pair, "glow"), "la combinaison ajoute le sien");
        helper.succeed();
    }

    /** Une combinaison dont une moitie est inconnue (son addon est retire) reste inerte : ni effet, ni ligne dans l'infobulle. */
    @GameTest(template = "empty")
    public static void comboWithUnknownHalfIsInert(GameTestHelper helper) {
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM,
                Infusions.of(Infusion.ECHO).with(ResourceLocation.fromNamespaceAndPath(PikoTestContent.NAMESPACE, "absent")));
        helper.assertTrue(PikoToolItem.infusions(pickaxe).activeCombos().isEmpty(), "aucune combinaison active");
        helper.assertTrue(!hasModifier(pickaxe, "ghost"), "l'effet de la combinaison ne tourne pas");
        helper.assertTrue(!mentions(tooltip(helper, pickaxe), "combo.piko_test.test_ghost_pair"), "pas de ligne de combinaison");
        helper.succeed();
    }
}
