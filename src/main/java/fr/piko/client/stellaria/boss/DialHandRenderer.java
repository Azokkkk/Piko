package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.piko.Piko;
import fr.piko.stellaria.boss.chronarch.DialHand;
import fr.piko.stellaria.boss.chronarch.DialHands;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Une aiguille du Cadran, couchee sur le disque : la grande (20 blocs) ou la petite (12 blocs) selon sa longueur, tournee a l'angle que
 * {@link DialHand#angleAt} calcule pour le temps de jeu du moment (fraction du tick comprise : elle tourne sans a-coup). Toujours
 * pleinement eclairee, sa lueur (le filet du dessus, le moyeu, la pointe) par-dessus. Sa boite de rendu couvre tout son tour.
 * <p>
 * L'aiguille fantome du Devoreur d'etoiles ({@link DialHand#isGhost}) est la grande, translucide et teintee de {@link #GHOST_TINT}, sans
 * lueur, mise a sa longueur (19,5 blocs) le long de l'aiguille.
 */
public class DialHandRenderer extends EntityRenderer<DialHand> {
    private static final ResourceLocation LONG = Piko.id("textures/entity/chronarch/dial_hand_long.png");
    private static final ResourceLocation LONG_GLOW = Piko.id("textures/entity/chronarch/dial_hand_long_glow.png");
    private static final ResourceLocation SHORT = Piko.id("textures/entity/chronarch/dial_hand_short.png");
    private static final ResourceLocation SHORT_GLOW = Piko.id("textures/entity/chronarch/dial_hand_short_glow.png");
    /** Une aiguille de plus de 16 blocs est la grande (20), sinon la petite (12). */
    private static final float LONG_FROM = 16;
    /** Un rien au-dessus du disque : pas de scintillement avec ses blocs. */
    private static final float LIFT = 0.02f;
    /** La teinte de l'aiguille fantome (ARGB) : un vert d'ame, a 60 % d'opacite. */
    private static final int GHOST_TINT = 0x996FE0B0;

    private final ModelPart longHand;
    private final ModelPart shortHand;

    public DialHandRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.longHand = context.bakeLayer(ChronarchModel.LONG_HAND_LAYER);
        this.shortHand = context.bakeLayer(ChronarchModel.SHORT_HAND_LAYER);
        this.shadowRadius = 0;
    }

    private static boolean isLong(DialHand hand) {
        return hand.isGhost() || hand.length() > LONG_FROM;
    }

    @Override
    public ResourceLocation getTextureLocation(DialHand hand) {
        return isLong(hand) ? LONG : SHORT;
    }

    @Override
    public void render(DialHand hand, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        boolean isLong = isLong(hand);
        ModelPart model = isLong ? longHand : shortHand;
        // l'angle croit dans le sens des aiguilles d'une montre depuis le nord : le modele pointe vers -Z, il tourne de -angle autour de Y
        float angle = hand.angleAt(hand.level().getGameTime() + (double) partialTick);
        pose.pushPose();
        pose.translate(0, LIFT, 0);
        pose.mulPose(Axis.YP.rotation(-angle));
        // le modele long fait 20 blocs : la fantome est mise a sa longueur le long de l'aiguille (Z)
        float along = hand.isGhost() ? hand.length() / DialHands.Kind.LONG.length() : 1;
        pose.scale(-ChronarchGeometry.HAND_SCALE, -ChronarchGeometry.HAND_SCALE, ChronarchGeometry.HAND_SCALE * along);
        pose.translate(0, -1.501, 0);
        if (hand.isGhost()) {
            model.render(pose, buffers.getBuffer(RenderType.entityTranslucent(LONG)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    GHOST_TINT);
        } else {
            model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(isLong ? LONG : SHORT)), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY);
            model.render(pose, buffers.getBuffer(RenderType.eyes(isLong ? LONG_GLOW : SHORT_GLOW)), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        super.render(hand, entityYaw, partialTick, pose, buffers, packedLight);
    }
}
