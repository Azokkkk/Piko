package fr.pikofarm.client;

import com.mojang.math.Transformation;
import fr.piko.api.machine.module.MachineModuleBlock;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.datagen.FarmBlockStates;
import fr.pikofarm.machine.module.FarmModuleBlock;
import fr.pikofarm.machine.module.ModuleBayBlock;
import fr.pikofarm.machine.module.ModuleBayData;
import fr.pikofarm.machine.module.ModuleKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Le modele de la baie a modules : le boitier de l'etat de bloc, et la cartouche de chaque case lue dans les donnees de modele du
 * bloc-entite ({@link ModuleBayData#KINDS}). Les cartouches sont les modeles {@code module_bay_<module>_<case>[_off]}, faits pour une
 * baie tournee vers le haut : elles sont tournees comme l'etat de bloc tourne le boitier, puis gardees en cache.
 */
public final class ModuleBayModel extends BakedModelWrapper<BakedModel> {
    private static final RandomSource RANDOM = RandomSource.create(42L);
    /** Les quads d'une cartouche tournee, par face, liaison, case et module. */
    private final Map<String, List<BakedQuad>> cache = new ConcurrentHashMap<>();

    public ModuleBayModel(BakedModel housing) {
        super(housing);
    }

    /** Le modele d'une cartouche, a charger avec les modeles du jeu (ModelEvent.RegisterAdditional). */
    public static ModelResourceLocation cartridge(ModuleKind kind, int slot, boolean linked) {
        return ModelResourceLocation.standalone(PikoFarm.id("block/m3d/module_bay_" + kind.getSerializedName() + "_" + slot + (linked ? "" : "_off")));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
                                    @Nullable RenderType renderType) {
        List<BakedQuad> housing = super.getQuads(state, side, rand, data, renderType);
        ModuleKind[] kinds = data.get(ModuleBayData.KINDS);
        // les cartouches sont pleines (comme le boitier) et jamais cachees par un voisin : toutes dans la liste sans face
        if (side != null || state == null || kinds == null || !(state.getBlock() instanceof ModuleBayBlock)
                || renderType != null && renderType != RenderType.solid()) {
            return housing;
        }
        List<BakedQuad> quads = new ArrayList<>(housing);
        Direction facing = state.getValue(FarmModuleBlock.FACING);
        boolean linked = state.getValue(MachineModuleBlock.LINKED);
        for (int slot = 0; slot < kinds.length && slot < ModuleBayBlock.SLOT_COUNT; slot++) {
            if (kinds[slot] != null && kinds[slot] != ModuleKind.NONE) {
                quads.addAll(cartridgeQuads(facing, linked, slot, kinds[slot]));
            }
        }
        return quads;
    }

    private List<BakedQuad> cartridgeQuads(Direction facing, boolean linked, int slot, ModuleKind kind) {
        return cache.computeIfAbsent(facing.getSerializedName() + linked + slot + kind.getSerializedName(), key -> {
            try {
                BakedModel model = Minecraft.getInstance().getModelManager().getModel(cartridge(kind, slot, linked));
                Transformation turn = BlockModelRotation.by(FarmBlockStates.rotationX(facing), FarmBlockStates.rotationY(facing))
                        .getRotation().blockCenterToCorner();
                List<BakedQuad> raw = new ArrayList<>(model.getQuads(null, null, RANDOM, ModelData.EMPTY, null));
                for (Direction direction : Direction.values()) {
                    raw.addAll(model.getQuads(null, direction, RANDOM, ModelData.EMPTY, null));
                }
                List<BakedQuad> turned = new ArrayList<>(raw.size());
                var transformer = QuadTransformers.applying(turn);
                for (BakedQuad quad : raw) {
                    BakedQuad moved = transformer.process(quad);
                    // la face tourne aussi, pour l'ombre et l'occlusion ambiante de la bonne direction
                    Direction faced = Direction.rotate(turn.getMatrix(), quad.getDirection());
                    turned.add(new BakedQuad(moved.getVertices(), moved.getTintIndex(), faced, moved.getSprite(), moved.isShade(),
                            moved.hasAmbientOcclusion()));
                }
                return List.copyOf(turned);
            } catch (RuntimeException e) {
                PikoFarm.LOGGER.warn("PikoFarm : cartouche {} {} illisible", kind.getSerializedName(), slot, e);
                return List.of();
            }
        });
    }
}
