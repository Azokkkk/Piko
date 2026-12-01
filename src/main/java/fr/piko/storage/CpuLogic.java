package fr.piko.storage;

import com.mojang.logging.LogUtils;
import fr.piko.registry.PikoDataComponents;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.storage.craft.JobDispatcher;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * Ce que toute unite de calcul fait de sa tache, quel que soit le bloc : le processeur de fabrication, et plus tard le coeur d'une
 * grappe. Il y en a un par unite ; il porte la tache, le {@linkplain JobDispatcher repartiteur} et le nom donne a l'enclume, et il
 * sait la faire avancer, l'arreter, la verser au stockage, la sauvegarder et la suivre dans l'objet quand le bloc est casse.
 * <p>
 * Le bloc garde ce qui lui est propre (ses motifs, sa priorite, son assembleur, son energie) et delegue le reste ici. Les cles du NBT
 * ({@code "job"} et {@code "CustomName"}) sont celles des mondes existants. Reserve au fil principal du serveur.
 */
public final class CpuLogic {
    /** Ticks entre deux passages de l'unite de calcul : jusqu'a P operations lancees par passage. */
    public static final int DISPATCH_TICKS = 5;
    /** Ticks entre deux essais de restitution : une tache arretee verse sa memoire au reseau quand il a de la place. */
    public static final int RESTITUTION_TICKS = 20;
    private static final Logger LOGGER = LogUtils.getLogger();

    private final BlockEntity owner;
    private final CraftingCpu cpu;
    private final JobDispatcher dispatcher = new JobDispatcher();
    @Nullable
    private CraftingJob job;
    /** Le nom donne a l'objet a l'enclume : c'est celui de l'unite de calcul dans les ecrans, et il suit le butin. */
    @Nullable
    private Component customName;

    /**
     * @param owner le bloc : il donne le monde, la position et {@code setChanged}
     * @param cpu   l'unite enregistree dans {@link CraftingJobs} : le meme objet que celui qui s'inscrit et se retire par {@link #register}
     */
    public CpuLogic(BlockEntity owner, CraftingCpu cpu) {
        this.owner = owner;
        this.cpu = cpu;
    }

    /** La tache en cours, y compris une tache de restitution ; {@code null} si l'unite n'en a pas. */
    @Nullable
    public CraftingJob job() {
        return job;
    }

    /** Confie une tache neuve a l'unite. */
    public void start(CraftingJob job) {
        setJob(job);
        owner.setChanged();
    }

    /** Toute tache qui commence ou s'arrete fait oublier au repartiteur ce qu'il avait retenu de la precedente. */
    private void setJob(@Nullable CraftingJob next) {
        job = next;
        dispatcher.forget();
    }

    /**
     * Arrete la tache et verse tout de suite sa memoire au stockage. Ce qui n'y entre pas reste dans la tache, en restitution
     * (voir {@link #tick}). Ce qu'un executant doit encore rendre n'est plus attendu : il ira au stockage.
     */
    public void cancel(@Nullable ServerPlayer by) {
        CraftingJob current = job;
        if (current == null) {
            return;
        }
        boolean wasRunning = current.state() != CraftingJob.State.RESTITUTION;
        current.stop();
        dispatcher.forget();
        Level level = owner.getLevel();
        if (level != null) {
            if (wasRunning) {
                notifyCancelled(level, current, by);
            }
            restitute(level, current);
        }
        owner.setChanged();
    }

    /** Le reseau a rendu quelque chose a la tache : on sauvegarde, sinon un objet sorti du stockage pourrait ne pas etre dans la tache. */
    public void memoryChanged() {
        owner.setChanged();
    }

    /**
     * Un tick serveur de l'unite. Dans l'ordre :
     * <ol>
     * <li>tache en restitution : toutes les {@value #RESTITUTION_TICKS} ticks, sa memoire est versee au stockage ;</li>
     * <li>sinon toutes les {@value #DISPATCH_TICKS} ticks, un passage : reseau hors ligne, la tache attend ; tache finie, elle se
     * termine ; {@code pause} non nulle, la tache attend pour cette raison (rien ne part) ; sinon jusqu'a {@code maxOps}
     * operations partent chez les executants du reseau.</li>
     * </ol>
     *
     * @param pause pourquoi l'unite ne peut pas lancer d'operation (le coeur sans energie...), ou {@code null}
     * @return le nombre d'operations lancees, 0 hors des ticks de repartition
     */
    public int tick(ServerLevel level, int maxOps, @Nullable Component pause) {
        CraftingJob current = job;
        if (current == null) {
            return 0;
        }
        long time = level.getGameTime();
        if (current.state() == CraftingJob.State.RESTITUTION) {
            if (time % RESTITUTION_TICKS == 0) {
                restitute(level, current);
            }
            return 0;
        }
        if (time % DISPATCH_TICKS != 0) {
            return 0;
        }
        int launched = runJob(level, current, maxOps, pause);
        // le passage change la tache (memoire, etapes, attendus) : on marque le bloc a chaque fois
        owner.setChanged();
        return launched;
    }

