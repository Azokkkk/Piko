package fr.piko.tool;

import fr.piko.Piko;
import fr.piko.api.infusion.InfusionEffect;
import fr.piko.api.infusion.InfusionTarget;
import fr.piko.api.infusion.InfusionType;
import fr.piko.fluid.PikoFluid;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Impregnations : appliquees a l'autel avec un liquide (quantite en mB)
 * ou un catalyseur. Chacune occupe un emplacement de l'outil ou de la piece d'armure stellaire, et ne va que sur ce qu'elle vise.
 */
public enum Infusion {
    CELERITY("celerity", 0xFF9B5CFF, InfusionTarget.TOOL, () -> PikoFluids.get(PikoFluid.MOLTEN_STELLARITE).source().get(), 250, null),
    FORTUNE("fortune", 0xFFFF4FD8, InfusionTarget.TOOL, () -> PikoFluids.get(PikoFluid.LIQUID_NEBULA).source().get(), 250, null),
    SILK_TOUCH("silk_touch", 0xFFFFD23A, InfusionTarget.TOOL, () -> PikoFluids.get(PikoFluid.MOLTEN_GOLD).source().get(), 250, null),
    AUTOSMELT("autosmelt", 0xFFFF6A2A, InfusionTarget.TOOL, () -> Fluids.LAVA, 1000, null),
    TEMPER("temper", 0xFF5FD0FF, InfusionTarget.ALL, () -> PikoFluids.get(PikoFluid.COOLANT).source().get(), 500, null),
    ECHO("echo", 0xFFA0FFE8, InfusionTarget.ALL, () -> PikoFluids.get(PikoFluid.ETHER).source().get(), 250, null),
    OVERCHARGE("overcharge", 0xFFFF5FD0, InfusionTarget.TOOL, () -> PikoFluids.get(PikoFluid.STELLAR_PLASMA).source().get(), 250, null),
    REACH("reach", 0xFFFF4F4F, InfusionTarget.TOOL, null, 0, () -> Items.REDSTONE_BLOCK),
    MAGNET("magnet", 0xFFE86FFF, InfusionTarget.TOOL, null, 0, () -> PikoItems.NEBULA_CRYSTAL.get()),
    // armure stellaire, une impregnation par piece
    BUBBLE("bubble", 0xFF5FC8FF, InfusionTarget.HEAD, null, 0, () -> Items.PUFFERFISH),
    EMBER("ember", 0xFFFF7A3A, InfusionTarget.CHEST, null, 0, () -> Items.MAGMA_CREAM),
    STRIDE("stride", 0xFFB4FF6A, InfusionTarget.LEGS, null, 0, () -> Items.SUGAR),
    FEATHER("feather", 0xFFE8E8F8, InfusionTarget.FEET, null, 0, () -> Items.PHANTOM_MEMBRANE),
    // par sorte d'outil : chacune a son catalyseur, que forCatalyst ne confond avec aucun autre ni avec un lingot de palier.
    // Toujours a la fin de l'enum : les objets rangent l'identifiant texte, mais l'ordre fixe celui des pages de JEI.
    WORLD_CLEAVER("world_cleaver", 0xFFFF3F6A, InfusionTarget.SWORD, null, 0, () -> PikoItems.CELESTIUM_INGOT.get()),
    REAPING("reaping", 0xFF7FE07A, InfusionTarget.SWORD, null, 0, () -> Items.RABBIT_FOOT),
    FELLER("feller", 0xFFC8954A, InfusionTarget.AXE, null, 0, () -> Items.GOLDEN_APPLE),
    VEIN("vein", 0xFF6FE8FF, InfusionTarget.PICKAXE, null, 0, () -> PikoItems.CELESTIAL_SHARD.get()),
    LANDSLIDE("landslide", 0xFFE8D27A, InfusionTarget.SHOVEL, null, 0, () -> Items.TNT);

    /** Vitesse en plus des jambieres en Elan (multiplie la vitesse de base). */
    public static final double STRIDE_SPEED = 0.15;

    /**
     * Coupe-Monde : +25 % des degats de l'epee (poing compris). Il ne s'ajoute pas a Tranchant : l'epee garde le plus fort des deux bonus,
     * comme les impregnations « enchantement » gardent le plus haut niveau.
     */
    public static final float WORLD_CLEAVER_BONUS = 0.25f;

