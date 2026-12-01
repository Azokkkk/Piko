package fr.piko.block;

import fr.piko.api.machine.OrientedMachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;

import fr.piko.registry.PikoBlocks;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * Machine orientable (facade vers le joueur). LIT : elle travaille (ecran anime, particules, son).
 * POWERED : elle a du courant (voyant vert sur la facade). COVERED : un bloc est pose dessus ; une machine au bati industriel
 * cache alors ce qui depasse de son chapeau et montre son joint (industrial_dock).
 */
public class MachineBlock extends OrientedMachineBlock {
    public static final DirectionProperty FACING = OrientedMachineBlock.FACING;
    public static final BooleanProperty LIT = OrientedMachineBlock.LIT;
    public static final BooleanProperty POWERED = OrientedMachineBlock.POWERED;
    public static final BooleanProperty COVERED = BooleanProperty.create("covered");
    /**
     * Machines sculptees une a une : montants, panneaux en retrait d'un pixel, dessus
     * decoupe. Leur modele n'est pas un cube plein, seul leur socle (16 x 2 x 16) l'est.
     */
    public static final Set<String> SCULPTED = Set.of("crusher", "purifier", "electric_furnace", "alloy_smelter", "electric_press",
            "circuit_assembler", "transmuter", "distiller", "crafting_processor", "pattern_encoder", "pump", "electrolyzer",
            "hydrogen_generator", "steam_turbine", "chemical_injector", "nebula_dissolver", "combustion_generator", "geothermal_generator",
            "charger", "wireless_charger", "wireless_access_point", "storage_controller", "disk_drive", "teleporter", "stellar_portal_controller", "crafting_core",
            "molecular_assembler", "stock_keeper", "casting_table");
    /**
     * Les machines sculptees au bati industriel (toutes sauf l'assembleur moleculaire, dont la chambre vitree monte jusqu'au bord, et la
     * table de moulage, dont le bac reste visible pour qu'on y voie le metal) : leurs details du dessus se cachent sous un bloc pose
     * dessus, et un terminal s'y emboite.
     */
    public static final Set<String> INDUSTRIAL = SCULPTED.stream()
            .filter(name -> !name.equals("molecular_assembler") && !name.equals("casting_table"))
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    private static final VoxelShape SCULPTED_OCCLUSION = Block.box(0, 0, 0, 16, 2, 16);