    /** Un passage de l'unite de calcul : termine la tache, ou lance jusqu'a {@code maxOps} operations chez les executants du reseau. */
    private int runJob(Level level, CraftingJob current, int maxOps, @Nullable Component pause) {
        StorageNetwork network = StorageNetworkManager.find(level, owner.getBlockPos());
        if (network == null || !network.isActive()) {
            current.waiting(Component.translatable("gui.piko.craft.reason.offline"));
            return 0;
        }
        if (current.finished()) {
            finish(level, network, current);
            return 0;
        }
        if (pause != null) {
            current.waiting(pause);
            return 0;
        }
        return dispatcher.dispatch(level, network, current, maxOps);
    }

    /**
     * Fin de tache : toute la memoire va au stockage sans passer par les taches. Si une partie n'y entre pas, elle reste
     * dans la memoire et la tache passe en restitution ; sinon l'unite est libre. Dans les deux cas le lanceur est prevenu.
     * Une sortie secondaire encore attendue (une sortie « a chance » qui ne tombe pas) est oubliee, avec une seule ligne de journal
     * par tache : ce qui revient ensuite n'est plus intercepte et va au stockage.
     */
    private void finish(Level level, StorageNetwork network, CraftingJob finished) {
        Map<CraftKey, Long> abandoned = finished.dropAwaited();
        if (!abandoned.isEmpty()) {
            LOGGER.info("Tache de fabrication de {} terminee sans attendre davantage : {} ira au stockage si cela revient", finished.target().name().getString(),
                    abandoned.entrySet().stream().map(entry -> entry.getValue() + " " + entry.getKey().name().getString()).toList());
        }
        pour(network, finished.memory());
        if (finished.memory().isEmpty()) {
            setJob(null);
        } else {
            finished.stop();
            dispatcher.forget();
        }
        notifyDone(level, finished);
    }

    /**
     * Verse la memoire dans le stockage, sans passer par les taches ; ce qui n'y entre pas reste dans la memoire (par cle :
     * le stockage peut etre plein pour l'une et pas pour l'autre). Renvoie vrai si quelque chose est entre.
     */
    private static boolean pour(StorageNetwork network, CraftingMemory memory) {
        boolean moved = false;
        for (Map.Entry<CraftKey, Long> entry : new LinkedHashMap<>(memory.view()).entrySet()) {
            CraftKey key = entry.getKey();
            long left = entry.getValue();
            while (left > 0) {
                int chunk = (int) Math.min(left, Integer.MAX_VALUE);
                int stored = switch (key) {
                    case CraftKey.ItemKey item -> chunk - network.insertToStorage(item.stack().stack().copyWithCount(chunk), false).getCount();
                    case CraftKey.FluidKey fluid -> network.insertFluidToStorage(fluid.template().copyWithAmount(chunk), false);
                    case CraftKey.ChemicalKey chemical -> (int) network.insertChemicalToStorage(chemical.id(), chunk, false);
                };
                memory.take(key, stored);
                left -= stored;
                moved |= stored > 0;
                if (stored < chunk) {
                    break; // le stockage est plein pour cette cle
                }
            }
        }
        return moved;
    }

    /** Un essai de restitution : verse la memoire de la tache arretee si le reseau est actif ; une fois vide, l'unite est libre. */
    private void restitute(Level level, CraftingJob stopped) {
        StorageNetwork network = StorageNetworkManager.find(level, owner.getBlockPos());
        if (network == null || !network.isActive()) {
            return;
        }
        boolean moved = pour(network, stopped.memory());
        if (stopped.memory().isEmpty() && job == stopped) {
            setJob(null);
            moved = true;
        }
        if (moved) {
            owner.setChanged();
        }
    }