    /** Plafonds de la casse en chaine, bloc casse compris : Abatteur (bucherons), Filon (minerais), Eboulement (sable et gravier). */
    public static final int FELLER_MAX = 64;
    public static final int VEIN_MAX = 32;
    public static final int LANDSLIDE_MAX = 32;

    /** Energie stockee par un outil en Surcharge, et cout par bloc. */
    public static final int OVERCHARGE_CAPACITY = 100_000;
    public static final int OVERCHARGE_COST = 200;

    private final String id;
    private final int color;
    private final InfusionTarget target;
    @Nullable
    private final Supplier<Fluid> fluid;
    private final int amount;
    @Nullable
    private final Supplier<Item> catalyst;

    Infusion(String id, int color, InfusionTarget target, @Nullable Supplier<Fluid> fluid, int amount, @Nullable Supplier<Item> catalyst) {
        this.id = id;
        this.color = color;
        this.target = target;
        this.fluid = fluid;
        this.amount = amount;
        this.catalyst = catalyst;
    }

    public String id() {
        return id;
    }

    public int color() {
        return color;
    }

    public int amount() {
        return amount;
    }

    public InfusionTarget target() {
        return target;
    }

    /**
     * L'impregnation convient-elle a cet objet ? Les outils prennent les leurs, chaque sorte d'outil et chaque piece d'armure stellaire la
     * sienne, et Trempe et Echo vont partout.
     */
    public boolean fits(ItemStack stack) {
        return InfusionFit.fits(target, stack);
    }

    /** Liquide a verser dans l'autel, ou null pour une impregnation a catalyseur. */
    @Nullable
    public Fluid fluid() {
        return fluid == null ? null : fluid.get();
    }

    /** Objet a poser dans l'emplacement de catalyseur, ou null. */
    @Nullable
    public Item catalyst() {
        return catalyst == null ? null : catalyst.get();
    }

    public String translationKey() {
        return "infusion.piko." + id;
    }

    /** Identifiant dans le registre {@code piko:infusion}. */
    public ResourceLocation key() {
        return Piko.id(id);
    }

    /**
     * Impregnations « enchantement » : Celerite = Efficacite III, Fortune nebulaire = Fortune II, Toucher delicat, Trempe = Solidite III,
     * Moisson = Butin II (epee) ; Bulle = Respiration III et Affinite aquatique, Braise = Protection contre le feu IV, Plume = Chute amortie IV.
     */
    public Map<ResourceKey<Enchantment>, Integer> enchantments() {
        return switch (this) {
            case CELERITY -> Map.of(Enchantments.EFFICIENCY, 3);
            case FORTUNE -> Map.of(Enchantments.FORTUNE, 2);
            case SILK_TOUCH -> Map.of(Enchantments.SILK_TOUCH, 1);
            case TEMPER -> Map.of(Enchantments.UNBREAKING, 3);
            case REAPING -> Map.of(Enchantments.LOOTING, 2);
            case BUBBLE -> Map.of(Enchantments.RESPIRATION, 3, Enchantments.AQUA_AFFINITY, 1);
            case EMBER -> Map.of(Enchantments.FIRE_PROTECTION, 4);
            case FEATHER -> Map.of(Enchantments.FEATHER_FALLING, 4);
            default -> Map.of();
        };
    }

    /** L'entree du registre, faite des valeurs de l'impregnation ; ses effets restent dans le code de Piko. */
    InfusionType toType() {
        return new InfusionType(color, target, fluid, amount, catalyst, enchantments(), InfusionEffect.NONE);
    }

    public boolean matches(FluidStack stack) {
        return fluid != null && !stack.isEmpty() && stack.getFluid().isSame(fluid.get());
    }

    public boolean matches(ItemStack stack) {
        return catalyst != null && stack.is(catalyst.get());
    }

    @Nullable
    public static Infusion byId(String id) {
        for (Infusion infusion : values()) {
            if (infusion.id.equals(id)) {
                return infusion;
            }
        }
        return null;
    }

    @Nullable
    public static Infusion forFluid(FluidStack stack) {
        for (Infusion infusion : values()) {
            if (infusion.matches(stack)) {
                return infusion;
            }
        }
        return null;
    }

    @Nullable
    public static Infusion forCatalyst(ItemStack stack) {
        for (Infusion infusion : values()) {
            if (infusion.matches(stack)) {
                return infusion;
            }
        }
        return null;
    }
}
