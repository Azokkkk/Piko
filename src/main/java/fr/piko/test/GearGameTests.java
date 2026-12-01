package fr.piko.test;

import fr.piko.Piko;
import fr.piko.armor.StellarArmorStats;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.menu.MachineMenu;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusion;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Lot 6 : l'autel fait monter outils et armure stellaire avec 3 lingots du palier suivant (ou le metal fondu), et l'armure stellaire suit
 * son palier comme les outils. Les objets passent par le menu de l'autel, comme un joueur (maj-clic depuis l'inventaire).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class GearGameTests {
    private static final BlockPos ALTAR = new BlockPos(2, 1, 2);

    private static InfusionAltarBlockEntity altar(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        return altar;
    }

    /** Le joueur ouvre l'autel et fait un maj-clic sur chaque pile de son inventaire, dans l'ordre. */
    private static MachineMenu shiftClickInto(InfusionAltarBlockEntity altar, ServerPlayer player, ItemStack... stacks) {
        for (int i = 0; i < stacks.length; i++) {
            player.getInventory().setItem(i, stacks[i]);
        }
        MachineMenu menu = new MachineMenu(1, player.getInventory(), altar);
        for (int i = 0; i < stacks.length; i++) {
            menu.quickMoveStack(player, inventorySlot(menu, player, i));
        }
        return menu;
    }

    private static int inventorySlot(MachineMenu menu, ServerPlayer player, int inventoryIndex) {
        for (Slot slot : menu.slots) {
            if (slot.container == player.getInventory() && slot.getContainerSlot() == inventoryIndex) {
                return slot.index;
            }
        }
        throw new IllegalStateException("case d'inventaire absente du menu : " + inventoryIndex);
    }

    private static ItemStack gearIn(InfusionAltarBlockEntity altar) {
        return altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
    }

    private static ItemStack catalystIn(InfusionAltarBlockEntity altar) {
        return altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST);
    }

    // --- Montee par lingots ---

    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void altarUpgradesToolWithIngots(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_lingots_outil", GameType.SURVIVAL);
        shiftClickInto(altar, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE),
                new ItemStack(PikoItems.STELLAR_STEEL_INGOT.get(), 5));
        helper.assertTrue(gearIn(altar).is(PikoItems.PICKAXE.get()), "la pioche est posee sur l'autel");
        helper.assertTrue(catalystIn(altar).getCount() == 5, "les 5 lingots vont dans la case de catalyseur : " + catalystIn(altar));
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    helper.assertTrue(ToolStats.tier(gearIn(altar)) == ToolTier.STELLAR_STEEL, "la pioche passe en acier stellaire");
                    helper.assertTrue(gearIn(altar).getMaxDamage() == 1600, "1600 de durabilite : " + gearIn(altar).getMaxDamage());
                    helper.assertTrue(catalystIn(altar).getCount() == 5 - InfusionAltarBlockEntity.UPGRADE_INGOTS, "3 lingots consommes, 2 restent");
                })
                .thenSucceed();
    }

    /**
     * Par tuyau, un lingot n'entre dans la case de catalyseur que s'il fait monter la piece posee : un coffre melange ne bloque pas
     * l'autel avec des lingots qu'aucun automatisme ne peut ressortir. Les catalyseurs passent comme avant.
     */
    @GameTest(template = "empty5")
    public static void altarAutomationTakesOnlyTheNextIngot(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        var pipe = altar.automationItems();
        int slot = InfusionAltarBlockEntity.CATALYST;
        helper.assertTrue(pipe.insertItem(slot, new ItemStack(PikoItems.STELLAR_STEEL_INGOT.get(), 3), true).getCount() == 3,
                "sans piece posee, pas de lingot");
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE));
        helper.assertTrue(pipe.insertItem(slot, new ItemStack(ToolTier.NEBULITE.repairItem(), 3), true).getCount() == 3,
                "le lingot de nebulite ne fait pas monter une pioche en stellarite : refuse");
        helper.assertTrue(pipe.insertItem(slot, new ItemStack(ToolTier.STELLAR_STEEL.repairItem(), 3), true).isEmpty(),
                "l'acier stellaire, palier suivant, entre");
        helper.assertTrue(pipe.insertItem(slot, new ItemStack(Items.PUFFERFISH), true).isEmpty(), "un catalyseur entre comme avant");
        helper.succeed();
    }

    /** Metal fondu et lingots ensemble : une seule montee, par le metal fondu (la regle d'avant), et les lingots restent. */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void moltenMetalWinsOverIngots(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.tank().fill(PikoFluids.get(PikoFluid.MOLTEN_STELLAR_STEEL).stack(InfusionAltarBlockEntity.UPGRADE_COST), IFluidHandler.FluidAction.EXECUTE);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_fondu_lingots", GameType.SURVIVAL);
        shiftClickInto(altar, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE),
                new ItemStack(PikoItems.STELLAR_STEEL_INGOT.get(), 3));
        helper.startSequence()
                .thenIdle(2 * InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    helper.assertTrue(ToolStats.tier(gearIn(altar)) == ToolTier.STELLAR_STEEL, "une montee, en acier stellaire");
                    helper.assertTrue(altar.tank().isEmpty(), "le metal fondu est consomme");
                    helper.assertTrue(catalystIn(altar).getCount() == 3, "les lingots restent : " + catalystIn(altar));
                })
                .thenSucceed();
    }

    /** Une piece d'armure ancienne (sans composant de palier) vaut la stellarite et monte avec 3 lingots. */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void armorWithoutTierIsStellarite(GameTestHelper helper) {
        ItemStack old = new ItemStack(PikoItems.STELLAR_HELMET.get());
        helper.assertTrue(ToolStats.tier(old) == ToolTier.STELLARITE, "sans composant : stellarite");
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_casque_ancien", GameType.SURVIVAL);
        shiftClickInto(altar, player, old, new ItemStack(PikoItems.STELLAR_STEEL_INGOT.get(), 3));
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    helper.assertTrue(ToolStats.tier(gearIn(altar)) == ToolTier.STELLAR_STEEL, "le casque passe en acier stellaire");
                    helper.assertTrue(gearIn(altar).getMaxDamage() == 11 * 30, "durabilite 11 x 30 : " + gearIn(altar).getMaxDamage());
                    helper.assertTrue(catalystIn(altar).isEmpty(), "3 lingots consommes");
                })
                .thenSucceed();
    }

    // --- Valeurs de l'armure ---

    /** Les 4 pieces en astralium sur un porte-armure (armure de base 0) : 22 d'armure, 16 de robustesse, 0,4 de recul. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void stellarArmorValuesFollowTier(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 1, 2));
        stand.setItemSlot(EquipmentSlot.HEAD, StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ASTRALIUM));
        stand.setItemSlot(EquipmentSlot.CHEST, StellarArmorStats.create(PikoItems.STELLAR_CHESTPLATE.get(), ToolTier.ASTRALIUM));
        stand.setItemSlot(EquipmentSlot.LEGS, StellarArmorStats.create(PikoItems.STELLAR_LEGGINGS.get(), ToolTier.ASTRALIUM));
        stand.setItemSlot(EquipmentSlot.FEET, StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.ASTRALIUM));
        helper.succeedWhen(() -> {
            helper.assertTrue(stand.getArmorValue() == 22, "22 d'armure : " + stand.getArmorValue());
            helper.assertTrue(stand.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 16, "16 de robustesse : " + stand.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            helper.assertTrue(Math.abs(stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - 0.4) < 1e-6,
                    "0,4 de recul : " + stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            helper.assertTrue(stand.getItemBySlot(EquipmentSlot.CHEST).getMaxDamage() == 16 * 75, "plastron : 1 200 de durabilite");
        });
    }

    /**
     * Les 4 pieces en abyssium : au-dessus de chaque armure du pack (releve du 24 novembre 2026 sur la copie du serveur :
     * au mieux 7, 12, 10 et 8 par case, 36 en tout pour le supremium eveille, 6 de robustesse par piece pour l'acier de dragon).
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void abyssiumArmorTopsThePack(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 1, 2));
        List<Item> pieces = List.of(PikoItems.STELLAR_HELMET.get(), PikoItems.STELLAR_CHESTPLATE.get(), PikoItems.STELLAR_LEGGINGS.get(),
                PikoItems.STELLAR_BOOTS.get());
        for (Item piece : pieces) {
            ItemStack stack = StellarArmorStats.create(piece, ToolTier.ABYSSIUM);
            stand.setItemSlot(((ArmorItem) piece).getEquipmentSlot(), stack);
        }
        int[] bestOfPack = {7, 12, 10, 8};
        int[] durability = {11 * 340, 16 * 340, 15 * 340, 13 * 340};
        helper.succeedWhen(() -> {
            // Sans AttributeFix, Minecraft plafonne l'armure a 30 et la robustesse a 20 : on additionne donc les pieces elles-memes.
            // Sur un serveur, AttributeFix leve ces deux plafonds a 1 000 000.
            double armor = 0;
            double toughness = 0;
            for (Item piece : pieces) {
                ItemStack worn = stand.getItemBySlot(((ArmorItem) piece).getEquipmentSlot());
                armor += amount(worn, Attributes.ARMOR);
                toughness += amount(worn, Attributes.ARMOR_TOUGHNESS);
            }
            helper.assertTrue(armor == 41, "41 d'armure : " + armor);
            helper.assertTrue(toughness == 28, "28 de robustesse : " + toughness);
            helper.assertTrue(Math.abs(stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - 1.0) < 1e-6,
                    "plus aucun recul : " + stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            for (int i = 0; i < pieces.size(); i++) {
                ArmorItem piece = (ArmorItem) pieces.get(i);
                helper.assertTrue(StellarArmorStats.defense(piece.getType(), ToolTier.ABYSSIUM) > bestOfPack[i],
                        piece + " au-dessus de " + bestOfPack[i] + " : " + StellarArmorStats.defense(piece.getType(), ToolTier.ABYSSIUM));
                int max = stand.getItemBySlot(piece.getEquipmentSlot()).getMaxDamage();
                helper.assertTrue(max == durability[i], piece + " : " + durability[i] + " de durabilite, obtenu " + max);
            }
        });
    }

    /** Somme des modificateurs d'un attribut que porte la piece. */
    private static double amount(ItemStack stack, Holder<Attribute> attribute) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                .filter(entry -> entry.attribute().is(attribute)).mapToDouble(entry -> entry.modifier().amount()).sum();
    }

    /** Un plastron d'abyssium forge avec les anciennes valeurs (2 080 de durabilite, 10 de protection, 10 % d'usure) se remet a jour. */
    @GameTest(template = "empty5")
    public static void forgedAbyssiumArmorIsRefreshed(GameTestHelper helper) {
        ItemStack stack = StellarArmorStats.create(PikoItems.STELLAR_CHESTPLATE.get(), ToolTier.ABYSSIUM, Infusion.EMBER);
        ResourceLocation id = ResourceLocation.withDefaultNamespace("armor.chestplate");
        stack.set(DataComponents.MAX_DAMAGE, 16 * 130);
        stack.set(DataComponents.DAMAGE, 208);
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(id, 10, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
                .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, 5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
                .add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, 0.2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
                .build());
        helper.assertTrue(StellarArmorStats.refresh(stack), "l'ancien plastron se remet a jour");
        helper.assertTrue(stack.getMaxDamage() == 16 * 340, "5 440 de durabilite : " + stack.getMaxDamage());
        helper.assertTrue(stack.getDamageValue() == 544, "toujours 10 % d'usure : " + stack.getDamageValue());
        double armor = amount(stack, Attributes.ARMOR);
        helper.assertTrue(armor == 13, "13 de protection : " + armor);
        helper.assertTrue(PikoToolItem.infusions(stack).has(Infusion.EMBER), "il garde la Braise");
        helper.assertFalse(StellarArmorStats.refresh(stack), "deja a jour : rien a refaire");
        helper.assertFalse(StellarArmorStats.refresh(new ItemStack(PikoItems.STELLAR_HELMET.get())), "sans palier : on n'y touche pas");
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void stellarArmorCraftedAtWorkbench(GameTestHelper helper) {
        ItemStack s = new ItemStack(PikoItems.STELLARITE_INGOT.get());
        CraftingInput input = CraftingInput.of(3, 3, List.of(s, ItemStack.EMPTY, s, s, s, s, s, s, s));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "8 lingots de stellarite en plastron : une recette");
        ItemStack result = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(result.is(PikoItems.STELLAR_CHESTPLATE.get()), "un plastron stellaire : " + result);
        helper.assertTrue(ToolStats.tier(result) == ToolTier.STELLARITE, "au palier 1");
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 1, 2));
        stand.setItemSlot(EquipmentSlot.CHEST, result);
        helper.succeedWhen(() -> helper.assertTrue(stand.getArmorValue() == 6, "6 d'armure : " + stand.getArmorValue()));
    }

    @GameTest(template = "empty5")
    public static void orichalcumArmorResistsFire(GameTestHelper helper) {
        Item boots = PikoItems.STELLAR_BOOTS.get();
        helper.assertFalse(StellarArmorStats.create(boots, ToolTier.NEBULITE).has(DataComponents.FIRE_RESISTANT), "la nebulite brule");
        helper.assertTrue(StellarArmorStats.create(boots, ToolTier.ORICHALCUM).has(DataComponents.FIRE_RESISTANT), "l'orichalque resiste au feu");
        helper.assertTrue(StellarArmorStats.create(boots, ToolTier.ASTRALIUM).has(DataComponents.FIRE_RESISTANT), "l'astralium aussi");
        helper.succeed();
    }

    // --- Impregnations ---

    /** Un outil refuse une impregnation d'armure : le catalyseur reste. */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void toolRefusesArmorInfusion(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE));
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(Items.PUFFERFISH));
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    helper.assertTrue(PikoToolItem.infusions(gearIn(altar)).size() == 0, "la pioche ne prend pas la Bulle");
                    helper.assertTrue(catalystIn(altar).getCount() == 1, "le poisson-globe reste");
                })
                .thenSucceed();
    }

    /** Chaque impregnation d'armure va sur sa piece : la Bulle sur le casque, pas sur les bottes ; la Fortune (outils) pas sur un plastron. */
    @GameTest(template = "empty7", timeoutTicks = 400)
    public static void armorInfusionFitsItsPiece(GameTestHelper helper) {
        InfusionAltarBlockEntity helmet = altar(helper, new BlockPos(1, 1, 1));
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_bulle", GameType.SURVIVAL);
        shiftClickInto(helmet, player, StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.STELLARITE), new ItemStack(Items.PUFFERFISH));
        InfusionAltarBlockEntity boots = altar(helper, new BlockPos(5, 1, 1));
        boots.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.STELLARITE));
        boots.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(Items.PUFFERFISH));
        InfusionAltarBlockEntity chest = altar(helper, new BlockPos(3, 1, 5));
        chest.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, StellarArmorStats.create(PikoItems.STELLAR_CHESTPLATE.get(), ToolTier.STELLARITE));
        chest.tank().fill(PikoFluids.get(PikoFluid.LIQUID_NEBULA).stack(250), IFluidHandler.FluidAction.EXECUTE);
        var respiration = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RESPIRATION);
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    helper.assertTrue(PikoToolItem.infusions(gearIn(helmet)).has(Infusion.BUBBLE), "le casque prend la Bulle");
                    helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(respiration, gearIn(helmet)) == 3, "elle vaut Respiration III");
                    helper.assertTrue(PikoToolItem.infusions(gearIn(boots)).size() == 0 && catalystIn(boots).getCount() == 1, "les bottes la refusent");
                    helper.assertTrue(PikoToolItem.infusions(gearIn(chest)).size() == 0 && chest.tank().getFluidAmount() == 250,
                            "le plastron refuse la Fortune nebulaire");
                })
                .thenSucceed();
    }

    /** Plume (Chute amortie IV) : de deux zombies qui tombent de la meme hauteur, celui qui a les bottes perd moins de vie. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void featherSoftensFalls(GameTestHelper helper) {
        Zombie bare = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Zombie booted = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
        booted.setItemSlot(EquipmentSlot.FEET, StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.STELLARITE, Infusion.FEATHER));
        helper.runAfterDelay(2, () -> {
            bare.causeFallDamage(12f, 1f, bare.damageSources().fall());
            booted.causeFallDamage(12f, 1f, booted.damageSources().fall());
            float lostBare = bare.getMaxHealth() - bare.getHealth();
            float lostBooted = booted.getMaxHealth() - booted.getHealth();
            helper.assertTrue(lostBare > 0 && lostBooted < lostBare, "la Plume amortit : " + lostBooted + " contre " + lostBare);
            helper.succeed();
        });
    }

    /** Elan : des jambieres qui donnent 15 % de vitesse a qui les porte. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void strideAddsSpeed(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 1, 2));
        stand.setItemSlot(EquipmentSlot.LEGS, StellarArmorStats.create(PikoItems.STELLAR_LEGGINGS.get(), ToolTier.STELLARITE, Infusion.STRIDE));
        helper.succeedWhen(() -> {
            double base = stand.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
            double speed = stand.getAttributeValue(Attributes.MOVEMENT_SPEED);
            helper.assertTrue(Math.abs(speed - base * (1 + Infusion.STRIDE_SPEED)) < 1e-6, "vitesse x1,15 : " + speed + " pour " + base);
        });
    }

    /** Les paliers de l'armure, dans l'ordre : chaque piece et chaque palier ont une valeur, et elles ne baissent jamais. */
    @GameTest(template = "empty5")
    public static void armorTiersNeverGoDown(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        for (Item piece : List.of(PikoItems.STELLAR_HELMET.get(), PikoItems.STELLAR_CHESTPLATE.get(), PikoItems.STELLAR_LEGGINGS.get(),
                PikoItems.STELLAR_BOOTS.get())) {
            int durability = 0;
            for (ToolTier tier : ToolTier.values()) {
                int next = StellarArmorStats.create(piece, tier).getMaxDamage();
                if (next <= durability) {
                    faults.add(piece + " " + tier);
                }
                durability = next;
            }
        }
        helper.assertTrue(faults.isEmpty(), "durabilite croissante : " + faults);
        helper.succeed();
    }

    // --- JEI et progres ---

    private static boolean holds(List<List<ItemStack>> slots, Item gear, ToolTier tier, Infusion infusion) {
        return slots.stream().flatMap(List::stream).anyMatch(stack -> stack.is(gear) && ToolStats.tier(stack) == tier
                && (infusion == null || PikoToolItem.infusions(stack).has(infusion)));
    }

    /** JEI montre, pour chaque piece d'armure stellaire et chaque palier : la montee (metal fondu et 3 lingots) et ses impregnations. */
    @GameTest(template = "empty")
    public static void jeiAltarCoversArmorAndIngots(GameTestHelper helper) {
        var displays = fr.piko.compat.jei.ForgeDisplays.altar();
        List<Item> gear = new ArrayList<>();
        PikoItems.stellarArmor().forEach(piece -> gear.add(piece.get()));
        gear.add(PikoItems.PICKAXE.get());
        for (Item item : gear) {
            for (ToolTier tier : ToolTier.values()) {
                ToolTier next = tier.next();
                if (next != null) {
                    helper.assertTrue(displays.stream().anyMatch(d -> holds(d.items(), item, tier, null) && holds(d.outItems(), item, next, null)
                                    && d.items().stream().flatMap(List::stream).anyMatch(stack -> stack.is(next.repairItem())
                                    && stack.getCount() == InfusionAltarBlockEntity.UPGRADE_INGOTS)),
                            "montee par lingots " + item + " " + tier.id() + " absente de JEI");
                    helper.assertTrue(displays.stream().anyMatch(d -> holds(d.items(), item, tier, null) && holds(d.outItems(), item, next, null)
                                    && !d.fluids().isEmpty()),
                            "montee par metal fondu " + item + " " + tier.id() + " absente de JEI");
                }
                for (Infusion infusion : Infusion.values()) {
                    boolean fits = infusion.fits(new ItemStack(item));
                    boolean shown = displays.stream().anyMatch(d -> holds(d.items(), item, tier, null) && holds(d.outItems(), item, tier, infusion));
                    helper.assertTrue(fits == shown, "impregnation " + infusion.id() + " sur " + item + " " + tier.id() + " : " + (fits ? "absente" : "en trop"));
                }
            }
        }
        helper.succeed();
    }

    /** JEI montre le reacteur dans ses quatre tailles impaires, avec chaque combustible (les deux de Piko, et ceux des addons). */
    @GameTest(template = "empty")
    public static void jeiReactorSizes(GameTestHelper helper) {
        var displays = fr.piko.compat.jei.ForgeDisplays.reactor();
        int fuels = fr.piko.api.PikoRegistries.REACTOR_FUELS.size();
        helper.assertTrue(fuels >= 2 && displays.size() == 4 * fuels, "4 tailles x " + fuels + " combustibles : " + displays.size());
        helper.succeed();
    }

    /** Le progres « Armure stellaire » existe, sous celui des outils. */
    @GameTest(template = "empty")
    public static void stellarArmorAdvancement(GameTestHelper helper) {
        var holder = helper.getLevel().getServer().getAdvancements().get(Piko.id("stellar_armor"));
        helper.assertTrue(holder != null, "progres absent");
        helper.assertTrue(holder.value().parent().map(Piko.id("epic")::equals).orElse(false), "enfant du progres des outils : " + holder.value().parent());
        helper.succeed();
    }
}
