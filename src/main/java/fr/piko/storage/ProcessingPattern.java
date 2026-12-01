package fr.piko.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Motif de traitement : ce qu'une machine recoit (1 a 9 entrees, objets, liquides ou produits chimiques de Mekanism) et ce qu'elle rend (1 a 3 sorties,
 * la premiere est la principale). Il ne coute aucune energie au reseau : la machine paie sur sa propre batterie.
 * Le constructeur normalise (quantites bornees, listes coupees) pour que rien de ce qu'on lit ne soit refuse. Un motif dont une
 * pile est refusee a la lecture ({@link PatternStacks}) est illisible : l'objet se charge sans motif, rien ne disparait.
 */
public record ProcessingPattern(List<CraftingMemory.Contents.Entry> inputEntries, List<CraftingMemory.Contents.Entry> outputEntries)
        implements Pattern {
    public static final int MAX_INPUTS = 9;
    public static final int MAX_OUTPUTS = 3;
    /** Nombre maximal de piles d'un meme objet dans une entree ou une sortie. */
    public static final int MAX_STACKS = 64;
    /** Quantite maximale d'un liquide dans une entree ou une sortie, en mB. */
    public static final int MAX_FLUID = 64_000;

    // MAP_CODEC sert au codec de Pattern (champ "kind" a cote). A la lecture, un objet que PatternStacks refuse (contenu, motif grave, trop
    // lourd) rend le motif illisible ; a l'ecriture, rien n'est refuse. Le codec des entrees est celui de la memoire d'une tache, qui ne
    // refuse rien : la garde est donc ici, sur le motif
    public static final MapCodec<ProcessingPattern> MAP_CODEC = PatternStacks.guarded(RecordCodecBuilder.mapCodec(i -> i.group(
            CraftingMemory.Contents.Entry.CODEC.listOf().fieldOf("inputs").forGetter(ProcessingPattern::inputEntries),
            CraftingMemory.Contents.Entry.CODEC.listOf().fieldOf("outputs").forGetter(ProcessingPattern::outputEntries)
    ).apply(i, ProcessingPattern::new)), ProcessingPattern::copiedStacks, ProcessingPattern::copiedFluids);
    public static final Codec<ProcessingPattern> CODEC = MAP_CODEC.codec();
    // les listes sont bornees au decodage : un paquet qui en annonce davantage est refuse avant d'etre lu
    public static final StreamCodec<RegistryFriendlyByteBuf, ProcessingPattern> STREAM_CODEC = StreamCodec.composite(
            CraftingMemory.Contents.Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INPUTS)), ProcessingPattern::inputEntries,
            CraftingMemory.Contents.Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_OUTPUTS)), ProcessingPattern::outputEntries,
            ProcessingPattern::new);

    public ProcessingPattern {
        inputEntries = normalize(inputEntries, MAX_INPUTS);
        outputEntries = normalize(outputEntries, MAX_OUTPUTS);
    }

    /** Quantite maximale d'une entree ou d'une sortie : 64 piles pour un objet, 64 000 mB pour un liquide ou un produit chimique. */
    public static long maxAmount(CraftKey key) {
        return switch (key) {
            case CraftKey.ItemKey item -> (long) MAX_STACKS * item.stack().stack().getMaxStackSize();
            case CraftKey.FluidKey fluid -> MAX_FLUID;
            case CraftKey.ChemicalKey chemical -> MAX_FLUID;
        };
    }

    // retire les quantites nulles ou negatives et les cles vides, ramene chaque quantite au maximum, coupe, puis copie
    private static List<CraftingMemory.Contents.Entry> normalize(List<CraftingMemory.Contents.Entry> entries, int max) {
        List<CraftingMemory.Contents.Entry> kept = new ArrayList<>();
        for (CraftingMemory.Contents.Entry entry : entries) {
            if (kept.size() >= max) {
                break;
            }
            if (entry == null || entry.key() == null || entry.amount() <= 0 || isEmpty(entry.key())) {
                continue;
            }
            kept.add(new CraftingMemory.Contents.Entry(entry.key(), Math.min(entry.amount(), maxAmount(entry.key()))));
        }
        return List.copyOf(kept);
    }

    // pour l'encodeur, qui retire lui aussi les cles vides avant de remplir ses cases
    static boolean isEmpty(CraftKey key) {
        return switch (key) {
            case CraftKey.ItemKey item -> item.stack().stack().isEmpty();
            case CraftKey.FluidKey fluid -> fluid.template().isEmpty();
            case CraftKey.ChemicalKey chemical -> chemical.isEmpty();
        };
    }

    /** Les objets que ce motif garde en copie : ceux de ses entrees et de ses sorties (les liquides n'en sont pas). */
    public List<ItemStack> copiedStacks() {
        List<ItemStack> out = new ArrayList<>();
        for (List<CraftingMemory.Contents.Entry> entries : List.of(inputEntries, outputEntries)) {
            for (CraftingMemory.Contents.Entry entry : entries) {
                if (entry.key() instanceof CraftKey.ItemKey item) {
                    out.add(item.stack().stack());
                }
            }
        }
        return out;
    }

    /** Les liquides que ce motif garde en copie, avec leurs composants : ceux de ses entrees et de ses sorties. */
    public List<FluidStack> copiedFluids() {
        List<FluidStack> out = new ArrayList<>();
        for (List<CraftingMemory.Contents.Entry> entries : List.of(inputEntries, outputEntries)) {
            for (CraftingMemory.Contents.Entry entry : entries) {
                if (entry.key() instanceof CraftKey.FluidKey fluid) {
                    out.add(fluid.template());
                }
            }
        }
        return out;
    }

    /** Un motif utilisable a au moins une entree et une sortie. */
    public boolean isValid() {
        return !inputEntries.isEmpty() && !outputEntries.isEmpty();
    }

    @Override
    public String kind() {
        return "processing";
    }

    /** Entrees regroupees par cle, dans l'ordre des cases. */
    @Override
    public Map<CraftKey, Long> inputs() {
        return merge(inputEntries);
    }

    /** Sorties regroupees par cle, dans l'ordre des cases : la premiere est la sortie principale. */
    @Override
    public Map<CraftKey, Long> outputs() {
        return merge(outputEntries);
    }

    private static Map<CraftKey, Long> merge(List<CraftingMemory.Contents.Entry> entries) {
        Map<CraftKey, Long> out = new LinkedHashMap<>();
        for (CraftingMemory.Contents.Entry entry : entries) {
            out.merge(entry.key(), entry.amount(), Long::sum);
        }
        return Collections.unmodifiableMap(out);
    }

    /** Le reseau ne paie rien : la machine se sert sur sa propre batterie. */
    @Override
    public int energyPerOperation() {
        return 0;
    }
}
