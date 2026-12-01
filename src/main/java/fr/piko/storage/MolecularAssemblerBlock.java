package fr.piko.storage;

import fr.piko.api.storage.NetworkBlock;

import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * L'assembleur moleculaire : une machine qui fabrique une grille 3 x 3 a la fois et la rend au fournisseur de motifs qui la lui a donnee.
 * C'est un bloc du reseau ({@link NetworkBlock}), comme celui d'AE2 : il relie sur ses six faces, et un fournisseur ou une grappe colles a lui
 * sont sur le reseau du cable qui le touche. Un simple passage : ni ordinateur, ni lecteur, ni unite de calcul, ni porteur de motifs (le
 * graphe de {@link StorageNetworkManager} ne le classe nulle part). Comme dans AE2, le reseau porte de l'energie : l'assembleur garde sa
 * propre batterie, que le reseau remplit sans cable ({@link NetworkEnergy}) et qu'un cable d'energie peut aussi remplir. Sa pose et sa casse
 * invalident le reseau ({@link NetworkMachineBlock}). Comme un cable, un assembleur colle a deux reseaux les joint : s'ils ont chacun un
 * ordinateur central, le reseau joint en a deux, ce que l'ecran des ordinateurs et le journal disent
 * ({@link StorageNetworkManager.Graph#severalControllers}). Orientable, avec
 * {@code LIT} (une grille progresse : l'objet fabrique flotte dans la chambre de verre) et {@code POWERED} (il a du courant).
 */
public class MolecularAssemblerBlock extends NetworkMachineBlock {
    public MolecularAssemblerBlock(Properties properties) {
        super(properties, PikoBlockEntities.MOLECULAR_ASSEMBLER);
    }

    /** Des etincelles dans la chambre de verre (au lieu de celles de l'ecran, qui sont celles des autres machines). */
    @Override
    protected void workingParticles(Direction facing, Level level, BlockPos pos, RandomSource random) {
        Vec3 chamber = modelPoint(pos, facing, 4 + random.nextFloat() * 8, 4 + random.nextFloat() * 8, 4 + random.nextFloat() * 8);
        level.addParticle(ParticleTypes.ELECTRIC_SPARK, chamber.x, chamber.y, chamber.z, 0, 0, 0);
    }
}
