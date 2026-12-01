package fr.piko.storage;

import com.mojang.logging.LogUtils;
import fr.piko.api.PikoRegistries;
import fr.piko.api.autocraft.PatternItem;
import fr.piko.api.autocraft.PatternStack;
import fr.piko.api.autocraft.PatternType;
import fr.piko.api.autocraft.PikoPattern;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/**
 * Les motifs d'addon ({@link PikoPattern}, portes par un objet {@link PatternItem}) lus comme des motifs de traitement de Piko : c'est ce
 * motif de traitement que l'autocraft joue et sauvegarde, si bien qu'une tache en cours reste lisible sans l'addon.
 */
public final class AddonPatterns {
    private static final Logger LOGGER = LogUtils.getLogger();
    // les classes de motifs (ou d'objets) qui ont deja leve une exception : un avertissement chacune, pas un par lecture ; le hashCode
    // d'une classe ne leve pas, celui d'un objet d'addon pourrait
    private static final Set<Object> WARNED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private AddonPatterns() {}

    /** Le motif d'addon de cette pile, lu comme un motif de traitement ; vide si ce n'est pas un objet motif d'addon ou s'il n'est pas lisible. */
    public static Optional<ProcessingPattern> of(ItemStack stack) {
        if (!(stack.getItem() instanceof PatternItem item)) {
            return Optional.empty();
        }
        PikoPattern pattern;
        try {
            pattern = item.pattern(stack);
        } catch (RuntimeException | LinkageError error) {
            warn(item.getClass(), error);
            return Optional.empty();
        }
        return toProcessing(pattern, type -> PikoRegistries.PATTERN_TYPES.getKey(type) != null);
    }

    /**
     * Le motif de traitement qui joue ce motif d'addon, ou vide s'il n'est pas lisible : motif ou type absent, liste ou case {@code null},
     * pile vide, quantite nulle ou negative, plus de {@link ProcessingPattern#MAX_INPUTS} entrees ou de {@link ProcessingPattern#MAX_OUTPUTS}
     * sorties, quantite au-dessus du plafond ({@link ProcessingPattern#maxAmount}), aucune sortie, ou exception. Rien n'est corrige en
     * silence : un motif qu'on couperait ne ferait plus ce que l'addon a dit.
     */
    public static Optional<ProcessingPattern> toProcessing(@Nullable PikoPattern pattern, Predicate<PatternType> registered) {
        if (pattern == null) {
            return Optional.empty();
        }
        try {
            PatternType type = pattern.type();
            if (type == null || !registered.test(type)) {
                return Optional.empty();
            }
            List<CraftingMemory.Contents.Entry> inputs = entries(pattern.inputs(), ProcessingPattern.MAX_INPUTS);
            List<CraftingMemory.Contents.Entry> outputs = entries(pattern.outputs(), ProcessingPattern.MAX_OUTPUTS);
            if (inputs == null || outputs == null || outputs.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new ProcessingPattern(inputs, outputs));
        } catch (RuntimeException | LinkageError error) {
            warn(pattern.getClass(), error);
            return Optional.empty();
        }
    }

    // les cases converties, dans l'ordre ; null si une case n'est pas lisible ou s'il y en a trop
    @Nullable
    private static List<CraftingMemory.Contents.Entry> entries(@Nullable List<PatternStack> stacks, int max) {
        if (stacks == null || stacks.size() > max) {
            return null;
        }
        List<CraftingMemory.Contents.Entry> out = new ArrayList<>(stacks.size());
        for (PatternStack stack : stacks) {
            CraftingMemory.Contents.Entry entry = entry(stack);
            if (entry == null) {
                return null;
            }
            out.add(entry);
        }
        return out;
    }

    @Nullable
    private static CraftingMemory.Contents.Entry entry(@Nullable PatternStack stack) {
        CraftKey key;
        long amount;
        switch (stack) {
            case null -> {
                return null;
            }
            case PatternStack.Item item -> {
                if (item.template() == null || item.template().isEmpty()) {
                    return null;
                }
                key = CraftKey.of(item.template());
                amount = item.count();
            }
            case PatternStack.Fluid fluid -> {
                if (fluid.template() == null || fluid.template().isEmpty()) {
                    return null;
                }
                key = CraftKey.of(fluid.template());
                amount = fluid.amount();
            }
            case PatternStack.Chemical chemical -> {
                if (chemical.id() == null) {
                    return null;
                }
                key = new CraftKey.ChemicalKey(chemical.id());
                amount = chemical.amount();
            }
        }
        if (amount <= 0 || amount > ProcessingPattern.maxAmount(key)) {
            return null;
        }
        return new CraftingMemory.Contents.Entry(key, amount);
    }

    private static void warn(Class<?> culprit, Throwable error) {
        if (WARNED.add(culprit)) {
            LOGGER.warn("Motif d'addon {} ignore : {}", culprit, error.toString());
        }
    }
}
