package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.pikocat.PikoCat;
import fr.piko.pikocat.PikoCatCommand;
import fr.piko.pikocat.PikoCatJobs;
import fr.piko.pikocat.PikoCatRecord;
import fr.piko.pikocat.PikoCatRegistry;
import fr.piko.pikocat.PikoCatService;
import fr.piko.pikocat.PikoCatState;
import fr.piko.pikocat.PikoCatUpgrades;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.tool.ToolTier;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** PikoCat : croquettes, ameliorations, entite, registre, rappel et epaule. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PikoCatGameTests {
    private static ItemStack result(GameTestHelper helper, String id) {
        var recipe = helper.getLevel().getRecipeManager().byKey(Piko.id(id));
        helper.assertTrue(recipe.isPresent(), "la recette " + id + " existe");
        return recipe.get().value().getResultItem(helper.getLevel().registryAccess());
    }

    private static void assertResult(GameTestHelper helper, String id, Item item, int count) {
        ItemStack stack = result(helper, id);
        helper.assertTrue(stack.is(item) && stack.getCount() == count, id + " donne " + count + " x " + item + ", pas " + stack);
    }

    /** Les croquettes (4 par poisson) et les griffes de chaque palier se fabriquent a l'etabli. */
    @GameTest(template = "empty")
    public static void pikocatRecipesExist(GameTestHelper helper) {
        assertResult(helper, "stellar_kibble", PikoItems.STELLAR_KIBBLE.get(), 4);
        for (ToolTier tier : java.util.Arrays.copyOf(ToolTier.values(), ToolTier.CLAW_TIERS)) {
            assertResult(helper, "pikocat_claws_" + tier.id(), PikoItems.pikocatClaws(tier.ordinal() + 1), 1);
        }
        helper.succeed();
    }

    private static PikoCat spawnCat(GameTestHelper helper) {
        return helper.spawn(PikoEntities.PIKOCAT.get(), new BlockPos(1, 2, 1));
    }

    /** Un chat relu dans une nouvelle entite (hors du monde), a partir de son tag. */
    private static PikoCat reload(GameTestHelper helper, CompoundTag tag) {
        PikoCat copy = PikoEntities.PIKOCAT.get().create(helper.getLevel());
        helper.assertTrue(copy != null, "le PikoCat se cree");
        copy.load(tag);
        return copy;
    }

    /** Un PikoCat neuf : 16 PV, violet, sans amelioration, compagnon, eveille. */
    @GameTest(template = "empty")
    public static void pikocatSpawnsWithDefaults(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        helper.assertTrue(cat.getMaxHealth() == PikoCat.BASE_HEALTH && cat.getHealth() == PikoCat.BASE_HEALTH, "16 PV, pas " + cat.getHealth());
        helper.assertTrue(cat.color() == DyeColor.PURPLE, "violet au depart, pas " + cat.color());
        helper.assertTrue(cat.upgrades().equals(PikoCatUpgrades.EMPTY), "aucune amelioration, pas " + cat.upgrades());
        helper.assertTrue(cat.job().id().equals(PikoCatJobs.COMPANION), "compagnon, pas " + cat.job().id());
        helper.assertFalse(cat.isKnockedOut(), "pas de K.O.");
        helper.succeed();
    }

    /** Couleur, ameliorations et metier survivent a la sauvegarde ; le collier donne 36 PV max. */
    @GameTest(template = "empty")
    public static void pikocatSaveRoundTrip(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        cat.setColor(DyeColor.BLACK);
        cat.setUpgrades(PikoCatUpgrades.EMPTY.with(PikoCatUpgrades.Slot.CLAWS, 3).with(PikoCatUpgrades.Slot.COLLAR, 1));
        PikoCat copy = reload(helper, cat.saveWithoutId(new CompoundTag()));
        helper.assertTrue(copy.color() == DyeColor.BLACK, "noir apres relecture, pas " + copy.color());
        helper.assertTrue(copy.upgrades().equals(cat.upgrades()), "memes ameliorations, pas " + copy.upgrades());
        helper.assertTrue(copy.job().id().equals(PikoCatJobs.COMPANION), "meme metier, pas " + copy.job().id());
        helper.assertTrue(copy.getMaxHealth() == PikoCat.BASE_HEALTH + PikoCat.COLLAR_HEALTH, "36 PV max avec le collier, pas " + copy.getMaxHealth());
        helper.succeed();
    }

    /** Un tag d'avant ces champs (ou abime) se relit avec les valeurs par defaut. */
    @GameTest(template = "empty")
    public static void oldSaveWithoutFieldsLoadsDefaults(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        cat.setColor(DyeColor.RED);
        cat.setUpgrades(PikoCatUpgrades.EMPTY.with(PikoCatUpgrades.Slot.BELL, 1));
        CompoundTag tag = cat.saveWithoutId(new CompoundTag());
        for (String key : new String[] {"color", "upgrades", "job", "KnockoutTicks"}) {
            tag.remove(key);
        }
        PikoCat copy = reload(helper, tag);
        helper.assertTrue(copy.color() == DyeColor.PURPLE, "violet par defaut, pas " + copy.color());
        helper.assertTrue(copy.upgrades().equals(PikoCatUpgrades.EMPTY), "aucune amelioration par defaut, pas " + copy.upgrades());
        helper.assertTrue(copy.job().id().equals(PikoCatJobs.COMPANION), "compagnon par defaut, pas " + copy.job().id());
        helper.succeed();
    }

    /** Un metier inconnu (mod retire, faute de frappe) redevient compagnon. */
    @GameTest(template = "empty")
    public static void unknownJobFallsBackToCompanion(GameTestHelper helper) {
        CompoundTag tag = spawnCat(helper).saveWithoutId(new CompoundTag());
        tag.getCompound("job").putString("id", "piko:inconnu");
        PikoCat copy = reload(helper, tag);
        helper.assertTrue(copy.job().id().equals(PikoCatJobs.COMPANION), "compagnon, pas " + copy.job().id());
        helper.succeed();
    }

    /** Une fiche au nom d'un maitre tire au hasard (le registre du serveur de test est partage entre les tests). */
    private static PikoCatRecord record(GameTestHelper helper) {
        return new PikoCatRecord(UUID.randomUUID(), "Minou", PikoCatState.WORLD, helper.getLevel().dimension(),
                helper.absolutePos(new BlockPos(1, 2, 1)), false, null, PikoCatJobs.COMPANION, new CompoundTag());
    }

    /** Le registre garde une fiche par maitre, se marque a sauver, et l'oublie sur demande. */
    @GameTest(template = "empty")
    public static void registryPutGetForget(GameTestHelper helper) {
        PikoCatRegistry registry = PikoCatRegistry.get(helper.getLevel().getServer());
        UUID owner = UUID.randomUUID();
        PikoCatRecord record = record(helper);
        registry.put(owner, record);
        helper.assertTrue(registry.get(owner).equals(Optional.of(record)), "la fiche est retrouvee");
        helper.assertTrue(registry.isDirty(), "le registre est a sauver");
        registry.forget(owner);
        helper.assertTrue(registry.get(owner).isEmpty(), "la fiche est oubliee");
        helper.succeed();
    }

    /** {@code /pikocat oublier} libere la fiche d'un joueur, pour qu'il refasse un PikoCat. */
    @GameTest(template = "empty")
    public static void forgetCommandFreesSlot(GameTestHelper helper) {
        PikoCatRegistry registry = PikoCatRegistry.get(helper.getLevel().getServer());
        GameProfile profile = new GameProfile(UUID.randomUUID(), "Lohann");
        registry.put(profile.getId(), record(helper));
        int forgotten = PikoCatCommand.forget(helper.getLevel().getServer().createCommandSourceStack(), List.of(profile));
        helper.assertTrue(forgotten == 1, "une fiche liberee, pas " + forgotten);
        helper.assertTrue(registry.get(profile.getId()).isEmpty(), "la fiche a disparu");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------- transformation et ordres

    /** Un joueur de test neuf (UUID tire au hasard : le registre est partage entre les tests), a cote du chat. */
    private static ServerPlayer player(GameTestHelper helper, String name) {
        return near(helper, new TestPlayer(helper.getLevel(), name));
    }

    /** Une machine (faux joueur, comme le deployeur de Create), a cote du chat. */
    private static ServerPlayer machine(GameTestHelper helper, String name) {
        return near(helper, FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name)));
    }

    private static ServerPlayer near(GameTestHelper helper, ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 1.5));
        player.moveTo(near.x, near.y, near.z);
        return player;
    }

    /** Un PikoCat a ce maitre, inscrit au registre. */
    private static PikoCat ownedCat(GameTestHelper helper, ServerPlayer owner) {
        PikoCat cat = spawnCat(helper);
        cat.tame(owner);
        PikoCatService.register(cat, owner.getUUID());
        return cat;
    }

    private static Cat tamedCat(GameTestHelper helper, ServerPlayer owner) {
        Cat cat = helper.spawn(EntityType.CAT, new BlockPos(1, 2, 1));
        cat.tame(owner);
        return cat;
    }

    private static ItemStack kibble(int count) {
        return new ItemStack(PikoItems.STELLAR_KIBBLE.get(), count);
    }

    /** Clic droit sur l'entite avec cet objet en main (passe par l'evenement d'interaction, comme en jeu). */
    private static InteractionResult click(ServerPlayer player, Entity target, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player.interactOn(target, InteractionHand.MAIN_HAND);
    }

    private static int held(ServerPlayer player) {
        return player.getMainHandItem().getCount();
    }

    private static List<PikoCat> pikoCats(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(PikoCat.class, helper.getBounds());
    }

    private static PikoCatRecord recordOf(GameTestHelper helper, ServerPlayer owner) {
        return PikoCatRegistry.get(helper.getLevel().getServer()).get(owner.getUUID()).orElse(null);
    }

    /** Une croquette donnee a son chat apprivoise en fait un PikoCat : meme nom, meme maitre, assis, violet, 16 PV. */
    @GameTest(template = "empty")
    public static void transformKeepsOwnerNameAndSitting(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_maitre");
        Cat cat = tamedCat(helper, owner);
        cat.setCustomName(Component.literal("Minou"));
        cat.setOrderedToSit(true);
        InteractionResult result = click(owner, cat, kibble(2));
        helper.assertTrue(result.consumesAction(), "la croquette transforme le chat, pas " + result);
        List<PikoCat> cats = pikoCats(helper);
        helper.assertTrue(cats.size() == 1, "un PikoCat, pas " + cats.size());
        PikoCat piko = cats.get(0);
        helper.assertTrue(piko.hasCustomName() && piko.getCustomName().getString().equals("Minou"), "il garde son nom, pas " + piko.getName().getString());
        helper.assertTrue(owner.getUUID().equals(piko.getOwnerUUID()), "il garde son maitre");
        helper.assertTrue(piko.isOrderedToSit(), "il reste assis");
        helper.assertTrue(piko.color() == DyeColor.PURPLE && piko.getHealth() == PikoCat.BASE_HEALTH, "violet a 16 PV, pas " + piko.color() + " a " + piko.getHealth());
        helper.assertTrue(held(owner) == 1, "une croquette prise, il en reste " + held(owner));
        helper.assertTrue(cat.isRemoved(), "le chat est retire");
        PikoCatRecord record = recordOf(helper, owner);
        helper.assertTrue(record != null && record.state() == PikoCatState.WORLD && record.catId().equals(piko.getUUID()), "la fiche pointe le PikoCat, pas " + record);
        helper.succeed();
    }

    /** Un chat sauvage, ou celui d'un autre joueur, ne se transforme pas : la croquette reste. */
    @GameTest(template = "empty")
    public static void transformRefusesUntamedOrOthersCat(GameTestHelper helper) {
        ServerPlayer player = player(helper, "pikocat_passant");
        Cat wild = helper.spawn(EntityType.CAT, new BlockPos(1, 2, 1));
        Cat others = tamedCat(helper, player(helper, "pikocat_autre"));
        for (Cat cat : List.of(wild, others)) {
            ItemStack stack = kibble(1);
            InteractionResult result = PikoCatService.transform(cat, player, stack);
            helper.assertTrue(result == InteractionResult.PASS, "refus, pas " + result);
            helper.assertTrue(stack.getCount() == 1 && !cat.isRemoved(), "la croquette et le chat restent");
        }
        helper.assertTrue(pikoCats(helper).isEmpty(), "aucun PikoCat");
        helper.succeed();
    }

    /** Un seul PikoCat par joueur : le deuxieme chat reste un chat, et la croquette n'est pas prise. */
    @GameTest(template = "empty")
    public static void secondPikoCatRefused(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_deux");
        PikoCatRegistry.get(helper.getLevel().getServer()).put(owner.getUUID(), record(helper));
        Cat cat = tamedCat(helper, owner);
        ItemStack stack = kibble(1);
        InteractionResult result = PikoCatService.transform(cat, owner, stack);
        helper.assertTrue(result == InteractionResult.PASS, "refus, pas " + result);
        helper.assertTrue(stack.getCount() == 1 && !cat.isRemoved() && pikoCats(helper).isEmpty(), "la croquette reste, le chat reste un chat");
        helper.succeed();
    }

    /** Main vide, le maitre le fait s'asseoir puis se relever. */
    @GameTest(template = "empty")
    public static void ordersSitToggles(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_assis");
        PikoCat cat = ownedCat(helper, owner);
        click(owner, cat, ItemStack.EMPTY);
        helper.assertTrue(cat.isOrderedToSit(), "il s'assoit");
        click(owner, cat, ItemStack.EMPTY);
        helper.assertTrue(!cat.isOrderedToSit(), "il se releve");
        helper.succeed();
    }

    /** Une amelioration se pose ; la meme sorte deja posee revient au joueur. */
    @GameTest(template = "empty")
    public static void upgradesInstallAndSwap(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_griffes");
        PikoCat cat = ownedCat(helper, owner);
        click(owner, cat, new ItemStack(PikoItems.pikocatClaws(1)));
        helper.assertTrue(cat.upgrades().claws() == 1 && owner.getMainHandItem().isEmpty(), "griffes 1 posees, pas " + cat.upgrades());
        click(owner, cat, new ItemStack(PikoItems.pikocatClaws(5)));
        helper.assertTrue(cat.upgrades().claws() == 5, "griffes 5 posees, pas " + cat.upgrades());
        helper.assertTrue(owner.getInventory().countItem(PikoItems.pikocatClaws(1)) == 1, "les griffes 1 sont rendues");
        click(owner, cat, new ItemStack(PikoItems.PIKOCAT_COLLAR.get()));
        helper.assertTrue(cat.getMaxHealth() == 36, "collier : 36 PV max, pas " + cat.getMaxHealth());
        helper.succeed();
    }

    /** La cle de Piko lui fait rendre toutes ses ameliorations. */
    @GameTest(template = "empty")
    public static void wrenchReturnsAllUpgrades(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_cle");
        PikoCat cat = ownedCat(helper, owner);
        PikoCatUpgrades all = new PikoCatUpgrades(3, true, true, true, true);
        cat.setUpgrades(all);
        click(owner, cat, new ItemStack(PikoItems.WRENCH.get()));
        helper.assertTrue(cat.upgrades().equals(PikoCatUpgrades.EMPTY), "plus rien de pose, pas " + cat.upgrades());
        for (ItemStack stack : all.asItems()) {
            helper.assertTrue(owner.getInventory().countItem(stack.getItem()) == 1, stack + " est rendu");
        }
        helper.assertTrue(owner.getMainHandItem().is(PikoItems.WRENCH.get()), "la cle reste en main");
        helper.succeed();
    }

    /** Un colorant change sa couleur ; le meme colorant une deuxieme fois n'est pas pris. */
    @GameTest(template = "empty")
    public static void dyeChangesColorOnce(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_rouge");
        PikoCat cat = ownedCat(helper, owner);
        click(owner, cat, new ItemStack(Items.RED_DYE, 2));
        owner.interactOn(cat, InteractionHand.MAIN_HAND);
        helper.assertTrue(cat.color() == DyeColor.RED, "il est rouge, pas " + cat.color());
        helper.assertTrue(held(owner) == 1, "un seul colorant pris, il en reste " + held(owner));
        helper.succeed();
    }

    /** Une croquette rend 4 PV a un chat blesse ; a PV pleins, elle n'est pas prise. */
    @GameTest(template = "empty")
    public static void kibbleHeals(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_soin");
        PikoCat cat = ownedCat(helper, owner);
        cat.setHealth(10);
        click(owner, cat, kibble(2));
        helper.assertTrue(cat.getHealth() == 14 && held(owner) == 1, "14 PV et une croquette prise, pas " + cat.getHealth() + " / " + held(owner));
        cat.setHealth(cat.getMaxHealth());
        owner.interactOn(cat, InteractionHand.MAIN_HAND);
        helper.assertTrue(held(owner) == 1, "a PV pleins, la croquette reste");
        helper.succeed();
    }

    /** Un PikoCat sans maitre (oeuf d'apparition) devient sien avec une croquette, si l'on n'en a pas deja un. */
    @GameTest(template = "empty")
    public static void adoptOwnerlessPikoCat(GameTestHelper helper) {
        ServerPlayer player = player(helper, "pikocat_adopte");
        PikoCat cat = spawnCat(helper);
        click(player, cat, kibble(1));
        helper.assertTrue(cat.isTame() && player.getUUID().equals(cat.getOwnerUUID()), "le PikoCat est adopte");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "la croquette est prise");
        PikoCatRecord record = recordOf(helper, player);
        helper.assertTrue(record != null && record.catId().equals(cat.getUUID()), "la fiche pointe le PikoCat, pas " + record);
        PikoCat second = spawnCat(helper);
        click(player, second, kibble(1));
        helper.assertTrue(!second.isTame() && held(player) == 1, "un deuxieme reste sans maitre, et la croquette reste");
        helper.succeed();
    }

    /** Une machine n'adopte ni ne transforme un chat, meme quand elle agit au nom de son maitre. */
    @GameTest(template = "empty")
    public static void machineCannotAdoptOrTransform(GameTestHelper helper) {
        ServerPlayer machine = machine(helper, "pikocat_deployeur");
        Cat cat = tamedCat(helper, machine);
        click(machine, cat, kibble(1));
        helper.assertTrue(!cat.isRemoved() && pikoCats(helper).isEmpty() && held(machine) == 1, "le chat reste un chat, la croquette reste");
        PikoCat ownerless = spawnCat(helper);
        click(machine, ownerless, kibble(1));
        helper.assertTrue(!ownerless.isTame() && held(machine) == 1, "le PikoCat reste sans maitre, la croquette reste");
        helper.assertTrue(recordOf(helper, machine) == null, "aucune fiche");
        helper.succeed();
    }

    /** Un autre joueur ne peut rien lui faire : colorant, cle, amelioration, croquette ou main vide. */
    @GameTest(template = "empty")
    public static void strangerCannotUseOrders(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_proprio");
        ServerPlayer stranger = player(helper, "pikocat_inconnu");
        PikoCat cat = ownedCat(helper, owner);
        PikoCatUpgrades before = new PikoCatUpgrades(2, false, false, false, false);
        cat.setUpgrades(before);
        cat.setHealth(10);
        for (ItemStack stack : List.of(new ItemStack(Items.RED_DYE), new ItemStack(PikoItems.WRENCH.get()),
                new ItemStack(PikoItems.PIKOCAT_COLLAR.get()), kibble(1), ItemStack.EMPTY)) {
            int count = stack.getCount();
            click(stranger, cat, stack);
            helper.assertTrue(held(stranger) == count, stack + " n'est pas pris");
        }
        helper.assertTrue(cat.color() == DyeColor.PURPLE && cat.upgrades().equals(before), "rien n'a change : " + cat.color() + " " + cat.upgrades());
        helper.assertTrue(!cat.isOrderedToSit() && cat.getHealth() == 10 && owner.getUUID().equals(cat.getOwnerUUID()), "ni assis, ni soigne, ni vole");
        helper.assertTrue(stranger.getInventory().countItem(PikoItems.pikocatClaws(2)) == 0, "aucune griffe rendue a l'inconnu");
        helper.succeed();
    }

    /** Inventaire plein : l'amelioration remplacee tombe aux pieds du maitre, jamais perdue. */
    @GameTest(template = "empty")
    public static void fullInventoryDropsReturnedUpgrade(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_plein");
        PikoCat cat = ownedCat(helper, owner);
        cat.setUpgrades(new PikoCatUpgrades(1, false, false, false, false));
        for (int slot = 0; slot < owner.getInventory().items.size(); slot++) {
            owner.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
        }
        // Main secondaire : la main principale garde sa pierre, il n'y a donc aucune case libre
        owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(PikoItems.pikocatClaws(5)));
        owner.interactOn(cat, InteractionHand.OFF_HAND);
        helper.assertTrue(cat.upgrades().claws() == 5, "griffes 5 posees, pas " + cat.upgrades());
        List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(2),
                item -> item.getItem().is(PikoItems.pikocatClaws(1)));
        helper.assertTrue(dropped.size() == 1, "les griffes 1 tombent aux pieds du maitre, pas " + dropped.size());
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------- combat, K.O., collier

    private static PikoCat clawed(GameTestHelper helper, int claws) {
        PikoCat cat = spawnCat(helper);
        cat.setUpgrades(PikoCatUpgrades.EMPTY.with(PikoCatUpgrades.Slot.CLAWS, claws));
        return cat;
    }

    /** Les degats de base suivent le palier des griffes : 4, 5, 6, 7 puis 9. */
    @GameTest(template = "empty")
    public static void clawDamagePerTier(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        float[] expected = {4, 5, 6, 7, 9};
        for (int level = 1; level <= 5; level++) {
            cat.setUpgrades(PikoCatUpgrades.EMPTY.with(PikoCatUpgrades.Slot.CLAWS, level));
            double damage = cat.getAttributeValue(Attributes.ATTACK_DAMAGE);
            helper.assertTrue(damage == expected[level - 1], "griffes " + level + " : " + expected[level - 1] + " degats, pas " + damage);
        }
        helper.succeed();
    }

    /** Des griffes d'astralium font passer un cochon de 10 a 1 PV. */
    @GameTest(template = "empty")
    public static void clawsHitHarder(GameTestHelper helper) {
        PikoCat cat = clawed(helper, 5);
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 1));
        helper.assertTrue(cat.doHurtTarget(pig), "le coup porte");
        helper.assertTrue(pig.getHealth() == 1, "le cochon a 1 PV, pas " + pig.getHealth());
        helper.succeed();
    }

    /** Sans griffes, il ne frappe pas et ne veut rien attaquer. */
    @GameTest(template = "empty")
    public static void noClawsNoAttack(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 1));
        helper.assertTrue(!cat.doHurtTarget(pig), "pas de coup sans griffes");
        helper.assertTrue(pig.getHealth() == 10, "le cochon garde 10 PV, pas " + pig.getHealth());
        helper.assertTrue(!cat.wantsToAttack(pig, player(helper, "pikocat_paisible")), "il ne veut pas attaquer");
        helper.succeed();
    }

    /** A 0 PV, il s'endort une minute a 1 PV au lieu de mourir, et rien ne le blesse pendant ce temps. */
    @GameTest(template = "empty")
    public static void knockoutInsteadOfDeath(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        cat.hurt(cat.damageSources().magic(), 100);
        helper.assertTrue(cat.isAlive() && !cat.isRemoved(), "il est vivant");
        helper.assertTrue(cat.knockoutTicks() == PikoCat.KNOCKOUT_TICKS && cat.getHealth() == 1, "K.O. 1200 ticks a 1 PV, pas " + cat.knockoutTicks() + " a " + cat.getHealth());
        cat.invulnerableTime = 0;
        helper.assertTrue(!cat.hurt(cat.damageSources().magic(), 1), "rien ne le blesse pendant son sommeil");
        helper.assertTrue(cat.getHealth() == 1, "toujours 1 PV");
        helper.succeed();
    }

    /** Au reveil, il retrouve la moitie de ses PV. */
    @GameTest(template = "empty")
    public static void wakesUpWithHalfHealth(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        cat.setHealth(1);
        cat.knockOutFor(3);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(!cat.isKnockedOut(), "il est reveille");
            helper.assertTrue(cat.getHealth() == 8, "8 PV au reveil, pas " + cat.getHealth());
            helper.succeed();
        });
    }

    /** Seul /kill le tue : sa fiche est liberee et ses ameliorations tombent au sol. */
    @GameTest(template = "empty")
    public static void killCommandFreesSlot(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "pikocat_adieu");
        PikoCat cat = ownedCat(helper, owner);
        cat.setUpgrades(new PikoCatUpgrades(2, true, false, false, false));
        cat.kill();
        helper.assertTrue(!cat.isAlive(), "il est mort");
        helper.assertTrue(recordOf(helper, owner) == null, "sa fiche est liberee");
        List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, cat.getBoundingBox().inflate(2),
                item -> item.getItem().is(PikoItems.pikocatClaws(2)) || item.getItem().is(PikoItems.PIKOCAT_COLLAR.get()));
        helper.assertTrue(dropped.size() == 2, "griffes et collier tombent au sol, pas " + dropped.size());
        helper.succeed();
    }

    /** Avec le collier, hors combat, il regagne 1 PV toutes les 3 secondes. */
    @GameTest(template = "empty")
    public static void collarRegenerates(GameTestHelper helper) {
        PikoCat cat = spawnCat(helper);
        cat.setUpgrades(new PikoCatUpgrades(0, true, false, false, false));
        cat.setHealth(20);
        helper.assertTrue(cat.getMaxHealth() == 36, "36 PV max avec le collier");
        helper.runAfterDelay(61, () -> {
            helper.assertTrue(cat.getHealth() >= 21, "au moins 21 PV, pas " + cat.getHealth());
            helper.succeed();
        });
    }
}
