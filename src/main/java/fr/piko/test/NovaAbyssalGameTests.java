package fr.piko.test;

import fr.piko.Piko;
import fr.piko.armor.NovaArmorItem;
import fr.piko.armor.NovaEnergy;
import fr.piko.armor.NovaModules;
import fr.piko.armor.ModuleType;
import fr.piko.armor.StellarArmorStats;
import fr.piko.recipe.NovaAbyssalUpgradeRecipe;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusion;
import fr.piko.tool.ToolTier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import fr.piko.armor.ModificationStationBlockEntity;
import fr.piko.armor.ModificationStationMenu;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import fr.piko.armor.AbyssalGuard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * La Nova d'abyssium : une piece Nova montee a l'etabli avec la piece stellaire d'abyssium de sa case, qui garde son energie
 * et ses modules et prend les valeurs de l'abyssium et la Garde de l'abime, payee en energie.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class NovaAbyssalGameTests {

    /** La piece chargee a plein, avec ces modules. */
    static ItemStack charged(ItemStack stack, NovaModules modules) {
        stack.set(PikoDataComponents.ENERGY.get(), NovaEnergy.CAPACITY);
        stack.set(PikoDataComponents.MODULES.get(), modules);
        return stack;
    }

    /** Une piece Nova d'abyssium, chargee a plein, sans module. */
    static ItemStack abyssal(Item nova) {
        ItemStack stack = charged(new ItemStack(nova), NovaModules.EMPTY);
        stack.set(PikoDataComponents.ABYSSAL.get(), Unit.INSTANCE);
        return stack;
    }

    /** Ce que l'etabli fait de ces objets poses dans une grille 3x3 (vide si aucune recette). */
    static Optional<ItemStack> craft(GameTestHelper helper, ItemStack... grid) {
        List<ItemStack> cells = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        for (int i = 0; i < grid.length; i++) {
            cells.set(i, grid[i]);
        }
        CraftingInput input = CraftingInput.of(3, 3, cells);
        var level = helper.getLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(RecipeHolder::value).map(recipe -> recipe.assemble(input, level.registryAccess()));
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, net.minecraft.resources.ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    // --- L'amelioration a l'etabli ---

    /** Le casque garde son energie, ses modules, ses enchantements et son nom, et devient d'abyssium. */
    @GameTest(template = "empty5")
    public static void novaUpgradeKeepsEverything(GameTestHelper helper) {
        Holder<Enchantment> protection = enchantment(helper, Enchantments.PROTECTION);
        NovaModules modules = NovaModules.EMPTY.withLevel(ModuleType.NIGHT_VISION, 1).withLevel(ModuleType.PROTECTION, 2);
        ItemStack helmet = charged(new ItemStack(PikoItems.NOVA_HELMET.get()), modules);
        helmet.set(PikoDataComponents.ENERGY.get(), 300_000);
        helmet.enchant(protection, 4);
        helmet.set(DataComponents.CUSTOM_NAME, Component.literal("Mon casque"));

        var level = helper.getLevel();
        List<ItemStack> cells = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        cells.set(0, helmet.copy());
        cells.set(1, StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ABYSSIUM));
        var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, cells), level);
        helper.assertTrue(found.isPresent() && found.get().id().equals(Piko.id("nova_helmet_abyssal")),
                "la recette d'amelioration du casque : " + found.map(RecipeHolder::id));
        helper.assertTrue(found.get().value() instanceof NovaAbyssalUpgradeRecipe, "une NovaAbyssalUpgradeRecipe : " + found.get().value());

        ItemStack upgraded = craft(helper, helmet.copy(), StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ABYSSIUM)).orElseThrow();
        helper.assertTrue(upgraded.is(PikoItems.NOVA_HELMET.get()) && upgraded.getCount() == 1, "un casque Nova : " + upgraded);
        helper.assertTrue(NovaEnergy.get(upgraded) == 300_000, "meme energie : " + NovaEnergy.get(upgraded));
        helper.assertTrue(NovaArmorItem.modules(upgraded).equals(modules), "memes modules : " + NovaArmorItem.modules(upgraded));
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(protection, upgraded) == 4, "Protection IV gardee");
        helper.assertTrue(upgraded.has(PikoDataComponents.ABYSSAL.get()) && NovaArmorItem.isAbyssal(upgraded), "le marqueur d'abyssium");
        helper.assertTrue(upgraded.get(DataComponents.CUSTOM_NAME).getString().equals("Mon casque"), "meme nom : " + upgraded.get(DataComponents.CUSTOM_NAME));
        helper.succeed();
    }

    /** JEI et le livre de recettes montrent le resultat de la recette : une piece d'abyssium, avec son nom et sa ligne de garde. */
    @GameTest(template = "empty5")
    public static void novaUpgradeShowsTheAbyssalResult(GameTestHelper helper) {
        var level = helper.getLevel();
        for (Item piece : novaPieces()) {
            ResourceLocation id = Piko.id(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(piece).getPath() + "_abyssal");
            var holder = level.getRecipeManager().byKey(id);
            helper.assertTrue(holder.isPresent(), "la recette " + id);
            ItemStack shown = holder.get().value().getResultItem(level.registryAccess());
            helper.assertTrue(shown.is(piece) && NovaArmorItem.isAbyssal(shown), id + " montre une piece d'abyssium : " + shown.getComponentsPatch());
        }
        helper.succeed();
    }

    /** La piece sacrifiee n'a pas a etre neuve : usee, enchantee et impregnee, elle sert quand meme. */
    @GameTest(template = "empty5")
    public static void novaUpgradeAcceptsAWornAbyssiumPiece(GameTestHelper helper) {
        ItemStack stellar = StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ABYSSIUM, Infusion.BUBBLE);
        stellar.setDamageValue(100);
        stellar.enchant(enchantment(helper, Enchantments.PROTECTION), 3);
        Optional<ItemStack> upgraded = craft(helper, charged(new ItemStack(PikoItems.NOVA_HELMET.get()), NovaModules.EMPTY), stellar);
        helper.assertTrue(upgraded.isPresent() && NovaArmorItem.isAbyssal(upgraded.get()), "la piece usee sert : " + upgraded);
        helper.succeed();
    }

    /** Pas sous l'abyssium, pas d'une autre case, pas deux fois. */
    @GameTest(template = "empty5")
    public static void novaUpgradeRefusesWrongInputs(GameTestHelper helper) {
        ItemStack nova = charged(new ItemStack(PikoItems.NOVA_HELMET.get()), NovaModules.EMPTY);
        helper.assertTrue(craft(helper, nova.copy(), StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.AURORIUM)).isEmpty(),
                "un casque stellaire d'aurorium ne suffit pas");
        helper.assertTrue(craft(helper, nova.copy(), StellarArmorStats.create(PikoItems.STELLAR_CHESTPLATE.get(), ToolTier.ABYSSIUM)).isEmpty(),
                "un plastron ne monte pas un casque");
        helper.assertTrue(craft(helper, abyssal(PikoItems.NOVA_HELMET.get()), StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ABYSSIUM)).isEmpty(),
                "un casque deja d'abyssium ne s'ameliore pas une seconde fois");
        helper.succeed();
    }

    // --- Les valeurs et le nom ---

    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    /** Les quatre pieces Nova, du casque aux bottes. */
    static List<Item> novaPieces() {
        return List.of(PikoItems.NOVA_HELMET.get(), PikoItems.NOVA_CHESTPLATE.get(), PikoItems.NOVA_LEGGINGS.get(), PikoItems.NOVA_BOOTS.get());
    }

    /** La somme de cet attribut dans les modificateurs effectifs de la piece (ceux que lit Minecraft, valeurs par defaut comprises). */
    static double amount(ItemStack stack, Holder<Attribute> attribute) {
        return stack.getAttributeModifiers().modifiers().stream().filter(entry -> entry.attribute().is(attribute))
                .mapToDouble(entry -> entry.modifier().amount()).sum();
    }

    /** Les quatre pieces Nova d'abyssium valent l'abyssium : 41 de protection, 28 de robustesse, plus de recul ; vides, elles le gardent. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void abyssalNovaMatchesAbyssium(GameTestHelper helper) {
        double armor = 0;
        double toughness = 0;
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 1, 2));
        for (Item piece : novaPieces()) {
            ItemStack stack = abyssal(piece);
            ArmorItem.Type type = ((ArmorItem) piece).getType();
            armor += amount(stack, Attributes.ARMOR);
            toughness += amount(stack, Attributes.ARMOR_TOUGHNESS);
            helper.assertTrue(amount(stack, Attributes.ARMOR) == StellarArmorStats.defense(type, ToolTier.ABYSSIUM),
                    piece + " : la protection de l'abyssium, obtenu " + amount(stack, Attributes.ARMOR));
            ResourceLocation id = ResourceLocation.withDefaultNamespace("armor." + type.getName());
            helper.assertTrue(stack.getAttributeModifiers().modifiers().stream().allMatch(entry -> entry.modifier().id().equals(id)),
                    piece + " : les modificateurs " + id + " de l'armure vanilla");
            stand.setItemSlot(((ArmorItem) piece).getEquipmentSlot(), stack);
        }
        helper.assertTrue(armor == 41, "41 de protection : " + armor);
        helper.assertTrue(toughness == 28, "28 de robustesse : " + toughness);
        ItemStack empty = abyssal(PikoItems.NOVA_HELMET.get());
        empty.set(PikoDataComponents.ENERGY.get(), 0);
        helper.assertTrue(amount(empty, Attributes.ARMOR) == 8, "un casque vide garde ses 8 : " + amount(empty, Attributes.ARMOR));
        helper.succeedWhen(() -> helper.assertTrue(Math.abs(stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - 1.0) < 1e-6,
                "plus aucun recul : " + stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
    }

    /** Sans le marqueur, la Nova reste a la netherite : 20 de protection, 12 de robustesse. */
    @GameTest(template = "empty5")
    public static void plainNovaStaysNetherite(GameTestHelper helper) {
        double armor = 0;
        double toughness = 0;
        for (Item piece : novaPieces()) {
            ItemStack stack = charged(new ItemStack(piece), NovaModules.EMPTY);
            armor += amount(stack, Attributes.ARMOR);
            toughness += amount(stack, Attributes.ARMOR_TOUGHNESS);
        }
        helper.assertTrue(armor == 20, "20 de protection : " + armor);
        helper.assertTrue(toughness == 12, "12 de robustesse : " + toughness);
        helper.succeed();
    }

    /** « Casque Nova d'abyssium » pour une piece marquee, « Casque Nova » sinon. */
    @GameTest(template = "empty5")
    public static void abyssalNovaIsNamed(GameTestHelper helper) {
        Item helmet = PikoItems.NOVA_HELMET.get();
        helper.assertTrue(nameKey(abyssal(helmet)).equals("item.piko.nova_helmet.abyssal"), "nom d'abyssium : " + nameKey(abyssal(helmet)));
        ItemStack plain = charged(new ItemStack(helmet), NovaModules.EMPTY);
        helper.assertTrue(nameKey(plain).equals("item.piko.nova_helmet"), "nom ordinaire : " + nameKey(plain));
        helper.succeed();
    }

    private static String nameKey(ItemStack stack) {
        return stack.getItem().getName(stack).getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    /** Poser puis retirer un module a la Station de Modification garde le marqueur, donc les valeurs de l'abyssium. */
    @GameTest(template = "empty5")
    public static void stationKeepsTheAbyssalMarker(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.MODIFICATION_STATION.get());
        ModificationStationBlockEntity station = helper.getBlockEntity(CENTER);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        station.items().setStackInSlot(ModificationStationMenu.ARMOR_SLOT, abyssal(PikoItems.NOVA_BOOTS.get()));
        station.items().setStackInSlot(ModificationStationMenu.MODULE_SLOT, new ItemStack(PikoItems.module(ModuleType.JUMP_BOOST), 1));
        ModificationStationMenu menu = new ModificationStationMenu(0, player.getInventory(), station);
        helper.assertTrue(menu.clickMenuButton(player, ModificationStationMenu.BUTTON_INSTALL), "installation");
        ItemStack boots = station.items().getStackInSlot(ModificationStationMenu.ARMOR_SLOT);
        helper.assertTrue(NovaArmorItem.modules(boots).level(ModuleType.JUMP_BOOST) == 1 && NovaArmorItem.isAbyssal(boots),
                "module pose, toujours d'abyssium");
        helper.assertTrue(menu.clickMenuButton(player, ModificationStationMenu.BUTTON_REMOVE + ModuleType.JUMP_BOOST.ordinal()), "retrait");
        boots = station.items().getStackInSlot(ModificationStationMenu.ARMOR_SLOT);
        helper.assertTrue(NovaArmorItem.isAbyssal(boots), "module retire, toujours d'abyssium");
        helper.assertTrue(amount(boots, Attributes.ARMOR) == 9, "9 de protection : " + amount(boots, Attributes.ARMOR));
        helper.succeed();
    }

    /**
     * Protection renforcee s'ajoute a la robustesse de l'abyssium : 7 pour la piece, +3 au niveau III. Un faux joueur ne fait pas tourner
     * son equipement : on lit donc la piece et le bonus du module a part, comme {@code modulesApplyEffectsAndUseEnergy}.
     */
    @GameTest(template = "empty5")
    public static void abyssalNovaKeepsReinforcedProtection(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack legs = abyssal(PikoItems.NOVA_LEGGINGS.get());
        legs.set(PikoDataComponents.MODULES.get(), NovaModules.EMPTY.withLevel(ModuleType.PROTECTION, 3));
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        helper.assertTrue(amount(legs, Attributes.ARMOR_TOUGHNESS) == 7, "7 de robustesse pour la piece : " + amount(legs, Attributes.ARMOR_TOUGHNESS));
        double before = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == before + 3,
                "+3 du module : " + before + " -> " + player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        helper.succeed();
    }

    // --- La Garde de l'abime, payee en energie ---

    static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** Les quatre pieces Nova d'abyssium, pleines, sur ce joueur. */
    static void dressNova(Player player) {
        for (Item piece : novaPieces()) {
            player.setItemSlot(((ArmorItem) piece).getEquipmentSlot(), abyssal(piece));
        }
    }

    /** Un faux joueur vetu des quatre pieces Nova d'abyssium, pleines. */
    static ServerPlayer wearingNova(GameTestHelper helper, String name, GameType mode) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, mode);
        dressNova(player);
        return player;
    }

    /** Le coup tel que la garde le laisse (la garde seule, sans le reste du bus). */
    static LivingIncomingDamageEvent guardHit(Player player, DamageSource source, float amount) {
        LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(player, new DamageContainer(source, amount));
        AbyssalGuard.onIncomingDamage(event);
        return event;
    }

    static int energy(Player player, EquipmentSlot slot) {
        return NovaEnergy.get(player.getItemBySlot(slot));
    }

    static Zombie zombie(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
    }

    /** Un coup de zombie de 10 : 9,2 absorbes, 0,8 passe ; chaque piece paie 2,3 points de part, 4 600 FE ; 18 400 en tout. */
    @GameTest(template = "empty5")
    public static void novaGuardPaysInEnergy(GameTestHelper helper) {
        ServerPlayer player = wearingNova(helper, "piko_nova_garde", GameType.SURVIVAL);
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.ACTIVE, "quatre Nova d'abyssium : la garde est la");
        LivingIncomingDamageEvent event = guardHit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(Math.abs(event.getAmount() - 0.8f) < 1e-4, "il passe 0,8 : " + event.getAmount());
        int spent = 0;
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 4_600, slot + " paie 4 600 FE : " + (NovaEnergy.CAPACITY - energy(player, slot)));
            spent += NovaEnergy.CAPACITY - energy(player, slot);
        }
        helper.assertTrue(spent == 18_400, "18 400 FE en tout : " + spent);
        helper.succeed();
    }

    /** Deux Nova d'abyssium et deux pieces stellaires d'abyssium font la garde ; chacune paie a sa facon. */
    @GameTest(template = "empty5")
    public static void mixedSetFormsTheGuard(GameTestHelper helper) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_nova_melange", GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.HEAD, abyssal(PikoItems.NOVA_HELMET.get()));
        player.setItemSlot(EquipmentSlot.CHEST, abyssal(PikoItems.NOVA_CHESTPLATE.get()));
        player.setItemSlot(EquipmentSlot.LEGS, StellarArmorStats.create(PikoItems.STELLAR_LEGGINGS.get(), ToolTier.ABYSSIUM));
        player.setItemSlot(EquipmentSlot.FEET, StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.ABYSSIUM));
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.ACTIVE, "l'ensemble melange fait la garde");
        LivingIncomingDamageEvent event = guardHit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(Math.abs(event.getAmount() - 0.8f) < 1e-4, "il passe 0,8 : " + event.getAmount());
        helper.assertTrue(energy(player, EquipmentSlot.HEAD) == NovaEnergy.CAPACITY - 4_600, "le casque Nova paie 4 600 FE");
        helper.assertTrue(energy(player, EquipmentSlot.CHEST) == NovaEnergy.CAPACITY - 4_600, "le plastron Nova paie 4 600 FE");
        int wear = player.getItemBySlot(EquipmentSlot.LEGS).getDamageValue() + player.getItemBySlot(EquipmentSlot.FEET).getDamageValue();
        helper.assertTrue(wear >= 4 && wear <= 6, "les pieces stellaires s'usent de 2,3 points chacune, arrondis au hasard : " + wear);
        helper.succeed();
    }

    /** Une piece Nova ordinaire dans l'ensemble : pas de garde. */
    @GameTest(template = "empty5")
    public static void plainNovaPieceBreaksTheSet(GameTestHelper helper) {
        ServerPlayer player = wearingNova(helper, "piko_nova_ordinaire", GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.FEET, charged(new ItemStack(PikoItems.NOVA_BOOTS.get()), NovaModules.EMPTY));
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.NONE, "des bottes Nova ordinaires : pas de garde");
        helper.succeed();
    }

    /** Un plastron sous 2 000 FE ne peut plus payer un point : la garde s'eteint, le coup passe en entier, personne ne paie. */
    @GameTest(template = "empty5")
    public static void emptyNovaTurnsTheGuardOff(GameTestHelper helper) {
        ServerPlayer player = wearingNova(helper, "piko_nova_vide", GameType.SURVIVAL);
        player.getItemBySlot(EquipmentSlot.CHEST).set(PikoDataComponents.ENERGY.get(), 1_999);
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.WORN_OUT, "la garde est eteinte");
        LivingIncomingDamageEvent event = guardHit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(!event.isCanceled() && event.getAmount() == 10f, "le coup passe en entier : " + event.getAmount());
        helper.assertTrue(energy(player, EquipmentSlot.CHEST) == 1_999, "le plastron ne paie rien");
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY, slot + " ne paie rien");
        }
        helper.succeed();
    }

    /** Un casque a 4 000 FE paie 2 points de part : la garde absorbe 8, pas 9,2 ; le casque se vide, la garde s'eteint. */
    @GameTest(template = "empty5")
    public static void capacityFollowsTheEmptiestNova(GameTestHelper helper) {
        ServerPlayer player = wearingNova(helper, "piko_nova_capacite", GameType.SURVIVAL);
        player.getItemBySlot(EquipmentSlot.HEAD).set(PikoDataComponents.ENERGY.get(), 4_000);
        LivingIncomingDamageEvent event = guardHit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(Math.abs(event.getAmount() - 2f) < 1e-4, "il passe 2 : " + event.getAmount());
        helper.assertTrue(energy(player, EquipmentSlot.HEAD) == 0, "le casque est vide : " + energy(player, EquipmentSlot.HEAD));
        for (EquipmentSlot slot : List.of(EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 4_000, slot + " paie 4 000 FE : " + (NovaEnergy.CAPACITY - energy(player, slot)));
        }
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.WORN_OUT, "puis la garde s'eteint");
        helper.succeed();
    }

    /** En creatif, la garde absorbe et la Nova ne paie rien. */
    @GameTest(template = "empty5")
    public static void novaGuardCostsNothingInCreative(GameTestHelper helper) {
        ServerPlayer player = wearingNova(helper, "piko_nova_creatif", GameType.CREATIVE);
        float absorbed = AbyssalGuard.absorb(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(Math.abs(absorbed - 9.2f) < 1e-4, "9,2 absorbes : " + absorbed);
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY, slot + " ne paie rien en creatif");
        }
        helper.succeed();
    }

    /** Dans la lave, la Nova ne paie que les coups que Minecraft laisserait passer : 2 000 FE par piece toutes les 10 ticks. */
    @GameTest(template = "empty5")
    public static void novaGuardKeepsTheCooldown(GameTestHelper helper) {
        TestPlayer player = BossTestKit.sturdyAt(helper, "piko_nova_delai", helper.absoluteVec(new Vec3(2.5, 1, 2.5)));
        dressNova(player);
        DamageSource lava = player.damageSources().lava();
        helper.assertFalse(player.hurt(lava, 4f), "la lave ne touche pas");
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 2_000, slot + " paie un point : " + (NovaEnergy.CAPACITY - energy(player, slot)));
        }
        helper.assertTrue(player.invulnerableTime == 20, "l'invulnerabilite d'un coup recu : " + player.invulnerableTime);
        for (int tick = 1; tick < 10; tick++) {
            player.tick();
            player.hurt(lava, 4f);
        }
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 2_000, slot + " : les coups rejetes ne coutent rien");
        }
        player.tick();
        player.hurt(lava, 4f);
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 4_000, slot + " : 10 ticks apres, le coup suivant se paie");
        }
        helper.assertTrue(player.getHealth() == 1000f, "aucun PV perdu : " + player.getHealth());
        helper.succeed();
    }

    /** L'infobulle d'une Nova d'abyssium annonce la garde, payee en energie ; celle d'une Nova ordinaire non. */
    @GameTest(template = "empty5")
    public static void abyssalNovaTooltipSaysEnergy(GameTestHelper helper) {
        TranslatableContents line = guardLine(abyssal(PikoItems.NOVA_BOOTS.get()), "tooltip.piko.armor.abyssal_guard.energy");
        helper.assertTrue(line != null, "la Nova d'abyssium annonce la garde payee en energie");
        helper.assertTrue(List.of(line.getArgs()).equals(List.of(92, 60)), "92 % des coups, 60 % de la magie : " + List.of(line.getArgs()));
        ItemStack plain = charged(new ItemStack(PikoItems.NOVA_BOOTS.get()), NovaModules.EMPTY);
        helper.assertTrue(guardLine(plain, "tooltip.piko.armor.abyssal_guard.energy") == null
                && guardLine(plain, "tooltip.piko.armor.abyssal_guard") == null, "la Nova ordinaire ne l'a pas");
        helper.succeed();
    }

    private static TranslatableContents guardLine(ItemStack stack, String key) {
        List<Component> tooltip = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        return tooltip.stream().map(Component::getContents).filter(c -> c instanceof TranslatableContents t && t.getKey().equals(key))
                .map(c -> (TranslatableContents) c).findFirst().orElse(null);
    }

    // --- Le bouclier energetique, apres la garde ---

    /** Les quatre Nova d'abyssium pleines, le plastron avec le bouclier III. */
    private static ServerPlayer shieldedNova(GameTestHelper helper, String name) {
        ServerPlayer player = wearingNova(helper, name, GameType.SURVIVAL);
        player.getItemBySlot(EquipmentSlot.CHEST).set(PikoDataComponents.MODULES.get(), NovaModules.EMPTY.withLevel(ModuleType.ENERGY_SHIELD, 3));
        return player;
    }

    /** Le coup tel que tout le bus le laisse (la garde puis le bouclier, dans l'ordre de leurs priorites). */
    private static LivingIncomingDamageEvent busHit(Player player, DamageSource source, float amount) {
        return NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player, new DamageContainer(source, amount)));
    }

    /** Un plastron Nova ordinaire, plein, avec le bouclier III. */
    private static ItemStack shieldChest() {
        return charged(new ItemStack(PikoItems.NOVA_CHESTPLATE.get()), NovaModules.EMPTY.withLevel(ModuleType.ENERGY_SHIELD, 3));
    }

    /** Coup de 10 : la garde laisse 0,8, le bouclier en prend la moitie ; il paie 0,4 point, 800 FE, en plus de la part du plastron. */
    @GameTest(template = "empty5")
    public static void shieldRunsAfterTheGuard(GameTestHelper helper) {
        ServerPlayer player = shieldedNova(helper, "piko_nova_bouclier");
        LivingIncomingDamageEvent event = busHit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(Math.abs(event.getAmount() - 0.4f) < 1e-4, "il passe 0,4 : " + event.getAmount());
        int chest = NovaEnergy.CAPACITY - energy(player, EquipmentSlot.CHEST);
        helper.assertTrue(chest == 4_600 + 800, "le plastron paie sa part de garde et le bouclier, 5 400 FE : " + chest);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 4_600, slot + " paie 4 600 FE : " + (NovaEnergy.CAPACITY - energy(player, slot)));
        }
        helper.succeed();
    }

    /** Garde eteinte par un casque vide : le bouclier reprend tout le coup et en absorbe la moitie, paye par le plastron seul. */
    @GameTest(template = "empty5")
    public static void shieldWorksWhenTheGuardIsOff(GameTestHelper helper) {
        ServerPlayer player = shieldedNova(helper, "piko_nova_bouclier_seul");
        player.getItemBySlot(EquipmentSlot.HEAD).set(PikoDataComponents.ENERGY.get(), 1_999);
        LivingIncomingDamageEvent event = busHit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(Math.abs(event.getAmount() - 5f) < 1e-4, "il passe 5 : " + event.getAmount());
        helper.assertTrue(energy(player, EquipmentSlot.CHEST) == NovaEnergy.CAPACITY - 10_000, "le plastron paie 5 points, 10 000 FE");
        helper.assertTrue(energy(player, EquipmentSlot.HEAD) == 1_999, "le casque ne paie rien");
        helper.succeed();
    }

    /** Un coup pare au bouclier (l'objet) ne touche pas le joueur : le bouclier energetique ne le paie pas. */
    @GameTest(template = "empty5")
    public static void shieldIgnoresAParriedHit(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        TestPlayer player = BossTestKit.sturdyAt(helper, "piko_nova_pare", helper.absoluteVec(new Vec3(2.5, 1, 0.5)));
        player.setItemSlot(EquipmentSlot.CHEST, shieldChest());
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 5; i++) {
            player.doTick();
        }
        Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1, 0.5));
        player.moveTo(spot.x, spot.y, spot.z, 0, 0);
        player.setYHeadRot(0);
        DamageSource attack = player.damageSources().mobAttack(zombie);
        helper.assertTrue(player.isDamageSourceBlocked(attack), "face au zombie, le bouclier pare son coup");
        int before = energy(player, EquipmentSlot.CHEST);
        player.hurt(attack, 8f);
        helper.assertTrue(energy(player, EquipmentSlot.CHEST) == before, "rien de paye pour un coup pare : " + (before - energy(player, EquipmentSlot.CHEST)));
        helper.succeed();
    }

    /** Juste apres un coup de 8 (4 passent), un coup de 3 est rejete par l'invulnerabilite : le bouclier ne le paie pas. */
    @GameTest(template = "empty5")
    public static void shieldIgnoresAHitInTheCooldown(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        TestPlayer player = BossTestKit.sturdyAt(helper, "piko_nova_delai_bouclier", helper.absoluteVec(new Vec3(0.5, 1, 0.5)));
        player.setItemSlot(EquipmentSlot.CHEST, shieldChest());
        DamageSource attack = player.damageSources().mobAttack(zombie);
        int before = energy(player, EquipmentSlot.CHEST);
        player.hurt(attack, 8f);
        int first = before - energy(player, EquipmentSlot.CHEST);
        helper.assertTrue(first == 8_000, "4 points absorbes, 8 000 FE : " + first);
        player.hurt(attack, 3f);
        int second = before - energy(player, EquipmentSlot.CHEST) - first;
        helper.assertTrue(second == 0, "le coup rejete ne coute rien : " + second);
        helper.succeed();
    }

    // --- L'invulnerabilite apres un coup reduit : le plancher est le coup brut, pas le coup reduit ---

    /**
     * Deux zombies frappent 10 dans la meme demi-seconde : sans la garde, Minecraft rejette le second (10 n'est pas plus que 10). La
     * garde ne doit donc pas le payer, meme si le premier n'a laisse passer que 0,8. Un coup de 12 ensuite ne se paie que pour ce qui
     * depasse 10 : 92 % de 2, soit 0,46 point par piece (920 FE).
     */
    @GameTest(template = "empty5")
    public static void guardPaysOnlyAboveTheBiggestRawHit(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        TestPlayer player = BossTestKit.sturdyAt(helper, "piko_nova_foule", helper.absoluteVec(new Vec3(0.5, 1, 0.5)));
        dressNova(player);
        DamageSource attack = player.damageSources().mobAttack(zombie);
        player.hurt(attack, 10f);
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 4_600, slot + " paie le premier coup : " + (NovaEnergy.CAPACITY - energy(player, slot)));
        }
        player.hurt(attack, 10f);
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 4_600,
                    slot + " ne paie pas le second coup, que Minecraft rejette : " + (NovaEnergy.CAPACITY - energy(player, slot)));
        }
        player.hurt(attack, 12f);
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(energy(player, slot) == NovaEnergy.CAPACITY - 4_600 - 920,
                    slot + " paie seulement ce qui depasse 10 : " + (NovaEnergy.CAPACITY - energy(player, slot)));
        }
        helper.succeed();
    }

    /** Bouclier III seul : un coup de 8 (4 passent), puis un de 6, rejete comme sans le bouclier ; puis un de 10, paye pour ses 2 de trop. */
    @GameTest(template = "empty5")
    public static void shieldPaysOnlyAboveTheBiggestRawHit(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        TestPlayer player = BossTestKit.sturdyAt(helper, "piko_nova_foule_bouclier", helper.absoluteVec(new Vec3(0.5, 1, 0.5)));
        player.setItemSlot(EquipmentSlot.CHEST, shieldChest());
        DamageSource attack = player.damageSources().mobAttack(zombie);
        int before = energy(player, EquipmentSlot.CHEST);
        player.hurt(attack, 8f);
        helper.assertTrue(before - energy(player, EquipmentSlot.CHEST) == 8_000, "le coup de 8 : 8 000 FE");
        player.hurt(attack, 6f);
        helper.assertTrue(before - energy(player, EquipmentSlot.CHEST) == 8_000,
                "le coup de 6, rejete sans le bouclier, ne coute rien : " + (before - energy(player, EquipmentSlot.CHEST) - 8_000));
        player.hurt(attack, 10f);
        helper.assertTrue(before - energy(player, EquipmentSlot.CHEST) == 10_000,
                "le coup de 10 se paie pour ses 2 de trop, 1 point : " + (before - energy(player, EquipmentSlot.CHEST) - 8_000));
        helper.succeed();
    }
}
