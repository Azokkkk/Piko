package fr.piko.storage;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import fr.piko.filter.PikoFilter;
import fr.piko.registry.PikoDataComponents;
import fr.piko.storage.craft.CraftingMemory;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

/**
 * Les piles qu'un objet peut garder en copie : celles d'un motif (entrees et sorties, objets et liquides), celles d'un filtre de tuyau (ses
 * modeles) et, plus generalement, toute pile choisie par le joueur qui finit dans un objet. Un seul predicat, {@link #encodable}, pour la
 * case de l'encodeur, le remplissage de JEI, les paquets, la gravure, la lecture d'un monde et les modeles du filtre. Un liquide
 * ({@link FluidStack}) porte des composants comme un objet, n'importe lesquels : un client modifie en envoie ce qu'il veut dans un paquet, et
 * le serveur ne croit que lui-meme ; il passe donc par la meme regle, mesure avec le codec du liquide.
 * <p>
 * Pourquoi : un objet qui garde une copie d'une pile garde aussi ce que cette pile porte. Sans regle, un motif peut copier une boite de Shulker
 * pleine, la boite peut ranger un motif, le motif copier la boite... : une chaine sans borne, dont l'encodage depasse un jour la limite des
 * paquets et deconnecte tous ceux qui voient l'objet (« un objet qui bannit »). La boite de Shulker coupe sa propre chaine
 * ({@code canFitInsideContainerItems}) ; la copie, elle, la prolongerait. Sont refusees :
 * <ul>
 * <li>une pile qui porte un contenu : {@code minecraft:container} ou {@code minecraft:bundle_contents} non vides, la grille du terminal de
 * fabrication sans fil ({@code piko:crafting_grid}), la memoire d'une tache ({@code piko:crafting_memory}), le reglage d'un filtre de tuyau
 * ({@code piko:pipe_filter}) ; on regarde le contenu, pas la presence du composant (une boite vide garde un composant vide) ;</li>
 * <li>une pile qui est un motif grave (de fabrication ou de traitement) ;</li>
 * <li>toute autre pile dont l'encodage depasse {@value #MAX_BYTES} octets, mesure par le codec : le contenu d'un objet d'un autre mod (sac a
 * dos, coffre portatif) tient dans cette borne ou il est refuse.</li>
 * </ul>
 * Une boite de Shulker vide, un sac vide, un terminal sans fil a grille vide et un motif vierge restent permis : l'autocraft des boites
 * marche. Avec ces regles, un objet qui garde des copies ne peut contenir au plus que des piles sans contenu, de {@value #MAX_BYTES} octets
 * chacune : la taille d'un motif ou d'un filtre ne depend plus de ce qu'on lui a donne.
 * <p>
 * A la lecture ({@link #guarded}, {@link #sanitized}), un motif lu avec une pile refusee est illisible : le composant manque a l'objet, qui se
 * charge quand meme et n'est plus un motif ({@code Pattern.of} est vide, l'ecran d'acces le voile en rouge ; la sortie de l'encodeur accepte un
 * tel objet, pour le re-graver). La lecture refuse le contenu et les motifs comme l'ecriture, mais sa borne de taille vaut le double
 * ({@link #MAX_READ_BYTES}) : une mise a jour d'un mod qui grossit de quelques octets l'encodage d'une pile gravee pres de la borne ne tue pas un
 * motif legitime. Le filtre de tuyau, deja en service, ne devient jamais illisible : un modele refuse devient l'objet nu, et le filtre garde
 * son comportement.
 */
public final class PatternStacks {
    private static final Logger LOGGER = LogUtils.getLogger();
    /**
     * La borne d'une pile copiee, en octets de son encodage NBT (le codec d'{@link ItemStack}, qui ecrit ce qui est sauvegarde et, de tres
     * pres, ce que les paquets envoient). Mesuree sur les objets ordinaires d'une recette (test {@code ordinaryRecipeItemsFitTheBound}) : livre
     * a huit enchantements 322 octets, potions a cinq effets 720, outil nomme et enchante 376, plastron Nova a tous les modules 358, livre
     * signe de trois pages 953, et le plus gros, la fusee que l'etabli sait faire au mieux (7 etoiles de 8 couleurs et 8 fondus, trainee et
     * scintillement) 1 114. 1 Kio refusait cette fusee, 2 Kio les admet tous : un motif ou un filtre pese au plus douze fois cela.
     */
    public static final int MAX_BYTES = 2048;
    /**
     * La borne de la lecture : le double de celle de l'ecriture. Le contenu et les motifs gravés y sont refuses comme a l'ecriture, mais un motif
     * grave sous {@link #MAX_BYTES} dont l'encodage grossit de quelques octets (mise a jour d'un mod ou de NeoForge) reste lisible : un motif
     * illisible est un objet mort.
     */
    public static final int MAX_READ_BYTES = 2 * MAX_BYTES;

