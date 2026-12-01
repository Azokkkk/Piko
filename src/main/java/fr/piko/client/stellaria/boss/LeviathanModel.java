package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.boss.leviathan.LeviathanBody;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import java.util.List;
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
 * Modele du Leviathan du neant (geometrie generee par script). Ce modele est la tete, dessinee par le rendu
 * de l'entite ; {@link Segment} est un anneau du corps ou la queue, que {@link LeviathanRenderer} pose le long du chemin. La tete
 * joue les sept animations JSON : la nage en boucle, les gestes a leur evenement (morsure, souffle, rugissement, plongee, coup
 * recu), la mort sur deathTime. Les anneaux et la queue ne jouent que la nage : les nageoires battent, la queue ondule.
 */
public class LeviathanModel extends HierarchicalModel<VoidLeviathan> {
    public static final ModelLayerLocation HEAD = layer("head"), RING = layer("ring"), TAIL = layer("tail");
    private static final AnimationHolder SWIM = anim("swim"), BITE = anim("bite"), BREATH = anim("breath"), ROAR = anim("roar"),
            DIVE = anim("dive"), HURT = anim("hurt"), DEATH = anim("death");
    /** L'animation de mort dure une seconde : les 20 ticks de deathTime. */
    private static final long DEATH_MS = 1000;
    /**
     * Mort : chaque segment s'eteint en {@code DARK_TICKS} ticks, {@code DARK_STEP} tick apres celui qui le suit (la queue la
     * premiere, la tete la derniere, au tick 13 : avant que le corps se brise, au tick {@link VoidLeviathan#SHATTER_TICK}). Eteint,
     * il garde {@code DARK} de sa lumiere : une silhouette noire.
     */
    private static final float DARK_TICKS = 2, DARK_STEP = 1, DARK = 0.15f;
    private static final Vector3f CACHE = new Vector3f();

    private final ModelPart root;
    private final ModelPart head;
    private final List<ModelPart> eyes;
    /** Mourant : pas de voile rouge des coups, il s'eteint. */
    private boolean dying;
    /** La lumiere de la tete (gris ARGB), qui baisse a sa mort. */
    private int shade = -1;

    public LeviathanModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.eyes = List.of(head.getChild("right_eye"), head.getChild("left_eye"));
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Piko.id("void_leviathan"), name);
    }

    private static AnimationHolder anim(String name) {
        return getAnimation(Piko.id("leviathan/" + name));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(VoidLeviathan leviathan, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
            float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partialTick = ageInTicks - leviathan.tickCount;
        dying = leviathan.deathTime > 0;
        shade = bodyColor(fade(leviathan, 0, partialTick));
        if (dying) {
            long millis = Mth.clamp((long) ((leviathan.deathTime - 1 + partialTick) * 50), 0, DEATH_MS);
            KeyframeAnimations.animate(this, DEATH.get(), millis, 1f, CACHE);
        } else {
            animate(leviathan.swimAnimation, SWIM, ageInTicks);
            animate(leviathan.biteAnimation, BITE, ageInTicks);
            animate(leviathan.breathAnimation, BREATH, ageInTicks);
            animate(leviathan.roarAnimation, ROAR, ageInTicks);
            animate(leviathan.diveAnimation, DIVE, ageInTicks);
            animate(leviathan.hurtAnimation, HURT, ageInTicks);
        }
        // tout le modele est la tete : elle se tourne en entier vers ou elle va, meme en mourant (le premier anneau la suit)
        head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot += headPitch * Mth.DEG_TO_RAD;
    }

    /** Mourant, sans le voile rouge des coups ; il s'assombrit. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        super.renderToBuffer(pose, buffer, light, dying ? OverlayTexture.NO_OVERLAY : overlay, FastColor.ARGB32.multiply(color, shade));
    }

    /** La lueur de la tete (texture de lueur, rendu additif) : sans l'assombrissement de la mort, qui passe par {@code color}. */
    public void renderGlow(PoseStack pose, VertexConsumer buffer, int color) {
        root.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
    }

    /** Les yeux seuls (le reste n'est pas dessine), une seconde fois par-dessus la lueur : ils flambent. */
    public void renderEyes(PoseStack pose, VertexConsumer buffer, int color) {
        root.getAllParts().forEach(part -> part.skipDraw = true);
        eyes.forEach(eye -> eye.skipDraw = false);
        root.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        root.getAllParts().forEach(part -> part.skipDraw = false);
    }

    /**
     * Mort : de 0 (allume) a 1 (eteint), la part deja eteinte du segment {@code segment} (0 la tete, 1 a {@code RINGS} les anneaux,
     * {@code RINGS + 1} la queue). Toujours 0 de son vivant.
     */
    static float fade(VoidLeviathan leviathan, int segment, float partialTick) {
        if (leviathan.deathTime <= 0) {
            return 0;
        }
        float start = (LeviathanBody.RINGS + 1 - segment) * DARK_STEP;
        return Mth.clamp((leviathan.deathTime - 1 + partialTick - start) / DARK_TICKS, 0, 1);
    }

    /** La couleur d'un segment qui s'eteint de {@code fade} : il garde un peu de lumiere. */
    static int bodyColor(float fade) {
        return gray(1 - fade * (1 - DARK));
    }

    /** Un gris ARGB opaque : multiplie une texture (ou une lueur additive) par {@code level}, de 0 a 1. */
    static int gray(float level) {
        int value = Math.round(255 * Mth.clamp(level, 0, 1));
        return FastColor.ARGB32.color(255, value, value, value);
    }

    /**
     * Un anneau du corps ou la queue : la nage seule, a l'instant que donne le rendu (chaque anneau un peu en retard sur le
     * precedent) ; les nageoires-ailes ne sont montrees que sur les anneaux qui les portent ({@link LeviathanGeometry#WING_RINGS}).
     */
    public static final class Segment extends HierarchicalModel<VoidLeviathan> {
        private final ModelPart root;
        private final List<ModelPart> wings;

        public Segment(ModelPart root) {
            this.root = root;
            ModelPart body = root.getChild(root.hasChild("ring") ? "ring" : "tail");
            this.wings = body.hasChild("right_fin") ? List.of(body.getChild("right_fin"), body.getChild("left_fin")) : List.of();
        }

        @Override
        public ModelPart root() {
            return root;
        }

        /** La pose vient de {@link #pose}, que le rendu appelle pour chaque anneau. */
        @Override
        public void setupAnim(VoidLeviathan leviathan, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                float headPitch) {}

        /** La nage a {@code swimMillis} (ou le repos si elle ne joue pas), les nageoires-ailes montrees ou non. */
        void pose(boolean swimming, long swimMillis, boolean showWings) {
            root.getAllParts().forEach(ModelPart::resetPose);
            if (swimming) {
                KeyframeAnimations.animate(this, SWIM.get(), swimMillis, 1f, CACHE);
            }
            wings.forEach(wing -> wing.visible = showWings);
        }
    }
}
