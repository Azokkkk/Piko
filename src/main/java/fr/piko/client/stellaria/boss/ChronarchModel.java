package fr.piko.client.stellaria.boss;

import static fr.piko.client.stellaria.boss.ChronarchGeometry.BUBBLE_RINGS;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.BUBBLE_SPEEDS;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.BUBBLE_SPIN;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.GEARS;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.GEAR_RATIOS;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.GEAR_SPEED;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.TAIL;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.TAIL_PERIOD;
import static fr.piko.client.stellaria.boss.ChronarchGeometry.TAIL_SWAY;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.boss.chronarch.Chronarch;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.entity.animation.json.AnimationHolder;
import org.joml.Vector3f;

/**
 * Modele du Chronarque, l'araignee horlogere (geometrie generee par script), et ses neuf animations JSON. Une seule
 * base a la fois : la mort (qui suit deathTime), l'eveil (sa chute de 6 blocs), ou la marche (walkAnimation, ses six pattes en deux
 * trepieds) avec les gestes par-dessus : balancier, sonnerie, stase, rembobinage, dereglement, coup recu. Le code y ajoute ce que les
 * animations ne portent pas : les rouages couches sous la fenetre du cadran tournent (l'horloge des rouages du Chronarque : plus vite a
 * chaque phase, a l'envers pendant le rembobinage, par a-coups deregle), sa queue de scorpion bat comme un metronome quand aucun geste ne
 * la tient (c'est elle qui porte le disque du balancier), sa carapace suit le regard, et la bulle du rembobinage tourne autour de lui
 * (elle n'est dessinee que dans la passe de lueur, quand il canalise).
 */
public class ChronarchModel extends HierarchicalModel<Chronarch> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("chronarch"), "main");
    public static final ModelLayerLocation LONG_HAND_LAYER = new ModelLayerLocation(Piko.id("dial_hand_long"), "main");
    public static final ModelLayerLocation SHORT_HAND_LAYER = new ModelLayerLocation(Piko.id("dial_hand_short"), "main");
    public static final ModelLayerLocation HOURGLASS_LAYER = new ModelLayerLocation(Piko.id("hourglass"), "main");
    private static final AnimationHolder WALK = anim("walk"), AWAKEN = anim("awaken"), PENDULUM = anim("pendulum"), CHIME = anim("chime"),
            STASIS = anim("stasis"), REWIND = anim("rewind"), DERAIL = anim("derail"), HURT = anim("hurt"), DEATH = anim("death");
    /** L'animation de mort dure une seconde : les 20 ticks de deathTime. */
    private static final long DEATH_MS = 1000;
    /** La marche : 2,2 fois la vitesse des membres (un pas tous les 1,3 bloc environ), pleine des 0,4 de walkAnimation. */
    private static final float WALK_SPEED = 2.2f, WALK_SCALE = 2.5f;
    /** La carapace suit le regard a moitie (de cote) et au tiers (de haut en bas) : le corps fait le reste. */
    private static final float LOOK_YAW = 0.5f, LOOK_PITCH = 0.3f;
    private static final Vector3f CACHE = new Vector3f();

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart bubble;
    private final ModelPart[] gears = new ModelPart[GEARS.length];
    private final ModelPart[] bubbleSpins = new ModelPart[BUBBLE_RINGS.length];
    /** Mourant : pas de voile rouge des coups. */
    private boolean dying;

    public ChronarchModel(ModelPart root) {
        this.root = root;
        ModelPart body = root.getChild("figure").getChild("body");
        this.head = body.getChild("head");
        this.tail = body.getChild(TAIL);
        for (int i = 0; i < GEARS.length; i++) {
            gears[i] = body.getChild(GEARS[i]);
        }
        this.bubble = root.getChild("bubble");
        for (int i = 0; i < BUBBLE_RINGS.length; i++) {
            bubbleSpins[i] = bubble.getChild(BUBBLE_RINGS[i]).getChild(BUBBLE_RINGS[i] + "_spin");
        }
    }

    private static AnimationHolder anim(String name) {
        return getAnimation(Piko.id("chronarch/" + name));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Chronarch chronarch, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partialTick = ageInTicks - chronarch.tickCount;
        dying = chronarch.deathTime > 0;
        if (dying) {
            long millis = Mth.clamp((long) ((chronarch.deathTime - 1 + partialTick) * 50), 0, DEATH_MS);
            KeyframeAnimations.animate(this, DEATH.get(), millis, 1f, CACHE);
        } else if (chronarch.awakenAnimation.isStarted()) {
            // il descend sur le Cadran et s'eveille : ni marche, ni geste, ni regard avant la fin
            animate(chronarch.awakenAnimation, AWAKEN, ageInTicks);
        } else {
            // tapi pendant le rembobinage : il ne marche pas (il est au centre)
            if (!chronarch.rewindAnimation.isStarted()) {
                animateWalk(WALK, limbSwing, limbSwingAmount, WALK_SPEED, WALK_SCALE);
            }
            animate(chronarch.rewindAnimation, REWIND, ageInTicks);
            animate(chronarch.derailAnimation, DERAIL, ageInTicks);
            animate(chronarch.pendulumAnimation, PENDULUM, ageInTicks);
            animate(chronarch.chimeAnimation, CHIME, ageInTicks);
            animate(chronarch.stasisAnimation, STASIS, ageInTicks);
            animate(chronarch.hurtAnimation, HURT, ageInTicks);
            head.yRot += netHeadYaw * Mth.DEG_TO_RAD * LOOK_YAW;
            head.xRot += headPitch * Mth.DEG_TO_RAD * LOOK_PITCH;
        }
        // les rouages engrenes, couches dans le boitier : la grande roue a GEAR_SPEED, les autres a l'envers selon le rapport de leurs rayons
        float clock = chronarch.gearClock(partialTick);
        for (int i = 0; i < GEARS.length; i++) {
            gears[i].yRot += clock * GEAR_SPEED * GEAR_RATIOS[i] % Mth.TWO_PI;
        }
        // la queue bat de gauche a droite comme un metronome, un aller-retour toutes les TAIL_PERIOD ticks
        tail.zRot += TAIL_SWAY * chronarch.pendulumSway(partialTick) * Mth.sin(ageInTicks * Mth.TWO_PI / TAIL_PERIOD);
        // la bulle tourne a l'envers autour de lui, chacun de ses anneaux dans son plan
        bubble.yRot = -ageInTicks * BUBBLE_SPIN % Mth.TWO_PI;
        for (int i = 0; i < BUBBLE_RINGS.length; i++) {
            bubbleSpins[i].yRot = ageInTicks * BUBBLE_SPEEDS[i] % Mth.TWO_PI;
        }
    }

    /** Sans la bulle (elle ne brille que dans la passe de lueur) ; mourant, sans le voile rouge des coups. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        bubble.visible = false;
        super.renderToBuffer(pose, buffer, light, dying ? OverlayTexture.NO_OVERLAY : overlay, color);
    }

    /** Une passe de lueur (rendu additif), toujours pleinement eclairee ; avec la bulle du rembobinage s'il canalise. */
    public void renderGlow(PoseStack pose, VertexConsumer buffer, int color, boolean withBubble) {
        bubble.visible = withBubble;
        root.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        bubble.visible = false;
    }
}