    private PatternStacks() {}

    /**
     * Cette pile peut-elle etre copiee dans un objet ? Le predicat des chemins du joueur et des paquets, qui ont un monde. JEI le demande a
     * chaque image pour chaque variante d'un ingredient : une pile sans composant propre et sans contenu passe avant tout calcul.
     */
    public static boolean encodable(ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty() || stack.getComponentsPatch().isEmpty() && holds(stack) == null) {
            return true;
        }
        return encodable(stack, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    /** Le meme predicat, mesure avec ces {@code ops} (ceux de la lecture en cours, ou {@link NbtOps#INSTANCE} sans registres). */
    public static <T> boolean encodable(ItemStack stack, DynamicOps<T> ops) {
        return refusal(stack, ops, MAX_BYTES) == null;
    }

    /** Le meme predicat pour un liquide : un {@link FluidStack} porte des composants comme une pile d'objet, et la meme borne s'y applique. */
    public static boolean encodable(FluidStack fluid, HolderLookup.Provider registries) {
        if (fluid.isEmpty() || fluid.getComponentsPatch().isEmpty() && holds(fluid) == null) {
            return true;
        }
        return encodable(fluid, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    public static <T> boolean encodable(FluidStack fluid, DynamicOps<T> ops) {
        return refusal(fluid, ops, MAX_BYTES) == null;
    }

    /** Pourquoi la pile est refusee a l'ecriture (pour le journal), ou {@code null} si elle est acceptee. Une pile vide n'a rien a copier : acceptee. */
    @Nullable
    public static <T> String refusal(ItemStack stack, DynamicOps<T> ops) {
        return refusal(stack, ops, MAX_BYTES);
    }

    // la meme question, avec la borne de taille qu'on lui donne : MAX_BYTES a l'ecriture, MAX_READ_BYTES a la lecture
    @Nullable
    private static <T> String refusal(ItemStack stack, DynamicOps<T> ops, int limit) {
        if (stack.isEmpty()) {
            return null;
        }
        String holds = holds(stack);
        if (holds != null) {
            return holds;
        }
        // sans composant propre, une pile ne porte que son objet et son nombre : rien a mesurer
        return stack.getComponentsPatch().isEmpty() ? null : tooBig(size(stack, ops), limit);
    }

    @Nullable
    private static <T> String refusal(FluidStack fluid, DynamicOps<T> ops, int limit) {
        if (fluid.isEmpty()) {
            return null;
        }
        String holds = holds(fluid);
        if (holds != null) {
            return holds;
        }
        return fluid.getComponentsPatch().isEmpty() ? null : tooBig(size(fluid, ops), limit);
    }

    @Nullable
    private static String tooBig(int size, int limit) {
        if (size < 0) {
            return "pile qui ne s'ecrit pas";
        }
        return size > limit ? "pile de " + size + " octets, la borne est de " + limit : null;
    }

    /** Ce que la pile (d'objet ou de liquide) porte qui la rend refusee, ou {@code null} : un contenu, ou un motif grave. */
    @Nullable
    private static String holds(DataComponentHolder holder) {
        ItemContainerContents container = holder.get(DataComponents.CONTAINER);
        if (container != null && container.nonEmptyStream().findAny().isPresent()) {
            return "conteneur non vide";
        }
        BundleContents bundle = holder.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) {
            return "sac non vide";
        }
        ItemContainerContents grid = holder.get(PikoDataComponents.CRAFTING_GRID.get());
        if (grid != null && grid.nonEmptyStream().findAny().isPresent()) {
            return "grille de terminal sans fil chargee";
        }
        CraftingMemory.Contents memory = holder.get(PikoDataComponents.CRAFTING_MEMORY.get());
        if (memory != null && !memory.entries().isEmpty()) {
            return "memoire de tache";
        }
        PikoFilter filter = holder.get(PikoDataComponents.PIPE_FILTER.get());
        if (filter != null && filter.count() > 0) {
            return "filtre de tuyau regle";
        }
        // un motif grave, de l'un ou l'autre type (la meme question que Pattern.of)
        return holder.has(PikoDataComponents.CRAFTING_PATTERN.get()) || holder.has(PikoDataComponents.PROCESSING_PATTERN.get()) ? "motif grave" : null;
    }

    /**
     * La taille de la pile, en octets de son encodage NBT (un exemplaire : le nombre ne pese rien) ; {@code -1} si elle ne s'encode pas.
     * C'est la mesure de la borne, aussi pour les tests et le journal.
     */
    public static int size(ItemStack stack, HolderLookup.Provider registries) {
        return size(stack, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    public static <T> int size(ItemStack stack, DynamicOps<T> ops) {
        return nbtBytes(ItemStack.CODEC.encodeStart(ops, stack.copyWithCount(1)).result(), ops);
    }

    /** La taille d'un liquide, en octets de son encodage NBT (le codec du liquide, composants compris) ; {@code -1} s'il ne s'encode pas. */
    public static int size(FluidStack fluid, HolderLookup.Provider registries) {
        return size(fluid, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    public static <T> int size(FluidStack fluid, DynamicOps<T> ops) {
        return nbtBytes(FluidStack.CODEC.encodeStart(ops, fluid.copyWithAmount(1)).result(), ops);
    }

    private static <T> int nbtBytes(Optional<T> encoded, DynamicOps<T> ops) {
        if (encoded.isEmpty()) {
            return -1;
        }
        Tag tag = encoded.get() instanceof Tag direct ? direct : ops.convertTo(NbtOps.INSTANCE, encoded.get());
        DataOutputStream counter = new DataOutputStream(OutputStream.nullOutputStream());
        try {
            NbtIo.writeAnyTag(tag, counter);
        } catch (IOException e) {
            return -1;
        }
        return counter.size();
    }

    /** L'objet nu : un exemplaire, sans composant, que le filtre garde a la place d'un modele refuse. Une pile nue ne porte rien : elle passe toujours. */
    public static ItemStack bare(ItemStack stack) {
        return new ItemStack(stack.getItem());
    }

    /**
     * Un codec de motif qui refuse a la lecture, avec ses piles ({@code stacks}), ce que {@link #encodable} refuse (avec la borne de
     * {@link #MAX_READ_BYTES} pour la taille) : le motif est alors une erreur
     * sans valeur partielle, donc illisible (le composant manque a l'objet, qui se charge). L'ecriture, elle, ne refuse jamais : un objet qui porte
     * deja une pile refusee (monde d'avant la regle, commande) ne doit pas disparaitre a la sauvegarde. Les erreurs du codec d'origine passent telles quelles.
     */
    public static <P> MapCodec<P> guarded(MapCodec<P> codec, Function<P, List<ItemStack>> stacks) {
        return guarded(codec, stacks, pattern -> List.of());
    }

    /** Comme {@link #guarded(MapCodec, Function)}, avec aussi les liquides que le motif garde en copie. */
    public static <P> MapCodec<P> guarded(MapCodec<P> codec, Function<P, List<ItemStack>> stacks, Function<P, List<FluidStack>> fluids) {
        return new MapCodec<>() {
            @Override
            public <T> Stream<T> keys(DynamicOps<T> ops) {
                return codec.keys(ops);
            }

            @Override
            public <T> DataResult<P> decode(DynamicOps<T> ops, MapLike<T> input) {
                return codec.decode(ops, input).flatMap(read -> {
                    for (ItemStack stack : stacks.apply(read)) {
                        String reason = refusal(stack, ops, MAX_READ_BYTES);
                        if (reason != null) {
                            return DataResult.error(() -> "Pile refusee dans un motif (" + reason + ") : " + stack);
                        }
                    }
                    for (FluidStack fluid : fluids.apply(read)) {
                        String reason = refusal(fluid, ops, MAX_READ_BYTES);
                        if (reason != null) {
                            return DataResult.error(() -> "Liquide refuse dans un motif (" + reason + ") : " + fluid);
                        }
                    }
                    return DataResult.success(read);
                });
            }

            @Override
            public <T> RecordBuilder<T> encode(P input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
                return codec.encode(input, ops, prefix);
            }

            @Override
            public String toString() {
                return "PatternStacks.guarded[" + codec + "]";
            }
        };
    }

    /**
     * Un codec de liste de piles (les modeles d'un filtre de tuyau, deja en service) qui ne refuse jamais une lecture : un modele refuse est
     * remplace, a sa place, par l'objet nu (un exemplaire, sans composant : une pile nue ne porte rien, elle passe toujours), et une ligne du
     * journal le dit. Le filtre ne compare que l'objet ({@code PikoFilter#allows}) : il se comporte exactement comme avant, avec son reglage et
     * ses autres modeles ; seule l'infobulle montre l'objet sans ses composants.
     */
    public static Codec<List<ItemStack>> sanitized(Codec<List<ItemStack>> codec, String owner) {
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<List<ItemStack>, T>> decode(DynamicOps<T> ops, T input) {
                return codec.decode(ops, input).map(read -> read.mapFirst(stacks -> {
                    List<ItemStack> kept = new ArrayList<>(stacks.size());
                    for (ItemStack stack : stacks) {
                        String reason = refusal(stack, ops, MAX_READ_BYTES);
                        if (reason != null) {
                            LOGGER.warn("{} : modele remplace par l'objet nu a la lecture ({}) : {}", owner, reason, stack);
                            kept.add(bare(stack));
                        } else {
                            kept.add(stack);
                        }
                    }
                    return kept;
                }));
            }

            @Override
            public <T> DataResult<T> encode(List<ItemStack> input, DynamicOps<T> ops, T prefix) {
                return codec.encode(input, ops, prefix);
            }
        };
    }
}
