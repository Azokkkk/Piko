package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.craft.ClusterScan;
import fr.piko.storage.craft.CpuNames;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftPlan;
import fr.piko.storage.craft.CraftingCpu;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
 * Serveur -> client : le plan d'une fabrication, ligne par ligne, et les unites de calcul du reseau. Les listes sont bornees
 * ({@link #MAX_LINES}, {@link #MAX_CPUS}) : le constructeur coupe ce qui depasse, un plan enorme ne fait jamais echouer l'envoi.
 *
 * @param target  la ressource demandee : un objet, ou un liquide (la quantite vit a cote)
 * @param amount  la quantite demandee, une fois bornee par le serveur : en objets, ou en mB pour un liquide
 * @param lines   une ligne par ressource du plan : les manques d'abord, puis ce qui est a fabriquer, puis ce qui vient du stock
 * @param memory  unites de memoire que la tache occuperait
 */
public record CraftPlanPayload(int containerId, CraftKey target, long amount, List<Line> lines, long operations, long energy,
                               long memory, boolean tooComplex, List<Cpu> cpus) implements CustomPacketPayload {
    public static final int MAX_LINES = 512;
    public static final int MAX_CPUS = 64;

    /** Une ressource du plan. Les quantites sont des objets, ou des mB pour un liquide ({@code key} dit lequel des deux). */
    public record Line(CraftKey key, long fromStock, long toCraft, long missing) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                CraftKey.STREAM_CODEC, Line::key,
                ByteBufCodecs.VAR_LONG, Line::fromStock,
                ByteBufCodecs.VAR_LONG, Line::toCraft,
                ByteBufCodecs.VAR_LONG, Line::missing,
                Line::new);
    }

    /**
     * Une unite de calcul du reseau : ce que l'ecran de plan sait d'elle pour rebatir le choix automatique ({@link CpuSelection.Unit}).
     * Un paquet forge est ramene dans ses bornes (le constructeur compact sert aussi au decodage).
     *
     * @param capacity     memoire qu'elle offre aux taches ; 0 si sa grappe n'est pas formee ; jamais negative
     * @param coprocessors ceux de sa grappe, de 0 a {@value ClusterScan#MAX_BLOCKS}
     * @param health       le numero d'un {@link CpuSelection.Health} (un numero inconnu : en regle)
     * @param mode         le numero d'un {@link CpuSelection.Mode} (un numero inconnu : tout)
     */
    public record Cpu(BlockPos pos, Component name, long capacity, int coprocessors, boolean idle, int health, int mode) {
        public Cpu {
            capacity = Math.max(0, capacity);
            coprocessors = Mth.clamp(coprocessors, 0, ClusterScan.MAX_BLOCKS);
            health = CpuSelection.Health.byId(health).ordinal();
            mode = CpuSelection.Mode.byId(mode).ordinal();
        }

        public static final StreamCodec<RegistryFriendlyByteBuf, Cpu> STREAM_CODEC = StreamCodec.of(
                (buf, c) -> {
                    BlockPos.STREAM_CODEC.encode(buf, c.pos());
                    ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, c.name());
                    buf.writeVarLong(c.capacity());
                    buf.writeVarInt(c.coprocessors());
                    buf.writeBoolean(c.idle());
                    buf.writeVarInt(c.health());
                    buf.writeVarInt(c.mode());
                },
                buf -> new Cpu(BlockPos.STREAM_CODEC.decode(buf), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readVarLong(),
                        buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt()));

        /** Ce que le choix de l'unite en sait. */
        public CpuSelection.Unit unit() {
            return new CpuSelection.Unit(idle, CpuSelection.Health.byId(health), capacity, coprocessors, CpuSelection.Mode.byId(mode));
        }
    }

    public static final Type<CraftPlanPayload> TYPE = new Type<>(Piko.id("craft_plan"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Line>> LINES = Line.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_LINES));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Cpu>> CPUS = Cpu.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CPUS));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftPlanPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId());
                CraftKey.STREAM_CODEC.encode(buf, p.target());
                buf.writeVarLong(p.amount());
                LINES.encode(buf, p.lines());
                buf.writeVarLong(p.operations());
                buf.writeVarLong(p.energy());
                buf.writeVarLong(p.memory());
                buf.writeBoolean(p.tooComplex());
                CPUS.encode(buf, p.cpus());
            },
            buf -> new CraftPlanPayload(buf.readVarInt(), CraftKey.STREAM_CODEC.decode(buf), buf.readVarLong(),
                    LINES.decode(buf), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readBoolean(), CPUS.decode(buf)));

    public CraftPlanPayload {
        lines = List.copyOf(lines.size() > MAX_LINES ? lines.subList(0, MAX_LINES) : lines);
        cpus = List.copyOf(cpus.size() > MAX_CPUS ? cpus.subList(0, MAX_CPUS) : cpus);
    }

    /**
     * Le plan tel que le terminal l'affiche : une ligne par entree de {@code plan.totals()} (le stock du reseau est dans
     * {@code fromStock}), triee en gardant l'ordre du plan dans chaque groupe.
     */
    public static CraftPlanPayload of(int containerId, CraftKey target, long amount, CraftPlan plan, List<CraftingCpu> cpus) {
        return of(containerId, target, amount, plan, cpus, CpuNames.names(cpus));
    }

    /** Comme ci-dessus, avec les noms que le reseau donne a {@code cpus} (un par unite, dans le meme ordre : {@code StorageNetwork#cpuNames}). */
    public static CraftPlanPayload of(int containerId, CraftKey target, long amount, CraftPlan plan, List<CraftingCpu> cpus, List<Component> names) {
        List<Line> missing = new ArrayList<>();
        List<Line> crafted = new ArrayList<>();
        List<Line> stock = new ArrayList<>();
        for (Map.Entry<CraftKey, CraftPlan.KeyTotal> entry : plan.totals().entrySet()) {
            CraftPlan.KeyTotal total = entry.getValue();
            Line line = new Line(entry.getKey(), total.fromStock(), total.crafted(), total.missing());
            (total.missing() > 0 ? missing : total.crafted() > 0 ? crafted : stock).add(line);
        }
        List<Line> lines = new ArrayList<>(missing);
        lines.addAll(crafted);
        lines.addAll(stock);
        // les noms ont ete calcules sur toute la liste : le numero d'un coeur ne depend pas de la coupure
        List<Cpu> units = new ArrayList<>();
        for (int i = 0; i < cpus.size() && i < MAX_CPUS; i++) {
            CraftingCpu cpu = cpus.get(i);
            CpuSelection.Unit unit = cpu.selectionUnit();
            units.add(new Cpu(cpu.cpuPos(), names.get(i), unit.capacity(), unit.coprocessors(), unit.idle(), unit.health().ordinal(), unit.mode().ordinal()));
        }
        return new CraftPlanPayload(containerId, target, amount, lines, plan.operations(), plan.energy(),
                plan.memory(), plan.tooComplex(), units);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftPlanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.craftPlan(payload));
    }
}
