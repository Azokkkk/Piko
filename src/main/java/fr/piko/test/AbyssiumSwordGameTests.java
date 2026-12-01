package fr.piko.test;

import fr.piko.Piko;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusion;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolKind;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * L'epee en abyssium affiche 50 de degats d'attaque (49 ecrits dans l'objet, plus 1 du poing). Les autres outils
 * et les autres paliers ne bougent pas ; les epees deja forgees se remettent a jour dans un inventaire.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AbyssiumSwordGameTests {

    /** Le modificateur de base des degats d'attaque ecrit dans l'objet (sans le poing). */
    private static double baseDamage(ItemStack stack) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                .filter(entry -> entry.attribute().is(Attributes.ATTACK_DAMAGE) && entry.modifier().id().equals(Item.BASE_ATTACK_DAMAGE_ID))
                .mapToDouble(entry -> entry.modifier().amount()).sum();
    }

    private static double sum(ItemStack stack, Holder<Attribute> attribute) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                .filter(entry -> entry.attribute().is(attribute)).mapToDouble(entry -> entry.modifier().amount()).sum();
    }

    /** L'epee neuve en abyssium porte 49, et son infobulle (avec le poing d'un joueur) dit 50 de degats d'attaque. */
    @GameTest(template = "empty5")
    public static void newAbyssiumSwordShowsFifty(GameTestHelper helper) {
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM);
        helper.assertTrue(baseDamage(sword) == 49, "49 ecrits dans l'epee : " + baseDamage(sword));
        helper.assertTrue(ToolStats.ABYSSIUM_SWORD_DAMAGE == 50f, "la valeur affichee est 50");
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_epee_abyssium", GameType.SURVIVAL);
        List<Component> lines = sword.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), player, TooltipFlag.Default.NORMAL);
        String damage = Component.translatable(Attributes.ATTACK_DAMAGE.value().getDescriptionId()).getString();
        boolean fifty = lines.stream().map(Component::getString).anyMatch(line -> line.contains(damage) && line.contains("50"));
        helper.assertTrue(fifty, "l'infobulle dit 50 de degats d'attaque : " + lines.stream().map(Component::getString).toList());
        helper.succeed();
    }

    /** L'autel fait monter une epee de l'aurorium (10 + 1 du poing) a l'abyssium : elle passe a 49 (50 affiches). */
    @GameTest(template = "empty5")
    public static void altarTakesTheSwordToFifty(GameTestHelper helper) {
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.AURORIUM);
        helper.assertTrue(baseDamage(sword) == 10, "l'aurorium reste a 10 : " + baseDamage(sword));
        ((PikoToolItem) sword.getItem()).applyTier(sword, ToolTier.ABYSSIUM);
        helper.assertTrue(baseDamage(sword) == 49, "montee a l'abyssium : 49 : " + baseDamage(sword));
        helper.succeed();
    }

    /**
     * Une epee en abyssium forgee avant le lot (11 ecrits, 10 % d'usure, Coupe-Monde et Portee) se remet a jour : 49, toujours 10 % d'usure,
     * ses impregnations et sa portee. Deja a jour, rien a refaire ; un palier inconnu n'est pas touche. Dans un inventaire, la remise a jour
     * vient seule en moins d'une seconde.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void forgedAbyssiumSwordIsRefreshed(GameTestHelper helper) {
        ItemStack sword = old(ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER, Infusion.REACH));
        double reach = sum(sword, Attributes.BLOCK_INTERACTION_RANGE);
        helper.assertTrue(reach > 0, "la Portee donne de la portee");
        helper.assertTrue(ToolStats.refresh(sword), "l'ancienne epee se remet a jour");
        helper.assertTrue(baseDamage(sword) == 49, "49 apres la remise a jour : " + baseDamage(sword));
        helper.assertTrue(sword.getDamageValue() == 1100, "toujours 10 % d'usure : " + sword.getDamageValue());
        helper.assertTrue(PikoToolItem.infusions(sword).has(Infusion.WORLD_CLEAVER) && PikoToolItem.infusions(sword).has(Infusion.REACH),
                "elle garde Coupe-Monde et la Portee");
        helper.assertTrue(sum(sword, Attributes.BLOCK_INTERACTION_RANGE) == reach, "elle garde sa portee");
        helper.assertFalse(ToolStats.refresh(sword), "deja a jour : rien a refaire");

        ItemStack future = old(ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM));
        future.set(PikoDataComponents.TOOL_TIER.get(), ResourceLocation.fromNamespaceAndPath("exemple", "futur"));
        helper.assertFalse(ToolStats.refresh(future), "un palier inconnu n'est pas touche");
        helper.assertTrue(baseDamage(future) == 11, "il garde ce qu'il avait : " + baseDamage(future));

        ItemStack held = old(ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM));
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_epee_inventaire", GameType.SURVIVAL);
        helper.onEachTick(() -> held.inventoryTick(helper.getLevel(), player, 0, true));
        helper.succeedWhen(() -> helper.assertTrue(baseDamage(held) == 49, "dans l'inventaire, elle passe a 49 : " + baseDamage(held)));
    }

    /** Les anciennes valeurs d'une epee en abyssium : 11 ecrits (12 affiches), 10 % d'usure. */
    private static ItemStack old(ItemStack sword) {
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        for (ItemAttributeModifiers.Entry entry : sword.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers()) {
            AttributeModifier modifier = entry.modifier().id().equals(Item.BASE_ATTACK_DAMAGE_ID)
                    ? new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 11, AttributeModifier.Operation.ADD_VALUE) : entry.modifier();
            builder.add(entry.attribute(), modifier, entry.slot());
        }
        sword.set(DataComponents.ATTRIBUTE_MODIFIERS, builder.build());
        sword.setDamageValue(sword.getMaxDamage() / 10);
        return sword;
    }

    /** Hors de l'epee en abyssium, rien ne change : la hache en abyssium 13, la pioche en abyssium 9, l'epee en aurorium 10. */
    @GameTest(template = "empty5")
    public static void otherGearKeepsItsDamage(GameTestHelper helper) {
        helper.assertTrue(baseDamage(ToolStats.create(PikoItems.AXE.get(), ToolTier.ABYSSIUM)) == 13, "hache en abyssium : 13");
        helper.assertTrue(baseDamage(ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM)) == 9, "pioche en abyssium : 9");
        helper.assertTrue(baseDamage(ToolStats.create(PikoItems.SWORD.get(), ToolTier.AURORIUM)) == 10, "epee en aurorium : 10");
        helper.assertTrue(ToolStats.attackDamage(ToolKind.HAMMER, ToolTier.ABYSSIUM) == 13, "marteau en abyssium : 13");
        helper.assertFalse(ToolStats.refresh(ToolStats.create(PikoItems.AXE.get(), ToolTier.ABYSSIUM)), "une hache a jour : rien a refaire");
        helper.succeed();
    }

    /** Coupe-Monde : 25 % des 50 de l'epee, soit 12,5, lu sur l'epee. */
    @GameTest(template = "empty5")
    public static void worldCleaverAddsTwelveAndAHalf(GameTestHelper helper) {
        helper.assertTrue(ToolStats.attackDamage(ToolKind.SWORD, ToolTier.ABYSSIUM) == 49f, "l'epee en abyssium : 49 sans le poing");
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER);
        double[] cleaver = {0};
        sword.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (modifier.id().equals(ToolStats.WORLD_CLEAVER_ID)) {
                cleaver[0] += modifier.amount();
            }
        });
        helper.assertTrue(cleaver[0] == 12.5, "Coupe-Monde lu sur l'epee : " + cleaver[0]);
        helper.succeed();
    }
}
