package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.boss.archon.Archon;
import java.util.List;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.entity.animation.json.AnimationHolder;
import org.joml.Vector3f;

/**
 * Modele de l'Archonte (geometrie generee par script) et ses huit animations JSON. Une seule base a la fois :
 * la mort (qui suit deathTime), l'eveil, ou le repos avec la priere par-dessus ; puis les gestes d'un coup (lances, orbe,
 * teleportation, coup recu). Le halo tourne lentement derriere sa tete.
 */
public class ArchonModel extends HierarchicalModel<Archon> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("archon"), "main");
    private static final AnimationHolder AWAKEN = anim("awaken"), IDLE = anim("idle"), LANCES = anim("lances"), ORB = anim("orb"),
            PRAY = anim("pray"), TELEPORT = anim("teleport"), HURT = anim("hurt"), DEATH = anim("death");
    /** La priere s'installe en 0,4 s : de debout a agenouillee sans a-coup. */
    private static final float PRAY_BLEND_MS = 400;
    /** L'animation de mort dure une seconde : les 20 ticks de deathTime. */
    private static final long DEATH_MS = 1000;
    /** Tour du halo, en radians par tick (un tour en un peu moins de 8 s). */
    private static final float HALO_SPIN = 0.04f;
    private static final Vector3f CACHE = new Vector3f();

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart halo;
    /** Le halo et ses barres et etoiles : seuls a briller quand elle est de pierre. */
    private final List<ModelPart> haloParts;
    /** Mourante : pas de voile rouge, elle redevient statue. */
    private boolean dying;

    public ArchonModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("body").getChild("head");
        this.halo = head.getChild("halo");
        this.haloParts = halo.getAllParts().toList();
    }

    private static AnimationHolder anim(String name) {
        return getAnimation(Piko.id("archon/" + name));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Archon archon, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        halo.zRot += ageInTicks * HALO_SPIN;
        dying = archon.deathTime > 0;
        if (dying) {
            float partialTick = ageInTicks - archon.tickCount;
            long millis = Mth.clamp((long) ((archon.deathTime - 1 + partialTick) * 50), 0, DEATH_MS);
            KeyframeAnimations.animate(this, DEATH.get(), millis, 1f, CACHE);
            return;
        }
        if (archon.awakenAnimation.isStarted()) {
            // la statue s'eveille : ni repos ni regard avant la fin
            animate(archon.awakenAnimation, AWAKEN, ageInTicks);
            return;
        }
        animate(archon.idleAnimation, IDLE, ageInTicks);
        archon.prayAnimation.updateTime(ageInTicks, 1f);
        archon.prayAnimation.ifStarted(state -> KeyframeAnimations.animate(this, PRAY.get(), state.getAccumulatedTime(),
                Math.min(1f, state.getAccumulatedTime() / PRAY_BLEND_MS), CACHE));
        animate(archon.lancesAnimation, LANCES, ageInTicks);
        animate(archon.orbAnimation, ORB, ageInTicks);
        animate(archon.teleportAnimation, TELEPORT, ageInTicks);
        animate(archon.hurtAnimation, HURT, ageInTicks);
        head.yRot += netHeadYaw * Mth.DEG_TO_RAD * 0.6f;
        head.xRot += headPitch * Mth.DEG_TO_RAD * 0.6f;
    }

    /** Mourante, sans le voile rouge des coups : elle se fige en pierre. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        super.renderToBuffer(pose, buffer, light, dying ? OverlayTexture.NO_OVERLAY : overlay, color);
    }

    /** Le halo seul (le reste du corps n'est pas dessine), pour la lueur d'une Archonte de pierre. */
    public void renderHalo(PoseStack pose, VertexConsumer buffer, int light, int color) {
        root.getAllParts().forEach(part -> part.skipDraw = true);
        haloParts.forEach(part -> part.skipDraw = false);
        root.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
        root.getAllParts().forEach(part -> part.skipDraw = false);
    }
}
