package fr.piko.storage;

import fr.piko.api.storage.StackKey;

import com.mojang.logging.LogUtils;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftPlan;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.StockRule;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * Mainteneur de stock : « garde X de ceci ». Six lignes, chacune une cle (objet ou liquide), une quantite visee et un lot. Toutes les
 * {@value #PERIOD} ticks il fait un {@linkplain #pass() passage} : pour chaque ligne dont le stock est sous la cible, et qui n'a pas deja
 * une tache en cours, il lance {@code min(manque, lot)} par {@link CraftingService#launch} en demandeur
 * {@link CpuSelection.Requester#AUTOMATION}, comme un automatisme.
 * <p>
 * Une ligne dont le lancement echoue apres avoir calcule un plan (il manque un ingredient, aucune unite libre, plan trop complexe, stock
 * change, exception) recule : elle reessaie apres {@link StockRule#retryDelay} ticks, 100 puis le double a chaque echec de suite, jusqu'a
 * {@value StockRule#MAX_RETRY_DELAY}. Entre-temps elle garde son etat et ne recalcule rien : un mainteneur bloque ne refait pas un plan
 * complet toutes les cinq secondes. Un refus qui ne coute rien (pas de motif, reseau hors ligne) reessaie au passage suivant. Le recul
 * repart de zero quand la ligne change (cle ou quantite), quand le reseau revient en ligne, quand le stock atteint la cible et quand un
 * lancement reussit. Il n'est pas sauvegarde : apres un rechargement, chaque ligne reessaie au premier passage.
 * <p>
 * Le premier passage d'un bloc neuf (pose, regle dans le meme tick) a lieu a son premier tick. Celui d'un bloc lu depuis le disque est
 * decale de {@link #phase()} ticks, propre a sa position : des mainteneurs charges ensemble (le demarrage du serveur, l'entree dans un
 * troncon) ne passent pas tous au meme tick, pour toujours.
 * <p>
 * Il retrouve ses taches par leur identifiant ({@link CraftingJob#id()}), sauvegarde avec la ligne ({@code job}, {@code cpu}, {@code amount}) :
 * jamais deux lancements pour la meme ligne, meme apres un rechargement. Une tache finie ou arretee (en restitution), ou dont l'unite est
 * chargee sans plus la porter, est oubliee ; une unite dont le chunk n'est pas charge compte comme « en cours ». Un mainteneur casse ou
 * decharge en pleine tache la laisse a l'unite, qui la finit seule. L'etat de chaque ligne n'est pas sauvegarde : le passage le recalcule.
 * <p>
 * {@code POWERED} : le reseau est en ligne ; {@code LIT} : une ligne est en cours.
 */
public class StockKeeperBlockEntity extends PikoBlockEntity {
    public static final int LINES = 6;
    /**
     * Ticks entre deux passages : un par mainteneur, quel que soit le nombre de lignes. Un passage fait un seul {@code counts()} pour ses
     * propres lectures ; chaque lancement recalcule en plus son plan (au plus six par passage).
     */
    public static final int PERIOD = 100;
    /** Valeur visee et lot d'une cle d'objet qui vient d'etre posee. */
    public static final long DEFAULT_ITEM_AMOUNT = 64;
    /** Valeur visee et lot d'un liquide qui vient d'etre pose, en mB. */
    public static final long DEFAULT_FLUID_AMOUNT = 16_000;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String LINES_TAG = "lines";

    /** Une ligne : la cle (vide si {@code null}), la quantite visee et le lot, en unites (mB pour un liquide). */
    public record Line(@Nullable CraftKey key, long target, long batch) {
        static final Line EMPTY = new Line(null, 0, 0);
    }

    /** L'etat d'une ligne. Les valeurs se transportent par {@link #ordinal}. */
    public enum LineState {
        /** Pas de cle, ou pas encore evaluee depuis qu'elle a change (le prochain passage la dit). */
        EMPTY,
        SATISFIED,
        RUNNING,
        MISSING,
        NO_CPU,
        NO_PATTERN,
        OFFLINE,
        TOO_COMPLEX;

        /** L'etat de ce numero ; hors bornes (une valeur forgee), {@link #EMPTY}. */
        public static LineState byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : EMPTY;
        }
    }

    /**
     * Ce qu'une ligne dit d'elle-meme. {@code count} est la quantite en cours ({@link LineState#RUNNING}) ou manquante
     * ({@link LineState#MISSING}) ; {@code MISSING} avec {@code count} a 0 dit que le stock a change pendant le lancement
     * ({@code STOCK_CHANGED}) et que {@code detail} est alors le message a montrer. {@code detail} est le message du lancement (pour
     * l'infobulle), sauf pour un {@code MISSING} qui a un manque a lire : la quantite de ce qui manque en premier ({@code messageAmount} de
     * sa cle : « n mB » pour un liquide), un espace et son nom. {@code RUNNING} et {@code SATISFIED} n'ont pas de detail.
     */
    public record LineStatus(LineState state, long count, Component detail) {
        static final LineStatus NONE = new LineStatus(LineState.EMPTY, 0, Component.empty());
        /** Un lancement a leve une exception : « manque » a 0 avec un message generique, et le passage suivant reessaie. */
        static final LineStatus FAILED = new LineStatus(LineState.MISSING, 0, Component.translatable("gui.piko.keeper.error"));

        /** L'issue d'un lancement de {@code amount} ; {@code STARTED} est « en cours », les refus gardent leur message. */
        public static LineStatus of(Launch launch, long amount) {
            Component message = launch.message();
            return switch (launch.status()) {
                case STARTED -> new LineStatus(LineState.RUNNING, amount, Component.empty());
                case NO_PATTERN -> new LineStatus(LineState.NO_PATTERN, 0, message);
                case NO_CPU -> new LineStatus(LineState.NO_CPU, 0, message);
                case OFFLINE -> new LineStatus(LineState.OFFLINE, 0, message);
                case TOO_COMPLEX -> new LineStatus(LineState.TOO_COMPLEX, 0, message);
                case MISSING -> missing(launch.plan(), message);
                // un retrait incomplet a un plan complet (rien ne manque) : « manque » a 0, avec le message ; on reessaie au passage suivant
                case STOCK_CHANGED, TOO_FAST -> new LineStatus(LineState.MISSING, 0, message);
            };
        }

        // le manque n'est lu que pour MISSING, et seulement s'il y en a un : un plan sans manque (jamais ici) ne doit pas faire tomber le serveur
        private static LineStatus missing(@Nullable CraftPlan plan, Component message) {
            if (plan != null && !plan.missing().isEmpty()) {
                Map.Entry<CraftKey, Long> first = plan.missing().entrySet().iterator().next();
                if (first.getValue() > 0) {
                    // la quantite (« n mB » pour un liquide, que seul le serveur sait : la cle manquante n'est pas celle de la ligne), un espace, le nom
                    CraftKey key = first.getKey();
                    return new LineStatus(LineState.MISSING, first.getValue(), key.messageAmount(first.getValue()).copy().append(" ").append(key.name()));
                }
            }
            return new LineStatus(LineState.MISSING, 0, message);
        }
    }

    /** Une ligne et son etat : le mainteneur les change, personne d'autre. */
    private static final class Row {
        @Nullable
        CraftKey key;
        long target;
        long batch;
        // le lien vers la tache lancee : son identifiant, l'unite qui la porte, et la quantite lancee (pour l'afficher sans l'unite)
        @Nullable
        UUID job;
        @Nullable
        BlockPos cpu;
        long amount;
        LineStatus status = LineStatus.NONE;
        // le recul, en memoire seulement : les echecs couteux de suite, et l'heure du monde avant laquelle la ligne ne relance pas (0 : aucune)
        int failures;
        long retryAt;

        void clear() {
            key = null;
            target = 0;
            batch = 0;
            forgetJob();
            status = LineStatus.NONE;
            resetRetry();
        }

        /** Le recul repart de zero : le prochain passage relance la ligne. */
        void resetRetry() {
            failures = 0;
            retryAt = 0;
        }

        /** Un echec couteux de plus : la ligne attend {@link StockRule#retryDelay} ticks avant de relancer. */
        void backOff(long now) {
            failures = failures == Integer.MAX_VALUE ? failures : failures + 1;
            retryAt = now + StockRule.retryDelay(failures, PERIOD);
        }

        void forgetJob() {
            job = null;
            cpu = null;
            amount = 0;
        }
    }

    /** Le stock du reseau pour un passage : les objets sont comptes une seule fois, au premier besoin. */
    private static final class Stock {
        private final StorageNetwork network;
        @Nullable
        private Map<StackKey, Long> items;

        Stock(StorageNetwork network) {
            this.network = network;
        }

        long of(CraftKey key) {
            return switch (key) {
                case CraftKey.ItemKey item -> {
                    if (items == null) {
                        items = network.counts();
                    }
                    yield items.getOrDefault(item.stack(), 0L);
                }
                case CraftKey.FluidKey fluid -> network.fluidAmount(fluid.template());
                case CraftKey.ChemicalKey chemical -> network.chemicals().getOrDefault(chemical.id(), 0L);
            };
        }
    }

    private final Row[] rows = new Row[LINES];
    // le premier passage d'un bloc neuf a lieu au premier tick : l'heure du monde est toujours au-dessus
    private long nextPass;
    // vrai apres une lecture du disque : le prochain tick decale le premier passage de la phase de la position
    private boolean phasePending;
    // monte a chaque changement qu'un ecran montrerait : ligne, quantite, etat ou lien
    private int revision;

    public StockKeeperBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.STOCK_KEEPER.get(), pos, state);
        for (int i = 0; i < LINES; i++) {
            rows[i] = new Row();
        }
    }

    private static boolean valid(int line) {
        return line >= 0 && line < LINES;
    }

    /** La ligne ; une ligne hors de [0, {@value #LINES}) est vide. */
    public Line line(int line) {
        if (!valid(line)) {
            return Line.EMPTY;
        }
        Row row = rows[line];
        return new Line(row.key, row.target, row.batch);
    }

    /** L'etat de la ligne au dernier passage ; une ligne hors bornes, ou pas encore evaluee, est {@link LineState#EMPTY}. */
    public LineStatus status(int line) {
        return valid(line) ? rows[line].status : LineStatus.NONE;
    }

    /**
     * L'heure du monde avant laquelle la ligne ne relance pas, apres un echec couteux ; 0 si elle n'attend pas (et pour une ligne hors
     * bornes). L'ecran en tire « nouvel essai dans N s ».
     */
    public long retryAt(int line) {
        return valid(line) ? rows[line].retryAt : 0;
    }

    /** L'identifiant de la tache que la ligne suit, ou {@code null}. */
    @Nullable
    public UUID jobId(int line) {
        return valid(line) ? rows[line].job : null;
    }

    /** Monte a chaque changement de ligne, de quantite, d'etat ou de lien : un ecran n'envoie que ce qui a une revision neuve. */
    public int revision() {
        return revision;
    }

    /**
     * Pose cette cle sur la ligne ({@code null} la vide). Refuse (faux) si la cle est vide, la ligne hors bornes, ou si la cle est deja sur
     * une autre ligne. Une cle nouvelle remet la quantite visee et le lot par defaut (64, ou 16 000 mB pour un liquide) et fait oublier la
     * tache de la ligne (qui continue seule) ; la meme cle sur la meme ligne ne change rien.
     */
    public boolean setKey(int line, @Nullable CraftKey key) {
        if (!valid(line) || (key != null && key.isEmpty())) {
            return false;
        }
        Row row = rows[line];
        if (Objects.equals(row.key, key)) {
            return true;
        }
        for (int other = 0; other < LINES; other++) {
            if (other != line && key != null && key.equals(rows[other].key)) {
                return false;
            }
        }
        row.clear();
        if (key != null) {
            row.key = key;
            row.target = row.batch = key.inMillibuckets() ? DEFAULT_FLUID_AMOUNT : DEFAULT_ITEM_AMOUNT;
        }
        revision++;
        setChanged();
        return true;
    }

    /** Change la quantite visee, ou le lot si {@code batch}, ramenee dans [1, {@link CraftingService#MAX_AMOUNT}] ; sans effet sur une ligne vide. */
    public void setAmount(int line, boolean batch, long amount) {
        if (!valid(line) || rows[line].key == null) {
            return;
        }
        Row row = rows[line];
        long clamped = clamp(amount);
        if (clamped == (batch ? row.batch : row.target)) {
            return;
        }
        if (batch) {
            row.batch = clamped;
        } else {
            row.target = clamped;
        }
        // une autre quantite est une autre demande : elle n'attend pas le recul de la precedente
        row.resetRetry();
        revision++;
        setChanged();
    }

    private static long clamp(long amount) {
        return Math.max(1, Math.min(amount, CraftingService.MAX_AMOUNT));
    }

    /** Le decalage, en ticks, du premier passage d'un mainteneur lu depuis le disque : stable pour une position, dans [0, {@value #PERIOD}). */
    int phase() {
        return Math.floorMod(worldPosition.hashCode(), PERIOD);
    }

    @Override
    public void serverTick() {
        long now = level.getGameTime();
        if (phasePending) {
            phasePending = false;
            nextPass = now + phase();
        }
        if (now >= nextPass) {
            nextPass = now + PERIOD;
            pass();
        }
    }

    /**
     * Un passage complet, ligne par ligne, avec un seul {@code counts()} du reseau pour les lectures du mainteneur (chaque lancement
     * recalcule son propre plan) :
     * <ol>
     * <li>sans cle : vide ;</li>
     * <li>reseau hors ligne : « hors ligne », rien n'est lance ;</li>
     * <li>une tache liee que son unite porte encore : « en cours » ; son unite pas chargee : « en cours » aussi (la quantite
     * sauvegardee) ; sinon la tache est finie ou perdue et le lien est oublie ;</li>
     * <li>stock au moins a la cible : « suffisant » ;</li>
     * <li>une ligne qui recule apres un echec ({@link #retryAt}) garde son etat jusqu'a l'heure de son nouvel essai ;</li>
     * <li>sinon un lancement de {@code min(manque, lot)} : l'etat est celui de son issue, et une tache lancee est suivie.</li>
     * </ol>
     */
    public void pass() {
        Level level = this.level;
        if (level == null || level.isClientSide) {
            return;
        }
        StorageNetwork network = StorageNetworkManager.find(level, worldPosition);
        boolean online = network != null && network.isActive();
        Stock stock = online ? new Stock(network) : null;
        long now = now();
        boolean changed = false;
        boolean linkChanged = false;
        boolean running = false;
        for (Row row : rows) {
            UUID jobBefore = row.job;
            long retryBefore = row.retryAt;
            LineStatus next;
            if (row.key == null) {
                next = LineStatus.NONE;
            } else if (!online) {
                next = new LineStatus(LineState.OFFLINE, 0, Component.translatable("gui.piko.craft.offline"));
                // le reseau qui revient est un autre reseau : la ligne relancera au premier passage en ligne
                row.resetRetry();
            } else {
                LineStatus followed = follow(level, row);
                next = followed != null ? followed : launchIfBelow(level, network, stock, row, now);
            }
            linkChanged |= !Objects.equals(jobBefore, row.job);
            // l'heure du nouvel essai se montre a l'ecran : la changer est un changement
            changed |= row.retryAt != retryBefore;
            if (!next.equals(row.status)) {
                row.status = next;
                changed = true;
            }
            running |= next.state() == LineState.RUNNING;
        }
        if (linkChanged) {
            setChanged();
        }
        if (changed || linkChanged) {
            revision++;
        }
        showState(level, online, running);
    }

    /**
     * La ligne suit une tache : « en cours » tant que son unite la porte (hors restitution) ou n'est pas chargee. {@code null} si elle n'en
     * suit pas, ou si elle est finie ou perdue : le lien est alors oublie, et le passage regarde le stock.
     */
    @Nullable
    private static LineStatus follow(Level level, Row row) {
        if (row.job == null) {
            return null;
        }
        CraftingCpu cpu = CraftingJobs.find(level, row.job);
        if (cpu == null && row.cpu != null) {
            if (!level.isLoaded(row.cpu)) {
                return new LineStatus(LineState.RUNNING, row.amount, Component.empty());
            }
            // l'unite est chargee mais le registre ne la montre pas encore (elle s'y inscrit au tick qui suit son chargement) : on la lit sur son bloc
            if (level.getBlockEntity(row.cpu) instanceof CraftingCpu there && there.job() != null && there.job().id().equals(row.job)) {
                cpu = there;
            }
        }
        CraftingJob job = cpu == null ? null : cpu.job();
        if (job != null && job.state() != CraftingJob.State.RESTITUTION) {
            return new LineStatus(LineState.RUNNING, job.amount(), Component.empty());
        }
        row.forgetJob();
        return null;
    }

    private LineStatus launchIfBelow(Level level, StorageNetwork network, Stock stock, Row row, long now) {
        long amount = StockRule.amountToLaunch(stock.of(row.key), row.target, row.batch);
        if (amount == 0) {
            row.resetRetry();
            return new LineStatus(LineState.SATISFIED, 0, Component.empty());
        }
        if (now < row.retryAt) {
            // la ligne recule : elle garde le dernier etat, sans recalculer un plan qui a echoue il y a peu
            return row.status;
        }
        Launch launch;
        try {
            launch = launch(level, network, row.key, amount);
        } catch (RuntimeException e) {
            // une exception dans le tick d'un bloc plante le serveur, et chaque chargement recommencerait : la ligne dit que le lancement a
            // echoue et recule comme un autre echec. Le journal ne le dit qu'une fois tant que la ligne reste en echec.
            if (!LineStatus.FAILED.equals(row.status)) {
                reportLaunchFailure(row.key, e);
            }
            row.backOff(now);
            return LineStatus.FAILED;
        }
        if (launch.status() == CraftingService.Status.STARTED && launch.jobId() != null && launch.cpuPos() != null) {
            row.job = launch.jobId();
            row.cpu = launch.cpuPos();
            row.amount = amount;
        }
        if (costly(launch.status())) {
            row.backOff(now);
        } else {
            row.resetRetry();
        }
        return LineStatus.of(launch, amount);
    }

    /**
     * Un refus qui a coute un plan complet (le stock et les motifs relus, jusqu'a 20 000 noeuds) : la ligne recule. Pas de motif et hors
     * ligne se savent sans plan, un lancement demarre n'est pas un echec ; ceux-la reessaient au passage suivant.
     */
    private static boolean costly(CraftingService.Status status) {
        return switch (status) {
            case MISSING, NO_CPU, TOO_COMPLEX, STOCK_CHANGED -> true;
            case STARTED, NO_PATTERN, OFFLINE, TOO_FAST -> false;
        };
    }

    /** L'heure du monde pour le recul ; les tests la remplacent pour avancer d'une minute sans l'attendre. */
    protected long now() {
        return level.getGameTime();
    }

    /** Dit au journal qu'un lancement a echoue, avec la pile de l'exception pour qui cherche pourquoi ; les tests le remplacent par un compte. */
    protected void reportLaunchFailure(CraftKey key, RuntimeException failure) {
        LOGGER.error("Mainteneur de stock de {} : le lancement de {} a echoue, nouvel essai plus tard", worldPosition, key, failure);
    }

    /** Le lancement d'une ligne, en automatisme ; les tests le remplacent par un qui leve une exception (rien d'autre n'en provoque une a la demande). */
    protected Launch launch(Level level, StorageNetwork network, CraftKey key, long amount) {
        return CraftingService.launch(level, network, key, amount, null, null, CpuSelection.Requester.AUTOMATION);
    }

    // les voyants ne changent que quand ils changent : jamais une mise a jour de bloc par passage
    private void showState(Level level, boolean online, boolean running) {
        BlockState state = level.getBlockState(worldPosition);
        if (state.getBlock() instanceof StockKeeperBlock
                && (state.getValue(MachineBlock.POWERED) != online || state.getValue(MachineBlock.LIT) != running)) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.POWERED, online).setValue(MachineBlock.LIT, running), Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------------------------------------ NBT

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ListTag lines = new ListTag();
        for (Row row : rows) {
            CompoundTag line = new CompoundTag();
            if (row.key != null) {
                CraftKey.CODEC.encodeStart(ops, row.key).resultOrPartial(error -> LOGGER.error("Mainteneur de stock de {} : cle non ecrite, {}", worldPosition, error))
                        .ifPresent(key -> line.put("key", key));
                line.putLong("target", row.target);
                line.putLong("batch", row.batch);
                if (row.job != null && row.cpu != null) {
                    line.putUUID("job", row.job);
                    line.putLong("cpu", row.cpu.asLong());
                    line.putLong("amount", row.amount);
                }
            }
            lines.add(line);
        }
        tag.put(LINES_TAG, lines);
    }

    /**
     * Relit les lignes avec tolerance : une cle illisible (objet d'un mod absent, tag ecrit a la main) ou deja lue plus haut vide la ligne,
     * les quantites sont ramenees dans [1, {@link CraftingService#MAX_AMOUNT}] (absentes : les valeurs par defaut), un lien qui ne se lit pas
     * en entier (identifiant ou unite) n'est pas un lien. Au-dela de {@value #LINES} lignes, le reste est ignore.
     */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        phasePending = true;
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ListTag lines = tag.getList(LINES_TAG, Tag.TAG_COMPOUND);
        for (int i = 0; i < LINES; i++) {
            Row row = rows[i];
            row.clear();
            if (i >= lines.size()) {
                continue;
            }
            CompoundTag line = lines.getCompound(i);
            CraftKey key = line.contains("key") ? CraftKey.CODEC.parse(ops, line.get("key")).result().orElse(null) : null;
            if (key == null || key.isEmpty() || isAbove(key, i)) {
                continue;
            }
            long defaults = key.inMillibuckets() ? DEFAULT_FLUID_AMOUNT : DEFAULT_ITEM_AMOUNT;
            row.key = key;
            row.target = line.contains("target", Tag.TAG_ANY_NUMERIC) ? clamp(line.getLong("target")) : defaults;
            row.batch = line.contains("batch", Tag.TAG_ANY_NUMERIC) ? clamp(line.getLong("batch")) : defaults;
            if (line.hasUUID("job") && line.contains("cpu", Tag.TAG_LONG)) {
                row.job = line.getUUID("job");
                row.cpu = BlockPos.of(line.getLong("cpu"));
                row.amount = clamp(line.getLong("amount"));
            }
        }
        revision++;
    }

    // la cle est-elle deja sur une des lignes avant celle-ci ? (un tag qui la repete : seule la premiere compte)
    private boolean isAbove(CraftKey key, int line) {
        for (int i = 0; i < line; i++) {
            if (key.equals(rows[i].key)) {
                return true;
            }
        }
        return false;
    }
}
