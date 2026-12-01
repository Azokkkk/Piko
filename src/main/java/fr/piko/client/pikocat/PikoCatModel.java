package fr.piko.client.pikocat;

import fr.piko.Piko;
import fr.piko.pikocat.PikoCat;
import fr.piko.pikocat.PikoCatUpgrades;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.entity.animation.json.AnimationHolder;
import org.joml.Vector3f;

/**
 * Modele du PikoCat (geometrie generee par script) et ses onze animations JSON.
 * Une seule base a la fois (sommeil, assis, marche ou repos), puis les animations d'un coup par-dessus.
 */
public class PikoCatModel extends HierarchicalModel<PikoCat> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("pikocat"), "main");
    private static final AnimationHolder WALK = anim("walk"), IDLE = anim("idle"), SIT_DOWN = anim("sit_down"), SIT = anim("sit"),
            STAND_UP = anim("stand_up"), GROOM = anim("groom"), SLEEP = anim("sleep"), SHOULDER = anim("shoulder"), ATTACK = anim("attack"),
            STRETCH = anim("stretch"), JOY = anim("joy");
    private static final Vector3f CACHE = new Vector3f();

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart collar, ribbon, bell, goggles;
    private final ModelPart[] claws, pads;

    public PikoCatModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        ModelPart body = root.getChild("body");
        this.collar = body.getChild("collar");
        this.ribbon = body.getChild("ribbon");
        this.bell = body.getChild("bell");
        this.goggles = head.getChild("goggles");
        ModelPart rightFront = root.getChild("right_front_leg"), leftFront = root.getChild("left_front_leg");
        ModelPart rightHind = root.getChild("right_hind_leg"), leftHind = root.getChild("left_hind_leg");
        this.claws = new ModelPart[] {rightFront.getChild("right_front_claws"), leftFront.getChild("left_front_claws")};
        this.pads = new ModelPart[] {rightFront.getChild("right_front_pad"), leftFront.getChild("left_front_pad"),
                rightHind.getChild("right_hind_pad"), leftHind.getChild("left_hind_pad")};
    }

    private static AnimationHolder anim(String name) {
        return getAnimation(Piko.id("pikocat/" + name));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    /** Montre les pieces des ameliorations posees ; la clochette pend a un ruban s'il n'y a pas de collier. */
    public void showUpgrades(PikoCatUpgrades u) {
        collar.visible = u.collar();
        ribbon.visible = u.bell() && !u.collar();
        bell.visible = u.bell();
        goggles.visible = u.goggles();
        for (ModelPart part : claws) {
            part.visible = u.claws() > 0;
        }
        for (ModelPart part : pads) {
            part.visible = u.pads();
        }
    }

    @Override
    public void setupAnim(PikoCat cat, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        showUpgrades(cat.upgrades());
        if (cat.sleep.isStarted()) {
            animate(cat.sleep, SLEEP, ageInTicks);
            return;
        }
        if (cat.sitDown.isStarted() || cat.sitting.isStarted()) {
            animate(cat.sitDown, SIT_DOWN, ageInTicks);
            animate(cat.sitting, SIT, ageInTicks);
            animate(cat.groom, GROOM, ageInTicks);
        } else {
            animateWalk(WALK, limbSwing, limbSwingAmount, 2f, 2.5f);
            animate(cat.idle, IDLE, ageInTicks);
            animate(cat.stretch, STRETCH, ageInTicks);
        }
        animate(cat.standUp, STAND_UP, ageInTicks);
        animate(cat.attack, ATTACK, ageInTicks);
        animate(cat.joy, JOY, ageInTicks);
        head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot += headPitch * Mth.DEG_TO_RAD;
    }

    /** Pose du chat sur l'epaule de son maitre (couche du joueur) : boucle d'epaule, ou sommeil. */
    public void setupShoulder(float ageInTicks, PikoCatUpgrades u, boolean sleeping) {
        root.getAllParts().forEach(ModelPart::resetPose);
        showUpgrades(u);
        KeyframeAnimations.animate(this, (sleeping ? SLEEP : SHOULDER).get(), (long) (ageInTicks * 50f), 1f, CACHE);
    }
}
