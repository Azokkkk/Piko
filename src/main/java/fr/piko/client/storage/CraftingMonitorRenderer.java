package fr.piko.client.storage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.piko.client.screen.PikoGui;
import fr.piko.storage.CraftingClusters;
import fr.piko.storage.CraftingMonitorBlock;
import fr.piko.storage.CraftingMonitorBlockEntity;
import fr.piko.storage.craft.CraftKey;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

/**
 * Ce que le coeur fabrique, sur la vitre de l'ecran de fabrication : l'icone de la cible, a plat, sur les deux tiers du haut, et
 * dessous ce qu'il en reste a recevoir. Tout est en pleine lumiere, comme un ecran allume. Un ecran eteint (grappe non formee) ou
 * sans tache ne dessine rien.
 * <p>
 * La vitre est celle du modele ({@code crafting_monitor}) : un carre de 11 pixels
 * centre sur la face, a 0,6 pixel de la face, derriere le cadre d'acier.
 */
public class CraftingMonitorRenderer implements BlockEntityRenderer<CraftingMonitorBlockEntity> {
    private static final float GLASS_HALF = 5.5f / 16f;
    // un peu devant la vitre, derriere le cadre (qui commence a 0,3 pixel de la face)
    private static final float GLASS_Z = 0.5f - 0.6f / 16f + 0.002f;
    // l'icone, au milieu des deux tiers du haut de la vitre ; sa profondeur est ecrasee pour qu'elle soit plate
    private static final float ICON_SIZE = 0.42f;
    private static final float ICON_Y = GLASS_HALF / 3;
    private static final float ICON_DEPTH = 0.01f;
    // le nombre, au milieu du tiers du bas : une ligne de police (9 unites) y tient, et ne depasse jamais les bords de la vitre
    private static final float TEXT_Y = -GLASS_HALF * 2 / 3;
    private static final float TEXT_SCALE = 0.022f;
    // l'espace entre les equerres violettes de la vitre (texture crafting_monitor_front_on : environ 0,41 bloc), moins une marge : un
    // nombre plus long est reduit, il ne passe jamais sur un repere
    private static final float TEXT_MAX_WIDTH = 0.40f;
    private static final int LINE_HEIGHT = 9;

    private final Font font;
    private final ItemRenderer items;

    public CraftingMonitorRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(CraftingMonitorBlockEntity monitor, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        CraftKey key = monitor.displayKey();
        if (key == null || !monitor.getBlockState().getValue(CraftingClusters.FORMED)) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(modelRotation(monitor.getBlockState().getValue(CraftingMonitorBlock.FACING)));
        // le modele regarde vers -Z, le repere de dessin vers +Z (x a droite, y en haut, comme pour un panneau)
        pose.mulPose(Axis.YP.rotationDegrees(180));

        ItemStack icon = key.icon();
        if (!icon.isEmpty()) {
            pose.pushPose();
            pose.translate(0, ICON_Y, GLASS_Z);
            pose.scale(ICON_SIZE, ICON_SIZE, ICON_DEPTH);
            // l'ombrage d'un objet vient de ses normales, donc de la face qui porte l'ecran : on les remet de face, vers le haut du monde,
            // comme dans un inventaire, pour que l'icone soit aussi claire sur les six faces
            pose.last().normal().identity().rotateX(-Mth.HALF_PI);
            items.renderStatic(icon, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, monitor.getLevel(), 0);
            pose.popPose();
        }

        Component text = PikoGui.amountText(key, monitor.displayAmount());
        // la taille d'une ligne, reduite pour que le nombre tienne entre les reperes d'angle de la vitre
        float scale = Math.min(TEXT_SCALE, TEXT_MAX_WIDTH / Math.max(1, font.width(text)));
        pose.translate(0, TEXT_Y, GLASS_Z);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2f, -LINE_HEIGHT / 2f, 0xFFFFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0,
                LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** La rotation que le blocstate donne au modele qui regarde au nord ({@code facingNorthModel} de PikoBlockStates) : x pour le haut et le bas, y pour le reste. */
    private static Quaternionf modelRotation(Direction facing) {
        return switch (facing) {
            case UP -> Axis.XP.rotationDegrees(90);
            case DOWN -> Axis.XP.rotationDegrees(-90);
            default -> Axis.YP.rotationDegrees(-((facing.toYRot() + 180) % 360));
        };
    }

    // loin, le nombre est illisible : on ne dessine que de pres
    @Override
    public int getViewDistance() {
        return 32;
    }
}
