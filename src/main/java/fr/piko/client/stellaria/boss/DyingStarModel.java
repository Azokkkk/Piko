package fr.piko.client.stellaria.boss;

import static fr.piko.client.stellaria.boss.DyingStarGeometry.BODY_SPIN;
import static fr.piko.client.stellaria.boss.DyingStarGeometry.CHARGE_SHRINK;
import static fr.piko.client.stellaria.boss.DyingStarGeometry.RINGS;
import static fr.piko.client.stellaria.boss.DyingStarGeometry.RING_CHARGE;
import static fr.piko.client.stellaria.boss.DyingStarGeometry.RING_PHASES;
import static fr.piko.client.stellaria.boss.DyingStarGeometry.RING_SPEEDS;
import static fr.piko.client.stellaria.boss.DyingStarGeometry.RING_TIGHTEN;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.boss.star.DyingStar;
import fr.piko.stellaria.boss.star.WhiteDwarf;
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
 * Modele de l'Etoile mourante (geometrie generee par script) : une sphere de cubes en deux hemispheres
 * autour d'un coeur blanc, et trois anneaux inclines. Elle joue les neuf animations JSON : la pulsation en boucle, les gestes a leur
 * evenement (eruption, taches, naissance des naines, gravite, charge, eclat, epuisement), la mort sur deathTime. Le code y ajoute ce
 * que les animations ne portent pas : la sphere tourne lentement sur elle-meme, chaque anneau tourne a sa vitesse (l'horloge des
 * anneaux de l'Etoile, plus rapide pendant la gravite), la gravite et la charge resserrent les anneaux, la charge retrecit la
 * sphere. {@link Dwarf} est la naine blanche.
 */
public class DyingStarModel extends HierarchicalModel<DyingStar> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("dying_star"), "main");
    public static final ModelLayerLocation DWARF_LAYER = new ModelLayerLocation(Piko.id("white_dwarf"), "main");
    private static final AnimationHolder PULSE = anim("pulse"), ERUPTION = anim("eruption"), SUNSPOTS = anim("sunspots"),
            DWARFS = anim("dwarfs"), GRAVITY = anim("gravity"), CHARGE = anim("charge"), BLAST = anim("blast"), EXHAUST = anim("exhaust"),
            DEATH = anim("death");
    /** L'animation de mort dure une seconde : les 20 ticks de deathTime. */
    private static final long DEATH_MS = 1000;
    /** En supernova, sa surface rougit (vert et bleu baissent) ; epuisee, elle s'assombrit de cette part. */
    private static final float SUPERNOVA_GREEN = 0.84f, SUPERNOVA_BLUE = 0.76f, EXHAUSTED_DIM = 0.35f;
    private static final Vector3f CACHE = new Vector3f();

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart[] rings = new ModelPart[RINGS.length];
    private final ModelPart[] spins = new ModelPart[RINGS.length];
    /** Mourante : pas de voile rouge des coups. */
    private boolean dying;
    /** La couleur de la surface (ARGB), qui rougit en supernova et baisse epuisee ou mourante. */
    private int shade = -1;

    public DyingStarModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        for (int i = 0; i < RINGS.length; i++) {
            rings[i] = root.getChild(RINGS[i]);
            spins[i] = rings[i].getChild(RINGS[i] + "_spin");
        }
    }

    private static AnimationHolder anim(String name) {
        return getAnimation(Piko.id("dying_star/" + name));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(DyingStar star, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partialTick = ageInTicks - star.tickCount;
        dying = star.deathTime > 0;
        shade = surfaceColor(star, partialTick);
        if (dying) {
            long millis = Mth.clamp((long) ((star.deathTime - 1 + partialTick) * 50), 0, DEATH_MS);
            KeyframeAnimations.animate(this, DEATH.get(), millis, 1f, CACHE);
        } else {
            animate(star.pulseAnimation, PULSE, ageInTicks);
            animate(star.eruptionAnimation, ERUPTION, ageInTicks);
            animate(star.sunspotsAnimation, SUNSPOTS, ageInTicks);
            animate(star.dwarfsAnimation, DWARFS, ageInTicks);
            animate(star.gravityAnimation, GRAVITY, ageInTicks);
            animate(star.chargeAnimation, CHARGE, ageInTicks);
            animate(star.blastAnimation, BLAST, ageInTicks);
            animate(star.exhaustAnimation, EXHAUST, ageInTicks);
        }
        // la sphere tourne sur elle-meme : ses taches passent d'un bord a l'autre
        body.yRot += ageInTicks * BODY_SPIN;
        float charge = star.chargeProgress(partialTick);
        float tight = star.ringTighten(partialTick);
        for (int i = 0; i < RINGS.length; i++) {
            // chaque anneau tourne a sa vitesse autour de son axe ; la gravite et la charge le resserrent (son plan seul, pas son epaisseur)
            spins[i].yRot = star.ringAngle(RING_SPEEDS[i], partialTick) + RING_PHASES[i];
            float radius = Mth.lerp(tight, 1, RING_TIGHTEN[i]) * Mth.lerp(charge, 1, RING_CHARGE[i]);
            rings[i].xScale *= radius;
            rings[i].zScale *= radius;
        }
        float shrink = 1 - CHARGE_SHRINK * charge;
        body.xScale *= shrink;
        body.yScale *= shrink;
        body.zScale *= shrink;
    }

    /** La couleur de sa surface : rougie en supernova, assombrie epuisee ; mourante, elle s'eteint avec sa lueur. */
    private static int surfaceColor(DyingStar star, float partialTick) {
        float level = (1 - EXHAUSTED_DIM * star.exhaustion(partialTick)) * DyingStarRenderer.deathFade(star, partialTick);
        boolean supernova = star.phase() == DyingStar.Phase.SUPERNOVA;
        float green = supernova ? SUPERNOVA_GREEN : 1, blue = supernova ? SUPERNOVA_BLUE : 1;
        return FastColor.ARGB32.colorFromFloat(1, level, level * green, level * blue);
    }

    /** Mourante, sans le voile rouge des coups ; sa couleur du moment. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        super.renderToBuffer(pose, buffer, light, dying ? OverlayTexture.NO_OVERLAY : overlay, FastColor.ARGB32.multiply(color, shade));
    }

    /** Une passe de lueur (texture de lueur ou blanche, rendu additif), toujours pleinement eclairee. */
    public void renderGlow(PoseStack pose, VertexConsumer buffer, int color) {
        root.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
    }

    /** Un gris ARGB opaque : multiplie une texture (ou une lueur additive) par {@code level}, de 0 a 1. */
    static int gray(float level) {
        int value = Math.round(255 * Mth.clamp(level, 0, 1));
        return FastColor.ARGB32.color(255, value, value, value);
    }

    /**
     * La naine blanche : sa petite sphere pulse et tourne lentement, son anneau fin tourne vite autour d'elle. Elle n'a pas
     * d'animation JSON ; sa mort (elle retrecit et s'eteint) est dans {@link WhiteDwarfRenderer}.
     */
    public static final class Dwarf extends HierarchicalModel<WhiteDwarf> {
        /** La sphere tourne de 0,05 radian par tick et pulse de 6 % (un battement toutes les 25 ticks environ). */
        private static final float SPIN = 0.05f, PULSE = 0.06f, PULSE_SPEED = 0.25f;

        private final ModelPart root;
        private final ModelPart dwarf;
        private final ModelPart ringSpin;

        public Dwarf(ModelPart root) {
            this.root = root;
            this.dwarf = root.getChild("dwarf");
            this.ringSpin = root.getChild("ring").getChild("ring_spin");
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(WhiteDwarf entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            dwarf.yRot = ageInTicks * SPIN;
            float pulse = 1 + PULSE * Mth.sin(ageInTicks * PULSE_SPEED);
            dwarf.xScale = pulse;
            dwarf.yScale = pulse;
            dwarf.zScale = pulse;
            ringSpin.yRot = ageInTicks * DyingStarGeometry.DWARF_RING_SPEED % Mth.TWO_PI;
        }
    }
}
