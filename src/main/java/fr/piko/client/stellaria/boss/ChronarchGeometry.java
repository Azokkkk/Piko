package fr.piko.client.stellaria.boss;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie du Chronarque et de ses aides : l'araignee horlogere (boitier octogonal couche, cadran et sa fenetre aux rouages, quatre yeux de
 * rubis, deux pinces qui tiennent les aiguilles, six pattes, queue de scorpion au disque de balancier, cloches et marteaux, ressorts caches
 * et la bulle du rembobinage) sur une texture de 256 x 128, la grande et la petite aiguille du
 * Cadran, et le sablier.
 * FICHIER GENERE par un script : ne pas modifier a la main.
 */
public final class ChronarchGeometry {
    /** Le rendu du Chronarque multiplie son modele par ce facteur (son boitier de 28 px fait 2,6 blocs). */
    public static final float CHRONARCH_SCALE = 1.5f;
    /** Le rendu des aiguilles multiplie leur modele par ce facteur (un pixel du modele fait 0,25 bloc). */
    public static final float HAND_SCALE = 4.0f;
    /** Le sable d'etoiles du sablier : 4 textures, chacune 5 ticks. */
    public static final int SAND_FRAMES = 4, SAND_FRAME_TICKS = 5;
    /** Les rouages sous la fenetre du cadran (enfants de "body") ; la grande roue tourne de GEAR_SPEED radians par tick de rouage autour de
     * l'axe du boitier (yRot), les autres selon leur rapport. */
    public static final String[] GEARS = {"gear_big", "gear_small", "gear_tiny"};
    public static final float GEAR_SPEED = 0.08f;
    public static final float[] GEAR_RATIOS = {1.0f, -1.5f, -2.14286f};
    /** La queue (sa base, "tail_0", enfant de "body") bat comme un metronome : TAIL_SWAY radians de chaque cote (zRot), un aller-retour en
     * TAIL_PERIOD ticks. */
    public static final String TAIL = "tail_0";
    public static final float TAIL_SWAY = 0.14f;
    public static final int TAIL_PERIOD = 40;
    /** La bulle du rembobinage : ses anneaux (chacun tourne dans son plan par "_spin") et leur vitesse ; elle tourne entiere a l'envers. */
    public static final String[] BUBBLE_RINGS = {"bubble_eq", "bubble_m0", "bubble_m1", "bubble_m2"};
    public static final float[] BUBBLE_SPEEDS = {-0.05f, 0.04f, -0.035f, 0.045f};
    public static final float BUBBLE_SPIN = 0.03f;

    private ChronarchGeometry() {}

