package fr.pikofarm.machine.module;

import fr.piko.api.machine.module.MachineModule;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * La baie a modules : un boitier colle a une machine (une seule par machine), ou l'on range jusqu'a quatre modules par son ecran. Chaque
 * case montre sa cartouche (turbine de vitesse, bobine d'efficacite, cellules du condensateur, lentille de precision...) : les cases ne
 * sont pas dans l'etat de bloc, que sept modules porteraient a 49 152 etats, mais dans les donnees de modele du bloc-entite. La baie est un module de l'API : reliee, elle s'allume et la machine ouvre une prise sous elle ; seule, elle reste grise.
 */
public class ModuleBayBlock extends FarmModuleBlock implements EntityBlock {
    public static final int SLOT_COUNT = 4;
    /** Le coin nord-ouest de chaque case sur le dessus du boitier (modele tourne vers le haut). */
    public static final double[][] SLOT_CORNERS = {{2, 2}, {8.5, 2}, {2, 8.5}, {8.5, 8.5}};
    public static final double SLOT_SIZE = 5.5, DECK = 7, CARTRIDGE_TOP = 12.5;
    /** Sur un flanc, le haut du boitier : le chapeau des machines (TOP_DECK de piko_machines.py). */
    public static final double SIDE_TOP = 14.5;
    /** La forme par face et par cases occupees (quatre bits). */
    private static final Map<Integer, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public ModuleBayBlock(ResourceKey<MachineModule> module, Properties properties) {
        super(module, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ModuleBayBlockEntity(pos, state);
    }

    /** Un module en main se range dans la premiere case qui le prend ; sinon l'ecran s'ouvre. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (ModuleKind.of(stack) == ModuleKind.NONE || !(level.getBlockEntity(pos) instanceof ModuleBayBlockEntity bay)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        ItemStack rest = ItemHandlerHelper.insertItem(bay.items(), stack.copyWithCount(1), level.isClientSide);
        if (!rest.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ModuleBayBlockEntity bay) {
            player.openMenu(bay, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ModuleBayBlockEntity bay) {
            bay.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** La forme suit les cartouches posees, lues sur le bloc-entite (le bloc a une forme dynamique, FarmBlocks). */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int occupied = 0;
        if (level.getBlockEntity(pos) instanceof ModuleBayBlockEntity bay) {
            ModuleKind[] kinds = bay.kinds();
            for (int i = 0; i < SLOT_COUNT; i++) {
                if (kinds[i] != ModuleKind.NONE) {
                    occupied |= 1 << i;
                }
            }
        }
        Direction facing = state.getValue(FACING);
        return SHAPES.computeIfAbsent(facing.ordinal() * 16 + occupied, key -> shape(facing, key % 16));
    }

    /** Le boitier, et chaque cartouche posee sur sa case. */
    private static VoxelShape shape(Direction facing, int occupied) {
        // sur un flanc, le boitier s'arrete au chapeau de la machine (le z du modele devient la hauteur)
        VoxelShape shape = oriented(facing, 0, 0, 0, 16, DECK, facing.getAxis().isHorizontal() ? SIDE_TOP : 16);
        for (int i = 0; i < SLOT_COUNT; i++) {
            if ((occupied & (1 << i)) != 0) {
                double x = SLOT_CORNERS[i][0], z = SLOT_CORNERS[i][1];
                shape = Shapes.or(shape, oriented(facing, x, DECK, z, x + SLOT_SIZE, CARTRIDGE_TOP, z + SLOT_SIZE));
            }
        }
        return shape;
    }

    /** Une boite du modele tourne vers le haut, tournee comme l'etat de bloc tourne le modele (x vers le bas ou l'horizontale, puis y). */
    static VoxelShape oriented(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        double[] a = turn(facing, x1, y1, z1), b = turn(facing, x2, y2, z2);
        return Block.box(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]),
                Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2]));
    }

    private static double[] turn(Direction facing, double x, double y, double z) {
        int quartersX = facing == Direction.UP ? 0 : facing == Direction.DOWN ? 2 : 1;
        int quartersY = facing.getAxis().isHorizontal() ? (((int) facing.toYRot() + 180) % 360) / 90 : 0;
        for (int i = 0; i < quartersX; i++) {
            double ny = z, nz = 16 - y;
            y = ny;
            z = nz;
        }
        for (int i = 0; i < quartersY; i++) {
            double nx = 16 - z, nz = x;
            x = nx;
            z = nz;
        }
        return new double[] {x, y, z};
    }
}
