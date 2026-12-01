package fr.piko.client.storage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.piko.block.MachineBlock;
import fr.piko.storage.MolecularAssemblerBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * L'objet que l'assembleur fabrique, flottant dans sa chambre de verre : il tourne, penche en arriere et oscille tant qu'une grille progresse
 * (le bloc est {@code LIT}), et ne se dessine pas sinon, ni sans recette (apercu vide). Le modele ({@code molecular_assembler})
 * laisse la chambre vide, entre deux emetteurs : de 3,5 a 12,6 pixels de haut et de 2,5 a 13,5 de large.
 * <p>
 * Il penche de {@value #LEAN_DEGREES} degres : un objet plat debout se verrait de chant par le dessus, penche il montre sa face. L'objet est
 * dessine sans transformation d'affichage ({@link ItemDisplayContext#NONE}) : tout modele tient alors dans un cube de un bloc, que l'on reduit
 * d'un facteur {@link #FLAT_SIZE} pour un objet plat et {@link #SOLID_SIZE} pour un bloc ou un objet a rendu propre (ces derniers sont des cubes
 * entiers). Au centre du bloc (8 pixels de haut), penche et a n'importe quel angle de rotation :
 * <ul>
 * <li>un objet plat de 8,3 pixels tient dans 3,3 + 0,56 (oscillation) pixels de part et d'autre du centre en hauteur (de 4,2 a 11,8) et dans un
 * rayon de 4,8 pixels ;</li>
 * <li>un cube de 5,4 pixels, le pire cas : 3,8 + 0,56 en hauteur (de 3,7 a 12,4) et un rayon de 4,7 pixels ;</li>
 * </ul>
 * la chambre offre 4,5 en bas, 4,6 en haut et 5,5 de rayon (le cadre interieur des montants commence a 2,5 pixels du bord) : l'objet ne sort de
 * la chambre sous aucun angle, a aucun point de l'oscillation.
 */
public class MolecularAssemblerRenderer implements BlockEntityRenderer<MolecularAssemblerBlockEntity> {
    private static final float FLAT_SIZE = 0.52f;
    private static final float SOLID_SIZE = 0.34f;
    private static final float LEAN_DEGREES = 35f;
    // le centre du bloc, et l'amplitude de l'oscillation (0,56 pixel)
    private static final float CENTER_Y = 0.5f;
    private static final float BOB = 0.035f;
    private static final float BOB_SPEED = 0.12f;
    private static final float SPIN_DEGREES_PER_TICK = 3f;

    private final ItemRenderer items;

    public MolecularAssemblerRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(MolecularAssemblerBlockEntity assembler, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack preview = assembler.preview();
        Level level = assembler.getLevel();
        if (preview.isEmpty() || level == null || !assembler.getBlockState().getValue(MachineBlock.LIT)) {
            return;
        }
        float time = level.getGameTime() + partialTick;
        // un objet plat se reduit moins qu'un bloc : son epaisseur ne compte pas (un objet a rendu propre, un coffre, est un cube entier)
        BakedModel model = items.getModel(preview, level, null, (int) assembler.getBlockPos().asLong());
        float size = !model.isGui3d() && !model.isCustomRenderer() ? FLAT_SIZE : SOLID_SIZE;
        pose.pushPose();
        pose.translate(0.5, CENTER_Y + Mth.sin(time * BOB_SPEED) * BOB, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(time * SPIN_DEGREES_PER_TICK));
        pose.mulPose(Axis.XP.rotationDegrees(-LEAN_DEGREES));
        pose.scale(size, size, size);
        // en pleine lumiere : l'objet luit dans la chambre, il ne depend pas de l'eclairage du bloc
        items.renderStatic(preview, ItemDisplayContext.NONE, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, level,
                (int) assembler.getBlockPos().asLong());
        pose.popPose();
    }
}
