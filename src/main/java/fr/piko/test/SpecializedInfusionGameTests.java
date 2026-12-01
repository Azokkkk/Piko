package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.armor.StellarArmorStats;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusion;
import fr.piko.tool.Infusions;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolKind;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les impregnations par sorte d'outil. Coupe-Monde et Moisson pour l'epee, Abatteur pour la hache, Filon pour la pioche,
 * Eboulement pour la pelle ; chacune ne va que sur sa sorte, a son propre catalyseur, et les anciennes impregnations ne changent pas.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class SpecializedInfusionGameTests {
    private static final List<Infusion> KIND_INFUSIONS = List.of(Infusion.WORLD_CLEAVER, Infusion.REAPING, Infusion.FELLER, Infusion.VEIN,
            Infusion.LANDSLIDE);

    private static InfusionAltarBlockEntity altar(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        return altar;
    }

    /** Joueur fictif hors de la liste des joueurs, comme pour le marteau ({@code ExpansionGameTests.hammerBreaks3x3}), un nom par test. */
    private static ServerPlayer miner(GameTestHelper helper, String name, ItemStack tool) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(GameType.SURVIVAL);
        player.setShiftKeyDown(false);
        Vec3 at = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        player.moveTo(at.x, at.y, at.z, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    private static int count(GameTestHelper helper, Block block, BlockPos from, BlockPos to) {
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (helper.getBlockState(pos).is(block)) {
                found++;
            }
        }
        return found;
    }

    // --- Cibles et catalyseurs ---

    /** Chaque nouvelle impregnation va sur sa sorte d'outil et sur aucune autre : ni le marteau, ni l'excavatrice, ni l'armure stellaire. */
    @GameTest(template = "empty")
    public static void kindInfusionsFitOnlyTheirKind(GameTestHelper helper) {
        Map<Infusion, Item> expected = Map.of(Infusion.WORLD_CLEAVER, PikoItems.SWORD.get(), Infusion.REAPING, PikoItems.SWORD.get(),
                Infusion.FELLER, PikoItems.AXE.get(), Infusion.VEIN, PikoItems.PICKAXE.get(), Infusion.LANDSLIDE, PikoItems.SHOVEL.get());
        List<Item> gear = new ArrayList<>(List.of(PikoItems.PICKAXE.get(), PikoItems.AXE.get(), PikoItems.SHOVEL.get(), PikoItems.SWORD.get(),
                PikoItems.HAMMER.get(), PikoItems.EXCAVATOR.get()));
        PikoItems.stellarArmor().forEach(piece -> gear.add(piece.get()));
        List<String> faults = new ArrayList<>();
        for (Infusion infusion : KIND_INFUSIONS) {
            for (Item item : gear) {
                ItemStack stack = item instanceof PikoToolItem ? ToolStats.create(item, ToolTier.ASTRALIUM)
                        : StellarArmorStats.create(item, ToolTier.ASTRALIUM);
                if (infusion.fits(stack) != (item == expected.get(infusion))) {
                    faults.add(infusion.id() + " sur " + item);
                }
            }
        }
        helper.assertTrue(faults.isEmpty(), "impregnations sur la mauvaise sorte : " + faults);
        helper.assertTrue(((PikoToolItem) PikoItems.HAMMER.get()).kind() == ToolKind.HAMMER, "le marteau reste une sorte a part");
        helper.succeed();
    }

    /**
     * Aucune recette d'avant ne change : chaque liquide et chaque catalyseur d'avant donne la meme impregnation. Les nouvelles ont chacune
     * un catalyseur que rien d'autre n'utilise, ni une autre impregnation, ni une montee de niveau (lingot de palier), et la case l'accepte.
     */
    @GameTest(template = "empty5")
    public static void catalystsAreUniqueAndOldRecipesKept(GameTestHelper helper) {
        Map<Fluid, Infusion> oldFluids = Map.of(PikoFluids.get(PikoFluid.MOLTEN_STELLARITE).source().get(), Infusion.CELERITY,
                PikoFluids.get(PikoFluid.LIQUID_NEBULA).source().get(), Infusion.FORTUNE,
                PikoFluids.get(PikoFluid.MOLTEN_GOLD).source().get(), Infusion.SILK_TOUCH, Fluids.LAVA, Infusion.AUTOSMELT,
                PikoFluids.get(PikoFluid.COOLANT).source().get(), Infusion.TEMPER, PikoFluids.get(PikoFluid.ETHER).source().get(), Infusion.ECHO,
                PikoFluids.get(PikoFluid.STELLAR_PLASMA).source().get(), Infusion.OVERCHARGE);
        oldFluids.forEach((fluid, infusion) -> helper.assertTrue(
                Infusion.forFluid(new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000)) == infusion, "liquide de " + infusion.id() + " change"));
        Map<Item, Infusion> oldCatalysts = Map.of(Items.REDSTONE_BLOCK, Infusion.REACH, PikoItems.NEBULA_CRYSTAL.get(), Infusion.MAGNET,
                Items.PUFFERFISH, Infusion.BUBBLE, Items.MAGMA_CREAM, Infusion.EMBER, Items.SUGAR, Infusion.STRIDE,
                Items.PHANTOM_MEMBRANE, Infusion.FEATHER);
        oldCatalysts.forEach((item, infusion) -> helper.assertTrue(Infusion.forCatalyst(new ItemStack(item)) == infusion,
                "catalyseur de " + infusion.id() + " change"));
        Map<Item, Infusion> catalysts = new HashMap<>();
        Map<Fluid, Infusion> fluids = new HashMap<>();
        for (Infusion infusion : Infusion.values()) {
            if (infusion.catalyst() != null) {
                Infusion other = catalysts.put(infusion.catalyst(), infusion);
                helper.assertTrue(other == null, infusion.id() + " et " + other + " partagent un catalyseur");
                ItemStack stack = new ItemStack(infusion.catalyst());
                helper.assertTrue(ToolTier.forIngot(stack) == null, infusion.id() + " : son catalyseur fait aussi monter de niveau");
                helper.assertTrue(Infusion.forCatalyst(stack) == infusion, infusion.id() + " : forCatalyst rend une autre impregnation");
            }
            if (infusion.fluid() != null) {
                Infusion other = fluids.put(infusion.fluid(), infusion);
                helper.assertTrue(other == null, infusion.id() + " et " + other + " partagent un liquide");
            }
            helper.assertTrue((infusion.catalyst() == null) != (infusion.fluid() == null), infusion.id() + " : un liquide ou un catalyseur");
        }
        InfusionAltarBlockEntity altar = altar(helper, new BlockPos(2, 1, 2));
        for (Infusion infusion : KIND_INFUSIONS) {
            helper.assertTrue(altar.guiItems().isItemValid(InfusionAltarBlockEntity.CATALYST, new ItemStack(infusion.catalyst())),
                    "la case de catalyseur refuse celui de " + infusion.id());
            helper.assertTrue(altar.automationItems().isItemValid(InfusionAltarBlockEntity.CATALYST, new ItemStack(infusion.catalyst())),
                    "un tuyau ne peut pas poser celui de " + infusion.id());
        }
        helper.succeed();
    }

    /** A l'autel, chaque nouvelle impregnation se pose sur la bonne sorte avec son catalyseur ; le lingot de celestium ne va pas sur une pioche. */
    @GameTest(template = "empty11", timeoutTicks = 400)
    public static void altarAppliesKindInfusionsToTheirKindOnly(GameTestHelper helper) {
        Map<Infusion, Item> tools = Map.of(Infusion.WORLD_CLEAVER, PikoItems.SWORD.get(), Infusion.REAPING, PikoItems.SWORD.get(),
                Infusion.FELLER, PikoItems.AXE.get(), Infusion.VEIN, PikoItems.PICKAXE.get(), Infusion.LANDSLIDE, PikoItems.SHOVEL.get());
        Map<Infusion, InfusionAltarBlockEntity> altars = new HashMap<>();
        int x = 1;
        for (Infusion infusion : KIND_INFUSIONS) {
            InfusionAltarBlockEntity altar = altar(helper, new BlockPos(x, 1, 1));
            altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(tools.get(infusion), ToolTier.STELLARITE));
            altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(infusion.catalyst()));
            altars.put(infusion, altar);
            x += 2;
        }
        InfusionAltarBlockEntity refused = altar(helper, new BlockPos(1, 1, 5));
        refused.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE));
        refused.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(PikoItems.CELESTIUM_INGOT.get()));
        InfusionAltarBlockEntity hammer = altar(helper, new BlockPos(5, 1, 5));
        hammer.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.HAMMER.get(), ToolTier.STELLARITE));
        hammer.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(PikoItems.CELESTIAL_SHARD.get()));
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    altars.forEach((infusion, altar) -> {
                        ItemStack gear = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
                        helper.assertTrue(PikoToolItem.infusions(gear).has(infusion), infusion.id() + " n'est pas posee sur " + gear.getItem());
                        helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(),
                                "le catalyseur de " + infusion.id() + " n'est pas consomme");
                    });
                    helper.assertTrue(PikoToolItem.infusions(refused.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)).size() == 0
                            && refused.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).getCount() == 1, "la pioche refuse Coupe-Monde");
                    helper.assertTrue(PikoToolItem.infusions(hammer.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)).size() == 0
                            && hammer.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).getCount() == 1, "le marteau refuse Filon");
                })
                .thenSucceed();
    }

    // --- Epee ---

    private static ItemStack sword(boolean cleaver, int sharpness, GameTestHelper helper) {
        ItemStack sword = cleaver ? ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER)
                : ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM);
        if (sharpness > 0) {
            sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), sharpness);
        }
        return sword;
    }

    /**
     * Coupe-Monde mesure : une epee en abyssium (50 au poing) gagne 12,5 (25 %), lu sur l'attribut de qui la tient et sur les degats d'un coup.
     * Il s'ajoute a Tranchant : avec Tranchant V (+3), le coup ote 15,5 de plus ; avec Tranchant I (+1), 13,5 de plus.
     */
    @GameTest(template = "empty11", timeoutTicks = 100)
    public static void worldCleaverAddsAQuarterOnTopOfSharpness(GameTestHelper helper) {
        // {Coupe-Monde, Tranchant, degats en plus attendus sur l'attribut, degats en plus attendus sur le coup}
        float[][] cases = {{0, 0, 0, 0}, {1, 0, 12.5f, 12.5f}, {0, 5, 0, 3}, {1, 5, 12.5f, 15.5f}, {1, 1, 12.5f, 13.5f}};
        List<Zombie> zombies = new ArrayList<>();
        List<IronGolem> golems = new ArrayList<>();
        for (int i = 0; i < cases.length; i++) {
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1 + 2 * i, 1, 1));
            ItemStack held = sword(cases[i][0] > 0, (int) cases[i][1], helper);
            zombie.setItemSlot(EquipmentSlot.MAINHAND, held);
            // ce que fait le tick de l'entite quand son equipement change, sans dependre de ce tick (un troncon de test peut ne pas en avoir)
            held.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
                var instance = zombie.getAttribute(attribute);
                if (instance != null) {
                    instance.addOrUpdateTransientModifier(modifier);
                }
            });
            zombies.add(zombie);
            golems.add(helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(1 + 2 * i, 1, 4)));
        }
        helper.runAfterDelay(1, () -> {
            double plain = zombies.get(0).getAttributeValue(Attributes.ATTACK_DAMAGE);
            for (int i = 0; i < cases.length; i++) {
                Zombie zombie = zombies.get(i);
                double bonus = zombie.getAttributeValue(Attributes.ATTACK_DAMAGE) - plain;
                helper.assertTrue(Math.abs(bonus - cases[i][2]) < 1e-4, "cas " + i + " : attribut +" + bonus + " au lieu de +" + cases[i][2]);
                IronGolem golem = golems.get(i);
                float before = golem.getHealth();
                zombie.doHurtTarget(golem);
                float lost = before - golem.getHealth();
                float expected = (float) plain + cases[i][3];
                helper.assertTrue(Math.abs(lost - expected) < 1e-3, "cas " + i + " : le coup ote " + lost + " au lieu de " + expected);
            }
            helper.assertTrue(Math.abs(plain - (3 + 49)) < 1e-4, "un zombie (3) avec l'epee en abyssium (+49) : " + plain);
            helper.succeed();
        });
    }

    /** Moisson vaut Butin II ; avec un enchantement Butin III, le plus haut des deux compte (pas d'addition). */
    @GameTest(template = "empty")
    public static void reapingIsLootingTwo(GameTestHelper helper) {
        var looting = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
        ItemStack reaping = ToolStats.create(PikoItems.SWORD.get(), ToolTier.STELLARITE, Infusion.REAPING);
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(looting, reaping) == 2, "Butin II");
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(looting, ToolStats.create(PikoItems.SWORD.get(), ToolTier.STELLARITE)) == 0,
                "sans Moisson, pas de Butin");
        reaping.enchant(looting, 3);
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(looting, reaping) == 3, "Butin III enchante l'emporte");
        helper.succeed();
    }

    // --- Hache : Abatteur ---

    /** Un petit chene : 5 buches et une couronne de feuilles naturelles autour du haut. */
    private static void smallTree(GameTestHelper helper, int x, int z) {
        for (int y = 1; y <= 5; y++) {
            helper.setBlock(new BlockPos(x, y, z), Blocks.OAK_LOG);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(x - 1, 4, z - 1), new BlockPos(x + 1, 6, z + 1))) {
            if (helper.getBlockState(pos).isAir()) {
                helper.setBlock(pos, Blocks.OAK_LEAVES);
            }
        }
    }

    /**
     * Abatteur coupe le petit chene d'un coup, une usure par buche, et laisse les feuilles (elles tombent seules). Une colonne de buches
     * sans feuilles naturelles (une maison, meme garnie de feuilles posees) ne perd que la buche coupee.
     */
    @GameTest(template = "empty7")
    public static void fellerFellsASmallTreeButNotAHouse(GameTestHelper helper) {
        smallTree(helper, 4, 4);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(new BlockPos(0, y, 0), Blocks.OAK_LOG);
        }
        helper.setBlock(new BlockPos(1, 3, 0), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        ServerPlayer player = miner(helper, "piko_abatteur", ToolStats.create(PikoItems.AXE.get(), ToolTier.STELLARITE, Infusion.FELLER));
        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 4))), "la buche du bas est coupee");
        helper.assertTrue(count(helper, Blocks.OAK_LOG, new BlockPos(3, 1, 3), new BlockPos(5, 6, 5)) == 0, "tout le tronc tombe");
        helper.assertTrue(count(helper, Blocks.OAK_LEAVES, new BlockPos(3, 4, 3), new BlockPos(5, 6, 5)) > 0, "les feuilles restent");
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 5, "une usure par buche : " + player.getMainHandItem().getDamageValue());
        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(0, 1, 0))), "la buche de la maison est coupee");
        helper.assertTrue(count(helper, Blocks.OAK_LOG, new BlockPos(0, 1, 0), new BlockPos(0, 3, 0)) == 2, "la maison garde ses deux autres buches");
        helper.succeed();
    }

    /** Accroupi, Abatteur ne coupe qu'une buche ; sans Abatteur, la hache aussi. */
    @GameTest(template = "empty7")
    public static void fellerSneakingOrWithoutCutsOneLog(GameTestHelper helper) {
        smallTree(helper, 1, 1);
        smallTree(helper, 5, 5);
        ServerPlayer sneaking = miner(helper, "piko_abatteur_accroupi", ToolStats.create(PikoItems.AXE.get(), ToolTier.STELLARITE, Infusion.FELLER));
        sneaking.setShiftKeyDown(true);
        sneaking.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 1, 1)));
        helper.assertTrue(count(helper, Blocks.OAK_LOG, new BlockPos(1, 1, 1), new BlockPos(1, 5, 1)) == 4, "accroupi : une buche");
        ServerPlayer plain = miner(helper, "piko_hache_simple", ToolStats.create(PikoItems.AXE.get(), ToolTier.STELLARITE));
        plain.gameMode.destroyBlock(helper.absolutePos(new BlockPos(5, 1, 5)));
        helper.assertTrue(count(helper, Blocks.OAK_LOG, new BlockPos(5, 1, 5), new BlockPos(5, 5, 5)) == 4, "sans Abatteur : une buche");
        helper.succeed();
    }

    /** Un tronc de 3 x 3 x 9 (81 buches) sous des feuilles : Abatteur en coupe 64, pas une de plus, et use 64 points. */
    @GameTest(template = "empty11")
    public static void fellerStopsAtItsCap(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(4, 1, 4), new BlockPos(6, 9, 6))) {
            helper.setBlock(pos, Blocks.OAK_LOG);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(4, 10, 4), new BlockPos(6, 10, 6))) {
            helper.setBlock(pos, Blocks.OAK_LEAVES);
        }
        ServerPlayer player = miner(helper, "piko_abatteur_plafond", ToolStats.create(PikoItems.AXE.get(), ToolTier.STELLARITE, Infusion.FELLER));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(5, 1, 5)));
        int left = count(helper, Blocks.OAK_LOG, new BlockPos(4, 1, 4), new BlockPos(6, 9, 6));
        helper.assertTrue(left == 81 - Infusion.FELLER_MAX, "64 buches coupees au plus : il en reste " + left);
        helper.assertTrue(player.getMainHandItem().getDamageValue() == Infusion.FELLER_MAX, "usure " + player.getMainHandItem().getDamageValue());
        helper.succeed();
    }

    // --- Pioche : Filon ---

    /**
     * Filon suit les minerais de fer relies (meme en diagonale), s'arrete a l'or qui les touche, et ne fait rien sur la pierre.
     */
    @GameTest(template = "empty7")
    public static void veinFollowsItsOreOnly(GameTestHelper helper) {
        List<BlockPos> iron = List.of(new BlockPos(2, 1, 2), new BlockPos(3, 1, 2), new BlockPos(3, 2, 2), new BlockPos(4, 3, 3));
        iron.forEach(pos -> helper.setBlock(pos, Blocks.IRON_ORE));
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.GOLD_ORE);
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.GOLD_ORE);
        helper.setBlock(new BlockPos(1, 1, 5), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 5), Blocks.STONE);
        ServerPlayer player = miner(helper, "piko_filon", ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE, Infusion.VEIN));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 2)));
        iron.forEach(pos -> helper.assertBlockNotPresent(Blocks.IRON_ORE, pos));
        helper.assertBlockPresent(Blocks.GOLD_ORE, new BlockPos(2, 2, 2));
        helper.assertBlockPresent(Blocks.GOLD_ORE, new BlockPos(5, 3, 3));
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 4, "une usure par minerai : " + player.getMainHandItem().getDamageValue());
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 1, 5)));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(1, 2, 5));
        helper.succeed();
    }

    /**
     * A 2 points de durabilite, Filon s'arrete pour ne pas casser une pioche ordinaire ; une pioche Incassable (Trempe + Echo) ou en
     * Surcharge chargee ne s'arrete pas : son usure ne peut pas la casser.
     */
    @GameTest(template = "empty7")
    public static void veinGoesOnWhenWearCannotBreakTheTool(GameTestHelper helper) {
        ItemStack plain = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM, Infusion.VEIN);
        ItemStack unbreakable = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM, Infusion.VEIN, Infusion.TEMPER, Infusion.ECHO);
        ItemStack overcharged = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM, Infusion.VEIN, Infusion.OVERCHARGE);
        overcharged.set(PikoDataComponents.ENERGY.get(), 10_000);
        List<ItemStack> picks = List.of(plain, unbreakable, overcharged);
        for (int i = 0; i < picks.size(); i++) {
            ItemStack pick = picks.get(i);
            pick.setDamageValue(pick.getMaxDamage() - 2);
            for (int z = 1; z <= 3; z++) {
                helper.setBlock(new BlockPos(1 + 2 * i, 1, z), Blocks.IRON_ORE);
            }
        }
        String[] names = {"piko_filon_use", "piko_filon_incassable", "piko_filon_surcharge"};
        int[] left = new int[picks.size()];
        for (int i = 0; i < picks.size(); i++) {
            ServerPlayer player = miner(helper, names[i], picks.get(i));
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1 + 2 * i, 1, 1)));
            left[i] = count(helper, Blocks.IRON_ORE, new BlockPos(1 + 2 * i, 1, 1), new BlockPos(1 + 2 * i, 1, 3));
            ItemStack held = player.getMainHandItem();
            helper.assertTrue(held.is(PikoItems.PICKAXE.get()) && held.getMaxDamage() - held.getDamageValue() >= 1,
                    names[i] + " : la pioche n'est pas cassee : " + held);
        }
        helper.assertTrue(left[0] == 2, "pioche ordinaire a 2 points : seul le minerai vise tombe, il en reste " + left[0]);
        helper.assertTrue(left[1] == 0, "pioche Incassable : toute la chaine tombe, il en reste " + left[1]);
        helper.assertTrue(left[2] == 0, "pioche en Surcharge chargee : toute la chaine tombe, il en reste " + left[2]);
        helper.succeed();
    }

    /** 50 minerais de fer en bloc : Filon en casse 32, pas un de plus. */
    @GameTest(template = "empty7")
    public static void veinStopsAtItsCap(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 1, 1), new BlockPos(5, 2, 5))) {
            helper.setBlock(pos, Blocks.IRON_ORE);
        }
        ServerPlayer player = miner(helper, "piko_filon_plafond", ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE, Infusion.VEIN));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)));
        int left = count(helper, Blocks.IRON_ORE, new BlockPos(1, 1, 1), new BlockPos(5, 2, 5));
        helper.assertTrue(left == 50 - Infusion.VEIN_MAX, "32 minerais casses au plus : il en reste " + left);
        helper.succeed();
    }

    /** Le marteau qui aurait Filon (posee a la main, l'autel la refuse) ne fait que son 3 x 3 : aucune chaine en plus. */
    @GameTest(template = "empty7")
    public static void hammerNeverChains(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 1, 3), new BlockPos(5, 5, 3))) {
            helper.setBlock(pos, Blocks.IRON_ORE);
        }
        ServerPlayer player = miner(helper, "piko_marteau_filon", ToolStats.create(PikoItems.HAMMER.get(), ToolTier.STELLARITE, Infusion.VEIN));
        Vec3 eye = helper.absoluteVec(new Vec3(3.5, 1.4, 0.5));
        player.moveTo(eye.x, eye.y, eye.z, 0f, 0f);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 3, 3)));
        int left = count(helper, Blocks.IRON_ORE, new BlockPos(1, 1, 3), new BlockPos(5, 5, 3));
        helper.assertTrue(left == 25 - 9, "le 3 x 3 seulement : il reste " + left);
        helper.succeed();
    }

    // --- Pelle : Eboulement ---

    /** Eboulement casse d'un coup la colonne de sable et de gravier au-dessus, sans rien faire tomber ; casser la terre dessous ne fait rien. */
    @GameTest(template = "empty7")
    public static void landslideBreaksTheColumnAbove(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
        for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(3, y, 3), Blocks.SAND);
        }
        helper.setBlock(new BlockPos(3, 5, 3), Blocks.GRAVEL);
        helper.setBlock(new BlockPos(3, 6, 3), Blocks.GRAVEL);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.DIRT);
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.SAND);
        ServerPlayer player = miner(helper, "piko_eboulement", ToolStats.create(PikoItems.SHOVEL.get(), ToolTier.STELLARITE, Infusion.LANDSLIDE));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 2, 3)));
        for (int y = 2; y <= 6; y++) {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, y, 3));
        }
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 1, 3));
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 5, "une usure par bloc : " + player.getMainHandItem().getDamageValue());
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 1, 1)));
        helper.assertBlockPresent(Blocks.SAND, new BlockPos(1, 2, 1));
        helper.runAfterDelay(1, () -> {
            var falling = helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, helper.getBounds().inflate(1),
                    entity -> entity.getBlockState().is(Blocks.GRAVEL));
            helper.assertTrue(falling.isEmpty(), "aucun gravier ne tombe");
            helper.succeed();
        });
    }

    // --- Equipements d'avant ---

    /**
     * Un outil impregne avant ce changement (le composant tel que l'ancien jar l'ecrivait) se relit a l'identique : memes impregnations, dans le meme
     * ordre, memes effets, rien de nouveau. Un identifiant inconnu (un jar plus recent) est garde et occupe sa case. Une epee qui avait deja la
     * Fortune (sans effet sur une epee) la garde, et n'a pas de Coupe-Monde.
     */
    @GameTest(template = "empty")
    public static void oldInfusedGearIsUnchanged(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack old;
        try {
            old = ItemStack.parse(registries, TagParser.parseTag(
                    "{id:\"piko:pickaxe\",count:1,components:{\"piko:tool_tier\":2,\"piko:infusions\":[\"celerity\",\"reach\",\"echo\",\"not_yet\"]}}"))
                    .orElseThrow();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        Infusions infusions = PikoToolItem.infusions(old);
        helper.assertTrue(infusions.ids().equals(List.of(Infusion.CELERITY.key(), Infusion.REACH.key(), Infusion.ECHO.key(), fr.piko.Piko.id("not_yet"))),
                "impregnations relues, l'inconnue gardee : " + infusions);
        helper.assertTrue(infusions.size() == 4, "l'inconnue occupe sa case");
        helper.assertTrue(ToolStats.tier(old) == ToolTier.NEBULITE, "niveau garde");
        var efficiency = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(efficiency, old) == 3, "Celerite vaut toujours Efficacite III");

        // un outil complet, ecrit puis relu : les composants ne bougent pas, et l'autel ne lui retire rien en le faisant monter
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ORICHALCUM, Infusion.FORTUNE, Infusion.TEMPER);
        ItemStack reread = ItemStack.parse(registries, sword.save(registries)).orElseThrow();
        helper.assertTrue(ItemStack.isSameItemSameComponents(sword, reread), "l'epee relue est la meme");
        helper.assertTrue(PikoToolItem.infusions(reread).equals(Infusions.of(Infusion.FORTUNE, Infusion.TEMPER)), "la Fortune reste sur l'epee");
        helper.assertTrue(reread.get(DataComponents.ATTRIBUTE_MODIFIERS).equals(sword.get(DataComponents.ATTRIBUTE_MODIFIERS)), "memes attributs");
        List<Object> modifiers = new ArrayList<>();
        reread.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (modifier.id().equals(ToolStats.WORLD_CLEAVER_ID)) {
                modifiers.add(modifier);
            }
        });
        helper.assertTrue(modifiers.isEmpty(), "pas de Coupe-Monde sans l'impregnation");
        ((PikoToolItem) reread.getItem()).applyTier(reread, ToolTier.ASTRALIUM);
        helper.assertTrue(PikoToolItem.infusions(reread).equals(Infusions.of(Infusion.FORTUNE, Infusion.TEMPER)), "la montee garde tout");
        helper.assertTrue(reread.get(PikoDataComponents.INFUSIONS.get()).size() == 2, "deux emplacements pris");
        helper.succeed();
    }
}
