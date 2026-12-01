package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.Pattern;
import fr.piko.storage.craft.ClusterScan;
import fr.piko.storage.craft.CpuNames;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : une ligne par unite de calcul du reseau, libre ou non, pour l'ecran des taches. Les listes sont bornees
 * ({@link #MAX_JOBS} unites, {@link #MAX_AMOUNTS} entrees par liste) : les constructeurs coupent ce qui depasse, l'envoi ne
 * leve jamais d'erreur.
 */
public record CraftJobsPayload(int containerId, List<Job> jobs) implements CustomPacketPayload {
    public static final int MAX_JOBS = 64;
    public static final int MAX_AMOUNTS = 27;

    /** Valeurs de {@link Job#state()}. */
    public static final int STATE_IDLE = 0;
    public static final int STATE_RUNNING = 1;
    public static final int STATE_WAITING = 2;
    public static final int STATE_RESTITUTION = 3;
    /** La tache n'a plus rien a lancer et attend des retours des executants : {@code reason} dit quoi (« 4 × Poudre de fer »). */
    public static final int STATE_AWAITING = 4;

    /** Une quantite de ressource : des objets, ou des mB pour un liquide ({@code key} dit lequel des deux). */
    public record Amount(CraftKey key, long amount) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Amount> STREAM_CODEC = StreamCodec.composite(
                CraftKey.STREAM_CODEC, Amount::key,
                ByteBufCodecs.VAR_LONG, Amount::amount,
                Amount::new);
    }

    /**
     * Une unite de calcul et sa tache. Sans tache ({@code state} = {@link #STATE_IDLE}) tout est a 0 ou vide, sauf ce qui decrit l'unite
     * ({@code capacity}, {@code coprocessors}, {@code health}).
     *
     * @param capacity     memoire que l'unite offre aux taches ; 0 si sa grappe n'est pas formee ; jamais negative
     * @param used         memoire que la tache occupe en ce moment (toutes les ressources de sa memoire, pas seulement les {@value #MAX_AMOUNTS}
     *                     que {@code memory} porte) ; jamais negative ; 0 sans tache
     * @param coprocessors ceux de sa grappe, de 0 a {@value ClusterScan#MAX_BLOCKS} (0 pour un processeur)
     * @param health       le numero d'un {@link CpuSelection.Health} (un numero inconnu : en regle)
     * @param state        un des {@code STATE_*} ; une valeur hors de [0, {@value #STATE_AWAITING}] (paquet forge) est ramenee dans ces bornes
     * @param reason       pourquoi la tache attend, ou ce qu'elle attend en retour ({@link #STATE_AWAITING}) ; vide sinon
     * @param product      ce que la tache fabrique ; vide pour une unite libre et pour une restitution sans cible
     * @param done         operations lancees
     * @param total        operations au depart
     * @param elapsedTicks ticks ecoules depuis le lancement
     * @param memory       ce que la tache a en memoire
     * @param awaited      ce que les executants doivent encore rendre
     * @param upcoming     ce que les operations qui restent a lancer produiront, par motif
     */
    public record Job(BlockPos pos, Component name, long capacity, long used, int coprocessors, int health, int state, Component reason,
                      Optional<CraftKey> product, long amount, long done, long total, long elapsedTicks, List<Amount> memory, List<Amount> awaited,
                      List<Amount> upcoming) {
        public Job {
            capacity = Math.max(0, capacity);
            used = Math.max(0, used);
            coprocessors = Mth.clamp(coprocessors, 0, ClusterScan.MAX_BLOCKS);
            health = CpuSelection.Health.byId(health).ordinal();
            state = Math.max(STATE_IDLE, Math.min(STATE_AWAITING, state));
            memory = bounded(memory);
            awaited = bounded(awaited);
            upcoming = bounded(upcoming);
        }

        private static final StreamCodec<RegistryFriendlyByteBuf, List<Amount>> AMOUNTS = Amount.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_AMOUNTS));
        private static final StreamCodec<RegistryFriendlyByteBuf, Optional<CraftKey>> PRODUCT = ByteBufCodecs.optional(CraftKey.STREAM_CODEC);
        public static final StreamCodec<RegistryFriendlyByteBuf, Job> STREAM_CODEC = StreamCodec.of(
                (buf, j) -> {
                    BlockPos.STREAM_CODEC.encode(buf, j.pos());
                    ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, j.name());
                    buf.writeVarLong(j.capacity());
                    buf.writeVarLong(j.used());
                    buf.writeVarInt(j.coprocessors());
                    buf.writeVarInt(j.health());
                    buf.writeVarInt(j.state());
                    ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, j.reason());
                    PRODUCT.encode(buf, j.product());
                    buf.writeVarLong(j.amount());
                    buf.writeVarLong(j.done());
                    buf.writeVarLong(j.total());
                    buf.writeVarLong(j.elapsedTicks());
                    AMOUNTS.encode(buf, j.memory());
                    AMOUNTS.encode(buf, j.awaited());
                    AMOUNTS.encode(buf, j.upcoming());
                },
                buf -> new Job(BlockPos.STREAM_CODEC.decode(buf), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                        buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), PRODUCT.decode(buf),
                        buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(),
                        AMOUNTS.decode(buf), AMOUNTS.decode(buf), AMOUNTS.decode(buf)));
    }

    public static final Type<CraftJobsPayload> TYPE = new Type<>(Piko.id("craft_jobs"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Job>> JOBS = Job.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_JOBS));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftJobsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftJobsPayload::containerId,
            JOBS, CraftJobsPayload::jobs,
            CraftJobsPayload::new);

    public CraftJobsPayload {
        jobs = List.copyOf(jobs.size() > MAX_JOBS ? jobs.subList(0, MAX_JOBS) : jobs);
    }

    private static <T> List<T> bounded(List<T> list) {
        return List.copyOf(list.size() > MAX_AMOUNTS ? list.subList(0, MAX_AMOUNTS) : list);
    }

    /** Les unites de {@code cpus}, dans leur ordre ; {@code gameTime} sert a compter le temps ecoule. */
    public static CraftJobsPayload of(int containerId, List<CraftingCpu> cpus, long gameTime) {
        return of(containerId, cpus, CpuNames.names(cpus), gameTime);
    }

    /** Comme ci-dessus, avec les noms que le reseau donne a {@code cpus} (un par unite, dans le meme ordre : {@code StorageNetwork#cpuNames}). */
    public static CraftJobsPayload of(int containerId, List<CraftingCpu> cpus, List<Component> names, long gameTime) {
        // les noms ont ete calcules sur toute la liste : le numero d'un coeur ne depend pas de la coupure
        List<Job> jobs = new ArrayList<>();
        for (int i = 0; i < cpus.size() && i < MAX_JOBS; i++) {
            jobs.add(job(cpus.get(i), names.get(i), gameTime));
        }
        return new CraftJobsPayload(containerId, jobs);
    }

    private static Job job(CraftingCpu cpu, Component name, long gameTime) {
        CpuSelection.Unit unit = cpu.selectionUnit();
        CraftingJob job = cpu.job();
        if (job == null) {
            return new Job(cpu.cpuPos(), name, unit.capacity(), 0, unit.coprocessors(), unit.health().ordinal(), STATE_IDLE, Component.empty(),
                    Optional.empty(), 0, 0, 0, 0, List.of(), List.of(), List.of());
        }
        int state = job.state() == CraftingJob.State.RESTITUTION ? STATE_RESTITUTION
                : job.awaitingReturn() ? STATE_AWAITING : job.reason() != null ? STATE_WAITING : STATE_RUNNING;
        CraftKey target = job.target();
        List<Amount> upcoming = new ArrayList<>();
        for (Map.Entry<Pattern, Long> step : job.steps().entrySet()) {
            if (upcoming.size() >= MAX_AMOUNTS) {
                break;
            }
            Pattern pattern = step.getKey();
            upcoming.add(new Amount(pattern.primaryOutput(), saturatingMultiply(step.getValue(), pattern.primaryCount())));
        }
        return new Job(cpu.cpuPos(), name, unit.capacity(), job.memory().units(), unit.coprocessors(), unit.health().ordinal(), state,
                job.reason() == null ? Component.empty() : job.reason(),
                Optional.ofNullable(target), job.amount(), job.doneOps(), job.totalOps(),
                Math.max(0, gameTime - job.startTick()), amounts(job.memory().view()), amounts(job.awaited()), upcoming);
    }

    private static List<Amount> amounts(Map<CraftKey, Long> content) {
        List<Amount> out = new ArrayList<>();
        for (Map.Entry<CraftKey, Long> entry : content.entrySet()) {
            if (out.size() >= MAX_AMOUNTS) {
                break;
            }
            out.add(new Amount(entry.getKey(), entry.getValue()));
        }
        return out;
    }

    private static long saturatingMultiply(long a, long b) {
        return a > 0 && b > Long.MAX_VALUE / a ? Long.MAX_VALUE : a * b;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftJobsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.craftJobs(payload));
    }
}
