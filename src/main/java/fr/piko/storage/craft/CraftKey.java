package fr.piko.storage.craft;

import fr.piko.api.storage.StackKey;

import fr.piko.api.text.Grouping;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.storage.CraftingPattern;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * Cle generique d'une ressource de fabrication : un objet (objet + composants), un liquide (liquide + composants) ou un produit chimique de
 * Mekanism (son identifiant, comme partout dans Piko : aucune classe de Mekanism ici).
 * Elle ne porte jamais de quantite : la quantite vit a cote, en unites (objets) ou en mB (liquides, produits chimiques).
 */
public sealed interface CraftKey permits CraftKey.ItemKey, CraftKey.FluidKey, CraftKey.ChemicalKey {
    // champ "type" (item, fluid ou chemical) qui distribue vers le codec de la cle ; un type inconnu est une erreur, pas une exception
    Codec<CraftKey> CODEC = Codec.STRING.partialDispatch("type",
            key -> DataResult.success(typeOf(key)),
            type -> switch (type) {
                case "item" -> DataResult.success(ItemKey.MAP_CODEC);
                case "fluid" -> DataResult.success(FluidKey.MAP_CODEC);
                case "chemical" -> DataResult.success(ChemicalKey.MAP_CODEC);
                default -> DataResult.error(() -> "Type de cle inconnu : " + type);
            });

