package fr.piko.machine;

import fr.piko.api.machine.Tierable;
import fr.piko.api.machine.MachineTier;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.MachineType;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * Machine de traitement. Son palier ({@link MachineTier#PROPERTY}) est dans son etat : il vient avec le bloc dans les sauvegardes et chez les
 * clients (l'ecran en depend), et une machine d'avant les paliers se lit au palier de base. Toutes les machines de traitement ont la propriete
 * (l'etat se construit avant que l'on connaisse la sorte), et toutes la changent desormais.
 */
public class ProcessingMachineBlock extends MachineBlock implements Tierable {
    /** Le type de machine, resolu au premier usage : le registre piko:machine_type se remplit apres celui des blocs. */
    private final ResourceKey<MachineType> type;
    private MachineKind kind;

    public ProcessingMachineBlock(ResourceKey<MachineType> type, Properties properties) {
        super(properties, PikoBlockEntities.PROCESSING_MACHINE);
        this.type = type;
    }

    public ResourceKey<MachineType> type() {
        return type;
    }

    public MachineKind kind() {
        if (kind == null) {
            kind = MachineKind.of(type);
        }
        return kind;
    }

    /** Seules les sortes a paliers prennent le kit (voir {@link MachineKind#tiered()}). */
    @Override
    public boolean tiered(BlockState state) {
        return kind().tiered();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MachineTier.PROPERTY);
    }
}
