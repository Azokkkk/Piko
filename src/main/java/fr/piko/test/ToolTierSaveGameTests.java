package fr.piko.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.piko.Piko;
import fr.piko.api.tool.PikoToolTiers;
import fr.piko.armor.StellarArmorStats;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusion;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le palier d'un outil ou d'une piece d'armure stellaire se sauvegarde par son identifiant (API A7a). Un objet d'avant, qui rangeait le
 * rang du palier, se relit a l'identique et se reecrit avec l'identifiant ; un identifiant inconnu est garde tel quel.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ToolTierSaveGameTests {
    private static ItemStack read(GameTestHelper helper, String json) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return ItemStack.CODEC.parse(ops, JsonParser.parseString(json)).getOrThrow();
    }

    private static JsonObject components(GameTestHelper helper, ItemStack stack) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return ItemStack.CODEC.encodeStart(ops, stack).getOrThrow().getAsJsonObject().getAsJsonObject("components");
    }

    /** Une pioche d'astralium d'avant le lot (rang 4) reste d'astralium, garde son infusion et se reecrit avec piko:astralium. */
    @GameTest(template = "empty")
    public static void oldRankReadsAsId(GameTestHelper helper) {
        ItemStack old = read(helper, "{\"id\":\"piko:pickaxe\",\"count\":1,\"components\":{\"piko:tool_tier\":4,\"piko:infusions\":[\"celerity\"]}}");
        helper.assertTrue(ToolStats.tier(old) == ToolTier.ASTRALIUM, "relue en astralium : " + ToolStats.tier(old));
        helper.assertTrue(PikoToolItem.infusions(old).equals(fr.piko.tool.Infusions.of(Infusion.CELERITY)), "son infusion reste");
        helper.assertTrue(PikoToolTiers.ASTRALIUM.equals(old.get(PikoDataComponents.TOOL_TIER.get())), "le composant porte l'identifiant");
        JsonObject written = components(helper, old);
        helper.assertTrue("piko:astralium".equals(written.get("piko:tool_tier").getAsString()), "reecrite avec l'identifiant : " + written);
        helper.succeed();
    }

    /**
     * Un identifiant inconnu (un jar plus recent, puis un retour en arriere) est garde : l'objet se relit et se reecrit sans changement, se
     * comporte comme un outil de stellarite, et l'autel ne le fait pas monter (ce qui ecraserait l'identifiant).
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void unknownTierIdIsKept(GameTestHelper helper) {
        ItemStack future = read(helper, "{\"id\":\"piko:pickaxe\",\"count\":1,\"components\":{\"piko:tool_tier\":\"exemple:futur\"}}");
        helper.assertTrue(ToolStats.tier(future) == ToolTier.STELLARITE, "se comporte en stellarite");
        helper.assertTrue(ToolStats.knownTier(future) == null, "palier inconnu");
        helper.assertTrue("exemple:futur".equals(components(helper, future).get("piko:tool_tier").getAsString()), "reecrit sans changement");
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        altar.tank().fill(PikoFluids.get(PikoFluid.MOLTEN_STELLAR_STEEL).stack(InfusionAltarBlockEntity.UPGRADE_COST), IFluidHandler.FluidAction.EXECUTE);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, future.copy());
        helper.startSequence().thenIdle(2 * InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack gear = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(ResourceLocation.parse("exemple:futur").equals(gear.get(PikoDataComponents.TOOL_TIER.get())),
                    "l'autel ne touche pas au palier inconnu : " + gear.get(PikoDataComponents.TOOL_TIER.get()));
            helper.assertTrue(altar.tank().getFluidAmount() == InfusionAltarBlockEntity.UPGRADE_COST, "le metal fondu reste");
        }).thenSucceed();
    }

    /** Une piece d'armure stellaire au palier inconnu : la remise a jour de chaque seconde ne la ramene pas en stellarite. */
    @GameTest(template = "empty")
    public static void unknownTierArmorIsKept(GameTestHelper helper) {
        ItemStack future = read(helper, "{\"id\":\"piko:stellar_helmet\",\"count\":1,\"components\":{\"piko:tool_tier\":\"exemple:futur\"}}");
        helper.assertTrue(!StellarArmorStats.refresh(future), "la remise a jour laisse la piece");
        helper.assertTrue(ResourceLocation.parse("exemple:futur").equals(future.get(PikoDataComponents.TOOL_TIER.get())),
                "palier garde : " + future.get(PikoDataComponents.TOOL_TIER.get()));
        helper.succeed();
    }

    /** Un outil au palier inconnu ne prend pas d'impregnation : l'autel reecrirait son palier en stellarite. */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void unknownTierIsNotInfused(GameTestHelper helper) {
        ItemStack future = read(helper, "{\"id\":\"piko:pickaxe\",\"count\":1,\"components\":{\"piko:tool_tier\":\"exemple:futur\"}}");
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, future.copy());
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(net.minecraft.world.item.Items.REDSTONE_BLOCK));
        helper.startSequence().thenIdle(2 * InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack gear = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(ResourceLocation.parse("exemple:futur").equals(gear.get(PikoDataComponents.TOOL_TIER.get())),
                    "palier garde : " + gear.get(PikoDataComponents.TOOL_TIER.get()));
            helper.assertTrue(PikoToolItem.infusions(gear).size() == 0, "aucune impregnation");
            helper.assertTrue(!altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(), "le catalyseur reste");
        }).thenSucceed();
    }

    /** Pour chaque palier, l'identifiant mene au meme palier, et la propriete de rendu piko:tier reste le rang / 10. */
    @GameTest(template = "empty")
    public static void pikoTiersKeepTheirRank(GameTestHelper helper) {
        for (ToolTier tier : ToolTier.values()) {
            helper.assertTrue(ToolTier.byKey(tier.key()) == tier, tier + " retrouve par son identifiant");
            helper.assertTrue(tier.key().equals(PikoToolTiers.LEGACY_ORDER.get(tier.ordinal())), tier + " a la place de son ancien rang");
            ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), tier);
            helper.assertTrue(ToolStats.tier(pickaxe) == tier, "la pioche est " + tier);
            helper.assertTrue(ToolStats.renderTier(pickaxe) == tier.ordinal() / 10f, "rendu de " + tier);
        }
        helper.succeed();
    }

    /**
     * Les recettes de l'abyssium et le progres Mythique reconnaissent les objets d'avant le lot (rang 7), relus par le codec : ce test garde
     * la compatibilite, avec les anciennes donnees comme avec les nouvelles.
     */
    @GameTest(template = "empty")
    public static void legacyToolMatchesAbyssalRecipe(GameTestHelper helper) {
        ItemStack oldPiece = read(helper, "{\"id\":\"piko:stellar_helmet\",\"count\":1,\"components\":{\"piko:tool_tier\":7}}");
        helper.assertTrue(StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ABYSSIUM).get(PikoDataComponents.TOOL_TIER.get())
                .equals(oldPiece.get(PikoDataComponents.TOOL_TIER.get())), "meme palier que la piece neuve");
        var level = helper.getLevel();
        List<ItemStack> cells = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        cells.set(0, new ItemStack(PikoItems.NOVA_HELMET.get()));
        cells.set(1, oldPiece);
        var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, cells), level);
        helper.assertTrue(found.isPresent() && found.get().id().equals(Piko.id("nova_helmet_abyssal")),
                "la recette du casque accepte la piece d'avant : " + found.map(RecipeHolder::id));

        ItemStack oldPickaxe = read(helper, "{\"id\":\"piko:pickaxe\",\"count\":1,\"components\":{\"piko:tool_tier\":7}}");
        var mythic = level.getServer().getAdvancements().get(Piko.id("mythic"));
        helper.assertTrue(mythic != null, "le progres piko:mythic existe");
        boolean matches = mythic.value().criteria().values().stream()
                .map(criterion -> criterion.triggerInstance())
                .filter(InventoryChangeTrigger.TriggerInstance.class::isInstance)
                .map(InventoryChangeTrigger.TriggerInstance.class::cast)
                .anyMatch(trigger -> trigger.items().stream().anyMatch(predicate -> predicate.test(oldPickaxe)));
        helper.assertTrue(matches, "le progres Mythique reconnait la pioche d'avant");
        helper.succeed();
    }
}
