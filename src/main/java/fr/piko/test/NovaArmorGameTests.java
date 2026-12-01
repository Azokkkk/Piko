package fr.piko.test;

import fr.piko.Piko;
import fr.piko.armor.ModificationStationBlockEntity;
import fr.piko.armor.ModificationStationMenu;
import fr.piko.armor.ModuleType;
import fr.piko.armor.NovaArmorItem;
import fr.piko.armor.NovaEnergy;
import fr.piko.armor.NovaModules;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class NovaArmorGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    private static ItemStack charged(ItemStack stack, NovaModules modules) {
        stack.set(PikoDataComponents.ENERGY.get(), NovaEnergy.CAPACITY);
        stack.set(PikoDataComponents.MODULES.get(), modules);
        return stack;
    }

    @GameTest(template = "empty")
    public static void stationInstallsAndRemovesModule(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.MODIFICATION_STATION.get());
        ModificationStationBlockEntity station = helper.getBlockEntity(CENTER);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        station.items().setStackInSlot(ModificationStationMenu.ARMOR_SLOT, new ItemStack(PikoItems.NOVA_BOOTS.get()));
        station.items().setStackInSlot(ModificationStationMenu.MODULE_SLOT, new ItemStack(PikoItems.module(ModuleType.NIGHT_VISION), 1));
        ModificationStationMenu menu = new ModificationStationMenu(0, player.getInventory(), station);

        helper.assertTrue(menu.installProblem() != null, "la vision nocturne ne va pas sur les bottes");
        helper.assertFalse(menu.clickMenuButton(player, ModificationStationMenu.BUTTON_INSTALL), "installation refusee");

        station.items().setStackInSlot(ModificationStationMenu.MODULE_SLOT, new ItemStack(PikoItems.module(ModuleType.JUMP_BOOST), 4));
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(menu.clickMenuButton(player, ModificationStationMenu.BUTTON_INSTALL), "installation " + (i + 1));
        }
        helper.assertFalse(menu.clickMenuButton(player, ModificationStationMenu.BUTTON_INSTALL), "niveau 3 maximum");
        ItemStack boots = station.items().getStackInSlot(ModificationStationMenu.ARMOR_SLOT);
        helper.assertTrue(NovaArmorItem.modules(boots).level(ModuleType.JUMP_BOOST) == 3, "super saut niveau 3");
        helper.assertTrue(station.items().getStackInSlot(ModificationStationMenu.MODULE_SLOT).getCount() == 1, "3 modules consommes");

        helper.assertTrue(menu.clickMenuButton(player, ModificationStationMenu.BUTTON_REMOVE + ModuleType.JUMP_BOOST.ordinal()), "retrait");
        helper.assertTrue(NovaArmorItem.modules(boots).level(ModuleType.JUMP_BOOST) == 2, "niveau 2 apres retrait");
        helper.assertTrue(player.getInventory().countItem(PikoItems.module(ModuleType.JUMP_BOOST)) == 1, "le module revient au joueur");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void modulesApplyEffectsAndUseEnergy(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.HEAD, charged(new ItemStack(PikoItems.NOVA_HELMET.get()),
                NovaModules.EMPTY.withLevel(ModuleType.NIGHT_VISION, 1)));
        player.setItemSlot(EquipmentSlot.LEGS, charged(new ItemStack(PikoItems.NOVA_LEGGINGS.get()),
                NovaModules.EMPTY.withLevel(ModuleType.SPEED, 2).withLevel(ModuleType.PROTECTION, 3)));
        double baseArmor = player.getAttributeValue(Attributes.ARMOR);
        double baseToughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);

        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));

        helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "vision nocturne active");
        helper.assertTrue(player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Piko.id("nova_speed")) != null, "bonus de vitesse");
        // Sans armure en plus : l'armure Nova vaut deja la netherite, quelques points de plus l'enverraient au plafond (80 %)
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR) == baseArmor, "la protection n'ajoute pas d'armure");
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == baseToughness + 3, "protection niveau 3 = +3 robustesse");
        helper.assertTrue(NovaEnergy.get(player.getItemBySlot(EquipmentSlot.HEAD)) < NovaEnergy.CAPACITY, "le casque consomme");

        // Module coupe : l'effet disparait
        ItemStack legs = player.getItemBySlot(EquipmentSlot.LEGS);
        legs.set(PikoDataComponents.MODULES.get(), NovaArmorItem.modules(legs).toggled(ModuleType.SPEED));
        player.tickCount += 5;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertTrue(player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Piko.id("nova_speed")) == null, "vitesse coupee");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void energyShieldAbsorbsDamage(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.CHEST, charged(new ItemStack(PikoItems.NOVA_CHESTPLATE.get()),
                NovaModules.EMPTY.withLevel(ModuleType.ENERGY_SHIELD, 3)));
        float before = player.getHealth();
        player.hurt(player.damageSources().magic(), 8f);
        float taken = before - player.getHealth();
        helper.assertTrue(Math.abs(taken - 4f) < 0.01f, "le bouclier niveau 3 doit absorber 50 % (pris : " + taken + ")");
        int used = NovaEnergy.CAPACITY - NovaEnergy.get(player.getItemBySlot(EquipmentSlot.CHEST));
        helper.assertTrue(used == 8_000, "4 points absorbes a 2 000 FE le point (consomme : " + used + ")");
        helper.succeed();
    }
}
