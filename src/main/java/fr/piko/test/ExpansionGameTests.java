package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.crafting.EngineeringTableBlockEntity;
import fr.piko.crafting.EngineeringTableMenu;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.CastingTableBlockEntity;
import fr.piko.forge.ForgeBlocks;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.forge.InductionHeaterBlockEntity;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.machine.DistillerBlockEntity;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.PipeSide;
import fr.piko.pipe.SideMode;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoRecipeTypes;
import fr.piko.tool.Combo;
import fr.piko.tool.Infusion;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Extension « forge » : minerais du Nether et de l'End, etabli d'ingenieur, transmutateur, outils, forge, autel. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ExpansionGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void transmuterMakesOrichalcumDust(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.TRANSMUTER.get());
        ProcessingMachineBlockEntity transmuter = helper.getBlockEntity(CENTER);
        transmuter.getEnergy().setStored(transmuter.getEnergy().getMaxEnergyStored());
        transmuter.guiItems().setStackInSlot(0, new ItemStack(PikoItems.STELLARITE_DUST.get(), 4));
        transmuter.guiItems().setStackInSlot(1, new ItemStack(PikoItems.NEBULA_CRYSTAL.get()));
        int output = transmuter.kind().outputSlot();
        helper.succeedWhen(() -> {
            transmuter.getEnergy().setStored(transmuter.getEnergy().getMaxEnergyStored());
            helper.assertTrue(transmuter.guiItems().getStackInSlot(output).is(PikoItems.ORICHALCUM_DUST.get()), "poudre d'orichalque creee");
        });
    }

    /** La recette du transmutateur n'existe pas a l'etabli normal ; a l'etabli d'ingenieur, elle consomme la grille. */
    @GameTest(template = "empty")
    public static void engineeringTableCraftsOnlyThere(GameTestHelper helper) {
        List<ItemStack> grid = List.of(
                new ItemStack(PikoItems.NEBULA_CRYSTAL.get()), new ItemStack(PikoItems.ADVANCED_CIRCUIT.get()), new ItemStack(PikoItems.NEBULA_CRYSTAL.get()),
                new ItemStack(PikoItems.COPPER_COIL.get()), new ItemStack(PikoItems.MACHINE_FRAME.get()), new ItemStack(PikoItems.COPPER_COIL.get()),
                new ItemStack(PikoItems.NEBULA_CRYSTAL.get()), new ItemStack(PikoItems.THERMAL_CIRCUIT.get()), new ItemStack(PikoItems.NEBULA_CRYSTAL.get()));
        var level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, grid);
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).isEmpty(), "impossible a l'etabli normal");
        helper.assertTrue(level.getRecipeManager().getRecipeFor(PikoRecipeTypes.ENGINEERING.get(), input, level).isPresent(), "recette d'ingenieur");

        helper.setBlock(CENTER, PikoBlocks.ENGINEERING_TABLE.get());
        EngineeringTableBlockEntity table = helper.getBlockEntity(CENTER);
        for (int i = 0; i < 9; i++) {
            table.grid().set(i, grid.get(i).copy());
        }
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        EngineeringTableMenu menu = new EngineeringTableMenu(0, player.getInventory(), helper.absolutePos(CENTER));
        var result = menu.getSlot(EngineeringTableMenu.RESULT);
        helper.assertTrue(result.getItem().is(PikoItems.TRANSMUTER.get()), "le transmutateur apparait dans le resultat");
        ItemStack taken = result.remove(1);
        result.onTake(player, taken);
        helper.assertTrue(table.grid().stream().allMatch(ItemStack::isEmpty), "la grille est consommee");
        helper.assertTrue(menu.getSlot(EngineeringTableMenu.RESULT).getItem().isEmpty(), "plus de resultat");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orePlacedFeaturesExist(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var placed = registries.registryOrThrow(Registries.PLACED_FEATURE);
        helper.assertTrue(placed.containsKey(Piko.id("orichalcum_ore")) && placed.containsKey(Piko.id("astralite_ore")), "filons enregistres");
        var modifiers = registries.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS);
        helper.assertTrue(modifiers.containsKey(Piko.id("add_nether_ores")) && modifiers.containsKey(Piko.id("add_end_ores")),
                "ajoutes au Nether et a l'End");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stellariteToolsHaveTierStats(GameTestHelper helper) {
        ItemStack pickaxe = new ItemStack(PikoItems.PICKAXE.get());
        helper.assertTrue(pickaxe.getMaxDamage() == 900, "900 de durabilite en stellarite");
        helper.assertTrue(pickaxe.getDestroySpeed(Blocks.STONE.defaultBlockState()) == 7f, "vitesse 7");
        helper.assertTrue(pickaxe.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()), "mine le diamant comme le fer");
        helper.assertFalse(pickaxe.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "pas l'obsidienne");
        pickaxe.setDamageValue(450);
        ToolStats.apply(pickaxe, ToolTier.NEBULITE, 0);
        helper.assertTrue(pickaxe.getMaxDamage() == 2200 && pickaxe.getDamageValue() == 1100, "nebulite : 2200, usure proportionnelle gardee");
        helper.assertTrue(pickaxe.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "la nebulite mine l'obsidienne");
        helper.assertTrue(new ItemStack(PikoItems.HAMMER.get()).getMaxDamage() == 1800, "le marteau a deux fois plus de durabilite");
        helper.succeed();
    }

    /** Mur de pierre 3x3 avec une bedrock dans un coin : le marteau casse les 8 pierres et laisse la bedrock. */
    @GameTest(template = "empty5")
    public static void hammerBreaks3x3(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 1, 3), new BlockPos(3, 3, 3))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        helper.setBlock(new BlockPos(1, 1, 3), Blocks.BEDROCK);
        // Joueur fictif hors de la liste des joueurs (un joueur de test « connecte » declenche des synchros de Create)
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("piko_test".getBytes()), "piko_test"));
        player.setGameMode(GameType.SURVIVAL);
        Vec3 eye = helper.absoluteVec(new Vec3(2.5, 0.9, 0.5));
        player.moveTo(eye.x, eye.y, eye.z, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.HAMMER.get()));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 2, 3)));
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 1, 3), new BlockPos(3, 3, 3))) {
            if (pos.getX() == 1 && pos.getY() == 1) {
                helper.assertBlockPresent(Blocks.BEDROCK, pos);
            } else {
                helper.assertBlockNotPresent(Blocks.STONE, pos);
            }
        }
        helper.assertTrue(player.getMainHandItem().getDamageValue() >= 8, "une usure par bloc casse");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bucketsPlaceAndPickUp(GameTestHelper helper) {
        var entry = PikoFluids.get(PikoFluid.LIQUID_NEBULA);
        helper.setBlock(CENTER, entry.block().get().defaultBlockState());
        BlockPos at = helper.absolutePos(CENTER);
        helper.assertTrue(helper.getLevel().getFluidState(at).getType().isSame(entry.source().get()), "source de nebuleuse posee");
        ItemStack picked = entry.block().get().pickupBlock(null, helper.getLevel(), at, helper.getBlockState(CENTER));
        helper.assertTrue(picked.is(entry.bucket().get()), "on la reprend avec un seau");
        helper.assertTrue(PikoFluids.of(entry.stack(144)) == PikoFluid.LIQUID_NEBULA, "le liquide est reconnu");
        helper.succeed();
    }

    // --- Forge Stellaire (gabarit 7x7x7 : forge de x 1..5, z 1..5 ; sol a y=1 ; controleur en (3,2,1) face au nord) ---

    private static final BlockPos FORGE = new BlockPos(3, 2, 1);
    private static final BlockPos DRAIN = new BlockPos(5, 2, 3);

    static ForgeControllerBlockEntity buildForge(GameTestHelper helper, int height, int heaters, boolean drain) {
        int placed = 0;
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                BlockPos pos = new BlockPos(x, 1, z);
                if (placed++ < heaters) {
                    helper.setBlock(pos, PikoBlocks.INDUCTION_HEATER.get());
                    helper.<InductionHeaterBlockEntity>getBlockEntity(pos).getEnergy().setStored(20_000);
                } else {
                    helper.setBlock(pos, PikoBlocks.FORGE_BRICKS.get());
                }
            }
        }
        for (int y = 2; y < 2 + height; y++) {
            for (int x = 1; x <= 5; x++) {
                for (int z = 1; z <= 5; z++) {
                    boolean edgeX = x == 1 || x == 5;
                    boolean edgeZ = z == 1 || z == 5;
                    if (edgeX != edgeZ) {
                        helper.setBlock(new BlockPos(x, y, z), y == 3 && x == 3 ? PikoBlocks.FORGE_GLASS.get() : PikoBlocks.FORGE_BRICKS.get());
                    }
                }
            }
        }
        helper.setBlock(FORGE, PikoBlocks.FORGE_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        if (drain) {
            helper.setBlock(DRAIN, PikoBlocks.FORGE_DRAIN.get().defaultBlockState().setValue(ForgeBlocks.Drain.FACING, Direction.EAST));
        }
        return helper.getBlockEntity(FORGE);
    }

    static int amount(ForgeControllerBlockEntity forge, PikoFluid fluid) {
        return forge.fluids().stream().filter(stack -> PikoFluids.of(stack) == fluid).mapToInt(FluidStack::getAmount).sum();
    }

    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void forgeFormsAndHeats(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = buildForge(helper, 2, 2, false);
        helper.succeedWhen(() -> {
            helper.assertTrue(forge.isFormed() && forge.height() == 2 && forge.capacity() == 8000, "forge formee sur 2 etages");
            helper.assertTrue(forge.temperature() >= 1000, "elle chauffe (" + forge.temperature() + ")");
        });
    }

    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeMeltsIngot(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = buildForge(helper, 1, 2, false);
        forge.setTemperature(1400);
        forge.items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        helper.succeedWhen(() -> helper.assertTrue(amount(forge, PikoFluid.MOLTEN_IRON) == 144, "un lingot donne 144 mB de fer en fusion"));
    }

    /** Un minerai brut fond en 216 mB (1,5 lingot, comme au purificateur) ; le minerai entier en 288 (2 lingots). */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeMeltsRawOreToOneAndAHalfIngots(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = buildForge(helper, 1, 2, false);
        forge.setTemperature(1400);
        forge.items().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        forge.items().setStackInSlot(1, new ItemStack(Items.IRON_ORE));
        helper.succeedWhen(() -> helper.assertTrue(amount(forge, PikoFluid.MOLTEN_IRON) == 216 + 288,
                "brut 216 + minerai 288 attendus, obtenu " + amount(forge, PikoFluid.MOLTEN_IRON)));
    }

    /** 288 acier + 288 stellarite : 432 d'acier stellaire, il reste 144 de stellarite et plus d'acier. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void alloyUsesExactRatio(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = buildForge(helper, 1, 3, false);
        forge.setTemperature(1800);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_STEEL).stack(288));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_STELLARITE).stack(288));
        helper.succeedWhen(() -> {
            helper.assertTrue(amount(forge, PikoFluid.MOLTEN_STELLAR_STEEL) == 432, "432 d'acier stellaire");
            helper.assertTrue(amount(forge, PikoFluid.MOLTEN_STEEL) == 0 && amount(forge, PikoFluid.MOLTEN_STELLARITE) == 144, "le reste demeure");
        });
    }

    /** Sans plasma, l'astralium ne se forme pas, meme a 2 400 degres ; avec plasma, oui. */
    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void astraliumNeedsPlasma(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = buildForge(helper, 1, 5, false);
        forge.setTemperature(2400);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_ORICHALCUM).stack(144));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_ASTRALITE).stack(144));
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> helper.assertTrue(amount(forge, PikoFluid.MOLTEN_ASTRALIUM) == 0, "pas d'astralium sans plasma"))
                .thenExecute(() -> forge.addFluid(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(200)))
                .thenWaitUntil(() -> helper.assertTrue(amount(forge, PikoFluid.MOLTEN_ASTRALIUM) == 288, "288 d'astralium avec du plasma"))
                .thenSucceed();
    }

    /** Le drain pousse la couche du bas (acier) dans le reservoir ; la stellarite, au-dessus, reste dans la forge. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void drainFillsTankWithBottomLayer(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = buildForge(helper, 1, 1, true);
        helper.setBlock(new BlockPos(6, 2, 3), PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(new BlockPos(6, 2, 3));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_STEEL).stack(300));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_STELLARITE).stack(100));
        helper.succeedWhen(() -> {
            helper.assertTrue(tank.tank().getFluidAmount() == 300 && PikoFluids.of(tank.tank().getFluid()) == PikoFluid.MOLTEN_STEEL, "300 d'acier dans le reservoir");
            helper.assertTrue(amount(forge, PikoFluid.MOLTEN_STELLARITE) == 100, "la stellarite reste dans la forge");
        });
    }

    /** Un mur casse : la forge se met en pause sans perdre son metal. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeStopsWhenBroken(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = buildForge(helper, 1, 1, false);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_STEEL).stack(500));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(forge.isFormed(), "forge formee"))
                .thenExecute(() -> helper.destroyBlock(new BlockPos(1, 2, 3)))
                .thenWaitUntil(() -> helper.assertFalse(forge.isFormed(), "forge en pause"))
                .thenExecute(() -> helper.assertTrue(amount(forge, PikoFluid.MOLTEN_STEEL) == 500, "le metal est garde"))
                .thenSucceed();
    }

    // --- Autel d'impregnation et table de moulage ---

    private static InfusionAltarBlockEntity altar(GameTestHelper helper, BlockPos pos, ItemStack tool, PikoFluid fluid, int amount) {
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, tool);
        if (fluid != null) {
            altar.tank().fill(PikoFluids.get(fluid).stack(amount), IFluidHandler.FluidAction.EXECUTE);
        }
        return altar;
    }

    private static ItemStack tool(ToolTier tier, Infusion... infusions) {
        return ToolStats.create(PikoItems.PICKAXE.get(), tier, infusions);
    }

    private static ItemStack toolIn(InfusionAltarBlockEntity altar) {
        return altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void altarUpgradesTool(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, CENTER, tool(ToolTier.STELLARITE), PikoFluid.MOLTEN_STELLAR_STEEL, 432);
        helper.succeedWhen(() -> {
            helper.assertTrue(ToolStats.tier(toolIn(altar)) == ToolTier.STELLAR_STEEL, "la pioche passe en acier stellaire");
            helper.assertTrue(toolIn(altar).getMaxDamage() == 1600 && altar.tank().isEmpty(), "1600 de durabilite, 432 mB consommes");
        });
    }

    /** Montee de niveau : les impregnations et l'usure relative sont gardees. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void upgradeKeepsInfusions(GameTestHelper helper) {
        ItemStack worn = tool(ToolTier.STELLARITE, Infusion.CELERITY);
        worn.setDamageValue(450);
        InfusionAltarBlockEntity altar = altar(helper, CENTER, worn, PikoFluid.MOLTEN_STELLAR_STEEL, 432);
        helper.succeedWhen(() -> {
            ItemStack tool = toolIn(altar);
            helper.assertTrue(ToolStats.tier(tool) == ToolTier.STELLAR_STEEL, "niveau 2");
            helper.assertTrue(PikoToolItem.infusions(tool).has(Infusion.CELERITY), "la celerite reste");
            helper.assertTrue(tool.getDamageValue() == 800, "usure gardee a moitie (" + tool.getDamageValue() + ")");
        });
    }

    /**
     * L'infobulle d'un outil a surcharge : la ligne d'energie vient de {@code PikoTooltips}, qui l'ajoute a tout objet Piko qui a la capacite
     * d'energie (l'outil l'a des qu'il porte la surcharge, et c'est alors que l'objet la redisait). L'objet ne la redit plus ; son niveau et ses
     * impregnations, eux, restent les siens. Meme regle et meme forme de test que pour les terminaux sans fil.
     */
    @GameTest(template = "empty")
    public static void toolTooltipSaysTheEnergyOnlyOnce(GameTestHelper helper) {
        ItemStack tool = tool(ToolTier.STELLARITE, Infusion.OVERCHARGE);
        tool.set(PikoDataComponents.ENERGY.get(), 5_000);
        helper.assertTrue(tool.getCapability(Capabilities.EnergyStorage.ITEM) != null, "PikoTooltips ajoute la ligne d'energie : l'outil a surcharge a la capacite d'energie");
        List<Component> lines = new ArrayList<>();
        tool.getItem().appendHoverText(tool, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
        helper.assertTrue(lines.stream().noneMatch(line -> line.getContents() instanceof TranslatableContents key && key.getKey().equals("gui.piko.energy")),
                "l'objet ne dit pas son energie, PikoTooltips s'en charge : " + lines);
        helper.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents key && key.getKey().equals("tooltip.piko.tool.tier")),
                "le niveau est dit par l'objet : " + lines);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void altarAppliesInfusion(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, CENTER, tool(ToolTier.STELLARITE), PikoFluid.LIQUID_NEBULA, 250);
        var fortune = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        helper.succeedWhen(() -> {
            helper.assertTrue(PikoToolItem.infusions(toolIn(altar)).has(Infusion.FORTUNE), "Fortune nebulaire appliquee");
            helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(fortune, toolIn(altar)) == 2, "elle compte comme Fortune II");
            helper.assertTrue(altar.tank().isEmpty(), "250 mB consommes");
        });
    }

    /** Plus d'emplacement, ou impregnation deja presente : l'autel ne fait rien et ne consomme rien. */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void altarRefusesFullTool(GameTestHelper helper) {
        InfusionAltarBlockEntity full = altar(helper, new BlockPos(1, 1, 1), tool(ToolTier.STELLARITE, Infusion.CELERITY), PikoFluid.LIQUID_NEBULA, 250);
        full.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(Items.REDSTONE_BLOCK));
        InfusionAltarBlockEntity twice = altar(helper, new BlockPos(3, 1, 3), tool(ToolTier.STELLAR_STEEL, Infusion.FORTUNE), PikoFluid.LIQUID_NEBULA, 250);
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    helper.assertTrue(PikoToolItem.infusions(toolIn(full)).size() == 1 && full.tank().getFluidAmount() == 250, "outil plein : rien ne bouge");
                    helper.assertTrue(full.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).getCount() == 1, "catalyseur garde");
                    helper.assertTrue(PikoToolItem.infusions(toolIn(twice)).size() == 1 && twice.tank().getFluidAmount() == 250, "deja presente : refusee");
                    helper.assertTrue(full.getEnergy().getEnergyStored() == 20_000, "pas d'energie depensee");
                })
                .thenSucceed();
    }

    /** Trempe deja la, Echo ajoute a l'autel : Incassable s'active et l'outil s'arrete a 1 de durabilite. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void comboActivates(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, CENTER, tool(ToolTier.STELLAR_STEEL, Infusion.TEMPER), PikoFluid.ETHER, 250);
        helper.succeedWhen(() -> {
            ItemStack tool = toolIn(altar).copy();
            helper.assertTrue(PikoToolItem.infusions(tool).active(Combo.UNBREAKABLE), "combinaison Incassable");
            // Usure plafonnee a chaque coup (Solidite III de la Trempe en retire encore) : on frappe jusqu'au plafond
            for (int i = 0; i < 400 && !tool.isEmpty(); i++) {
                tool.hurtAndBreak(100, helper.getLevel(), null, item -> {});
            }
            helper.assertTrue(!tool.isEmpty() && tool.getDamageValue() == tool.getMaxDamage() - 1, "l'outil ne casse pas");
        });
    }

    @GameTest(template = "empty5")
    public static void autosmeltDropsIngot(GameTestHelper helper) {
        BlockPos ore = new BlockPos(2, 1, 3);
        helper.setBlock(ore, Blocks.IRON_ORE);
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("piko_test".getBytes()), "piko_test"));
        player.setGameMode(GameType.SURVIVAL);
        Vec3 eye = helper.absoluteVec(new Vec3(2.5, 0.5, 1.5));
        player.moveTo(eye.x, eye.y, eye.z, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool(ToolTier.STELLARITE, Infusion.AUTOSMELT));
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertItemEntityPresent(Items.IRON_INGOT, ore, 2);
        helper.assertItemEntityNotPresent(Items.RAW_IRON, ore, 2);
        helper.succeed();
    }

    /** Or brut a la cuisson : 1 point d'XP par objet, sans tirage. L'Autofonte le donne en orbes, en plus du lingot. */
    @GameTest(template = "empty5")
    public static void autosmeltGivesSmeltingExperience(GameTestHelper helper) {
        BlockPos ore = new BlockPos(2, 1, 3);
        helper.setBlock(ore, Blocks.GOLD_ORE);
        ServerPlayer player = miner(helper, tool(ToolTier.STELLARITE, Infusion.AUTOSMELT));
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertItemEntityPresent(Items.GOLD_INGOT, ore, 2);
        helper.assertTrue(experienceAround(helper, ore) == 1, "1 point d'XP en orbes : " + experienceAround(helper, ore));
        helper.succeed();
    }

    /** Un bloc qui ne se cuit pas garde son XP a lui (le minerai de diamant), et n'en gagne pas. */
    @GameTest(template = "empty5")
    public static void autosmeltKeepsTheBlockExperience(GameTestHelper helper) {
        BlockPos ore = new BlockPos(2, 1, 3);
        helper.setBlock(ore, Blocks.DIAMOND_ORE);
        ServerPlayer player = miner(helper, tool(ToolTier.STELLARITE, Infusion.AUTOSMELT));
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        int experience = experienceAround(helper, ore);
        helper.assertItemEntityPresent(Items.DIAMOND, ore, 2);
        helper.assertTrue(experience >= 3 && experience <= 7, "l'XP du minerai de diamant (3 a 7) : " + experience);
        helper.succeed();
    }

    /**
     * Forge d'etoiles (Autofonte et Fortune) : l'XP ne compte que l'or brut cuit, pas les lingots du bonus. Avec n ors bruts, n points et
     * n + n / 2 lingots (un de plus une fois sur deux si n est impair).
     */
    @GameTest(template = "empty5")
    public static void starForgeExperienceCountsTheSmeltedOresOnly(GameTestHelper helper) {
        BlockPos ore = new BlockPos(2, 1, 3);
        helper.setBlock(ore, Blocks.GOLD_ORE);
        ItemStack pickaxe = tool(ToolTier.STELLARITE, Infusion.AUTOSMELT, Infusion.FORTUNE);
        helper.assertTrue(PikoToolItem.infusions(pickaxe).active(Combo.STAR_FORGE), "la Forge d'etoiles est active");
        ServerPlayer player = miner(helper, pickaxe);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        int smelted = experienceAround(helper, ore);
        int ingots = countAround(helper, ore, Items.GOLD_INGOT);
        boolean expected = ingots == smelted + smelted / 2 || (smelted % 2 == 1 && ingots == smelted + smelted / 2 + 1);
        helper.assertTrue(smelted >= 1 && expected, smelted + " points d'XP pour " + ingots + " lingots");
        helper.succeed();
    }

    /** Avec l'Aimant, le lingot va dans l'inventaire et l'XP tombe quand meme en orbes, comme pour un minerai ordinaire. */
    @GameTest(template = "empty5")
    public static void magnetLeavesSmeltingExperienceAsOrbs(GameTestHelper helper) {
        BlockPos ore = new BlockPos(2, 1, 3);
        helper.setBlock(ore, Blocks.GOLD_ORE);
        ServerPlayer player = miner(helper, tool(ToolTier.STELLARITE, Infusion.AUTOSMELT, Infusion.MAGNET));
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 1, "le lingot est dans l'inventaire");
        helper.assertItemEntityNotPresent(Items.GOLD_INGOT, ore, 2);
        helper.assertTrue(experienceAround(helper, ore) == 1, "1 point d'XP en orbes : " + experienceAround(helper, ore));
        helper.succeed();
    }

    /** Un mineur factice en survie, a deux blocs devant le minerai, l'outil en main. */
    private static ServerPlayer miner(GameTestHelper helper, ItemStack tool) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("piko_test".getBytes()), "piko_test"));
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        Vec3 eye = helper.absoluteVec(new Vec3(2.5, 0.5, 1.5));
        player.moveTo(eye.x, eye.y, eye.z, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    // l'XP des orbes a deux blocs du minerai
    private static int experienceAround(GameTestHelper helper, BlockPos pos) {
        AABB box = new AABB(helper.absolutePos(pos)).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, box).stream().mapToInt(ExperienceOrb::getValue).sum();
    }

    private static int countAround(GameTestHelper helper, BlockPos pos, Item item) {
        AABB box = new AABB(helper.absolutePos(pos)).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, box).stream()
                .filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void castingTableMakesNebuliteIngot(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CASTING_TABLE.get());
        CastingTableBlockEntity table = helper.getBlockEntity(CENTER);
        table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.INGOT_MOLD.get()));
        table.tank().fill(PikoFluids.get(PikoFluid.MOLTEN_NEBULITE).stack(144), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            helper.assertTrue(table.output().is(PikoItems.NEBULITE_INGOT.get()), "un lingot de nebulite coule");
            helper.assertTrue(table.tank().isEmpty(), "144 mB consommes");
            helper.assertTrue(table.guiItems().getStackInSlot(CastingTableBlockEntity.MOLD).is(PikoItems.INGOT_MOLD.get()), "le moule reste");
        });
    }

    /** Sans moule rien n'entre ; avec un moule a lingot, seulement 144 mB ; la nebulite n'a pas de bloc. */
    @GameTest(template = "empty")
    public static void castingTableTakesOneCast(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CASTING_TABLE.get());
        CastingTableBlockEntity table = helper.getBlockEntity(CENTER);
        var nebulite = PikoFluids.get(PikoFluid.MOLTEN_NEBULITE).stack(1000);
        helper.assertTrue(table.tank().fill(nebulite, IFluidHandler.FluidAction.EXECUTE) == 0, "sans moule, rien n'entre");
        table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.BLOCK_MOLD.get()));
        helper.assertTrue(table.tank().fill(nebulite, IFluidHandler.FluidAction.EXECUTE) == 0, "pas de bloc de nebulite");
        table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.INGOT_MOLD.get()));
        helper.assertTrue(table.tank().fill(nebulite, IFluidHandler.FluidAction.EXECUTE) == 144, "un lingot : 144 mB");
        helper.assertTrue(table.tank().fill(nebulite, IFluidHandler.FluidAction.EXECUTE) == 0, "puis plus rien");
        helper.succeed();
    }

    // --- Distillateur et port a plasma ---

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void distillerMakesEther(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.DISTILLER.get());
        DistillerBlockEntity distiller = helper.getBlockEntity(CENTER);
        distiller.getEnergy().setStored(20_000);
        distiller.fluids().fill(new FluidStack(Fluids.WATER, 600), IFluidHandler.FluidAction.EXECUTE);
        distiller.guiItems().setStackInSlot(DistillerBlockEntity.INPUT, new ItemStack(PikoItems.NEBULA_DUST.get(), 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(PikoFluids.of(distiller.output().getFluid()) == PikoFluid.ETHER && distiller.output().getFluidAmount() == 500, "500 mB d'ether");
            helper.assertTrue(distiller.water().getFluidAmount() == 100, "500 mB d'eau consommes");
            helper.assertTrue(distiller.guiItems().getStackInSlot(DistillerBlockEntity.INPUT).getCount() == 1, "une poudre consommee");
            helper.assertTrue(distiller.fluids().drain(1000, IFluidHandler.FluidAction.SIMULATE).getAmount() == 500, "on vide la sortie, pas l'eau");
        });
    }

    /** Reacteur 3x3x3 (comme ReactorGameTests) avec un port a plasma dans la coque et un reservoir derriere. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void plasmaPortOutputsPlasma(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 2, 2);
        BlockPos controllerPos = new BlockPos(2, 2, 1);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            helper.setBlock(pos, PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(controllerPos, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(new BlockPos(2, 2, 3), PikoBlocks.PLASMA_PORT.get());
        helper.setBlock(new BlockPos(2, 2, 4), PikoBlocks.TANK.get());
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controllerPos);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        TankBlockEntity tank = helper.getBlockEntity(new BlockPos(2, 2, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "le reacteur tourne");
            helper.assertTrue(PikoFluids.of(tank.tank().getFluid()) == PikoFluid.STELLAR_PLASMA && tank.tank().getFluidAmount() >= 50,
                    "du plasma arrive dans le reservoir");
        });
    }

    /**
     * Un tuyau de liquide Piko pose contre le port a plasma s'y raccorde (le port expose une capacite de liquide : c'est elle que les
     * tuyaux, de Piko ou d'un autre mod, cherchent pour se relier). Regle en extraction cote port, il en tire le plasma jusqu'a un
     * reservoir : un tuyau Piko ne recoit rien qu'on lui pousse, il aspire.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void pipeConnectsToPlasmaPort(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 2, 2);
        BlockPos controllerPos = new BlockPos(2, 2, 1);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            helper.setBlock(pos, PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(controllerPos, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(new BlockPos(2, 2, 3), PikoBlocks.PLASMA_PORT.get());
        BlockPos tankPos = new BlockPos(2, 1, 4);
        helper.setBlock(tankPos, PikoBlocks.TANK.get());
        BlockPos pipePos = new BlockPos(2, 2, 4);
        PipeBlock pipe = (PipeBlock) PikoBlocks.COPPER_FLUID_PIPE.get();
        helper.setBlock(pipePos, pipe);
        pipe.refresh(helper.getLevel(), helper.absolutePos(pipePos));
        helper.assertTrue(helper.getBlockState(pipePos).getValue(PipeBlock.SIDES.get(Direction.NORTH)) != PipeSide.NONE,
                "le tuyau se raccorde au port a plasma");
        pipe.setMode(helper.getLevel(), helper.absolutePos(pipePos), Direction.NORTH, SideMode.EXTRACT);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controllerPos);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        TankBlockEntity tank = helper.getBlockEntity(tankPos);
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "le reacteur tourne");
            helper.assertTrue(PikoFluids.of(tank.tank().getFluid()) == PikoFluid.STELLAR_PLASMA && tank.tank().getFluidAmount() >= 50,
                    "le plasma passe par le tuyau jusqu'au reservoir : " + tank.tank().getFluid().getAmount());
        });
    }
}
