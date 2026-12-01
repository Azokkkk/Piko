package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.nova.NovaModule;
import fr.piko.armor.ModuleType;
import fr.piko.registry.PikoItems;
import fr.piko.armor.ModificationStationBlockEntity;
import fr.piko.armor.ModificationStationMenu;
import fr.piko.armor.NovaArmorEffects;
import fr.piko.armor.NovaArmorItem;
import fr.piko.armor.NovaEnergy;
import fr.piko.armor.NovaModules;
import fr.piko.network.ToggleModulePayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Lot A7c de l'API : le registre piko:nova_module et les modules d'addon. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class NovaModuleRegistryGameTests {
    /** Les 15 modules de Piko sont dans le registre avec les valeurs de l'enumeration, dans cet ordre. */
    @GameTest(template = "empty")
    public static void pikoModulesAreRegistered(GameTestHelper helper) {
        for (ModuleType type : ModuleType.values()) {
            NovaModule module = PikoRegistries.NOVA_MODULES.get(type.key());
            helper.assertTrue(module != null, type.key() + " enregistre");
            helper.assertTrue(module.slot() == type.slot() && module.maxLevel() == type.maxLevel() && module.energyPerTick() == type.energyPerTick()
                    && module.color() == type.color(), type.key() + " : piece, niveau, cout ou couleur");
            helper.assertTrue(module.item().get().asItem() == PikoItems.module(type), type.key() + " : objet");
        }
        List<ResourceLocation> order = PikoRegistries.NOVA_MODULES.keySet().stream().filter(id -> id.getNamespace().equals(Piko.MOD_ID))
                .sorted(Comparator.comparingInt(id -> PikoRegistries.NOVA_MODULES.getId(PikoRegistries.NOVA_MODULES.get(id)))).toList();
        helper.assertTrue(order.equals(Arrays.stream(ModuleType.values()).map(ModuleType::key).toList()), "ordre : " + order);
        helper.succeed();
    }

    /** L'ancienne table de NovaArmorEffects.costPerTick, recopiee telle quelle. */
    private static int oldCost(ModuleType type, int level, Player player) {
        return switch (type) {
            case WATER_BREATHING -> player.isUnderWater() ? type.energyPerTick() : 0;
            case FLIGHT -> player.getAbilities().flying ? type.energyPerTick() : 0;
            case SPEED -> player.isSprinting() ? type.energyPerTick() * level : 0;
            case HUNGERLESS_SPRINT -> player.isSprinting() ? type.energyPerTick() : 0;
            case PROTECTION -> type.energyPerTick() * level;
            default -> type.energyPerTick();
        };
    }

    private static void compare(GameTestHelper helper, Player player, String state) {
        for (ModuleType type : ModuleType.values()) {
            for (int level = 1; level <= type.maxLevel(); level++) {
                int now = PikoRegistries.NOVA_MODULES.get(type.key()).costPerTick(player, level);
                helper.assertTrue(now == oldCost(type, level, player), type + " niveau " + level + " " + state + " : " + now + " au lieu de "
                        + oldCost(type, level, player));
            }
        }
    }

    /** Un joueur factice qui dit lui-meme s'il est sous l'eau (le vrai ne le sait qu'apres un tick complet). */
    private static final class Diver extends Player {
        boolean underwater;

        Diver(GameTestHelper helper) {
            super(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), 0, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "plongeur"));
        }

        @Override
        public boolean isUnderWater() {
            return underwater;
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }
    }

    /** Chaque module de Piko coute la meme chose qu'avant le lot : a l'arret, en sprint, en vol et sous l'eau. */
    @GameTest(template = "empty")
    public static void pikoModuleCostsAreUnchanged(GameTestHelper helper) {
        Diver player = new Diver(helper);
        compare(helper, player, "a l'arret");
        player.setSprinting(true);
        compare(helper, player, "en sprint");
        player.setSprinting(false);
        player.getAbilities().flying = true;
        compare(helper, player, "en vol");
        player.getAbilities().flying = false;
        player.underwater = true;
        compare(helper, player, "sous l'eau");
        helper.succeed();
    }

    private static ItemStack parse(GameTestHelper helper, String snbt) {
        try {
            return ItemStack.parse(helper.getLevel().registryAccess(), TagParser.parseTag(snbt)).orElseThrow();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Le composant piko:modules tel que l'objet l'ecrit. */
    private static CompoundTag written(GameTestHelper helper, ItemStack stack) {
        return ((CompoundTag) stack.save(helper.getLevel().registryAccess())).getCompound("components").getCompound("piko:modules");
    }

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

    /** Un plastron Nova d'avant le lot garde ses modules, leurs niveaux et ceux qui sont desactives, et se reecrit a l'identique. */
    @GameTest(template = "empty")
    public static void oldNovaArmorIsUnchanged(GameTestHelper helper) {
        String component = "{levels:{flight:1,energy_shield:3},disabled:[\"flight\"]}";
        ItemStack chest = parse(helper, "{id:\"piko:nova_chestplate\",count:1,components:{\"piko:modules\":" + component + "}}");
        NovaModules modules = NovaArmorItem.modules(chest);
        helper.assertTrue(modules.level(ModuleType.FLIGHT) == 1 && !modules.enabled(ModuleType.FLIGHT), "Vol 1, desactive");
        helper.assertTrue(modules.level(ModuleType.ENERGY_SHIELD) == 3 && modules.enabled(ModuleType.ENERGY_SHIELD), "Bouclier 3, actif");
        try {
            helper.assertTrue(written(helper, chest).equals(TagParser.parseTag(component)), "reecrit : " + written(helper, chest));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
    }

    /** Un module inconnu (addon retire) reste sur la piece, n'est pas liste parmi les modules connus, et s'affiche comme inconnu. */
    @GameTest(template = "empty")
    public static void unknownModuleIsKept(GameTestHelper helper) {
        ItemStack boots = parse(helper, "{id:\"piko:nova_boots\",count:1,components:{\"piko:modules\":{levels:{\"exemple:futur\":2,jump_boost:1}}}}");
        NovaModules modules = NovaArmorItem.modules(boots);
        helper.assertTrue(modules.installedModules().stream().map(h -> h.unwrapKey().orElseThrow().location()).toList()
                .equals(List.of(ModuleType.JUMP_BOOST.key())), "connus : Super saut seul");
        helper.assertTrue(modules.level(ResourceLocation.parse("exemple:futur")) == 2, "l'inconnu garde son niveau");
        CompoundTag levels = written(helper, boots).getCompound("levels");
        helper.assertTrue(levels.getInt("exemple:futur") == 2 && levels.getInt("jump_boost") == 1 && levels.size() == 2, "reecrit : " + levels);
        helper.assertTrue(mentions(boots.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.Default.NORMAL),
                "tooltip.piko.unknown_module"), "l'infobulle le dit inconnu");
        helper.succeed();
    }

    /** La station installe un module d'addon, et son bouton de retrait (apres ceux de Piko) retire celui-la, pas un autre. */
    @GameTest(template = "empty")
    public static void addonModuleAtStation(GameTestHelper helper) {
        BlockPos center = new BlockPos(1, 1, 1);
        helper.setBlock(center, PikoBlocks.MODIFICATION_STATION.get());
        ModificationStationBlockEntity station = helper.getBlockEntity(center);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack boots = new ItemStack(PikoItems.NOVA_BOOTS.get());
        boots.set(PikoDataComponents.MODULES.get(), NovaModules.EMPTY.withLevel(ModuleType.JUMP_BOOST, 1));
        station.items().setStackInSlot(ModificationStationMenu.ARMOR_SLOT, boots);
        station.items().setStackInSlot(ModificationStationMenu.MODULE_SLOT, new ItemStack(PikoTestContent.TEST_MODULE.get()));
        ModificationStationMenu menu = new ModificationStationMenu(0, player.getInventory(), station);
        helper.assertTrue(menu.installProblem() == null, "installable : " + menu.installProblem());
        helper.assertTrue(menu.clickMenuButton(player, ModificationStationMenu.BUTTON_INSTALL), "installe");
        ItemStack after = station.items().getStackInSlot(ModificationStationMenu.ARMOR_SLOT);
        helper.assertTrue(NovaArmorItem.modules(after).level(PikoTestContent.TEST_GLIDE.getId()) == 1, "test_glide niveau 1");
        int button = ModificationStationMenu.BUTTON_REMOVE + PikoRegistries.NOVA_MODULES.getId(PikoTestContent.TEST_GLIDE.get());
        helper.assertTrue(menu.clickMenuButton(player, button), "retire");
        NovaModules left = NovaArmorItem.modules(station.items().getStackInSlot(ModificationStationMenu.ARMOR_SLOT));
        helper.assertTrue(left.level(PikoTestContent.TEST_GLIDE.getId()) == 0 && left.level(ModuleType.JUMP_BOOST) == 1, "seul test_glide part");
        helper.assertTrue(player.getInventory().countItem(PikoTestContent.TEST_MODULE.get()) == 1, "l'objet revient");
        helper.succeed();
    }

    /** Le paquet envoie le module par identifiant ; un module qui n'est pas installe ne change rien. */
    @GameTest(template = "empty")
    public static void toggleByIdIgnoresUnknown(GameTestHelper helper) {
        ToggleModulePayload payload = new ToggleModulePayload(EquipmentSlot.FEET, PikoTestContent.TEST_GLIDE.getId());
        ByteBuf buffer = Unpooled.buffer();
        ToggleModulePayload.STREAM_CODEC.encode(buffer, payload);
        ToggleModulePayload read = ToggleModulePayload.STREAM_CODEC.decode(buffer);
        helper.assertTrue(read.equals(payload), "aller-retour : " + read);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack boots = new ItemStack(PikoItems.NOVA_BOOTS.get());
        boots.set(PikoDataComponents.MODULES.get(), NovaModules.EMPTY.withLevel(PikoTestContent.TEST_GLIDE.getId(), 1));
        player.setItemSlot(EquipmentSlot.FEET, boots);
        ToggleModulePayload.toggle(player, read);
        helper.assertTrue(!NovaArmorItem.modules(player.getItemBySlot(EquipmentSlot.FEET)).enabled(PikoTestContent.TEST_GLIDE.getId()), "desactive");
        NovaModules before = NovaArmorItem.modules(player.getItemBySlot(EquipmentSlot.FEET));
        ToggleModulePayload.toggle(player, new ToggleModulePayload(EquipmentSlot.FEET, ResourceLocation.parse("exemple:futur")));
        helper.assertTrue(NovaArmorItem.modules(player.getItemBySlot(EquipmentSlot.FEET)).equals(before), "un module absent ne change rien");
        helper.succeed();
    }

    private static ItemStack chargedBoots(NovaModules modules) {
        ItemStack boots = new ItemStack(PikoItems.NOVA_BOOTS.get());
        boots.set(PikoDataComponents.MODULES.get(), modules);
        NovaEnergy.add(boots, 100_000);
        return boots;
    }

    /** Un module d'addon tire son energie (3 FE/t par niveau) et son rappel tick recoit le niveau qui tourne. */
    @GameTest(template = "empty")
    public static void addonModuleDrainsAndTicks(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.FEET, chargedBoots(NovaModules.EMPTY.withLevel(PikoTestContent.TEST_GLIDE.getId(), 2)));
        int before = NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET));
        NovaArmorEffects.tickArmor(player);
        int drained = before - NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET));
        helper.assertTrue(drained == 3 * 2 * NovaArmorEffects.PERIOD, "energie tiree : " + drained);
        helper.assertTrue(Integer.valueOf(2).equals(PikoTestContent.TEST_GLIDE_TICKS.get(player.getUUID())), "tick recoit 2 : "
                + PikoTestContent.TEST_GLIDE_TICKS.get(player.getUUID()));
        helper.succeed();
    }

    /** Desactive, le module d'addon ne coute rien et son rappel recoit 0. */
    @GameTest(template = "empty")
    public static void disabledAddonModuleTicksZero(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        NovaModules modules = NovaModules.EMPTY.withLevel(PikoTestContent.TEST_GLIDE.getId(), 2).toggled(PikoTestContent.TEST_GLIDE.getId());
        player.setItemSlot(EquipmentSlot.FEET, chargedBoots(modules));
        int before = NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET));
        NovaArmorEffects.tickArmor(player);
        helper.assertTrue(NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET)) == before, "rien de tire");
        helper.assertTrue(Integer.valueOf(0).equals(PikoTestContent.TEST_GLIDE_TICKS.get(player.getUUID())), "tick recoit 0 : "
                + PikoTestContent.TEST_GLIDE_TICKS.get(player.getUUID()));
        helper.succeed();
    }

    /** Un module inconnu ne tourne pas et ne coute rien. */
    @GameTest(template = "empty")
    public static void unknownModuleCostsNothing(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.FEET, chargedBoots(NovaModules.EMPTY.withLevel(ResourceLocation.parse("exemple:futur"), 3)));
        int before = NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET));
        NovaArmorEffects.tickArmor(player);
        helper.assertTrue(NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET)) == before, "energie gardee");
        helper.succeed();
    }
}