    /** Le Chronarque : tout l'automate dans "figure" (accroche au sol sous son centre), le boitier dans "body", la bulle a part. */
    public static LayerDefinition createChronarch() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition figure = root.addOrReplaceChild("figure", CubeListBuilder.create(), PartPose.offset(0.0f, 24.0f, 0.0f));
        PartDefinition body = figure.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-13.0f, -4.0f, -13.0f, 26.0f, 8.0f, 26.0f)
                .texOffs(147, 0).addBox(-6.2f, -1.4f, -6.2f, 12.4f, 0.5f, 12.4f)
                .texOffs(78, 0).addBox(-3.0f, -3.2f, 11.4f, 6.0f, 5.2f, 3.2f), PartPose.offsetAndRotation(0.0f, -10.5f, 0.0f, 0.17453f, 0.0f, 0.0f));
        body.addOrReplaceChild("dial", CubeListBuilder.create()
                .texOffs(78, 0).addBox(-11.5f, -1.5f, -11.5f, 23.0f, 1.5f, 23.0f), PartPose.offset(0.0f, -4.05f, 0.0f));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(186, 0).addBox(-6.0f, -2.6f, -5.5f, 12.0f, 5.2f, 6.5f)
                .texOffs(210, 19).addBox(-4.5f, 2.6f, -5.0f, 9.0f, 1.0f, 5.0f), PartPose.offset(0.0f, 0.8f, -11.5f));
        head.addOrReplaceChild("right_brow", CubeListBuilder.create()
                .texOffs(218, 25).addBox(-6.6f, -1.2f, -1.4f, 6.6f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, -2.6f, -5.5f, 0.0f, 0.0f, 0.12f));
        head.addOrReplaceChild("left_brow", CubeListBuilder.create()
                .texOffs(218, 25).mirror().addBox(-0.0f, -1.2f, -1.4f, 6.6f, 1.5f, 2.0f).mirror(false), PartPose.offsetAndRotation(0.0f, -2.6f, -5.5f, 0.0f, 0.0f, -0.12f));
        head.addOrReplaceChild("right_eye_a", CubeListBuilder.create()
                .texOffs(18, 11).addBox(-1.15f, -1.15f, -0.6f, 2.3f, 2.3f, 0.7f)
                .texOffs(180, 14).addBox(-0.75f, -0.75f, -1.05f, 1.5f, 1.5f, 0.65f), PartPose.offset(-4.25f, -0.45f, -5.5f));
        head.addOrReplaceChild("left_eye_a", CubeListBuilder.create()
                .texOffs(18, 11).mirror().addBox(-1.15f, -1.15f, -0.6f, 2.3f, 2.3f, 0.7f).mirror(false)
                .texOffs(180, 14).mirror().addBox(-0.75f, -0.75f, -1.05f, 1.5f, 1.5f, 0.65f).mirror(false), PartPose.offset(4.25f, -0.45f, -5.5f));
        head.addOrReplaceChild("right_eye_b", CubeListBuilder.create()
                .texOffs(18, 11).addBox(-1.15f, -1.15f, -0.6f, 2.3f, 2.3f, 0.7f)
                .texOffs(180, 14).addBox(-0.75f, -0.75f, -1.05f, 1.5f, 1.5f, 0.65f), PartPose.offset(-1.45f, -0.15f, -5.5f));
        head.addOrReplaceChild("left_eye_b", CubeListBuilder.create()
                .texOffs(18, 11).mirror().addBox(-1.15f, -1.15f, -0.6f, 2.3f, 2.3f, 0.7f).mirror(false)
                .texOffs(180, 14).mirror().addBox(-0.75f, -0.75f, -1.05f, 1.5f, 1.5f, 0.65f).mirror(false), PartPose.offset(1.45f, -0.15f, -5.5f));
        head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(247, 11).addBox(-0.75f, 0.0f, -0.75f, 1.5f, 1.8f, 1.5f)
                .texOffs(186, 5).addBox(-0.45f, 1.8f, -0.45f, 0.9f, 1.0f, 0.9f), PartPose.offsetAndRotation(-2.0f, 2.4f, -4.8f, -0.6f, 0.0f, 0.18f));
        head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(247, 11).mirror().addBox(-0.75f, 0.0f, -0.75f, 1.5f, 1.8f, 1.5f).mirror(false)
                .texOffs(186, 5).mirror().addBox(-0.45f, 1.8f, -0.45f, 0.9f, 1.0f, 0.9f).mirror(false), PartPose.offsetAndRotation(2.0f, 2.4f, -4.8f, -0.6f, 0.0f, -0.18f));
        PartDefinition rightArm = head.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(144, 25).addBox(-1.7f, -1.7f, -1.7f, 3.4f, 3.4f, 3.4f)
                .texOffs(207, 25).addBox(-1.2f, -1.2f, -6.0f, 2.4f, 2.4f, 5.0f), PartPose.offsetAndRotation(-6.0f, -0.2f, -3.2f, -0.25f, 0.85f, 0.0f));
        PartDefinition leftArm = head.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(144, 25).mirror().addBox(-1.7f, -1.7f, -1.7f, 3.4f, 3.4f, 3.4f).mirror(false)
                .texOffs(207, 25).mirror().addBox(-1.2f, -1.2f, -6.0f, 2.4f, 2.4f, 5.0f).mirror(false), PartPose.offsetAndRotation(6.0f, -0.2f, -3.2f, -0.25f, -0.85f, 0.0f));
        PartDefinition rightForearm = rightArm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(147, 7).addBox(-1.4f, -1.4f, -1.4f, 2.8f, 2.8f, 2.8f)
                .texOffs(115, 32).addBox(-1.0f, -1.0f, -5.6f, 2.0f, 2.0f, 4.6f), PartPose.offsetAndRotation(0.0f, 0.0f, -6.0f, -0.7f, -1.25f, 0.0f));
        PartDefinition leftForearm = leftArm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(147, 7).mirror().addBox(-1.4f, -1.4f, -1.4f, 2.8f, 2.8f, 2.8f).mirror(false)
                .texOffs(115, 32).mirror().addBox(-1.0f, -1.0f, -5.6f, 2.0f, 2.0f, 4.6f).mirror(false), PartPose.offsetAndRotation(0.0f, 0.0f, -6.0f, -0.7f, 1.25f, 0.0f));
        PartDefinition rightClaw = rightForearm.addOrReplaceChild("right_claw", CubeListBuilder.create()
                .texOffs(101, 32).addBox(-1.6f, -1.6f, -2.6f, 3.2f, 3.2f, 2.8f)
                .texOffs(40, 34).addBox(-1.9f, -1.0f, -6.0f, 1.0f, 2.0f, 3.6f)
                .texOffs(40, 34).addBox(0.9f, -1.0f, -6.0f, 1.0f, 2.0f, 3.6f), PartPose.offsetAndRotation(0.0f, 0.0f, -5.6f, 0.2f, 0.5f, 0.0f));
        PartDefinition leftClaw = leftForearm.addOrReplaceChild("left_claw", CubeListBuilder.create()
                .texOffs(101, 32).mirror().addBox(-1.6f, -1.6f, -2.6f, 3.2f, 3.2f, 2.8f).mirror(false)
                .texOffs(40, 34).mirror().addBox(0.9f, -1.0f, -6.0f, 1.0f, 2.0f, 3.6f).mirror(false)
                .texOffs(40, 34).mirror().addBox(-1.9f, -1.0f, -6.0f, 1.0f, 2.0f, 3.6f).mirror(false), PartPose.offsetAndRotation(0.0f, 0.0f, -5.6f, 0.2f, -0.5f, 0.0f));
        body.addOrReplaceChild("right_bell", CubeListBuilder.create()
                .texOffs(78, 10).addBox(-0.5f, 0.0f, -0.5f, 1.0f, 3.7f, 1.0f)
                .texOffs(0, 19).addBox(-2.8f, -0.7f, -2.8f, 5.6f, 0.7f, 5.6f)
                .texOffs(233, 24).addBox(-2.3f, -2.6f, -2.3f, 4.6f, 1.9f, 4.6f)
                .texOffs(28, 34).addBox(-1.5f, -3.8f, -1.5f, 3.0f, 1.2f, 3.0f)
                .texOffs(221, 0).addBox(-0.5f, -4.5f, -0.5f, 1.0f, 0.7f, 1.0f), PartPose.offsetAndRotation(-11.4f, -7.6f, 3.6f, 0.0f, 0.0f, -0.18f));
        body.addOrReplaceChild("left_bell", CubeListBuilder.create()
                .texOffs(78, 10).mirror().addBox(-0.5f, 0.0f, -0.5f, 1.0f, 3.7f, 1.0f).mirror(false)
                .texOffs(0, 19).mirror().addBox(-2.8f, -0.7f, -2.8f, 5.6f, 0.7f, 5.6f).mirror(false)
                .texOffs(233, 24).mirror().addBox(-2.3f, -2.6f, -2.3f, 4.6f, 1.9f, 4.6f).mirror(false)
                .texOffs(28, 34).mirror().addBox(-1.5f, -3.8f, -1.5f, 3.0f, 1.2f, 3.0f).mirror(false)
                .texOffs(221, 0).mirror().addBox(-0.5f, -4.5f, -0.5f, 1.0f, 0.7f, 1.0f).mirror(false), PartPose.offsetAndRotation(11.4f, -7.6f, 3.6f, 0.0f, 0.0f, 0.18f));
        body.addOrReplaceChild("right_striker", CubeListBuilder.create()
                .texOffs(0, 19).addBox(-0.3f, -4.6f, -0.3f, 0.6f, 4.6f, 0.6f)
                .texOffs(248, 24).addBox(-0.7f, -5.7f, -1.2f, 1.4f, 1.2f, 1.9f), PartPose.offset(-10.8f, -4.2f, 7.4f));
        body.addOrReplaceChild("left_striker", CubeListBuilder.create()
                .texOffs(0, 19).mirror().addBox(-0.3f, -4.6f, -0.3f, 0.6f, 4.6f, 0.6f).mirror(false)
                .texOffs(248, 24).mirror().addBox(-0.7f, -5.7f, -1.2f, 1.4f, 1.2f, 1.9f).mirror(false), PartPose.offset(10.8f, -4.2f, 7.4f));
        body.addOrReplaceChild("right_spring", CubeListBuilder.create()
                .texOffs(70, 34).addBox(-4.6f, -0.3f, -0.3f, 4.6f, 0.6f, 0.6f)
                .texOffs(17, 0).addBox(-1.8f, -1.5f, -1.5f, 0.5f, 3.0f, 3.0f)
                .texOffs(17, 0).addBox(-2.8f, -1.5f, -1.5f, 0.5f, 3.0f, 3.0f)
                .texOffs(17, 0).addBox(-3.8f, -1.5f, -1.5f, 0.5f, 3.0f, 3.0f)
                .texOffs(0, 11).addBox(-5.0f, -1.0f, -1.0f, 0.6f, 2.0f, 2.0f), PartPose.offset(-7.8f, -0.4f, 0.0f));
        body.addOrReplaceChild("left_spring", CubeListBuilder.create()
                .texOffs(70, 34).mirror().addBox(-0.0f, -0.3f, -0.3f, 4.6f, 0.6f, 0.6f).mirror(false)
                .texOffs(17, 0).mirror().addBox(1.3f, -1.5f, -1.5f, 0.5f, 3.0f, 3.0f).mirror(false)
                .texOffs(17, 0).mirror().addBox(2.3f, -1.5f, -1.5f, 0.5f, 3.0f, 3.0f).mirror(false)
                .texOffs(17, 0).mirror().addBox(3.3f, -1.5f, -1.5f, 0.5f, 3.0f, 3.0f).mirror(false)
                .texOffs(0, 11).mirror().addBox(4.4f, -1.0f, -1.0f, 0.6f, 2.0f, 2.0f).mirror(false), PartPose.offset(7.8f, -0.4f, 0.0f));
        body.addOrReplaceChild("right_hatch", CubeListBuilder.create()
                .texOffs(239, 13).addBox(-0.45f, 0.0f, -2.6f, 0.45f, 4.6f, 5.2f), PartPose.offset(-13.0f, -2.6f, 0.0f));
        body.addOrReplaceChild("left_hatch", CubeListBuilder.create()
                .texOffs(239, 13).mirror().addBox(-0.0f, 0.0f, -2.6f, 0.45f, 4.6f, 5.2f).mirror(false), PartPose.offset(13.0f, -2.6f, 0.0f));
        body.addOrReplaceChild("case_wall_0", CubeListBuilder.create()
                .texOffs(224, 0).addBox(-5.5f, -3.8f, -13.0f, 11.0f, 7.6f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        body.addOrReplaceChild("case_wall_1", CubeListBuilder.create()
                .texOffs(224, 0).addBox(-5.5f, -3.8f, -13.0f, 11.0f, 7.6f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.35619f, 0.0f));
        body.addOrReplaceChild("case_wall_2", CubeListBuilder.create()
                .texOffs(224, 0).addBox(-5.5f, -3.8f, -13.0f, 11.0f, 7.6f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.92699f, 0.0f));
        body.addOrReplaceChild("case_wall_3", CubeListBuilder.create()
                .texOffs(224, 0).addBox(-5.5f, -3.8f, -13.0f, 11.0f, 7.6f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.49779f, 0.0f));
        PartDefinition gearBig = body.addOrReplaceChild("gear_big", CubeListBuilder.create()
                .texOffs(56, 34).addBox(-3.0f, 0.0f, -0.45f, 6.0f, 0.5f, 0.9f)
                .texOffs(129, 32).addBox(-0.45f, 0.02f, -3.0f, 0.9f, 0.46f, 6.0f)
                .texOffs(235, 31).addBox(-2.1f, 0.06f, -2.1f, 4.2f, 0.38f, 4.2f)
                .texOffs(217, 5).addBox(-0.5f, -0.25f, -0.5f, 1.0f, 0.4f, 1.0f), PartPose.offset(-1.2f, -3.4f, 0.5f));
        gearBig.addOrReplaceChild("gear_big_b", CubeListBuilder.create()
                .texOffs(56, 34).addBox(-3.0f, 0.03f, -0.45f, 6.0f, 0.44f, 0.9f)
                .texOffs(129, 32).addBox(-0.45f, 0.05f, -3.0f, 0.9f, 0.4f, 6.0f)
                .texOffs(235, 31).addBox(-2.1f, 0.09f, -2.1f, 4.2f, 0.32f, 4.2f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition gearSmall = body.addOrReplaceChild("gear_small", CubeListBuilder.create()
                .texOffs(82, 34).addBox(-2.0f, 0.0f, -0.375f, 4.0f, 0.5f, 0.75f)
                .texOffs(119, 25).addBox(-0.375f, 0.02f, -2.0f, 0.75f, 0.46f, 4.0f)
                .texOffs(212, 13).addBox(-1.4f, 0.06f, -1.4f, 2.8f, 0.38f, 2.8f)
                .texOffs(217, 5).addBox(-0.5f, -0.25f, -0.5f, 1.0f, 0.4f, 1.0f), PartPose.offsetAndRotation(2.5f, -3.15f, -1.6f, 0.0f, 0.3f, 0.0f));
        gearSmall.addOrReplaceChild("gear_small_b", CubeListBuilder.create()
                .texOffs(82, 34).addBox(-2.0f, 0.03f, -0.375f, 4.0f, 0.44f, 0.75f)
                .texOffs(119, 25).addBox(-0.375f, 0.05f, -2.0f, 0.75f, 0.4f, 4.0f)
                .texOffs(212, 13).addBox(-1.4f, 0.09f, -1.4f, 2.8f, 0.32f, 2.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition gearTiny = body.addOrReplaceChild("gear_tiny", CubeListBuilder.create()
                .texOffs(18, 15).addBox(-1.4f, 0.0f, -0.3f, 2.8f, 0.45f, 0.6f)
                .texOffs(247, 15).addBox(-0.3f, 0.02f, -1.4f, 0.6f, 0.41f, 2.8f)
                .texOffs(17, 6).addBox(-0.95f, 0.06f, -0.95f, 1.9f, 0.33f, 1.9f)
                .texOffs(217, 5).addBox(-0.5f, -0.25f, -0.5f, 1.0f, 0.4f, 1.0f), PartPose.offsetAndRotation(1.4f, -2.85f, 2.9f, 0.0f, 0.5f, 0.0f));
        gearTiny.addOrReplaceChild("gear_tiny_b", CubeListBuilder.create()
                .texOffs(18, 15).addBox(-1.4f, 0.03f, -0.3f, 2.8f, 0.39f, 0.6f)
                .texOffs(247, 15).addBox(-0.3f, 0.05f, -1.4f, 0.6f, 0.35f, 2.8f)
                .texOffs(17, 6).addBox(-0.95f, 0.09f, -0.95f, 1.9f, 0.27f, 1.9f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition rightLegFront = figure.addOrReplaceChild("right_leg_front", CubeListBuilder.create()
                .texOffs(160, 26).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f), PartPose.offsetAndRotation(-9.3f, -7.95236f, -8.68962f, 0.0f, -0.76794f, 0.0f));
        PartDefinition leftLegFront = figure.addOrReplaceChild("left_leg_front", CubeListBuilder.create()
                .texOffs(160, 26).mirror().addBox(-2.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f).mirror(false), PartPose.offsetAndRotation(9.3f, -7.95236f, -8.68962f, 0.0f, 0.76794f, 0.0f));
        PartDefinition rightFemurFront = rightLegFront.addOrReplaceChild("right_femur_front", CubeListBuilder.create()
                .texOffs(183, 14).addBox(-12.5f, -1.4f, -1.4f, 12.5f, 2.8f, 2.8f)
                .texOffs(78, 20).addBox(-10.5f, -2.0f, -0.9f, 7.5f, 0.6f, 1.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.48503f));
        PartDefinition leftFemurFront = leftLegFront.addOrReplaceChild("left_femur_front", CubeListBuilder.create()
                .texOffs(183, 14).mirror().addBox(-0.0f, -1.4f, -1.4f, 12.5f, 2.8f, 2.8f).mirror(false)
                .texOffs(78, 20).mirror().addBox(3.0f, -2.0f, -0.9f, 7.5f, 0.6f, 1.8f).mirror(false), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -1.48503f));
        rightFemurFront.addOrReplaceChild("right_tibia_front", CubeListBuilder.create()
                .texOffs(176, 26).addBox(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f)
                .texOffs(147, 14).addBox(-16.0f, -1.1f, -1.1f, 14.5f, 2.2f, 2.2f)
                .texOffs(188, 26).addBox(-9.0f, -1.7f, -0.5f, 3.0f, 0.6f, 1.0f)
                .texOffs(46, 34).addBox(-19.5f, -0.75f, -0.75f, 3.5f, 1.5f, 1.5f)
                .texOffs(18, 23).addBox(-22.0f, -0.4f, -0.4f, 2.5f, 0.8f, 0.8f), PartPose.offsetAndRotation(-12.5f, 0.0f, 0.0f, 0.0f, 0.0f, -2.63789f));
        leftFemurFront.addOrReplaceChild("left_tibia_front", CubeListBuilder.create()
                .texOffs(176, 26).mirror().addBox(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f).mirror(false)
                .texOffs(147, 14).mirror().addBox(1.5f, -1.1f, -1.1f, 14.5f, 2.2f, 2.2f).mirror(false)
                .texOffs(188, 26).mirror().addBox(6.0f, -1.7f, -0.5f, 3.0f, 0.6f, 1.0f).mirror(false)
                .texOffs(46, 34).mirror().addBox(16.0f, -0.75f, -0.75f, 3.5f, 1.5f, 1.5f).mirror(false)
                .texOffs(18, 23).mirror().addBox(19.5f, -0.4f, -0.4f, 2.5f, 0.8f, 0.8f).mirror(false), PartPose.offsetAndRotation(12.5f, 0.0f, 0.0f, 0.0f, 0.0f, 2.63789f));
        PartDefinition rightLegMid = figure.addOrReplaceChild("right_leg_mid", CubeListBuilder.create()
                .texOffs(160, 26).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f), PartPose.offsetAndRotation(-12.6f, -9.51519f, 0.17365f, 0.0f, -0.06981f, 0.0f));
        PartDefinition leftLegMid = figure.addOrReplaceChild("left_leg_mid", CubeListBuilder.create()
                .texOffs(160, 26).mirror().addBox(-2.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f).mirror(false), PartPose.offsetAndRotation(12.6f, -9.51519f, 0.17365f, 0.0f, 0.06981f, 0.0f));
        PartDefinition rightFemurMid = rightLegMid.addOrReplaceChild("right_femur_mid", CubeListBuilder.create()
                .texOffs(183, 14).addBox(-12.5f, -1.4f, -1.4f, 12.5f, 2.8f, 2.8f)
                .texOffs(78, 20).addBox(-10.5f, -2.0f, -0.9f, 7.5f, 0.6f, 1.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.20407f));
        PartDefinition leftFemurMid = leftLegMid.addOrReplaceChild("left_femur_mid", CubeListBuilder.create()
                .texOffs(183, 14).mirror().addBox(-0.0f, -1.4f, -1.4f, 12.5f, 2.8f, 2.8f).mirror(false)
                .texOffs(78, 20).mirror().addBox(3.0f, -2.0f, -0.9f, 7.5f, 0.6f, 1.8f).mirror(false), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -1.20407f));
        rightFemurMid.addOrReplaceChild("right_tibia_mid", CubeListBuilder.create()
                .texOffs(176, 26).addBox(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f)
                .texOffs(147, 14).addBox(-16.0f, -1.1f, -1.1f, 14.5f, 2.2f, 2.2f)
                .texOffs(188, 26).addBox(-9.0f, -1.7f, -0.5f, 3.0f, 0.6f, 1.0f)
                .texOffs(46, 34).addBox(-19.5f, -0.75f, -0.75f, 3.5f, 1.5f, 1.5f)
                .texOffs(18, 23).addBox(-22.0f, -0.4f, -0.4f, 2.5f, 0.8f, 0.8f), PartPose.offsetAndRotation(-12.5f, 0.0f, 0.0f, 0.0f, 0.0f, -2.45498f));
        leftFemurMid.addOrReplaceChild("left_tibia_mid", CubeListBuilder.create()
                .texOffs(176, 26).mirror().addBox(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f).mirror(false)
                .texOffs(147, 14).mirror().addBox(1.5f, -1.1f, -1.1f, 14.5f, 2.2f, 2.2f).mirror(false)
                .texOffs(188, 26).mirror().addBox(6.0f, -1.7f, -0.5f, 3.0f, 0.6f, 1.0f).mirror(false)
                .texOffs(46, 34).mirror().addBox(16.0f, -0.75f, -0.75f, 3.5f, 1.5f, 1.5f).mirror(false)
                .texOffs(18, 23).mirror().addBox(19.5f, -0.4f, -0.4f, 2.5f, 0.8f, 0.8f).mirror(false), PartPose.offsetAndRotation(12.5f, 0.0f, 0.0f, 0.0f, 0.0f, 2.45498f));
        PartDefinition rightLegRear = figure.addOrReplaceChild("right_leg_rear", CubeListBuilder.create()
                .texOffs(160, 26).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f), PartPose.offsetAndRotation(-9.3f, -11.07803f, 9.03692f, 0.0f, 0.73304f, 0.0f));
        PartDefinition leftLegRear = figure.addOrReplaceChild("left_leg_rear", CubeListBuilder.create()
                .texOffs(160, 26).mirror().addBox(-2.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f).mirror(false), PartPose.offsetAndRotation(9.3f, -11.07803f, 9.03692f, 0.0f, -0.73304f, 0.0f));
        PartDefinition rightFemurRear = rightLegRear.addOrReplaceChild("right_femur_rear", CubeListBuilder.create()
                .texOffs(183, 14).addBox(-12.5f, -1.4f, -1.4f, 12.5f, 2.8f, 2.8f)
                .texOffs(78, 20).addBox(-10.5f, -2.0f, -0.9f, 7.5f, 0.6f, 1.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.05642f));
        PartDefinition leftFemurRear = leftLegRear.addOrReplaceChild("left_femur_rear", CubeListBuilder.create()
                .texOffs(183, 14).mirror().addBox(-0.0f, -1.4f, -1.4f, 12.5f, 2.8f, 2.8f).mirror(false)
                .texOffs(78, 20).mirror().addBox(3.0f, -2.0f, -0.9f, 7.5f, 0.6f, 1.8f).mirror(false), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -1.05642f));
        rightFemurRear.addOrReplaceChild("right_tibia_rear", CubeListBuilder.create()
                .texOffs(176, 26).addBox(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f)
                .texOffs(147, 14).addBox(-16.0f, -1.1f, -1.1f, 14.5f, 2.2f, 2.2f)
                .texOffs(188, 26).addBox(-9.0f, -1.7f, -0.5f, 3.0f, 0.6f, 1.0f)
                .texOffs(46, 34).addBox(-19.5f, -0.75f, -0.75f, 3.5f, 1.5f, 1.5f)
                .texOffs(18, 23).addBox(-22.0f, -0.4f, -0.4f, 2.5f, 0.8f, 0.8f), PartPose.offsetAndRotation(-12.5f, 0.0f, 0.0f, 0.0f, 0.0f, -2.4513f));
        leftFemurRear.addOrReplaceChild("left_tibia_rear", CubeListBuilder.create()
                .texOffs(176, 26).mirror().addBox(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f).mirror(false)
                .texOffs(147, 14).mirror().addBox(1.5f, -1.1f, -1.1f, 14.5f, 2.2f, 2.2f).mirror(false)
                .texOffs(188, 26).mirror().addBox(6.0f, -1.7f, -0.5f, 3.0f, 0.6f, 1.0f).mirror(false)
                .texOffs(46, 34).mirror().addBox(16.0f, -0.75f, -0.75f, 3.5f, 1.5f, 1.5f).mirror(false)
                .texOffs(18, 23).mirror().addBox(19.5f, -0.4f, -0.4f, 2.5f, 0.8f, 0.8f).mirror(false), PartPose.offsetAndRotation(12.5f, 0.0f, 0.0f, 0.0f, 0.0f, 2.4513f));
        PartDefinition tail0 = body.addOrReplaceChild("tail_0", CubeListBuilder.create()
                .texOffs(78, 10).addBox(-2.2f, -4.4f, -2.2f, 4.4f, 4.4f, 4.4f)
                .texOffs(0, 11).addBox(-2.6f, -0.9f, -2.6f, 5.2f, 1.2f, 5.2f)
                .texOffs(186, 0).addBox(-0.45f, -3.6f, 2.1f, 0.9f, 2.6f, 1.3f)
                .texOffs(93, 10).addBox(-0.7f, -0.2f, -0.7f, 1.4f, 2.4f, 1.4f), PartPose.offsetAndRotation(0.0f, -0.6f, 13.2f, -0.87266f, 0.0f, 0.0f));
        PartDefinition tail1 = tail0.addOrReplaceChild("tail_1", CubeListBuilder.create()
                .texOffs(196, 21).addBox(-2.0f, -4.2f, -2.0f, 4.0f, 4.2f, 4.0f)
                .texOffs(104, 25).addBox(-2.4f, -0.9f, -2.4f, 4.8f, 1.2f, 4.8f)
                .texOffs(217, 0).addBox(-0.45f, -3.4f, 1.9f, 0.9f, 2.4f, 1.3f)
                .texOffs(93, 10).addBox(-0.7f, -0.2f, -0.7f, 1.4f, 2.4f, 1.4f), PartPose.offsetAndRotation(0.0f, -4.4f, 0.0f, 0.62832f, 0.0f, 0.0f));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail_2", CubeListBuilder.create()
                .texOffs(219, 29).addBox(-1.8f, -4.0f, -1.8f, 3.6f, 4.0f, 3.6f)
                .texOffs(124, 25).addBox(-2.2f, -0.9f, -2.2f, 4.4f, 1.2f, 4.4f)
                .texOffs(238, 10).addBox(-0.45f, -3.2f, 1.7f, 0.9f, 2.2f, 1.3f)
                .texOffs(93, 10).addBox(-0.7f, -0.2f, -0.7f, 1.4f, 2.4f, 1.4f), PartPose.offsetAndRotation(0.0f, -4.2f, 0.0f, 0.62832f, 0.0f, 0.0f));
        PartDefinition tail3 = tail2.addOrReplaceChild("tail_3", CubeListBuilder.create()
                .texOffs(188, 30).addBox(-1.6f, -3.8f, -1.6f, 3.2f, 3.8f, 3.2f)
                .texOffs(143, 33).addBox(-2.0f, -0.9f, -2.0f, 4.0f, 1.2f, 4.0f)
                .texOffs(233, 19).addBox(-0.45f, -3.0f, 1.5f, 0.9f, 2.0f, 1.3f)
                .texOffs(93, 10).addBox(-0.7f, -0.2f, -0.7f, 1.4f, 2.4f, 1.4f), PartPose.offsetAndRotation(0.0f, -4.0f, 0.0f, 0.62832f, 0.0f, 0.0f));
        PartDefinition tail4 = tail3.addOrReplaceChild("tail_4", CubeListBuilder.create()
                .texOffs(147, 0).addBox(-1.4f, -3.6f, -1.4f, 2.8f, 3.6f, 2.8f)
                .texOffs(204, 33).addBox(-1.8f, -0.9f, -1.8f, 3.6f, 1.2f, 3.6f)
                .texOffs(208, 20).addBox(-0.45f, -2.8f, 1.3f, 0.9f, 1.8f, 1.3f)
                .texOffs(93, 10).addBox(-0.7f, -0.2f, -0.7f, 1.4f, 2.4f, 1.4f), PartPose.offsetAndRotation(0.0f, -3.8f, 0.0f, 0.62832f, 0.0f, 0.0f));
        PartDefinition tail5 = tail4.addOrReplaceChild("tail_5", CubeListBuilder.create()
                .texOffs(16, 34).addBox(-1.25f, -3.4f, -1.25f, 2.5f, 3.4f, 2.5f)
                .texOffs(0, 34).addBox(-1.65f, -0.9f, -1.65f, 3.3f, 1.2f, 3.3f)
                .texOffs(139, 25).addBox(-0.45f, -2.6f, 1.15f, 0.9f, 1.6f, 1.3f)
                .texOffs(93, 10).addBox(-0.7f, -0.2f, -0.7f, 1.4f, 2.4f, 1.4f), PartPose.offsetAndRotation(0.0f, -3.6f, 0.0f, 0.62832f, 0.0f, 0.0f));
        tail5.addOrReplaceChild("pendulum", CubeListBuilder.create()
                .texOffs(192, 20).addBox(-0.7f, -2.0f, -0.7f, 1.4f, 2.0f, 1.4f)
                .texOffs(217, 10).addBox(-3.4f, -3.4f, -3.4f, 6.8f, 1.4f, 6.8f)
                .texOffs(170, 20).addBox(-4.4f, -3.3f, -2.0f, 8.8f, 1.2f, 4.0f)
                .texOffs(0, 0).addBox(-2.0f, -3.3f, -4.4f, 4.0f, 1.2f, 8.8f), PartPose.offsetAndRotation(0.0f, -3.4f, 0.0f, -0.87266f, 0.0f, 0.0f));
        rightClaw.addOrReplaceChild("held_long", CubeListBuilder.create()
                .texOffs(78, 0).addBox(-0.4f, 0.0f, -0.25f, 0.8f, 2.5f, 0.5f)
                .texOffs(156, 25).addBox(-1.0f, 2.5f, -0.35f, 2.0f, 1.8f, 0.7f)
                .texOffs(250, 0).addBox(-0.6f, -10.0f, -0.25f, 1.2f, 10.0f, 0.5f)
                .texOffs(18, 19).addBox(-1.4f, -12.8f, -0.3f, 2.8f, 2.8f, 0.6f)
                .texOffs(94, 0).addBox(-0.8f, -15.4f, -0.25f, 1.6f, 2.6f, 0.5f)
                .texOffs(22, 0).addBox(-0.35f, -16.8f, -0.25f, 0.7f, 1.4f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, -4.4f, 1.01229f, 0.0f, 0.0f));
        leftClaw.addOrReplaceChild("held_short", CubeListBuilder.create()
                .texOffs(156, 7).addBox(-0.4f, 0.0f, -0.25f, 0.8f, 2.0f, 0.5f)
                .texOffs(172, 26).addBox(-0.9f, 2.0f, -0.35f, 1.8f, 1.6f, 0.7f)
                .texOffs(0, 0).addBox(-0.6f, -7.0f, -0.25f, 1.2f, 7.0f, 0.5f)
                .texOffs(124, 32).addBox(-1.6f, -10.2f, -0.3f, 3.2f, 3.2f, 0.6f)
                .texOffs(156, 0).addBox(-0.4f, -11.6f, -0.25f, 0.8f, 1.4f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, -4.4f, 1.01229f, 0.0f, 0.0f));
        PartDefinition bubble = root.addOrReplaceChild("bubble", CubeListBuilder.create(), PartPose.offset(0.0f, -3.0f, 0.0f));
        PartDefinition bubbleEq = bubble.addOrReplaceChild("bubble_eq", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition bubbleEqSpin = bubbleEq.addOrReplaceChild("bubble_eq_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_0", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_0", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.19635f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_1", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.58905f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_2", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_2", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.98175f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_3", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.37445f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_4", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5708f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_4", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.76715f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_5", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.15984f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_6", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.35619f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_6", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.55254f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_7", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.94524f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_8", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.14159f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_8", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.33794f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_9", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.73064f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_10", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.92699f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_10", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.12334f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_11", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.51604f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_12", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.71239f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_12", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.90874f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_13", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.30144f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_node_14", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.49779f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_14", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.69414f, 0.0f));
        bubbleEqSpin.addOrReplaceChild("bubble_eq_band_15", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.08684f, 0.0f));
        PartDefinition bubbleM0 = bubble.addOrReplaceChild("bubble_m0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 1.5708f, 0.0f, 0.0f));
        PartDefinition bubbleM0Spin = bubbleM0.addOrReplaceChild("bubble_m0_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_0", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_0", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.19635f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_1", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.58905f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_2", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_2", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.98175f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_3", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.37445f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_4", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5708f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_4", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.76715f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_5", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.15984f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_6", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.35619f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_6", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.55254f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_7", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.94524f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_8", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.14159f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_8", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.33794f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_9", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.73064f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_10", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.92699f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_10", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.12334f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_11", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.51604f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_12", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.71239f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_12", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.90874f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_13", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.30144f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_node_14", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.49779f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_14", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.69414f, 0.0f));
        bubbleM0Spin.addOrReplaceChild("bubble_m0_band_15", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.08684f, 0.0f));
        PartDefinition bubbleM1 = bubble.addOrReplaceChild("bubble_m1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 1.5708f, 1.0472f, 0.0f));
        PartDefinition bubbleM1Spin = bubbleM1.addOrReplaceChild("bubble_m1_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_0", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_0", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.19635f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_1", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.58905f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_2", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_2", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.98175f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_3", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.37445f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_4", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5708f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_4", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.76715f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_5", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.15984f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_6", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.35619f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_6", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.55254f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_7", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.94524f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_8", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.14159f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_8", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.33794f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_9", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.73064f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_10", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.92699f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_10", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.12334f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_11", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.51604f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_12", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.71239f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_12", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.90874f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_13", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.30144f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_node_14", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.49779f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_14", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.69414f, 0.0f));
        bubbleM1Spin.addOrReplaceChild("bubble_m1_band_15", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.08684f, 0.0f));
        PartDefinition bubbleM2 = bubble.addOrReplaceChild("bubble_m2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 1.5708f, 2.0944f, 0.0f));
        PartDefinition bubbleM2Spin = bubbleM2.addOrReplaceChild("bubble_m2_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_0", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offset(0.0f, 0.0f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_0", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.19635f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_1", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.58905f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_2", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_2", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.98175f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_3", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.37445f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_4", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5708f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_4", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.76715f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_5", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.15984f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_6", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.35619f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_6", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.55254f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_7", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.94524f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_8", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.14159f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_8", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.33794f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_9", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.73064f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_10", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.92699f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_10", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.12334f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_11", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.51604f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_12", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.71239f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_12", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.90874f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_13", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.30144f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_node_14", CubeListBuilder.create()
                .texOffs(137, 33).addBox(-1.2f, -0.7f, 26.3f, 2.4f, 1.4f, 1.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.49779f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_14", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.69414f, 0.0f));
        bubbleM2Spin.addOrReplaceChild("bubble_m2_band_15", CubeListBuilder.create()
                .texOffs(147, 20).addBox(-5.26744f, -0.3f, 26.0812f, 10.535f, 0.6f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.08684f, 0.0f));
        return LayerDefinition.create(mesh, 256, 128);
    }

    /** La grande aiguille, couchee et pointee vers -Z : 80 px (20 blocs a l'echelle HAND_SCALE), son cache-axe a l'origine. */
    public static LayerDefinition createLongHand() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hand", CubeListBuilder.create()
                .texOffs(22, 0).addBox(-2.0f, 22.5f, -2.0f, 4.0f, 1.5f, 4.0f)
                .texOffs(40, 0).addBox(-1.0f, 22.0f, -1.0f, 2.0f, 0.5f, 2.0f)
                .texOffs(0, 0).addBox(-1.2f, 22.2f, -16.6f, 2.4f, 1.8f, 15.1f)
                .texOffs(22, 2).addBox(-0.4f, 21.8f, -16.6f, 0.8f, 0.4f, 15.1f)
                .texOffs(0, 0).addBox(-1.2f, 22.2f, -31.7f, 2.4f, 1.8f, 15.1f)
                .texOffs(22, 2).addBox(-0.4f, 21.8f, -31.7f, 0.8f, 0.4f, 15.1f)
                .texOffs(0, 0).addBox(-1.2f, 22.2f, -46.8f, 2.4f, 1.8f, 15.1f)
                .texOffs(22, 2).addBox(-0.4f, 21.8f, -46.8f, 0.8f, 0.4f, 15.1f)
                .texOffs(0, 0).addBox(-1.2f, 22.2f, -61.9f, 2.4f, 1.8f, 15.1f)
                .texOffs(22, 2).addBox(-0.4f, 21.8f, -61.9f, 0.8f, 0.4f, 15.1f)
                .texOffs(40, 11).addBox(-2.6f, 22.2f, -68.0f, 5.2f, 1.8f, 1.3f)
                .texOffs(40, 11).addBox(-2.6f, 22.2f, -62.8f, 5.2f, 1.8f, 1.3f)
                .texOffs(0, 8).addBox(-2.6f, 22.2f, -66.7f, 1.3f, 1.8f, 3.9f)
                .texOffs(0, 8).addBox(1.3f, 22.2f, -66.7f, 1.3f, 1.8f, 3.9f)
                .texOffs(14, 19).addBox(-1.6f, 22.2f, -74.5f, 3.2f, 1.8f, 6.6f)
                .texOffs(0, 0).addBox(-0.8f, 22.2f, -80.0f, 1.6f, 1.8f, 5.6f)
                .texOffs(0, 18).addBox(-0.4f, 21.8f, -79.5f, 0.8f, 0.4f, 12.0f)
                .texOffs(40, 0).addBox(-0.8f, 22.2f, 1.5f, 1.6f, 1.8f, 9.0f)
                .texOffs(22, 6).addBox(-1.75f, 22.0f, 9.5f, 3.5f, 2.0f, 3.5f)
                .texOffs(22, 12).addBox(-2.4f, 22.1f, 10.25f, 4.8f, 1.9f, 2.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** La petite aiguille : 48 px (12 blocs), plus haute que la grande. */
    public static LayerDefinition createShortHand() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hand", CubeListBuilder.create()
                .texOffs(51, 13).addBox(-1.5f, 21.4f, -1.5f, 3.0f, 2.6f, 3.0f)
                .texOffs(0, 0).addBox(-1.3f, 21.6f, -12.7f, 2.6f, 2.4f, 11.5f)
                .texOffs(30, 0).addBox(-0.4f, 21.2f, -12.7f, 0.8f, 0.4f, 11.5f)
                .texOffs(0, 0).addBox(-1.3f, 21.6f, -24.2f, 2.6f, 2.4f, 11.5f)
                .texOffs(30, 0).addBox(-0.4f, 21.2f, -24.2f, 0.8f, 0.4f, 11.5f)
                .texOffs(0, 0).addBox(-1.3f, 21.6f, -35.7f, 2.6f, 2.4f, 11.5f)
                .texOffs(30, 0).addBox(-0.4f, 21.2f, -35.7f, 0.8f, 0.4f, 11.5f)
                .texOffs(32, 13).addBox(-2.6f, 21.6f, -42.0f, 5.2f, 2.4f, 6.4f)
                .texOffs(18, 0).addBox(-1.6f, 21.6f, -45.0f, 3.2f, 2.4f, 3.1f)
                .texOffs(0, 0).addBox(-0.7f, 21.6f, -48.0f, 1.4f, 2.4f, 3.1f)
                .texOffs(18, 13).addBox(-0.4f, 21.2f, -47.5f, 0.8f, 0.4f, 12.0f)
                .texOffs(44, 0).addBox(-1.0f, 21.6f, 1.2f, 2.0f, 2.4f, 5.0f)
                .texOffs(0, 15).addBox(-1.8f, 21.6f, 5.5f, 3.6f, 2.4f, 3.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Le sablier : "frame", "sand_top", "stream", "sand_bottom", "spill" (brise), "glass" et "shards" (brise). */
    public static LayerDefinition createHourglass() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("frame", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.5f, 21.5f, -6.5f, 13.0f, 2.5f, 13.0f)
                .texOffs(0, 0).addBox(-6.5f, -8.0f, -6.5f, 13.0f, 2.5f, 13.0f)
                .texOffs(109, 21).addBox(-6.0f, -5.6f, -6.0f, 1.5f, 27.2f, 1.5f)
                .texOffs(109, 21).addBox(4.5f, -5.6f, -6.0f, 1.5f, 27.2f, 1.5f)
                .texOffs(109, 21).addBox(-6.0f, -5.6f, 4.5f, 1.5f, 27.2f, 1.5f)
                .texOffs(109, 21).addBox(4.5f, -5.6f, 4.5f, 1.5f, 27.2f, 1.5f)
                .texOffs(51, 5).addBox(-1.0f, -9.5f, -1.0f, 2.0f, 1.6f, 2.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("sand_top", CubeListBuilder.create()
                .texOffs(41, 22).addBox(-3.5f, 0.5f, -3.5f, 7.0f, 4.9f, 7.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("stream", CubeListBuilder.create()
                .texOffs(124, 5).addBox(-0.4f, 5.4f, -0.4f, 0.8f, 12.2f, 0.8f), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("sand_bottom", CubeListBuilder.create()
                .texOffs(81, 21).addBox(-3.5f, 17.0f, -3.5f, 7.0f, 4.6f, 7.0f)
                .texOffs(36, 16).addBox(-2.0f, 15.6f, -2.0f, 4.0f, 1.5f, 4.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("spill", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-6.0f, 20.6f, -6.0f, 12.0f, 1.0f, 12.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("glass", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-4.5f, -6.0f, -4.5f, 9.0f, 11.5f, 9.0f)
                .texOffs(79, 0).addBox(-1.5f, 5.3f, -1.5f, 3.0f, 4.4f, 3.0f)
                .texOffs(52, 0).addBox(-4.5f, 9.5f, -4.5f, 9.0f, 12.5f, 9.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("shards", CubeListBuilder.create()
                .texOffs(46, 0).addBox(-4.5f, 18.4f, -4.6f, 6.0f, 3.4f, 0.4f)
                .texOffs(39, 0).addBox(4.2f, 15.9f, -3.0f, 0.4f, 5.9f, 5.0f)
                .texOffs(62, 22).addBox(-2.0f, 19.0f, 4.2f, 6.5f, 2.9f, 0.4f)
                .texOffs(115, 0).addBox(-4.5f, -5.9f, -4.6f, 5.0f, 4.0f, 0.4f)
                .texOffs(0, 0).addBox(-4.6f, -5.9f, 0.0f, 0.4f, 6.0f, 4.5f), PartPose.offset(0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
}
