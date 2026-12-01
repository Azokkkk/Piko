package fr.piko.test;

import static fr.piko.test.BossTestKit.cleanUpAtTimeout;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.StarDevourerTestKit.NORTH_WEST;
import static fr.piko.test.StarDevourerTestKit.SOUTH_EAST;
import static fr.piko.test.StarDevourerTestKit.cleanUp;
import static fr.piko.test.StarDevourerTestKit.fighter;
import static fr.piko.test.StarDevourerTestKit.well;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.api.infusion.PikoInfusions;
import fr.piko.armor.StellarArmorStats;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.boss.BossCover;
import fr.piko.stellaria.boss.devourer.DevourerMoves;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import fr.piko.stellaria.boss.devourer.WellErosion;
import fr.piko.stellaria.boss.devourer.WellSummon;
import fr.piko.tool.Combo;
import fr.piko.tool.Devouring;
import fr.piko.tool.Infusion;
import fr.piko.tool.Infusions;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.RelicEffects;
import fr.piko.tool.relic.Relics;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La devoration du Devoreur d'etoiles : la marque {@code piko:devoured} eteint toutes les impregnations de l'objet en main pendant 200 ticks
 * (enchantements, Coupe-Monde, l'Allonge, la chaine, les effets d'addon), sans toucher a la liste gardee (l'autel, l'API) ; elle n'est jamais
 * sauvee ; la relique ne se devore pas. Puis l'attaque elle-meme : l'annonce, le rayon que seul un pylone arrete, le tour par tour dans
 * l'ordre des UUID, l'arme qu'on change, et les joueurs qui ne se battent pas. Chaque test qui pose le Puits a son propre {@code batch} et
 * le retire, meme s'il echoue ; ses joueurs se tiennent sur des colonnes d'anneau 10, loin de l'horizon et du bord, sur les diagonales (les
 * pylones sont pres des axes).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class DevouringGameTests {
    /** Une frappe recue : le joueur, son heure de jeu, sa sorte et le degat du coup (avant l'armure). */
    private record Hit(ServerPlayer player, long tick, StarDevourer.Strike kind, float amount) {}

    private static ItemStack cleaverSword() {
        return ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER, Infusion.REAPING, Infusion.REACH, Infusion.ECHO);
    }

    /** Le total des modificateurs {@code id} lus sur l'objet (evenement des attributs compris), toutes cases. */
    private static double modifier(ItemStack stack, ResourceLocation id) {
        return stack.getAttributeModifiers().modifiers().stream().filter(entry -> entry.modifier().id().equals(id))
                .mapToDouble(entry -> entry.modifier().amount()).sum();
    }

    private static boolean hasModifier(ItemStack stack, ResourceLocation id) {
        return stack.getAttributeModifiers().modifiers().stream().anyMatch(entry -> entry.modifier().id().equals(id));
    }

    /** Le modificateur {@code id} ecrit dans le composant d'attributs de l'objet (la statistique ecrite, sans l'evenement). */
    private static boolean written(ItemStack stack, Holder<Attribute> attribute, ResourceLocation id) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                .anyMatch(entry -> entry.attribute().is(attribute) && entry.modifier().id().equals(id));
    }

    private static Holder<Enchantment> looting(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
    }

    private static boolean marked(ItemStack stack) {
        return stack.has(PikoDataComponents.DEVOURED.get());
    }

    private static ServerPlayer miner(GameTestHelper helper, String name, ItemStack tool) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(GameType.SURVIVAL);
        player.setShiftKeyDown(false);
        Vec3 at = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        player.moveTo(at.x, at.y, at.z, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    // ------------------------------------------------------------------------------------------------ la marque

    /**
     * Une epee en abyssium qui porte Coupe-Monde, Moisson, l'Allonge et Echo, devoree : plus aucune impregnation effective, ni Coupe-Monde ni
     * la portee dans ses attributs, Butin a 0. Sa liste gardee et sa portee ecrite ne changent pas. Des jambieres en Elan perdent leur
     * vitesse, et une pioche en Filon ne mine plus en chaine. 200 ticks plus tard, tout revient ; un objet sans impregnation n'est pas marque.
     */
    @GameTest(template = "empty7", timeoutTicks = 260)
    public static void devourTurnsOffEveryInfusion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = level.getGameTime();
        ItemStack sword = cleaverSword();
        helper.assertTrue(Devouring.effective(sword).size() == 4, "avant : quatre impregnations effectives");
        helper.assertTrue(hasModifier(sword, ToolStats.WORLD_CLEAVER_ID) && hasModifier(sword, ToolStats.REACH_ID), "avant : Coupe-Monde et la portee");
        helper.assertTrue(sword.getEnchantmentLevel(looting(helper)) == 2, "avant : Butin II");
        ItemStack leggings = StellarArmorStats.create(PikoItems.STELLAR_LEGGINGS.get(), ToolTier.ABYSSIUM, Infusion.STRIDE);
        helper.assertTrue(hasModifier(leggings, StellarArmorStats.STRIDE_ID), "avant : l'Elan");
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE, Infusion.VEIN);

        ItemStack plain = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM);
        helper.assertFalse(Devouring.devour(plain, now), "sans impregnation : rien a devorer");
        helper.assertFalse(marked(plain), "sans impregnation : pas de marque");
        helper.assertFalse(Devouring.devour(new ItemStack(Items.DIAMOND_SWORD), now), "un objet ordinaire n'est pas devore");

        helper.assertTrue(Devouring.devour(sword, now) && Devouring.devour(leggings, now) && Devouring.devour(pickaxe, now), "les trois sont devores");
        helper.assertTrue(sword.get(PikoDataComponents.DEVOURED.get()) == now + Devouring.DURATION, "la marque porte la fin, dans 200 ticks");
        helper.assertTrue(Devouring.isDevoured(sword, now + Devouring.DURATION - 1) && !Devouring.isDevoured(sword, now + Devouring.DURATION),
                "devoree jusqu'au tick 199, plus au tick 200");
        helper.assertTrue(Devouring.isDevoured(sword), "devoree a l'heure du serveur");
        helper.assertTrue(Devouring.effective(sword).size() == 0, "plus aucune impregnation effective : " + Devouring.effective(sword));
        helper.assertTrue(PikoToolItem.infusions(sword).size() == 4, "la liste gardee ne change pas");
        helper.assertFalse(hasModifier(sword, ToolStats.WORLD_CLEAVER_ID), "Coupe-Monde est eteint");
        helper.assertFalse(hasModifier(sword, ToolStats.REACH_ID), "la portee de l'Allonge est retiree");
        helper.assertTrue(written(sword, Attributes.BLOCK_INTERACTION_RANGE, ToolStats.REACH_ID), "la portee ecrite reste dans l'objet");
        helper.assertTrue(sword.getEnchantmentLevel(looting(helper)) == 0, "Butin a 0");
        helper.assertTrue(sword.getAllEnchantments(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)).getLevel(looting(helper)) == 0,
                "Butin absent de tous les enchantements");
        helper.assertFalse(hasModifier(leggings, StellarArmorStats.STRIDE_ID), "l'Elan est eteint");

        BlockPos origin = new BlockPos(2, 1, 2);
        List<BlockPos> vein = List.of(origin, new BlockPos(3, 1, 2), new BlockPos(3, 2, 2));
        vein.forEach(pos -> helper.setBlock(pos, Blocks.IRON_ORE));
        ServerPlayer player = miner(helper, "piko_devore_filon", pickaxe);
        player.gameMode.destroyBlock(helper.absolutePos(origin));
        helper.assertBlockNotPresent(Blocks.IRON_ORE, origin);
        helper.assertBlockPresent(Blocks.IRON_ORE, new BlockPos(3, 1, 2));
        helper.assertBlockPresent(Blocks.IRON_ORE, new BlockPos(3, 2, 2));

        helper.runAfterDelay(Devouring.DURATION + 1, () -> {
            helper.assertTrue(level.getGameTime() >= now + Devouring.DURATION, "200 ticks sont passes");
            helper.assertFalse(Devouring.isDevoured(sword), "la marque est passee");
            helper.assertTrue(Devouring.effective(sword).size() == 4, "les quatre impregnations reviennent");
            helper.assertTrue(modifier(sword, ToolStats.WORLD_CLEAVER_ID) == 12.5, "Coupe-Monde revient : " + modifier(sword, ToolStats.WORLD_CLEAVER_ID));
            helper.assertTrue(modifier(sword, ToolStats.REACH_ID) == 1.5, "la portee revient : " + modifier(sword, ToolStats.REACH_ID));
            helper.assertTrue(sword.getEnchantmentLevel(looting(helper)) == 2, "Butin II revient");
            helper.assertTrue(hasModifier(leggings, StellarArmorStats.STRIDE_ID), "l'Elan revient");
            List<BlockPos> second = List.of(new BlockPos(5, 1, 5), new BlockPos(5, 2, 5), new BlockPos(5, 3, 5));
            second.forEach(pos -> helper.setBlock(pos, Blocks.IRON_ORE));
            player.gameMode.destroyBlock(helper.absolutePos(second.get(0)));
            second.forEach(pos -> helper.assertBlockNotPresent(Blocks.IRON_ORE, pos));
            helper.succeed();
        });
    }

    /**
     * La relique ne se devore pas : un joueur tient une epee qui porte Nova et Coupe-Monde, devoree. Son coup charge blesse toujours le
     * voisin de la cible (40 % du coup), mais sans Coupe-Monde : ses degats d'attaque sont les 50 de l'epee, sans les 12,5 en plus.
     */
    @GameTest(template = "empty11")
    public static void devourSparesTheRelic(GameTestHelper helper) {
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER);
        Relics.set(sword, Relic.NOVA);
        helper.assertTrue(Devouring.devour(sword, helper.getLevel().getGameTime()), "l'epee est devoree");
        TestPlayer player = TestPlayer.joined(helper.getLevel(), "devore_nova");
        orCleanUp(player::leave, () -> {
            player.moveTo(helper.absoluteVec(new Vec3(5.5, 1, 1.5)));
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            player.settle();
            // le tick du serveur (doTick) remet la force d'attaque et lit les attributs de l'objet en main
            for (int i = 0; i < 30; i++) {
                player.doTick();
            }
            helper.assertTrue(Relics.of(player.getMainHandItem()).orElse(null) == Relic.NOVA, "l'epee garde Nova");
            helper.assertTrue(Devouring.isDevoured(player.getMainHandItem()), "toujours devoree");
            helper.assertTrue(player.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(ToolStats.WORLD_CLEAVER_ID) == null,
                    "le joueur n'a pas le bonus de Coupe-Monde");
            helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == ToolStats.ABYSSIUM_SWORD_DAMAGE,
                    "50 de degats d'attaque, pas 62,5 : " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            Mob target = husk(helper, 5.5f, 5.5f);
            Mob neighbour = husk(helper, 7.5f, 5.5f);
            player.attack(target);
            float hit = 10_000 - target.getHealth();
            float burst = 10_000 - neighbour.getHealth();
            helper.assertTrue(hit > 0, "la cible est touchee");
            helper.assertTrue(burst > 0 && Math.abs(burst - hit * RelicEffects.NOVA_SHARE) < 0.05f, "Nova blesse le voisin : " + burst + " pour " + hit);
            player.leave();
        });
        helper.succeed();
    }

    /** Un husk sans armure (il ne brule pas au soleil), a 10 000 PV, que rien ne repousse. */
    private static Mob husk(GameTestHelper helper, float x, float z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, x, 1f, z);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10_000);
        mob.setHealth(10_000);
        return mob;
    }

    /**
     * La marque n'est jamais ecrite sur le disque : l'objet sauve n'a pas de cle {@code piko:devoured}, et relu, il n'est pas devore et garde
     * ses impregnations. Elle part pourtant au client (synchronisee par le reseau), pour l'infobulle.
     */
    @GameTest(template = "empty")
    public static void devouredMarkIsNeverSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack sword = cleaverSword();
        helper.assertTrue(Devouring.devour(sword, level.getGameTime()), "l'epee est devoree");
        Tag saved = sword.save(level.registryAccess());
        CompoundTag components = ((CompoundTag) saved).getCompound("components");
        helper.assertFalse(components.contains("piko:devoured"), "pas de marque sauvee : " + components.getAllKeys());
        helper.assertTrue(components.contains("piko:infusions"), "les impregnations sont sauvees");
        ItemStack reread = ItemStack.parse(level.registryAccess(), saved).orElseThrow();
        helper.assertFalse(marked(reread) || Devouring.isDevoured(reread), "relue, l'epee n'est pas devoree");
        helper.assertTrue(PikoToolItem.infusions(reread).equals(PikoToolItem.infusions(sword)), "relue, elle garde ses impregnations");
        helper.assertTrue(Devouring.effective(reread).size() == 4, "relue, elles jouent toutes");

        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        ItemStack.STREAM_CODEC.encode(buffer, sword);
        ItemStack received = ItemStack.STREAM_CODEC.decode(buffer);
        helper.assertTrue(received.get(PikoDataComponents.DEVOURED.get()) == level.getGameTime() + Devouring.DURATION,
                "la marque part au client, avec sa fin");
        helper.succeed();
    }

    /** Une marque passee ne compte plus, et le tick d'inventaire suivant l'efface, sur un outil comme sur une piece d'armure. */
    @GameTest(template = "empty")
    public static void expiredMarkIsInert(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = level.getGameTime();
        ServerPlayer holder = AutocraftGameTests.fakePlayer(helper, "piko_marque_passee", GameType.SURVIVAL);
        ItemStack sword = cleaverSword();
        ItemStack helmet = StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ABYSSIUM, Infusion.BUBBLE);
        for (ItemStack stack : List.of(sword, helmet)) {
            helper.assertTrue(Devouring.devour(stack, now - 300), "marquee il y a 300 ticks");
            helper.assertTrue(marked(stack), "la marque est la");
            helper.assertFalse(Devouring.isDevoured(stack, now) || Devouring.isDevoured(stack), "une marque passee ne compte plus");
            helper.assertTrue(Devouring.effective(stack).size() == PikoToolItem.infusions(stack).size(), "ses impregnations jouent");
        }
        helper.assertTrue(hasModifier(sword, ToolStats.WORLD_CLEAVER_ID), "Coupe-Monde joue avec une marque passee");
        sword.inventoryTick(level, holder, 0, true);
        helmet.inventoryTick(level, holder, 39, false);
        helper.assertFalse(marked(sword), "le tick d'inventaire efface la marque de l'epee");
        helper.assertFalse(marked(helmet), "et celle du casque");

        ItemStack fresh = cleaverSword();
        Devouring.devour(fresh, now);
        fresh.inventoryTick(level, holder, 0, true);
        helper.assertTrue(marked(fresh) && Devouring.isDevoured(fresh), "une marque en cours reste");
        Devouring.clearIfExpired(fresh, now + Devouring.DURATION - 1);
        helper.assertTrue(marked(fresh), "elle reste jusqu'a sa fin");
        Devouring.clearIfExpired(fresh, now + Devouring.DURATION);
        helper.assertFalse(marked(fresh), "elle part a sa fin");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ jamais de perte d'objet

    /** Un coup de 5 points d'usure, sans porteur (ni Solidite d'un vrai enchantement : rien ne le reduit au hasard). */
    private static void wear(GameTestHelper helper, ItemStack stack) {
        stack.hurtAndBreak(5, helper.getLevel(), null, item -> {});
    }

    /**
     * Une epee Incassable (Trempe + Echo) devoree s'use, mais ne casse jamais : a 1 point, un coup de 5 la laisse a 1 point ; a 3 points, il
     * ne lui en retire que 2 ; neuve, elle prend les 5 (la Trempe est eteinte). Une epee devoree que sa liste ne protegeait pas casse, comme
     * avant.
     */
    @GameTest(template = "empty")
    public static void devouredUnbreakableNeverBreaks(GameTestHelper helper) {
        long now = helper.getLevel().getGameTime();
        ItemStack last = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.TEMPER, Infusion.ECHO);
        helper.assertTrue(PikoToolItem.infusions(last).active(Combo.UNBREAKABLE), "Incassable, dans sa liste gardee");
        ItemStack worn = last.copy();
        ItemStack fresh = last.copy();
        ItemStack plain = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER);
        int max = last.getMaxDamage();
        last.setDamageValue(max - 1);
        worn.setDamageValue(max - 3);
        plain.setDamageValue(max - 1);
        for (ItemStack stack : List.of(last, worn, fresh, plain)) {
            helper.assertTrue(Devouring.devour(stack, now) && Devouring.isDevoured(stack), "devoree");
            wear(helper, stack);
        }
        helper.assertFalse(last.isEmpty(), "a 1 point, l'epee Incassable devoree ne casse pas");
        helper.assertTrue(last.getDamageValue() == max - 1, "elle reste a 1 point : " + (max - last.getDamageValue()));
        helper.assertTrue(worn.getDamageValue() == max - 1, "a 3 points, le coup ne lui en retire que 2 : " + (max - worn.getDamageValue()));
        helper.assertTrue(fresh.getDamageValue() == 5, "neuve, elle s'use des 5 points : " + fresh.getDamageValue());
        helper.assertTrue(plain.isEmpty(), "sans protection dans sa liste, l'epee devoree casse comme avant");
        helper.succeed();
    }

    /** Un casque stellaire Incassable devore, a 1 point : un coup de 5 le laisse a 1 point. */
    @GameTest(template = "empty")
    public static void devouredUnbreakableArmorNeverBreaks(GameTestHelper helper) {
        long now = helper.getLevel().getGameTime();
        ItemStack helmet = StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), ToolTier.ABYSSIUM, Infusion.TEMPER, Infusion.ECHO);
        helper.assertTrue(PikoToolItem.infusions(helmet).active(Combo.UNBREAKABLE), "Incassable, dans sa liste gardee");
        int max = helmet.getMaxDamage();
        helmet.setDamageValue(max - 1);
        helper.assertTrue(Devouring.devour(helmet, now) && Devouring.isDevoured(helmet), "devore");
        wear(helper, helmet);
        helper.assertFalse(helmet.isEmpty(), "le casque Incassable devore ne casse pas");
        helper.assertTrue(helmet.getDamageValue() == max - 1, "il reste a 1 point : " + (max - helmet.getDamageValue()));
        helper.succeed();
    }

    /**
     * Une pioche en Surcharge devoree, a 1 point : avec de quoi payer le coup (5 x 200 FE), elle ne casse pas, et son energie ne paie rien ;
     * sans assez d'energie, sa liste ne l'aurait pas protegee : elle casse, comme avant.
     */
    @GameTest(template = "empty")
    public static void devouredOverchargeNeverBreaks(GameTestHelper helper) {
        long now = helper.getLevel().getGameTime();
        ItemStack charged = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM, Infusion.OVERCHARGE);
        ItemStack drained = charged.copy();
        int max = charged.getMaxDamage();
        charged.set(PikoDataComponents.ENERGY.get(), 10_000);
        drained.set(PikoDataComponents.ENERGY.get(), 5 * Infusion.OVERCHARGE_COST - 1);
        for (ItemStack stack : List.of(charged, drained)) {
            stack.setDamageValue(max - 1);
            helper.assertTrue(Devouring.devour(stack, now) && Devouring.isDevoured(stack), "devoree");
            wear(helper, stack);
        }
        helper.assertFalse(charged.isEmpty(), "chargee, la pioche devoree ne casse pas");
        helper.assertTrue(charged.getDamageValue() == max - 1, "elle reste a 1 point : " + (max - charged.getDamageValue()));
        helper.assertTrue(PikoToolItem.energy(charged) == 10_000, "son energie ne paie pas l'usure : " + PikoToolItem.energy(charged));
        helper.assertTrue(drained.isEmpty(), "sans de quoi payer le coup, elle casse comme avant");
        helper.succeed();
    }

    /**
     * L'autel garde la liste : une epee devoree dans sa case d'outil garde ses impregnations, que {@code PikoInfusions.on} liste toujours, et
     * en prend une de plus sans perdre les autres (Moisson, par la patte de lapin, en plus de Coupe-Monde).
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void altarKeepsStoredInfusions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER);
        // devoree jusqu'apres l'operation de l'autel (200 ticks de plus que la devoration ordinaire)
        Devouring.devour(sword, level.getGameTime() + InfusionAltarBlockEntity.TICKS);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, sword);
        ItemStack inSlot = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
        helper.assertTrue(Devouring.isDevoured(inSlot), "devoree dans la case d'outil");
        helper.assertTrue(PikoToolItem.infusions(inSlot).equals(Infusions.of(Infusion.WORLD_CLEAVER)), "la case d'outil garde la liste");
        helper.assertTrue(PikoInfusions.on(inSlot).equals(List.of(Infusion.WORLD_CLEAVER.key())), "l'API la liste : " + PikoInfusions.on(inSlot));
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(Items.RABBIT_FOOT));
        helper.startSequence().thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack done = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(PikoToolItem.infusions(done).equals(Infusions.of(Infusion.WORLD_CLEAVER, Infusion.REAPING)),
                    "Moisson s'ajoute a Coupe-Monde : " + PikoToolItem.infusions(done));
            helper.assertTrue(PikoInfusions.on(done).equals(List.of(Infusion.WORLD_CLEAVER.key(), Infusion.REAPING.key())),
                    "l'API liste les deux : " + PikoInfusions.on(done));
            helper.assertTrue(Devouring.isDevoured(done), "toujours devoree apres l'autel");
        }).thenSucceed();
    }

    /**
     * L'infobulle d'une epee devoree dit la devoration, et ses lignes d'impregnation (combinaison comprise) sont en gris fonce barre ;
     * celles d'une epee intacte gardent leur couleur.
     */
    @GameTest(template = "empty")
    public static void tooltipGraysDevouredInfusions(GameTestHelper helper) {
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER, Infusion.TEMPER, Infusion.ECHO);
        List<Component> intact = tooltip(helper, sword);
        List<Component> intactLines = infusionLines(intact);
        helper.assertTrue(intactLines.size() == 4, "trois impregnations et Incassable : " + intactLines);
        helper.assertTrue(intactLines.stream().noneMatch(DevouringGameTests::grayedOut), "intacte : les lignes gardent leur couleur");
        helper.assertTrue(intact.stream().noneMatch(line -> key(line, "tooltip.piko.devoured")), "intacte : pas de devoration");

        Devouring.devour(sword, helper.getLevel().getGameTime());
        List<Component> devoured = tooltip(helper, sword);
        helper.assertTrue(devoured.stream().anyMatch(line -> key(line, "tooltip.piko.devoured")), "la ligne de la devoration : " + devoured);
        List<Component> lines = infusionLines(devoured);
        helper.assertTrue(lines.size() == 4, "les memes quatre lignes : " + lines);
        helper.assertTrue(lines.stream().allMatch(DevouringGameTests::grayedOut), "en gris fonce barre : " + lines.stream().map(Component::getStyle).toList());
        helper.succeed();
    }

    private static List<Component> tooltip(GameTestHelper helper, ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.Default.NORMAL);
        return lines;
    }

    /** La ligne (ou l'un de ses morceaux) est la traduction de {@code key}. */
    private static boolean key(Component line, String key) {
        if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)) {
            return true;
        }
        return line.getSiblings().stream().anyMatch(sibling -> key(sibling, key));
    }

    /** Les lignes d'impregnation et de combinaison : celles qui traduisent une cle {@code infusion.} ou {@code combo.}. */
    private static List<Component> infusionLines(List<Component> tooltip) {
        return tooltip.stream().filter(line -> line.getSiblings().stream().anyMatch(sibling -> sibling.getContents() instanceof TranslatableContents t
                && (t.getKey().startsWith("infusion.") || t.getKey().startsWith("combo.")))).toList();
    }

    private static boolean grayedOut(Component line) {
        return TextColor.fromLegacyFormat(ChatFormatting.DARK_GRAY).equals(line.getStyle().getColor()) && line.getStyle().isStrikethrough();
    }

    // ------------------------------------------------------------------------------------------------ l'attaque

    /** Un joueur du combat ({@link StarDevourerTestKit#fighter}), une epee impregnee en main. */
    private static TestPlayer armed(GameTestHelper helper, BlockPos center, String name, Vec3 column) {
        TestPlayer player = fighter(helper, center, name, column);
        player.setItemInHand(InteractionHand.MAIN_HAND, cleaverSword());
        return player;
    }

    private static List<Hit> devours(List<Hit> hits, ServerPlayer player) {
        return hits.stream().filter(hit -> hit.player() == player && hit.kind() == StarDevourer.Strike.DEVOUR).toList();
    }

    /** Le coup vaut DEVOUR_SHARE (35 %) des PV max du joueur. */
    private static boolean fifth(Hit hit) {
        return Math.abs(hit.amount() - DevourerMoves.DEVOUR_SHARE * hit.player().getMaxHealth()) < 0.01f;
    }

    /**
     * Seul un pylone arrete le rayon : un joueur cache derriere le pylone est (entre la gueule et ses yeux) n'est ni frappe ni marque ; un
     * joueur derriere un mur de pierre pose avant l'invocation prend la devoration (35 % de ses PV max) et son epee est marquee.
     */
    @GameTest(template = "empty7", batch = "devourer_devour_cover", timeoutTicks = 120)
    public static void devourRayStoppedByPylonOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        // le mur de pierre, sur la diagonale sud-est, entre la gueule et la colonne (7, 7)
        for (int dx = 4; dx <= 5; dx++) {
            for (int dz = 4; dz <= 5; dz++) {
                for (int dy = 1; dy <= 6; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
        TestPlayer walled = armed(helper, center, "devore_mur", SOUTH_EAST);
        // derriere le pylone est (son emprise : x de 6 a 8, z de 0 a 2), sur la colonne (10, 1)
        TestPlayer hidden = armed(helper, center, "devore_pylone", new Vec3(10, 0, 0.5));
        List<TestPlayer> players = List.of(walled, hidden);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Hit> hits = new ArrayList<>();
        List<UUID> aimed = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(WellLayout.ring(10, 1) == 10 && WellLayout.ring(7, 7) == 10, "deux colonnes d'anneau 10");
            Vec3 maw = devourer.maw();
            Optional<BlockPos> pylon = BossCover.coverOnSight(level, maw, hidden.getEyePosition());
            helper.assertTrue(pylon.isPresent() && level.getBlockState(pylon.get()).is(PikoBlocks.ANCHOR_PYLON.get()),
                    "un pylone est entre la gueule et les yeux du cache : " + pylon);
            helper.assertTrue(BossCover.coverOnSight(level, maw, walled.getEyePosition()).isEmpty(), "rien ne couvre le joueur du mur");
            helper.assertTrue(stoneOnLine(level, maw, walled.getEyePosition()), "le mur de pierre est bien sur la ligne");
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, level.getGameTime(), kind, player.lastHurt));
        });
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> orCleanUp(cleanUp, () -> {
                    helper.assertTrue(devourer.targets().size() == 2, "les deux joueurs sont vises : " + devourer.targets());
                    devourer.moves().devour();
                    aimed.add(devourer.moves().devourTarget());
                }))
                .thenIdle(DevourerMoves.DEVOUR_WARNING + 2)
                .thenExecute(() -> orCleanUp(cleanUp, () -> {
                    devourer.moves().devour();
                    aimed.add(devourer.moves().devourTarget());
                }))
                .thenIdle(DevourerMoves.DEVOUR_WARNING + 2)
                .thenExecute(() -> {
                    cleanUp.run();
                    helper.assertTrue(aimed.contains(walled.getUUID()) && aimed.contains(hidden.getUUID()), "chacun a ete vise une fois : " + aimed);
                    helper.assertTrue(devours(hits, hidden).isEmpty(), "le pylone arrete le rayon : " + devours(hits, hidden));
                    helper.assertFalse(marked(hidden.getMainHandItem()), "l'epee du cache n'est pas marquee");
                    List<Hit> struck = devours(hits, walled);
                    helper.assertTrue(struck.size() == 1 && fifth(struck.get(0)), "le mur de pierre ne protege pas : " + struck);
                    helper.assertTrue(marked(walled.getMainHandItem()) && Devouring.isDevoured(walled.getMainHandItem()), "son epee est devoree");
                })
                .thenSucceed();
    }

    /** Un point du segment, tous les quarts de bloc, est dans de la pierre. */
    private static boolean stoneOnLine(ServerLevel level, Vec3 from, Vec3 to) {
        int steps = (int) Math.ceil(from.distanceTo(to) / 0.25);
        for (int i = 0; i <= steps; i++) {
            if (level.getBlockState(BlockPos.containing(from.lerp(to, (double) i / steps))).is(Blocks.STONE)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Changer d'arme sauve : pendant l'annonce, le joueur passe de son epee impregnee (case 1 de la barre) a une epee sans impregnation (case
     * 2). Au rayon, rien n'est marque, ni l'une ni l'autre ; il prend quand meme 35 % de ses PV max.
     */
    @GameTest(template = "empty7", batch = "devourer_devour_swap", timeoutTicks = 100)
    public static void swappingWeaponSaves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = armed(helper, center, "devore_change", SOUTH_EAST);
        ItemStack infused = player.getInventory().getItem(0);
        ItemStack spare = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM);
        player.getInventory().setItem(1, spare);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Hit> hits = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(player.getInventory().selected == 0 && player.getMainHandItem() == infused, "il tient l'epee impregnee, en case 1");
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            StarDevourer.onStrike = (target, kind) -> hits.add(new Hit(target, level.getGameTime(), kind, target.lastHurt));
        });
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> orCleanUp(cleanUp, () -> {
                    devourer.moves().devour();
                    helper.assertTrue(player.getUUID().equals(devourer.moves().devourTarget()), "il est vise");
                }))
                .thenIdle(5)
                .thenExecute(() -> player.getInventory().selected = 1)
                .thenIdle(DevourerMoves.DEVOUR_WARNING)
                .thenExecute(() -> {
                    cleanUp.run();
                    helper.assertTrue(player.getMainHandItem() == spare, "au rayon, il tient l'epee sans impregnation");
                    helper.assertFalse(marked(spare), "l'epee sans impregnation n'est pas marquee");
                    helper.assertFalse(marked(infused), "l'epee impregnee, en case 1, reste propre");
                    List<Hit> struck = devours(hits, player);
                    helper.assertTrue(struck.size() == 1 && fifth(struck.get(0)), "il prend quand meme DEVOUR_SHARE : " + struck);
                })
                .thenSucceed();
    }

    /**
     * Le tour par tour : avec deux joueurs, les devorations alternent dans l'ordre des UUID. La premiere part tout de suite ; les suivantes
     * viennent 120 ticks apres (premiere et seconde phase), puis 80 en derniere phase. Chacune s'annonce par le geste
     * {@code EVENT_DEVOUR} et frappe 20 ticks plus tard.
     */
    @GameTest(template = "empty7", batch = "devourer_devour_turns", timeoutTicks = 1000)
    public static void devourTakesTurns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(DevourerMoves.every(StarDevourer.Phase.FIRST) == DevourerMoves.DEVOUR_EVERY
                && DevourerMoves.every(StarDevourer.Phase.SECOND) == DevourerMoves.DEVOUR_EVERY
                && DevourerMoves.every(StarDevourer.Phase.LAST) == DevourerMoves.DEVOUR_EVERY_FAST, "120, 120 puis 80");
        helper.assertTrue(DevourerMoves.DEVOUR_EVERY == 120 && DevourerMoves.DEVOUR_EVERY_FAST == 80 && DevourerMoves.DEVOUR_WARNING == 20
                && DevourerMoves.DEVOUR_SHARE == 0.35f && Devouring.DURATION == 200, "les valeurs de la devoration");
        BlockPos center = well(helper);
        List<TestPlayer> players = new ArrayList<>(List.of(armed(helper, center, "devore_tour_a", SOUTH_EAST),
                armed(helper, center, "devore_tour_b", NORTH_WEST)));
        players.sort(Comparator.comparing(TestPlayer::getUUID));
        TestPlayer first = players.get(0), second = players.get(1);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Hit> hits = new ArrayList<>();
        List<Long> starts = new ArrayList<>();
        List<UUID> aimed = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            // seul le rythme de la devoration compte ici : les attaques de la derniere phase sont tenues a l'ecart
            devourer.holdAttacks(StarDevourer.Attack.WAVE, StarDevourer.Attack.SINGULARITY, StarDevourer.Attack.MEMORY);
            StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, level.getGameTime(), kind, player.lastHurt));
            devourer.onGesture(event -> {
                if (event == StarDevourer.EVENT_DEVOUR) {
                    starts.add(level.getGameTime());
                    aimed.add(devourer.moves().devourTarget());
                }
            });
        });
        boolean[] last = {false};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            if (devourer.tickCount == 2) {
                devourer.moves().devour();
            }
            // la deuxieme est partie : la derniere phase commence (30 % des PV)
            if (starts.size() == 2 && !last[0]) {
                last[0] = true;
                devourer.setHealth(devourer.getMaxHealth() * 0.3f);
            }
            if (starts.size() < 4 || level.getGameTime() < starts.get(3) + DevourerMoves.DEVOUR_WARNING + 1) {
                return;
            }
            cleanUp.run();
            helper.assertTrue(starts.size() == 4, "quatre devorations : " + starts);
            helper.assertTrue(aimed.equals(List.of(first.getUUID(), second.getUUID(), first.getUUID(), second.getUUID())),
                    "elles alternent dans l'ordre des UUID : " + aimed);
            helper.assertTrue(starts.get(1) - starts.get(0) == DevourerMoves.DEVOUR_EVERY, "DEVOUR_EVERY ticks en premiere phase : " + starts);
            helper.assertTrue(starts.get(2) - starts.get(1) == DevourerMoves.DEVOUR_EVERY_FAST, "DEVOUR_EVERY_FAST ticks en derniere phase : " + starts);
            helper.assertTrue(starts.get(3) - starts.get(2) == DevourerMoves.DEVOUR_EVERY_FAST, "toujours DEVOUR_EVERY_FAST : " + starts);
            List<Hit> struck = hits.stream().filter(hit -> hit.kind() == StarDevourer.Strike.DEVOUR).toList();
            helper.assertTrue(struck.size() == 4, "quatre frappes : " + struck);
            for (int i = 0; i < 4; i++) {
                Hit hit = struck.get(i);
                helper.assertTrue(hit.player().getUUID().equals(aimed.get(i)), "la frappe " + i + " touche le joueur vise");
                helper.assertTrue(hit.tick() == starts.get(i) + DevourerMoves.DEVOUR_WARNING, "la frappe " + i + " DEVOUR_WARNING ticks apres l'annonce : " + hit.tick());
                helper.assertTrue(fifth(hit), "DEVOUR_SHARE des PV max : " + hit.amount());
            }
            helper.succeed();
        }));
        cleanUpAtTimeout(helper, 1000, cleanUp);
    }

    /** L'epuisement force de {@link #devourWaitsDuringExhaustion} : 100 ticks. */
    private static final int EXHAUST = 100;

    /**
     * Epuise, il ne devore pas : la premiere devoration part (a la main), puis, 10 ticks avant la suivante, il est epuise 100 ticks. Aucune
     * devoration ne commence pendant l'epuisement ; son minuteur attend, et la suivante part ensuite, decalee d'autant de ticks qu'il a ete
     * epuise.
     */
    @GameTest(template = "empty7", batch = "devourer_devour_exhausted", timeoutTicks = 520)
    public static void devourWaitsDuringExhaustion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = armed(helper, center, "devore_epuise", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Long> starts = new ArrayList<>();
        List<Long> startsExhausted = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            devourer.onGesture(event -> {
                if (event == StarDevourer.EVENT_DEVOUR) {
                    starts.add(level.getGameTime());
                    if (devourer.isExhausted()) {
                        startsExhausted.add(level.getGameTime());
                    }
                }
            });
        });
        long[] exhausted = {-1};
        int[] frozen = {0};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            if (devourer.tickCount == 2) {
                devourer.moves().devour();
            }
            if (starts.isEmpty()) {
                return;
            }
            long now = level.getGameTime();
            if (exhausted[0] < 0) {
                if (now == starts.get(0) + DevourerMoves.DEVOUR_EVERY - 10) {
                    devourer.exhaust(EXHAUST);
                    exhausted[0] = now;
                }
                return;
            }
            // le tick du Devoreur qui vient de passer l'a vu epuise : son minuteur n'a pas bouge
            if (devourer.isExhausted()) {
                frozen[0]++;
                helper.assertTrue(starts.size() == 1, "aucune devoration ne commence pendant l'epuisement : " + starts);
                return;
            }
            if (starts.size() < 2) {
                return;
            }
            cleanUp.run();
            helper.assertTrue(starts.size() == 2 && startsExhausted.isEmpty(), "deux devorations, aucune epuise : " + starts + ", " + startsExhausted);
            helper.assertTrue(frozen[0] > 0, "il a ete epuise des ticks du Devoreur : " + frozen[0]);
            helper.assertTrue(starts.get(1) > exhausted[0] + EXHAUST - 1, "la suivante part apres l'epuisement : " + starts + ", epuise au tick " + exhausted[0]);
            helper.assertTrue(starts.get(1) - starts.get(0) == DevourerMoves.DEVOUR_EVERY + frozen[0],
                    "son minuteur a attendu : " + (DevourerMoves.DEVOUR_EVERY + frozen[0]) + " ticks attendus entre les deux, pas " + (starts.get(1) - starts.get(0)));
            helper.succeed();
        }));
        cleanUpAtTimeout(helper, 520, cleanUp);
    }

    /**
     * Au repos, aucune devoration : celle qui s'annonce s'arrete sans frapper, et pendant plus d'un rythme entier (DEVOUR_EVERY ticks), aucune autre
     * ne part, alors que le joueur reste la.
     */
    @GameTest(template = "empty7", batch = "devourer_devour_rest", timeoutTicks = 440)
    public static void devourStopsAtRest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = armed(helper, center, "devore_repos", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Hit> hits = new ArrayList<>();
        List<Long> starts = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            StarDevourer.onStrike = (struck, kind) -> hits.add(new Hit(struck, level.getGameTime(), kind, struck.lastHurt));
            devourer.onGesture(event -> {
                if (event == StarDevourer.EVENT_DEVOUR) {
                    starts.add(level.getGameTime());
                }
            });
        });
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> orCleanUp(cleanUp, () -> {
                    devourer.moves().devour();
                    helper.assertTrue(player.getUUID().equals(devourer.moves().devourTarget()), "la devoration s'annonce sur lui");
                }))
                .thenIdle(5)
                .thenExecute(() -> orCleanUp(cleanUp, () -> {
                    devourer.startRest();
                    helper.assertTrue(devourer.isResting() && !devourer.moves().busy(), "au repos, la devoration en cours s'arrete");
                }))
                .thenIdle(DevourerMoves.DEVOUR_EVERY + 10)
                .thenExecute(() -> {
                    boolean resting = devourer.isResting();
                    cleanUp.run();
                    helper.assertTrue(resting, "toujours au repos : personne ne l'a frappe");
                    helper.assertTrue(starts.size() == 1, "une seule devoration, celle d'avant le repos : " + starts);
                    helper.assertTrue(devours(hits, player).isEmpty(), "aucun rayon ne frappe, ni celui d'avant le repos ni un autre : " + devours(hits, player));
                })
                .thenSucceed();
    }

    /**
     * Un creatif n'est jamais vise : seul le joueur en survie l'est, deux fois de suite, et l'epee du creatif n'est pas marquee. Un joueur
     * qui passe en creatif pendant l'annonce n'est ni frappe ni marque (reverifie au rayon), et sans joueur qui se bat, rien ne part.
     */
    @GameTest(template = "empty7", batch = "devourer_devour_creative", timeoutTicks = 160)
    public static void devourSparesCreative(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer creative = armed(helper, center, "devore_creatif", NORTH_WEST);
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer fighter = armed(helper, center, "devore_survie", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(creative, fighter), devourer);
        List<Hit> hits = new ArrayList<>();
        List<UUID> aimed = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, level.getGameTime(), kind, player.lastHurt));
        });
        Runnable devour = () -> orCleanUp(cleanUp, () -> {
            devourer.moves().devour();
            aimed.add(devourer.moves().devourTarget());
        });
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> orCleanUp(cleanUp, () -> helper.assertTrue(devourer.targets().equals(List.of(fighter)),
                        "seul le joueur en survie est vise : " + devourer.targets())))
                .thenExecute(devour)
                .thenIdle(DevourerMoves.DEVOUR_WARNING + 2)
                .thenExecute(() -> fighter.getMainHandItem().remove(PikoDataComponents.DEVOURED.get()))
                .thenExecute(devour)
                .thenIdle(DevourerMoves.DEVOUR_WARNING + 2)
                .thenExecute(() -> orCleanUp(cleanUp, () -> {
                    helper.assertTrue(devours(hits, fighter).size() == 2 && marked(fighter.getMainHandItem()), "le joueur en survie est frappe deux fois");
                    fighter.getMainHandItem().remove(PikoDataComponents.DEVOURED.get());
                }))
                .thenExecute(devour)
                .thenIdle(5)
                .thenExecute(() -> fighter.setGameMode(GameType.CREATIVE))
                .thenIdle(DevourerMoves.DEVOUR_WARNING)
                .thenExecute(devour)
                .thenExecute(() -> {
                    cleanUp.run();
                    UUID survivor = fighter.getUUID();
                    helper.assertTrue(aimed.subList(0, 3).equals(List.of(survivor, survivor, survivor)), "trois fois le joueur en survie : " + aimed);
                    helper.assertTrue(aimed.get(3) == null, "sans joueur qui se bat, rien ne part : " + aimed);
                    helper.assertTrue(devours(hits, creative).isEmpty() && !marked(creative.getMainHandItem()), "le creatif n'est ni frappe ni marque");
                    helper.assertTrue(devours(hits, fighter).size() == 2, "passe en creatif pendant l'annonce, il n'est pas frappe : " + devours(hits, fighter));
                    helper.assertFalse(marked(fighter.getMainHandItem()), "ni marque");
                    helper.assertFalse(WellErosion.inHorizon(center, fighter.position()), "hors de l'horizon");
                })
                .thenSucceed();
    }
}