    StreamCodec<RegistryFriendlyByteBuf, CraftKey> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CraftKey decode(RegistryFriendlyByteBuf buf) {
            // 0 objet, 1 liquide (l'ancien booleen), 2 produit chimique
            return switch (buf.readByte()) {
                case 1 -> new FluidKey(FluidStack.STREAM_CODEC.decode(buf));
                case 2 -> new ChemicalKey(ResourceLocation.STREAM_CODEC.decode(buf));
                default -> new ItemKey(new StackKey(ItemStack.STREAM_CODEC.decode(buf)));
            };
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, CraftKey key) {
            switch (key) {
                case ItemKey item -> {
                    buf.writeByte(0);
                    ItemStack.STREAM_CODEC.encode(buf, item.stack().stack());
                }
                case FluidKey fluid -> {
                    buf.writeByte(1);
                    FluidStack.STREAM_CODEC.encode(buf, fluid.template());
                }
                case ChemicalKey chemical -> {
                    buf.writeByte(2);
                    ResourceLocation.STREAM_CODEC.encode(buf, chemical.id());
                }
            }
        }
    };

    private static String typeOf(CraftKey key) {
        return switch (key) {
            case ItemKey item -> "item";
            case FluidKey fluid -> "fluid";
            case ChemicalKey chemical -> "chemical";
        };
    }

    /** Cle d'un objet, quelle que soit la quantite de la pile. */
    static CraftKey of(ItemStack stack) {
        return new ItemKey(new StackKey(stack));
    }

    /** Cle d'un liquide, quelle que soit la quantite de la pile. */
    static CraftKey of(FluidStack stack) {
        return new FluidKey(stack);
    }

    /** Cle d'un produit chimique de Mekanism, par son identifiant. */
    static CraftKey chemical(ResourceLocation id) {
        return new ChemicalKey(id);
    }

    /** Vrai si la quantite se compte en mB (un liquide, un produit chimique), faux pour un objet. */
    default boolean inMillibuckets() {
        return !(this instanceof ItemKey);
    }

    /** Unites de memoire occupees par {@code amount} : un objet = 1, 1 000 mB de liquide ou de produit chimique = 1 (arrondi au-dessus). */
    long units(long amount);

    /**
     * Icone d'affichage : l'objet, le seau rempli du liquide (vide si le liquide n'a pas de seau), ou une cuve chimique de base remplie du
     * produit (vide sans Mekanism).
     */
    ItemStack icon();

    Component name();

    /** Vrai si la cle ne designe rien : une pile vide, ou un liquide vide. Un paquet du client ne doit jamais en faire une cible. */
    boolean isEmpty();

    /** Quantite pour l'affichage : le nombre pour un objet, « n mB » pour un liquide. */
    Component amountText(long amount);

    /**
     * La quantite pour un message que le serveur ecrit (« Fabrication lancee : ... ») : le serveur ne connait pas la langue du joueur, les
     * milliers sont groupes par la regle neutre de {@link Grouping#grouped(long)} pour un objet (« 16 000 ») comme pour un liquide
     * (« 16 000 mB »).
     */
    Component messageAmount(long amount);

    record ItemKey(StackKey stack) implements CraftKey {
        public static final MapCodec<ItemKey> MAP_CODEC = ItemStack.CODEC.xmap(
                stack -> new ItemKey(new StackKey(stack)), key -> key.stack().stack()).fieldOf("stack");

        @Override
        public long units(long amount) {
            return amount;
        }

        @Override
        public ItemStack icon() {
            return stack.stack().copy();
        }

        @Override
        public Component name() {
            return stack.stack().getHoverName();
        }

        @Override
        public boolean isEmpty() {
            return stack.stack().isEmpty();
        }

        @Override
        public Component amountText(long amount) {
            return Component.literal(Long.toString(amount));
        }

        @Override
        public Component messageAmount(long amount) {
            return Component.literal(Grouping.grouped(amount));
        }
    }

    record FluidKey(FluidStack template) implements CraftKey {
        public static final MapCodec<FluidKey> MAP_CODEC = FluidStack.CODEC.xmap(FluidKey::new, FluidKey::template).fieldOf("fluid");

        public FluidKey {
            template = template.copyWithAmount(1);
        }

        @Override
        public long units(long amount) {
            return Math.ceilDiv(amount, 1000L);
        }

        @Override
        public ItemStack icon() {
            return FluidUtil.getFilledBucket(template);
        }

        @Override
        public Component name() {
            return template.getHoverName();
        }

        @Override
        public boolean isEmpty() {
            return template.isEmpty();
        }

        @Override
        public Component amountText(long amount) {
            return Component.translatable("gui.piko.craft.mb", amount);
        }

        @Override
        public Component messageAmount(long amount) {
            return Component.translatable("gui.piko.craft.mb", Grouping.grouped(amount));
        }

        // FluidStack n'a pas d'egalite par valeur : on compare liquide et composants, sans la quantite
        @Override
        public boolean equals(Object other) {
            return other instanceof FluidKey key && FluidStack.isSameFluidSameComponents(template, key.template);
        }

        @Override
        public int hashCode() {
            return FluidStack.hashFluidAndComponents(template);
        }
    }

    /**
     * Un produit chimique de Mekanism, par son identifiant : la cle se lit et s'ecrit sans Mekanism (un monde ouvert sans lui garde ses motifs),
     * et seuls son nom et son icone le demandent.
     */
    record ChemicalKey(ResourceLocation id) implements CraftKey {
        public static final MapCodec<ChemicalKey> MAP_CODEC = ResourceLocation.CODEC.xmap(ChemicalKey::new, ChemicalKey::id).fieldOf("chemical");
        /** Le produit vide de Mekanism : jamais une cle valable. */
        private static final ResourceLocation EMPTY = ResourceLocation.fromNamespaceAndPath(MekanismCompat.MOD_ID, "empty");

        @Override
        public long units(long amount) {
            return Math.ceilDiv(amount, 1000L);
        }

        @Override
        public ItemStack icon() {
            return MekanismCompat.tankIcon(id);
        }

        @Override
        public Component name() {
            return MekanismCompat.name(id);
        }

        @Override
        public boolean isEmpty() {
            return EMPTY.equals(id);
        }

        @Override
        public Component amountText(long amount) {
            return Component.translatable("gui.piko.craft.mb", amount);
        }

        @Override
        public Component messageAmount(long amount) {
            return Component.translatable("gui.piko.craft.mb", Grouping.grouped(amount));
        }
    }
}