    public MachineBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(POWERED, false)
                .setValue(COVERED, false));
    }

    /** Une machine sculptee au bati industriel (voir {@link #INDUSTRIAL}). */
    public boolean isIndustrial() {
        return INDUSTRIAL.contains(BuiltInRegistries.BLOCK.getKey(this).getPath());
    }

    /**
     * Ce qui couvre une machine : une machine au bati industriel (les deux s'empilent), un terminal (il s'y emboite) ou tout bloc qui
     * descend jusqu'a elle par le milieu de son dessous (un bloc plein, un entonnoir, une lanterne, un cable qui y plonge) : le dessus de
     * la machine le traverserait. Une torche, un cable qui passe au-dessus sans y descendre la laissent decouverte.
     */
    public static boolean covers(BlockGetter level, BlockPos abovePos, BlockState above) {
        return above.getBlock() instanceof MachineBlock machine && machine.isIndustrial()
                || above.getBlock() instanceof fr.piko.storage.TerminalBlock
                || above.isFaceSturdy(level, abovePos, Direction.DOWN, net.minecraft.world.level.block.SupportType.CENTER);
    }

    /**
     * Une machine sculptee ne cache aux blocs voisins que ce que couvre son socle : sinon ils ne dessinent pas leur face
     * contre elle et l'on voit a travers (le bloc du milieu, en bas de l'anneau du portail stellaire, montrait le vide).
     */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SCULPTED.contains(BuiltInRegistries.BLOCK.getKey(this).getPath()) ? SCULPTED_OCCLUSION
                : super.getOcclusionShape(state, level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COVERED);
    }

    @Nullable
    @Override
    protected MenuProvider menuProvider(BlockState state, Level level, BlockPos pos, BlockEntity blockEntity) {
        return PikoEntityBlock.machineMenu(blockEntity, getName());
    }

    /** Clic droit avec un seau (ou tout objet a liquide) : remplit ou vide le reservoir de la machine, s'il en a un. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.getFluidHandler(stack).isPresent()
                && FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Son d'ambiance et particules quand la machine travaille (comme le crepitement du four). */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        if (random.nextInt(8) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, workingSound(), net.minecraft.sounds.SoundSource.BLOCKS,
                    0.35f, 0.9f + random.nextFloat() * 0.2f, false);
        }
        if (state.getValue(COVERED) && isIndustrial()) {
            // le dessus est cache sous le bloc pose dessus : la fumee et les etincelles du dessus n'ont plus d'ou sortir
            screenSparks(state.getValue(FACING), level, pos, random);
        } else {
            workingParticles(state.getValue(FACING), level, pos, random);
        }
    }

    /** Fumee pour les generateurs et les fours, etincelles sur l'ecran pour les autres machines. */
    protected void workingParticles(Direction facing, Level level, BlockPos pos, RandomSource random) {
        if (this == PikoBlocks.COMBUSTION_GENERATOR.get()) {
            Vec3 top = modelPoint(pos, facing, 11 + jitter(random), 22, 11 + jitter(random));
            level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, top.x, top.y, top.z, 0, 0.03, 0);
        } else if (this == PikoBlocks.GEOTHERMAL_GENERATOR.get()) {
            Vec3 top = modelPoint(pos, facing, 8 + jitter(random) * 2, 20.7, 8 + jitter(random) * 2);
            level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMOKE, top.x, top.y, top.z, 0, 0.02, 0);
        } else if (this == PikoBlocks.CASTING_TABLE.get()) {
            // Le metal refroidit : un filet de vapeur au-dessus du plateau
            Vec3 pad = modelPoint(pos, facing, 5 + random.nextFloat() * 6, 18, 5 + random.nextFloat() * 6);
            level.addParticle(ParticleTypes.WHITE_SMOKE, pad.x, pad.y, pad.z, 0, 0.03, 0);
        } else if (this == PikoBlocks.INFUSION_ALTAR.get()) {
            // Les runes montent vers le disque holographique
            Vec3 rune = modelPoint(pos, facing, 2 + random.nextFloat() * 12, 14, 2 + random.nextFloat() * 12);
            level.addParticle(ParticleTypes.ENCHANT, rune.x, rune.y + 1, rune.z, (pos.getX() + 0.5 - rune.x) * 2, -0.6, (pos.getZ() + 0.5 - rune.z) * 2);
        } else if (this == PikoBlocks.WIRELESS_CHARGER.get()) {
            // Le cristal du mat emet : des etincelles qui s'ecartent en anneau
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3 crystal = modelPoint(pos, facing, 8, 24.2, 8);
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, crystal.x, crystal.y, crystal.z, Math.cos(angle) * 0.08, 0.01, Math.sin(angle) * 0.08);
        } else if (this == PikoBlocks.CHARGER.get()) {
            Vec3 pad = modelPoint(pos, facing, 5 + random.nextFloat() * 6, 16.5, 5 + random.nextFloat() * 6);
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pad.x, pad.y, pad.z, 0, 0.05, 0);
        } else {
            if (this == PikoBlocks.ELECTRIC_FURNACE.get()) {
                Vec3 vent = modelPoint(pos, facing, 8 + jitter(random) * 2, 15.6, 8 + jitter(random) * 2);
                level.addParticle(ParticleTypes.SMOKE, vent.x, vent.y, vent.z, 0, 0.02, 0);
            } else if (this == PikoBlocks.ALLOY_SMELTER.get()) {
                // l'une des deux tremies
                Vec3 chute = modelPoint(pos, facing, random.nextBoolean() ? 4.5 : 11.5, 19.2, 8);
                level.addParticle(ParticleTypes.SMOKE, chute.x, chute.y, chute.z, 0, 0.02, 0);
            }
            screenSparks(facing, level, pos, random);
        }
    }

    /** Des etincelles devant la vitre du hublot (piko_machines.viewport : 5..11 x 4,5..11). */
    protected void screenSparks(Direction facing, Level level, BlockPos pos, RandomSource random) {
        Vec3 screen = modelPoint(pos, facing, 5 + random.nextFloat() * 6, 4.5 + random.nextFloat() * 6.5, -0.3);
        Vec3 out = Vec3.atLowerCornerOf(facing.getNormal()).scale(0.04);
        level.addParticle(ParticleTypes.ELECTRIC_SPARK, screen.x, screen.y, screen.z, out.x, out.y + 0.02, out.z);
    }

    private static float jitter(RandomSource random) {
        return (random.nextFloat() - 0.5f) * 2;
    }

    /**
     * Point du monde correspondant a un point du modele (pixels 0-16, facade au nord),
     * avec la meme rotation que l'etat de bloc (y = facing + 180).
     */
    public static Vec3 modelPoint(BlockPos pos, Direction facing, double x, double y, double z) {
        double rx = switch (facing) {
            case EAST -> 16 - z;
            case SOUTH -> 16 - x;
            case WEST -> z;
            default -> x;
        };
        double rz = switch (facing) {
            case EAST -> x;
            case SOUTH -> 16 - z;
            case WEST -> 16 - x;
            default -> z;
        };
        return new Vec3(pos.getX() + rx / 16, pos.getY() + y / 16, pos.getZ() + rz / 16);
    }

    protected net.minecraft.sounds.SoundEvent workingSound() {
        return this == PikoBlocks.COMBUSTION_GENERATOR.get() || this == PikoBlocks.GEOTHERMAL_GENERATOR.get()
                ? fr.piko.registry.PikoSounds.GENERATOR_BURN.get()
                : fr.piko.registry.PikoSounds.MACHINE_HUM.get();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        return super.getStateForPlacement(context)
                .setValue(COVERED, covers(context.getLevel(), above, context.getLevel().getBlockState(above)));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        BlockState updated = super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        return direction == Direction.UP && updated.is(this) ? updated.setValue(COVERED, covers(level, neighborPos, neighborState)) : updated;
    }
}
