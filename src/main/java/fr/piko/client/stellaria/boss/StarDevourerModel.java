package fr.piko.client.stellaria.boss;

import static fr.piko.client.stellaria.boss.StarDevourerGeometry.DISK_SPEEDS;
import static fr.piko.client.stellaria.boss.StarDevourerGeometry.DISK_SPINS;
import static fr.piko.client.stellaria.boss.StarDevourerGeometry.MEMORY_COLORS;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.entity.animation.json.AnimationHolder;
import org.joml.Vector3f;

/**
 * Modele du Devoreur d'etoiles, la gueule d'ombre (geometrie generee par script), et ses huit animations JSON.
 * Mourant, il joue l'effondrement sur deathTime ; sinon, la respiration en boucle tant qu'aucun geste ne joue (montee du vide,
 * devoration, souvenir, singularite, epuisement), et le coup recu par-dessus. Le code y ajoute ce que les animations ne portent pas : les
 * deux bandes du disque tournent (l'horloge du disque du Devoreur, ralentie a l'epuisement, acceleree pendant l'ecrasement ; les
 * animations ne touchent jamais les "_spin"), la lumiere des souvenirs ("orb") n'est montree que pendant un souvenir, teinte de la couleur
 * du boss rejoue, et la gerbe ("burst") qu'a sa mort.
 */
public class StarDevourerModel extends HierarchicalModel<StarDevourer> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("star_devourer"), "main");
    private static final AnimationHolder IDLE = anim("idle"), EMERGE = anim("emerge"), DEVOUR = anim("devour"), MEMORY = anim("memory"),
            SINGULARITY = anim("singularity"), EXHAUST = anim("exhaust"), HURT = anim("hurt"), DEATH = anim("death");
    /** L'animation de mort dure les {@link StarDevourerGeometry#DEATH_TICKS} ticks de deathTime. */
    private static final long DEATH_MS = StarDevourerGeometry.DEATH_TICKS * 50L;
    private static final Vector3f CACHE = new Vector3f();

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart orb;
    private final ModelPart burst;
    private final ModelPart[] spins = new ModelPart[DISK_SPINS.length];
    /** Son voile du moment (OverlayTexture, {@link StarDevourerRenderer#overlay}). */
    private int overlay = OverlayTexture.NO_OVERLAY;
    /** La lumiere du souvenir en cours est montree, de cette couleur (ARGB). */
    private boolean orbShown;
    private int orbColor = -1;

    public StarDevourerModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.orb = body.getChild("orb");
        this.burst = body.getChild("burst");
        ModelPart disk = root.getChild("disk");
        for (int i = 0; i < DISK_SPINS.length; i++) {
            spins[i] = disk.getChild(DISK_SPINS[i]);
        }
    }

    private static AnimationHolder anim(String name) {
        return getAnimation(Piko.id("star_devourer/" + name));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(StarDevourer devourer, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partialTick = ageInTicks - devourer.tickCount;
        boolean dying = devourer.deathTime > 0;
        overlay = StarDevourerRenderer.overlay(devourer.novaWhite(partialTick), devourer.hurtTime > 0, dying);
        if (dying) {
            long millis = Mth.clamp((long) ((devourer.deathTime - 1 + partialTick) * 50), 0, DEATH_MS);
            KeyframeAnimations.animate(this, DEATH.get(), millis, 1f, CACHE);
        } else {
            if (!devourer.gesturing()) {
                animate(devourer.idleAnimation, IDLE, ageInTicks);
            }
            animate(devourer.emergeAnimation, EMERGE, ageInTicks);
            animate(devourer.devourAnimation, DEVOUR, ageInTicks);
            animate(devourer.memoryAnimation, MEMORY, ageInTicks);
            animate(devourer.singularityAnimation, SINGULARITY, ageInTicks);
            animate(devourer.exhaustAnimation, EXHAUST, ageInTicks);
            animate(devourer.hurtAnimation, HURT, ageInTicks);
        }
        // les bandes du disque tournent autour de leur axe, chacune a sa vitesse (la bande interieure plus vite)
        for (int i = 0; i < spins.length; i++) {
            spins[i].yRot = devourer.diskSpin(DISK_SPEEDS[i], partialTick);
        }
        burst.visible = dying;
        orbShown = !dying && devourer.memoryAnimation.isStarted();
        orbColor = MEMORY_COLORS[Math.floorMod(devourer.memoryShown(), MEMORY_COLORS.length)];
    }

    /**
     * Avec son propre voile ({@link StarDevourerRenderer#overlay}) a la place de celui du rendu de vanilla ; la lumiere du souvenir a sa
     * couleur.
     */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int vanillaOverlay, int color) {
        renderAll(pose, buffer, light, overlay, color);
    }

    /** Une passe de lueur (rendu additif), toujours pleinement eclairee ; la lumiere du souvenir a sa couleur. */
    public void renderGlow(PoseStack pose, VertexConsumer buffer, int color) {
        renderAll(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
    }

    /** Tout le modele sans la lumiere des souvenirs, puis elle seule (pendant un souvenir), a sa place dans le corps et teinte. */
    private void renderAll(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        orb.visible = false;
        root.render(pose, buffer, light, overlay, color);
        if (orbShown) {
            orb.visible = true;
            pose.pushPose();
            root.translateAndRotate(pose);
            body.translateAndRotate(pose);
            orb.render(pose, buffer, light, overlay, FastColor.ARGB32.multiply(color, orbColor));
            pose.popPose();
            orb.visible = false;
        }
    }
}
