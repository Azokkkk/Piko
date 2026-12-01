package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.stellaria.boss.chronarch.ChronoEcho;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/**
 * Un echo du Chronarque : la copie fantome du joueur dont il rejoue le trajet, avec son skin (celui de la liste des joueurs, sinon le skin
 * par defaut de son UUID), mince ou large comme lui, translucide et teinte de bleu pale. Toujours pleinement eclaire, sans nom ni ombre.
 */
public class ChronoEchoRenderer extends LivingEntityRenderer<ChronoEcho, PlayerModel<ChronoEcho>> {
    /** Bleu pale, a 60 % d'opacite (ARGB). */
    static final int TINT = 0x99A8D8FF;
    /** La taille d'un joueur : son modele a 15/16. */
    private static final float PLAYER_SCALE = 0.9375f;

    private final PlayerModel<ChronoEcho> wide;
    private final PlayerModel<ChronoEcho> slim;

    public ChronoEchoRenderer(EntityRendererProvider.Context context) {
        this(context, new EchoModel(context.bakeLayer(ModelLayers.PLAYER), false),
                new EchoModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true));
    }

    private ChronoEchoRenderer(EntityRendererProvider.Context context, PlayerModel<ChronoEcho> wide, PlayerModel<ChronoEcho> slim) {
        super(context, wide, 0);
        this.wide = wide;
        this.slim = slim;
    }

    /** Le skin du joueur rejoue : celui de la liste des joueurs s'il y est, sinon le skin par defaut de son UUID (ou de l'echo). */
    private static PlayerSkin skin(ChronoEcho echo) {
        UUID source = echo.source();
        if (source == null) {
            return DefaultPlayerSkin.get(echo.getUUID());
        }
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(source);
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(source);
    }

    @Override
    public void render(ChronoEcho echo, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        model = skin(echo).model() == PlayerSkin.Model.SLIM ? slim : wide;
        super.render(echo, entityYaw, partialTick, pose, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ChronoEcho echo) {
        return skin(echo).texture();
    }

    /** Translucide : on voit le Cadran a travers. */
    @Nullable
    @Override
    protected RenderType getRenderType(ChronoEcho echo, boolean bodyVisible, boolean translucent, boolean glowing) {
        return RenderType.entityTranslucent(getTextureLocation(echo));
    }

    @Override
    protected void scale(ChronoEcho echo, PoseStack pose, float partialTick) {
        pose.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override
    protected int getBlockLightLevel(ChronoEcho echo, BlockPos pos) {
        return 15;
    }

    @Override
    protected boolean shouldShowName(ChronoEcho echo) {
        return false;
    }

    /** Le modele du joueur, teinte de bleu pale et translucide. */
    private static final class EchoModel extends PlayerModel<ChronoEcho> {
        EchoModel(ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            super.renderToBuffer(pose, buffer, light, overlay, FastColor.ARGB32.multiply(color, TINT));
        }
    }
}
