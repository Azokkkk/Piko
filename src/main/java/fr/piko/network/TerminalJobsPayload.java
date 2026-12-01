package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.JobStrip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : les taches en cours du reseau, pour la ligne du terminal de fabrication. Leger, car il part tant que le terminal est
 * ouvert (au rythme du contenu, et seulement s'il change) : ni memoire ni listes, seulement de quoi dessiner une case et son infobulle. Borne :
 * au plus {@link #MAX_JOBS} taches (celles du joueur d'abord, {@link JobStrip#bounded}), un nom de lanceur d'au plus {@link #MAX_NAME}
 * caracteres ; le constructeur coupe ce qui depasse, l'envoi ne leve jamais d'erreur. Aucun UUID ne part : le serveur dit lui-meme si la
 * tache est celle du joueur ({@link Entry#mine}).
 */
public record TerminalJobsPayload(int containerId, List<Entry> jobs) implements CustomPacketPayload {
    public static final int MAX_JOBS = 64;
    /** Un nom de joueur tient en 16 caracteres ; la marge couvre les noms d'un serveur hors ligne. */
    public static final int MAX_NAME = 32;
    /** Le nom d'un lanceur que le serveur ne connait plus (jamais revenu depuis, cache des profils vide). */
    public static final String UNKNOWN_NAME = "?";

    /**
     * Une tache en cours.
     *
     * @param cpu       l'unite de calcul qui la porte : une unite n'a qu'une tache, l'ecran des taches s'ouvre sur elle
     * @param product   ce qu'elle fabrique
     * @param amount    la quantite demandee (mB pour un liquide) ; jamais negative
     * @param remaining ce qu'il reste a fabriquer, de 0 a {@code amount} ({@link JobStrip#remaining})
     * @param done      operations lancees, de 0 a {@code total}
     * @param total     operations au depart ; jamais negatif
     * @param state     {@link CraftJobsPayload#STATE_RUNNING}, {@link CraftJobsPayload#STATE_WAITING} ou {@link CraftJobsPayload#STATE_AWAITING} ;
     *                  toute autre valeur (paquet forge) se lit « en cours »
     * @param mine      lancee par le joueur du menu
     * @param launcher  le nom du joueur qui l'a lancee ; vide pour un automatisme (mainteneur de stock, carte de fabrication, vieille tache)
     */
    public record Entry(BlockPos cpu, CraftKey product, long amount, long remaining, long done, long total, int state, boolean mine,
                        Optional<String> launcher) {
        public Entry {
            amount = Math.max(0, amount);
            remaining = Math.max(0, Math.min(remaining, amount));
            total = Math.max(0, total);
            done = Math.max(0, Math.min(done, total));
            if (state != CraftJobsPayload.STATE_WAITING && state != CraftJobsPayload.STATE_AWAITING) {
                state = CraftJobsPayload.STATE_RUNNING;
            }
            launcher = launcher.map(Entry::boundedName);
        }

        /** Un automatisme n'a pas de lanceur. */
        public boolean automatic() {
            return launcher.isEmpty();
        }

        private static String boundedName(String name) {
            return name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
        }

        private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<String>> LAUNCHER = ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(MAX_NAME));
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.of(
                (buf, e) -> {
                    BlockPos.STREAM_CODEC.encode(buf, e.cpu());
                    CraftKey.STREAM_CODEC.encode(buf, e.product());
                    buf.writeVarLong(e.amount());
                    buf.writeVarLong(e.remaining());
                    buf.writeVarLong(e.done());
                    buf.writeVarLong(e.total());
                    buf.writeVarInt(e.state());
                    buf.writeBoolean(e.mine());
                    LAUNCHER.encode(buf, e.launcher());
                },
                buf -> new Entry(BlockPos.STREAM_CODEC.decode(buf), CraftKey.STREAM_CODEC.decode(buf), buf.readVarLong(), buf.readVarLong(),
                        buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readBoolean(), LAUNCHER.decode(buf)));
    }

    public static final Type<TerminalJobsPayload> TYPE = new Type<>(Piko.id("terminal_jobs"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Entry>> JOBS = Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_JOBS));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalJobsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalJobsPayload::containerId,
            JOBS, TerminalJobsPayload::jobs,
            TerminalJobsPayload::new);

    public TerminalJobsPayload {
        jobs = List.copyOf(jobs.size() > MAX_JOBS ? jobs.subList(0, MAX_JOBS) : jobs);
    }

    /**
     * Les taches en cours de {@code cpus}, du plus ancien lancement au plus recent (l'ordre des unites departage), vues par le joueur
     * {@code viewer} : les unites libres et les restitutions (sans produit) sont sautees. {@code names} donne le nom d'un lanceur ; il
     * n'est appele que pour une tache qui en a un.
     */
    public static TerminalJobsPayload of(int containerId, List<CraftingCpu> cpus, @Nullable UUID viewer, Function<UUID, String> names) {
        List<CraftingJob> running = new ArrayList<>();
        List<BlockPos> positions = new ArrayList<>();
        for (CraftingCpu cpu : cpus) {
            CraftingJob job = cpu.job();
            if (job != null && job.target() != null && job.state() != CraftingJob.State.RESTITUTION) {
                running.add(job);
                positions.add(cpu.cpuPos());
            }
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < running.size(); i++) {
            order.add(i);
        }
        order.sort(Comparator.comparingLong(i -> running.get(i).startTick())); // tri stable : l'ordre des unites departage
        List<Integer> kept = JobStrip.bounded(order, i -> viewer != null && viewer.equals(running.get(i).launcher()), MAX_JOBS);
        List<Entry> entries = new ArrayList<>(kept.size());
        for (int i : kept) {
            entries.add(entry(positions.get(i), running.get(i), viewer, names));
        }
        return new TerminalJobsPayload(containerId, entries);
    }

    private static Entry entry(BlockPos cpu, CraftingJob job, @Nullable UUID viewer, Function<UUID, String> names) {
        CraftKey target = job.target();
        int state = job.awaitingReturn() ? CraftJobsPayload.STATE_AWAITING
                : job.reason() != null ? CraftJobsPayload.STATE_WAITING : CraftJobsPayload.STATE_RUNNING;
        UUID launcher = job.launcher();
        return new Entry(cpu, target, job.amount(), JobStrip.remaining(job.amount(), job.memory().get(target)), job.doneOps(), job.totalOps(),
                state, launcher != null && launcher.equals(viewer),
                // un nom introuvable reste un joueur : jamais « automatisme » pour une tache qui a un lanceur
                Optional.ofNullable(launcher).map(id -> Objects.requireNonNullElse(names.apply(id), UNKNOWN_NAME)));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalJobsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.terminalJobs(payload));
    }
}
