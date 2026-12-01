package fr.piko.api.energy;

import fr.piko.api.pipe.PipeTier;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Les cables, batteries, panneaux solaires et tuyaux d'un addon, faits par Piko : un addon enregistre son palier dans
 * {@code piko:cable_tier}, {@code piko:battery_tier}, {@code piko:solar_tier} ou {@code piko:pipe_tier}, puis son bloc avec l'une de ces
 * methodes, dans le fournisseur d'un {@code DeferredRegister} de blocs. Le bloc rendu est celui de Piko : il rejoint les memes reseaux, a le
 * meme ecran, et la batterie garde son energie en objet (avec le butin de {@code PikoEnergyLoot.battery}). Le palier n'est lu qu'au premier
 * usage : il peut etre enregistre apres le bloc.
 *
 * <p>Chaque methode a une forme sans proprietes (celles des blocs de Piko) et une forme qui prend les proprietes de l'addon.
 */
public final class PikoEnergyBlocks {
    /** Ce que Piko installe : les constructeurs de ses blocs. Des proprietes {@code null} veulent dire celles de Piko. */
    public interface Factory {
        Block cable(Supplier<? extends CableTier> tier, @Nullable BlockBehaviour.Properties properties);

        Block battery(Supplier<? extends BatteryTier> tier, @Nullable BlockBehaviour.Properties properties);

        Block solarPanel(Supplier<? extends SolarTier> tier, @Nullable BlockBehaviour.Properties properties);

        Block itemPipe(Supplier<? extends PipeTier> tier, @Nullable BlockBehaviour.Properties properties);

        /** {@code gas} : un tuyau a gaz, qui ne se relie qu'aux tuyaux a gaz et ne porte que des gaz. */
        Block fluidPipe(Supplier<? extends PipeTier> tier, @Nullable BlockBehaviour.Properties properties, boolean gas);
    }

    @Nullable
    private static volatile Factory factory;

    private PikoEnergyBlocks() {}

    /** Reserve a Piko, qui l'appelle une fois a sa construction. Un second appel est refuse. */
    public static synchronized void install(Factory installed) {
        if (factory != null) {
            throw new IllegalStateException("La fabrique des blocs d'energie de Piko est deja installee");
        }
        if (installed == null) {
            throw new IllegalArgumentException("fabrique nulle");
        }
        factory = installed;
    }

    /** Vrai une fois Piko construit. */
    public static boolean isInstalled() {
        return factory != null;
    }

    /** Un cable d'energie : il relie les blocs d'energie, et le cable le plus lent d'un reseau en fixe le debit. */
    public static Block cable(Supplier<? extends CableTier> tier) {
        return factory("cable").cable(tier, null);
    }

    public static Block cable(Supplier<? extends CableTier> tier, BlockBehaviour.Properties properties) {
        return factory("cable").cable(tier, properties);
    }

    /** Une batterie : l'avant donne, les autres faces recoivent (reglables a l'ecran), et elle garde son energie une fois cassee. */
    public static Block battery(Supplier<? extends BatteryTier> tier) {
        return factory("batterie").battery(tier, null);
    }

    public static Block battery(Supplier<? extends BatteryTier> tier, BlockBehaviour.Properties properties) {
        return factory("batterie").battery(tier, properties);
    }

    /** Un panneau solaire : il produit de jour a ciel ouvert (moitie sous la pluie) et pousse son energie sur les cotes et en dessous. */
    public static Block solarPanel(Supplier<? extends SolarTier> tier) {
        return factory("panneau solaire").solarPanel(tier, null);
    }

    public static Block solarPanel(Supplier<? extends SolarTier> tier, BlockBehaviour.Properties properties) {
        return factory("panneau solaire").solarPanel(tier, properties);
    }

    /** Un tuyau d'objets, qui rejoint les tuyaux d'objets de Piko. */
    public static Block itemPipe(Supplier<? extends PipeTier> tier) {
        return factory("tuyau").itemPipe(tier, null);
    }

    public static Block itemPipe(Supplier<? extends PipeTier> tier, BlockBehaviour.Properties properties) {
        return factory("tuyau").itemPipe(tier, properties);
    }

    /** Un tuyau de liquide, qui rejoint les tuyaux de liquide de Piko. */
    public static Block fluidPipe(Supplier<? extends PipeTier> tier) {
        return factory("tuyau").fluidPipe(tier, null, false);
    }

    public static Block fluidPipe(Supplier<? extends PipeTier> tier, BlockBehaviour.Properties properties) {
        return factory("tuyau").fluidPipe(tier, properties, false);
    }

    /** Un tuyau a gaz, qui rejoint les tuyaux a gaz de Piko. */
    public static Block gasPipe(Supplier<? extends PipeTier> tier) {
        return factory("tuyau").fluidPipe(tier, null, true);
    }

    public static Block gasPipe(Supplier<? extends PipeTier> tier, BlockBehaviour.Properties properties) {
        return factory("tuyau").fluidPipe(tier, properties, true);
    }

    private static Factory factory(String what) {
        Factory installed = factory;
        if (installed == null) {
            throw new IllegalStateException("Piko n'est pas charge : impossible de creer le bloc (" + what + ")");
        }
        return installed;
    }
}