    /** Le joueur qui a lance la tache, s'il est en ligne. */
    @Nullable
    private static ServerPlayer launcherOf(Level level, CraftingJob job) {
        MinecraftServer server = level.getServer();
        UUID launcher = job.launcher();
        if (server == null || launcher == null || job.target() == null) {
            return null;
        }
        return server.getPlayerList().getPlayer(launcher);
    }

    private static void notifyDone(Level level, CraftingJob job) {
        ServerPlayer player = launcherOf(level, job);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("message.piko.craft.done", job.target().messageAmount(job.amount()), job.target().name()));
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.5f, 1.5f);
        }
    }

    private static void notifyCancelled(Level level, CraftingJob job, @Nullable ServerPlayer by) {
        ServerPlayer player = launcherOf(level, job);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("message.piko.craft.cancelled", job.target().messageAmount(job.amount()), job.target().name(),
                    by == null ? Component.literal("?") : by.getName()));
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.5f, 1f);
        }
    }

    /** L'unite s'inscrit dans le registre des unites chargees : le reseau y cherche les taches qui attendent ce qui entre dans le stockage. */
    public void register() {
        Level level = owner.getLevel();
        if (level != null && !level.isClientSide) {
            CraftingJobs.register(level, cpu);
        }
    }

    /**
     * Le registre retient l'unite, donc son monde : on la retire des deux facons dont elle quitte le jeu ({@code setRemoved} et
     * {@code onChunkUnloaded}). Cote serveur seulement : le registre est celui du fil serveur, et meme une lecture y ecrit (la
     * table faible purge ses entrees mortes).
     */
    public void unregister() {
        Level level = owner.getLevel();
        if (level != null && !level.isClientSide) {
            CraftingJobs.unregister(level, cpu);
        }
    }

    /**
     * Un joueur va casser le bloc (appele cote serveur, avant le retrait). Le butin est calcule apres : tout ce qui est verse ici
     * doit donc etre sorti du bloc avant, sans quoi il serait compte deux fois.
     * <ol>
     * <li>L'unite quitte le registre : plus rien ne l'interceptera.</li>
     * <li>La memoire de la tache est versee dans le stockage, puis {@code alsoPour} verse ce que le bloc garde d'autre (le processeur
     * y passe la file et le tampon de son assembleur, le coeur rien) ; le tampon passe par l'interception, une tache d'une autre
     * unite qui attend ces resultats les recoit.</li>
     * <li>Si une tache tournait, son lanceur en est prevenu, comme a l'annulation.</li>
     * <li>S'il reste de la memoire et que le butin ne tombera pas (creatif, sans le bon outil, ou regle {@code doTileDrops}
     * coupee), l'objet du bloc tombe ici, avec l'energie et la memoire, comme une boite de Shulker ; la tache est alors
     * retiree du bloc. Sinon le butin emporte la memoire, et la tache reste en place pour qu'il la lise.</li>
     * </ol>
     *
     * @param alsoPour appele avec le reseau quand il est actif, apres le versement de la memoire
     */
    public void beforePlayerBreak(Player player, BlockState state, Consumer<StorageNetwork> alsoPour) {
        Level level = owner.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        BlockPos pos = owner.getBlockPos();
        CraftingJobs.unregister(level, cpu);
        CraftingJob stopped = job != null && job.state() != CraftingJob.State.RESTITUTION ? job : null;
        StorageNetwork network = StorageNetworkManager.find(level, pos);
        if (network != null && network.isActive()) {
            if (job != null) {
                pour(network, job.memory());
            }
            alsoPour.accept(network);
        }
        if (stopped != null) {
            notifyCancelled(level, stopped, player instanceof ServerPlayer by ? by : null);
        }
        if (job == null) {
            return;
        }
        if (job.memory().isEmpty()) {
            setJob(null);
        } else if (player.isCreative() || !state.canHarvestBlock(level, pos, player)
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            dropWithMemory(level, pos);
        }
        owner.setChanged();
    }

    /**
     * La memoire de la tache suit le butin ({@link PikoDataComponents#CRAFTING_MEMORY}), calcule avant le retrait du bloc par toutes
     * les casses sauf celle d'un joueur, qui l'a deja versee ou emportee (voir {@link #beforePlayerBreak}). Sauf si la regle
     * {@code doTileDrops} est coupee : le butin ne tombe alors pas (explosion, cle a molette, {@code destroyBlock}, machine d'un
     * autre mod), et la memoire serait perdue. Le bloc fait alors tomber l'objet lui-meme, avec la memoire. Regle active, le butin
     * l'a deja : un second objet la dupliquerait. La casse d'un joueur a deja retire la tache, rien ne tombe deux fois.
     * <p>
     * Le bloc l'appelle depuis {@code dropContents}.
     */
    public void dropLeftMemory(Level level, BlockPos pos) {
        if (job != null && !job.memory().isEmpty() && !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            dropWithMemory(level, pos);
        }
    }

    /** Fait tomber l'objet du bloc avec l'energie et la memoire de la tache, puis retire la tache du bloc : l'objet la porte seul. */
    private void dropWithMemory(Level level, BlockPos pos) {
        ItemStack drop = new ItemStack(owner.getBlockState().getBlock());
        drop.applyComponents(owner.collectComponents());
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), drop);
        setJob(null);
    }

    /** Le nom donne a l'enclume, ou {@code null} : l'unite s'appelle alors par sa position ou son numero. */
    @Nullable
    public Component customName() {
        return customName;
    }

    public void setCustomName(@Nullable Component name) {
        this.customName = name;
        owner.setChanged();
    }

    /** Le nom et la memoire suivent l'objet du bloc (composants de donnees) ; a appeler depuis {@code collectImplicitComponents}. */
    public void collectComponents(DataComponentMap.Builder builder) {
        builder.set(DataComponents.CUSTOM_NAME, customName);
        if (job != null && !job.memory().isEmpty()) {
            builder.set(PikoDataComponents.CRAFTING_MEMORY.get(), job.memory().contents());
        }
    }

    /**
     * Un objet qui porte de la memoire la rend a ce reseau : la tache de restitution la verse des qu'il y a de la place. A appeler
     * depuis {@code applyImplicitComponents}, avec le nom et la memoire de l'objet.
     */
    public void applyComponents(@Nullable Component name, @Nullable CraftingMemory.Contents memory) {
        customName = name;
        if (memory == null || memory.entries().isEmpty()) {
            return;
        }
        if (job == null) {
            setJob(CraftingJob.restitution(CraftingMemory.of(memory), UUID.randomUUID()));
        } else {
            // une tache deja la : la memoire du bloc s'y ajoute, rien ne se perd
            memory.entries().forEach(entry -> job.memory().add(entry.key(), entry.amount()));
        }
    }

    /** La memoire est dans le composant : la tache et le nom ne doivent pas suivre l'objet une seconde fois par le NBT du bloc. */
    public static void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("job");
        tag.remove("CustomName");
    }

    /** Ecrit le nom et la tache, sous les cles {@code "CustomName"} et {@code "job"} ; une tache qui ne s'encode pas n'est jamais abandonnee. */
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (customName != null) {
            tag.putString("CustomName", Component.Serializer.toJson(customName, registries));
        }
        if (job != null) {
            RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
            BlockPos pos = owner.getBlockPos();
            // une tache qui ne s'encode pas n'est jamais abandonnee : sa memoire s'ecrit seule, en restitution
            Tag encoded = CraftingJob.encodeOrRestitution(ops, job, message -> LOGGER.error("Unite de calcul de {} : {}", pos, message));
            if (encoded != null) {
                tag.put("job", encoded);
            } else {
                LOGGER.error("La memoire de la tache de fabrication de {} n'est pas sauvegardee et sera perdue au prochain chargement : {}",
                        pos, job.memory().view());
            }
        }
    }

    /** Relit le nom et la tache ; une tache qui ne se lit pas en entier ne perd jamais sa memoire ({@link CraftingJob#decodeOrRestitution}). */
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        customName = tag.contains("CustomName", Tag.TAG_STRING) ? parseCustomName(tag.getString("CustomName"), registries) : null;
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        Tag saved = tag.get("job");
        setJob(saved == null ? null : CraftingJob.decodeOrRestitution(ops, saved, LOGGER::error));
        if (saved != null && job == null) {
            LOGGER.error("La tache de fabrication de {} est perdue : meme sa memoire ne se lit pas", owner.getBlockPos());
        }
    }

    // un nom illisible (ecrit a la main, mod absent) est ignore plutot que de casser le chargement du bloc
    @Nullable
    private static Component parseCustomName(String json, HolderLookup.Provider registries) {
        try {
            return Component.Serializer.fromJson(json, registries);
        } catch (Exception e) {
            LOGGER.warn("Nom d'unite de calcul illisible, il est ignore : {}", json, e);
            return null;
        }
    }
}
