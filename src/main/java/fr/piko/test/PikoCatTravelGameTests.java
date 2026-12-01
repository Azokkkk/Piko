package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.pikocat.PikoCat;
import fr.piko.pikocat.PikoCatCommand;
import fr.piko.pikocat.PikoCatJobs;
import fr.piko.pikocat.PikoCatRecall;
import fr.piko.pikocat.PikoCatRecord;
import fr.piko.pikocat.PikoCatRegistry;
import fr.piko.pikocat.PikoCatService;
import fr.piko.pikocat.PikoCatState;
import fr.piko.pikocat.PikoCatUpgrades;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * PikoCat, jamais separes : poche, voyage, rappel et doublons. Un GameTest ne sait pas decharger un chunk : on couvre le
 * chat loin mais charge, le chunk charge sans le chat, et l'attente du ticket ; le vrai rappel depuis un chunk decharge se
 * verifie en jeu.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PikoCatTravelGameTests {
    static final BlockPos FEET = new BlockPos(1, 1, 1);
    /** Plus de 48 blocs au-dessus du maitre : assez loin pour un rappel, sans deborder chez les tests voisins. */
    private static final BlockPos FAR = new BlockPos(1, 101, 1);

    /** Le maitre (UUID tire au hasard : le registre est partage), debout sur une dalle de pierre. */
    static ServerPlayer owner(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        stand(helper, player, FEET);
        return player;
    }

    static void stand(GameTestHelper helper, ServerPlayer player, BlockPos feet) {
        helper.setBlock(feet.below(), Blocks.STONE);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(feet));
        player.moveTo(at.x, at.y, at.z);
    }

    /** Un PikoCat a ce maitre, inscrit au registre ; sans IA, il reste ou on le pose (meme en l'air). */
    static PikoCat cat(GameTestHelper helper, ServerPlayer owner, BlockPos pos) {
        PikoCat cat = helper.spawn(PikoEntities.PIKOCAT.get(), pos);
        cat.setNoAi(true);
        cat.tame(owner);
        PikoCatService.register(cat, owner.getUUID());
        return cat;
    }

    static PikoCatRegistry registry(GameTestHelper helper) {
        return PikoCatRegistry.get(helper.getLevel().getServer());
    }

    static PikoCatRecord recordOf(GameTestHelper helper, ServerPlayer owner) {
        return registry(helper).get(owner.getUUID()).orElse(null);
    }

    private static PikoCatRecord worldRecord(GameTestHelper helper, UUID catId, ResourceKey<net.minecraft.world.level.Level> dimension) {
        return new PikoCatRecord(catId, "Fantome", PikoCatState.WORLD, dimension, helper.absolutePos(FAR), false, null, PikoCatJobs.COMPANION,
                new CompoundTag());
    }

    static PikoCat loaded(GameTestHelper helper, UUID id) {
        return helper.getLevel().getEntity(id) instanceof PikoCat cat && !cat.isRemoved() ? cat : null;
    }

    static boolean near(GameTestHelper helper, UUID id, ServerPlayer owner) {
        PikoCat cat = loaded(helper, id);
        return cat != null && cat.distanceTo(owner) < 3;
    }

    /** Un PikoCat d'UUID choisi, a ce maitre, qu'on fait entrer dans le monde. */
    private static PikoCat join(GameTestHelper helper, ServerPlayer owner, UUID id) {
        PikoCat cat = PikoEntities.PIKOCAT.get().create(helper.getLevel());
        helper.assertTrue(cat != null, "le PikoCat se cree");
        cat.setUUID(id);
        cat.tame(owner);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(FEET));
        cat.moveTo(at.x, at.y, at.z);
        helper.getLevel().addFreshEntity(cat);
        return cat;
    }

    /** En poche puis dehors : le meme chat (UUID, PV, ameliorations, couleur, nom), et la fiche suit. */
    @GameTest(template = "empty")
    public static void pocketAndReleaseKeepCat(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_poche");
        PikoCat cat = cat(helper, owner, FEET);
        cat.setUpgrades(PikoCatUpgrades.EMPTY.with(PikoCatUpgrades.Slot.CLAWS, 2));
        cat.setColor(DyeColor.GREEN);
        cat.setHealth(12);
        cat.setCustomName(Component.literal("Pixel"));
        UUID id = cat.getUUID();
        helper.assertTrue(PikoCatService.store(cat, PikoCatState.POCKET), "le chat entre en poche");
        PikoCatRecord pocket = recordOf(helper, owner);
        helper.assertTrue(cat.isRemoved() && pocket != null && pocket.state() == PikoCatState.POCKET && pocket.stored() != null,
                "retire du monde, fiche en poche, pas " + pocket);
        PikoCat back = PikoCatService.release(owner);
        helper.assertTrue(back != null && back.getUUID().equals(id), "le meme chat ressort");
        helper.assertTrue(back.getHealth() == 12 && back.upgrades().claws() == 2 && back.color() == DyeColor.GREEN
                && back.getName().getString().equals("Pixel"), "a l'identique, pas " + back.getHealth() + " " + back.upgrades() + " " + back.color());
        PikoCatRecord world = recordOf(helper, owner);
        helper.assertTrue(world.state() == PikoCatState.WORLD && world.stored() == null, "la fiche repasse dans le monde, pas " + world);
        helper.succeed();
    }

    /** Le sachet ramene un chat loin (mais charge) aux pieds de son maitre. */
    @GameTest(template = "empty")
    public static void recallBringsFarCat(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_rappel");
        UUID id = cat(helper, owner, FAR).getUUID();
        PikoCatRecall.request(owner);
        helper.succeedWhen(() -> helper.assertTrue(near(helper, id, owner), "le chat est revenu pres du maitre"));
    }

    /** Chunk charge mais chat absent : l'attente se termine, la fiche est gardee (l'admin peut l'oublier). */
    @GameTest(template = "empty")
    public static void recallMissingCatKeepsRecord(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_absent");
        registry(helper).put(owner.getUUID(), worldRecord(helper, UUID.randomUUID(), helper.getLevel().dimension()));
        PikoCatRecall.request(owner);
        helper.assertTrue(PikoCatRecall.pending(owner.getUUID()), "on attend les entites du chunk");
        helper.succeedWhen(() -> {
            helper.assertTrue(!PikoCatRecall.pending(owner.getUUID()), "l'attente est finie");
            helper.assertTrue(recordOf(helper, owner) != null, "la fiche est gardee");
        });
    }

    /** Un chat assis n'est pas rappele tout seul. */
    @GameTest(template = "empty")
    public static void sittingCatIsNotAutoRecalled(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_assis");
        PikoCat cat = cat(helper, owner, FAR);
        cat.setOrderedToSit(true);
        Vec3 before = cat.position();
        PikoCatRecall.check(owner);
        helper.assertTrue(!PikoCatRecall.pending(owner.getUUID()), "pas d'attente");
        helper.assertTrue(!cat.isRemoved() && cat.position().equals(before), "le chat n'a pas bouge");
        cat.discard();
        helper.succeed();
    }

    /** Le chat qui suit entre en poche a la deconnexion et ressort a la connexion. */
    @GameTest(template = "empty")
    public static void followingCatPocketedOnLogout(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_depart");
        PikoCat cat = cat(helper, owner, FEET.above(5));
        UUID id = cat.getUUID();
        PikoCatService.onLogout(owner);
        PikoCatRecord record = recordOf(helper, owner);
        helper.assertTrue(cat.isRemoved() && record.state() == PikoCatState.POCKET, "en poche a la deconnexion, pas " + record.state());
        PikoCatService.onLogin(owner);
        helper.assertTrue(near(helper, id, owner), "il ressort pres du maitre a la connexion");
        helper.succeed();
    }

    /** Un double charge alors que la fiche le dit en poche (plantage) n'entre pas dans le monde. */
    @GameTest(template = "empty")
    public static void duplicateRefused(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_double");
        UUID id = UUID.randomUUID();
        registry(helper).put(owner.getUUID(), worldRecord(helper, id, helper.getLevel().dimension()).stored(PikoCatState.POCKET, new CompoundTag()));
        join(helper, owner, id);
        helper.assertTrue(helper.getLevel().getEntity(id) == null, "le double est refuse");
        helper.succeed();
    }

    /** Un PikoCat que la fiche ne designe pas redevient sans maitre, assis. */
    @GameTest(template = "empty")
    public static void strayCopyBecomesOwnerless(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_errant");
        UUID real = UUID.randomUUID();
        registry(helper).put(owner.getUUID(), worldRecord(helper, real, helper.getLevel().dimension()));
        PikoCat stray = join(helper, owner, UUID.randomUUID());
        helper.assertTrue(loaded(helper, stray.getUUID()) != null, "l'errant est dans le monde");
        helper.assertTrue(stray.getOwnerUUID() == null && !stray.isTame() && stray.isOrderedToSit(), "sans maitre et assis");
        helper.assertTrue(recordOf(helper, owner).catId().equals(real), "la fiche designe toujours le vrai chat");
        helper.succeed();
    }

    /** Tombe dans le vide : il revient aupres de son maitre. */
    @GameTest(template = "empty")
    public static void voidSendsCatToOwner(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_vide");
        PikoCat cat = cat(helper, owner, FAR);
        UUID id = cat.getUUID();
        PikoCatService.rescueFromVoid(cat, owner);
        helper.assertTrue(near(helper, id, owner), "il revient pres du maitre");
        helper.succeed();
    }

    /** Maitre emmure : pas de place, le chat reste en poche (on reessaiera plus tard). */
    @GameTest(template = "empty5")
    public static void noRoomKeepsCatInPocket(GameTestHelper helper) {
        ServerPlayer owner = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "pc_emmure"));
        PikoCat cat = cat(helper, owner, new BlockPos(2, 4, 2));
        helper.assertTrue(PikoCatService.store(cat, PikoCatState.POCKET), "en poche");
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 4, 2, 4)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        owner.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1, 2.5));
        owner.moveTo(at.x, at.y, at.z);
        helper.assertTrue(PikoCatService.release(owner) == null, "pas de place pour sortir");
        helper.assertTrue(recordOf(helper, owner).state() == PikoCatState.POCKET, "la fiche reste en poche");
        helper.succeed();
    }

    /** Fiche dans une dimension absente (datapack retire) : pas de plantage, fiche gardee, pas d'attente. */
    @GameTest(template = "empty")
    public static void missingDimensionIsNotACrash(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_ailleurs");
        registry(helper).put(owner.getUUID(), worldRecord(helper, UUID.randomUUID(), ResourceKey.create(Registries.DIMENSION, Piko.id("absent"))));
        PikoCatRecall.request(owner);
        helper.assertTrue(recordOf(helper, owner) != null && !PikoCatRecall.pending(owner.getUUID()), "fiche gardee, pas d'attente");
        helper.succeed();
    }

    /** Maitre mort et reapparu (nouvelle entite, meme UUID) : il retrouve son chat. */
    @GameTest(template = "empty")
    public static void respawnedOwnerGetsCatBack(GameTestHelper helper) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "pc_revenant");
        ServerPlayer first = FakePlayerFactory.get(helper.getLevel(), profile);
        stand(helper, first, FEET);
        PikoCat cat = cat(helper, first, FEET);
        UUID id = cat.getUUID();
        helper.assertTrue(PikoCatService.store(cat, PikoCatState.POCKET), "en poche");
        ServerPlayer second = new FakePlayer(helper.getLevel(), profile);
        stand(helper, second, FEET);
        PikoCatRecall.check(second);
        helper.assertTrue(near(helper, id, second), "le chat sort pres du maitre reapparu");
        helper.succeed();
    }

    /** Accroupi, on secoue le sachet : le chat accourt (meme assis), rien n'est consomme, et il faut attendre avant de recommencer. */
    @GameTest(template = "empty")
    public static void kibbleCallsWhenSneaking(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_sachet");
        owner.setShiftKeyDown(true);
        PikoCat cat = cat(helper, owner, FAR);
        cat.setOrderedToSit(true);
        UUID id = cat.getUUID();
        ItemStack kibble = new ItemStack(PikoItems.STELLAR_KIBBLE.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, kibble);
        kibble.use(helper.getLevel(), owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(owner.getCooldowns().isOnCooldown(PikoItems.STELLAR_KIBBLE.get()), "le sachet est en attente");
        helper.assertTrue(owner.getMainHandItem().getCount() == 1, "rien n'est consomme");
        helper.succeedWhen(() -> helper.assertTrue(near(helper, id, owner), "le chat accourt"));
    }

    // ------------------------------------------------------------------------------------------- revue finale

    /**
     * Un plantage ne perd jamais le chat. La poche est ecrite sur le disque des qu'il quitte le monde : son chunk peut etre
     * sauve sans lui juste apres. A la sortie, le disque garde la copie de poche (meme quand un autre maitre fait ecrire le
     * registre) jusqu'a la sauvegarde du monde, qui ecrit aussi son chunk.
     */
    @GameTest(template = "empty")
    public static void registryOnDiskNeverLosesCat(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerPlayer owner = owner(helper, "Disque");
        PikoCat cat = cat(helper, owner, FEET.east());
        helper.assertTrue(PikoCatService.store(cat, PikoCatState.POCKET), "le chat part en poche");
        helper.assertTrue(onDisk(helper, owner) == PikoCatState.POCKET, "la poche est sur le disque : " + onDisk(helper, owner));
        helper.assertTrue(PikoCatService.release(owner) != null, "il ressort");
        registry(helper).flush(server); // un autre maitre range son chat
        helper.assertTrue(onDisk(helper, owner) == PikoCatState.POCKET, "le disque garde la poche : " + onDisk(helper, owner));
        server.overworld().getDataStorage().save();
        helper.assertTrue(onDisk(helper, owner) == PikoCatState.WORLD, "la sauvegarde du monde ecrit la sortie : " + onDisk(helper, owner));
        helper.succeed();
    }

    /** L'etat de la fiche de ce maitre telle que le fichier du registre la garde, ou null. */
    private static PikoCatState onDisk(GameTestHelper helper, ServerPlayer owner) {
        var server = helper.getLevel().getServer();
        IOUtilities.waitUntilIOWorkerComplete();
        try {
            CompoundTag tag = NbtIo.readCompressed(PikoCatRegistry.file(server), NbtAccounter.unlimitedHeap());
            return PikoCatRegistry.load(tag.getCompound("data"), server.registryAccess()).get(owner.getUUID()).map(PikoCatRecord::state)
                    .orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    /** Le chunk se decharge : la derniere position du chat va dans sa fiche (crochet appele avant le retrait). */
    @GameTest(template = "empty")
    public static void unloadTracksPosition(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "Dechargement");
        PikoCat cat = cat(helper, owner, FEET.east());
        BlockPos moved = helper.absolutePos(FEET.east().above());
        cat.moveTo(Vec3.atBottomCenterOf(moved));
        cat.onRemovedFromLevel();
        helper.assertTrue(moved.equals(recordOf(helper, owner).pos()), "la fiche suit le chat : " + recordOf(helper, owner).pos());
        helper.succeed();
    }

    /** Sur un tapis, le chat trouve sa place : il ressort pose dessus. */
    @GameTest(template = "empty5")
    public static void releaseOnCarpet(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "Tapis");
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.WHITE_CARPET);
            }
        }
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(2, 1, 2))).add(0, 1 / 16.0, 0);
        owner.moveTo(at.x, at.y, at.z);
        PikoCat cat = cat(helper, owner, new BlockPos(2, 2, 3));
        helper.assertTrue(PikoCatService.store(cat, PikoCatState.POCKET), "le chat part en poche");
        PikoCat out = PikoCatService.release(owner);
        helper.assertTrue(out != null, "il ressort sur le tapis");
        helper.assertTrue(Math.abs(out.getY() - at.y) < 0.01, "pose sur le tapis : " + out.getY() + " au lieu de " + at.y);
        helper.succeed();
    }

    /** /pikocat oublier garde la fiche d'un chat en poche ou sur l'epaule : il n'est pas perdu, rien n'est detruit. */
    @GameTest(template = "empty")
    public static void forgetKeepsStoredCat(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_oubli_poche");
        PikoCat cat = cat(helper, owner, FEET.east());
        helper.assertTrue(PikoCatService.store(cat, PikoCatState.POCKET), "le chat part en poche");
        int forgotten = PikoCatCommand.forget(helper.getLevel().getServer().createCommandSourceStack(), List.of(owner.getGameProfile()));
        helper.assertTrue(forgotten == 0, "rien n'est oublie, pas " + forgotten);
        PikoCatRecord record = recordOf(helper, owner);
        helper.assertTrue(record != null && record.state() == PikoCatState.POCKET && record.stored() != null, "la poche est gardee : " + record);
        helper.succeed();
    }

    /** /pikocat oublier arrete aussi le rappel en cours : on ne cherche plus un chat dont la fiche est liberee. */
    @GameTest(template = "empty")
    public static void forgetStopsRecall(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_oubli_rappel");
        registry(helper).put(owner.getUUID(), worldRecord(helper, UUID.randomUUID(), helper.getLevel().dimension()));
        PikoCatRecall.request(owner);
        helper.assertTrue(PikoCatRecall.pending(owner.getUUID()), "un rappel attend");
        int forgotten = PikoCatCommand.forget(helper.getLevel().getServer().createCommandSourceStack(), List.of(owner.getGameProfile()));
        helper.assertTrue(forgotten == 1, "la fiche est liberee, pas " + forgotten);
        helper.assertTrue(!PikoCatRecall.pending(owner.getUUID()), "le rappel est arrete");
        helper.succeed();
    }
}
