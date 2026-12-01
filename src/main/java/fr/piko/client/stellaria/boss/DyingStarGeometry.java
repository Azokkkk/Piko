package fr.piko.client.stellaria.boss;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie de l'Etoile mourante et de sa naine blanche : l'Etoile est une sphere de cubes coupee en deux hemispheres autour d'un coeur
 * blanc, et trois anneaux inclines faits de segments, sur une texture de 256 x 256 ; la naine, une petite sphere et son anneau
 * fin, sur une texture de 64 x 64.
 * FICHIER GENERE par un script : ne pas modifier a la main.
 */
public final class DyingStarGeometry {
    /** Le rendu de l'Etoile multiplie son modele par ce facteur (sa sphere de 34 px fait 4,25 blocs). */
    public static final float STAR_SCALE = 2.0f;
    /** Les taches : 4 textures, chacune 5 ticks. */
    public static final int SPOT_FRAMES = 4, SPOT_FRAME_TICKS = 5;
    /** L'Etoile tourne sur elle-meme, en radians par tick. */
    public static final float BODY_SPIN = 0.0063f;
    /** Pendant la charge de la supernova, la sphere retrecit de cette part. */
    public static final float CHARGE_SHRINK = 0.45f;
    /** Les trois anneaux : le groupe incline de chacun ; "_spin" y ajoute le groupe que le rendu fait tourner. */
    public static final String[] RINGS = {"ring_a", "ring_b", "ring_c"};
    /** Vitesse de chaque anneau (radians par tick), son angle de depart, et son rayon quand la gravite ou la charge le resserre. */
    public static final float[] RING_SPEEDS = {0.05f, -0.032f, 0.021f};
    public static final float[] RING_PHASES = {0.0f, 1.3f, 2.6f};
    public static final float[] RING_TIGHTEN = {0.94f, 0.86f, 0.8f};
    public static final float[] RING_CHARGE = {0.74f, 0.7f, 0.66f};
    /** L'anneau de la naine : sa vitesse, en radians par tick. */
    public static final float DWARF_RING_SPEED = 0.12f;

    private DyingStarGeometry() {}

    /** L'Etoile : la sphere (hemispheres "upper" et "lower", coeur "core", dans "body") et les trois anneaux. */
    public static LayerDefinition createStar() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0f, 6.0f, 0.0f));
        body.addOrReplaceChild("upper", CubeListBuilder.create()
                .texOffs(146, 201).addBox(-17.0f, -5.0f, -5.0f, 34.0f, 5.0f, 10.0f)
                .texOffs(212, 34).addBox(-5.0f, -17.0f, -5.0f, 10.0f, 17.0f, 10.0f)
                .texOffs(88, 0).addBox(-5.0f, -5.0f, -17.0f, 10.0f, 5.0f, 34.0f)
                .texOffs(76, 210).addBox(-15.0f, -9.0f, -4.0f, 30.0f, 9.0f, 8.0f)
                .texOffs(158, 164).addBox(-15.0f, -4.0f, -9.0f, 30.0f, 4.0f, 18.0f)
                .texOffs(122, 39).addBox(-9.0f, -15.0f, -4.0f, 18.0f, 15.0f, 8.0f)
                .texOffs(198, 122).addBox(-4.0f, -15.0f, -9.0f, 8.0f, 15.0f, 18.0f)
                .texOffs(146, 34).addBox(-9.0f, -4.0f, -15.0f, 18.0f, 4.0f, 30.0f)
                .texOffs(76, 39).addBox(-4.0f, -9.0f, -15.0f, 8.0f, 9.0f, 30.0f)
                .texOffs(84, 186).addBox(-12.0f, -12.0f, -6.0f, 24.0f, 12.0f, 12.0f)
                .texOffs(0, 78).addBox(-12.0f, -6.0f, -12.0f, 24.0f, 6.0f, 24.0f)
                .texOffs(0, 108).addBox(-6.0f, -12.0f, -12.0f, 12.0f, 12.0f, 24.0f)
                .texOffs(0, 151).addBox(-10.0f, -10.0f, -10.0f, 20.0f, 10.0f, 20.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        body.addOrReplaceChild("lower", CubeListBuilder.create()
                .texOffs(156, 186).addBox(-17.0f, 0.0f, -5.0f, 34.0f, 5.0f, 10.0f)
                .texOffs(208, 0).addBox(-5.0f, 0.0f, -5.0f, 10.0f, 17.0f, 10.0f)
                .texOffs(0, 0).addBox(-5.0f, 0.0f, -17.0f, 10.0f, 5.0f, 34.0f)
                .texOffs(0, 209).addBox(-15.0f, 0.0f, -4.0f, 30.0f, 9.0f, 8.0f)
                .texOffs(62, 164).addBox(-15.0f, 0.0f, -9.0f, 30.0f, 4.0f, 18.0f)
                .texOffs(46, 39).addBox(-9.0f, 0.0f, -4.0f, 18.0f, 15.0f, 8.0f)
                .texOffs(54, 0).addBox(-4.0f, 0.0f, -9.0f, 8.0f, 15.0f, 18.0f)
                .texOffs(142, 0).addBox(-9.0f, 0.0f, -15.0f, 18.0f, 4.0f, 30.0f)
                .texOffs(0, 39).addBox(-4.0f, 0.0f, -15.0f, 8.0f, 9.0f, 30.0f)
                .texOffs(178, 98).addBox(-12.0f, 0.0f, -6.0f, 24.0f, 12.0f, 12.0f)
                .texOffs(128, 68).addBox(-12.0f, 0.0f, -12.0f, 24.0f, 6.0f, 24.0f)
                .texOffs(130, 98).addBox(-6.0f, 0.0f, -12.0f, 12.0f, 12.0f, 24.0f)
                .texOffs(118, 134).addBox(-10.0f, 0.0f, -10.0f, 20.0f, 10.0f, 20.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        body.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(0, 186).addBox(-13.0f, -3.5f, -8.0f, 26.0f, 7.0f, 16.0f)
                .texOffs(70, 82).addBox(-8.0f, -3.5f, -13.0f, 16.0f, 7.0f, 26.0f)
                .texOffs(50, 122).addBox(-11.0f, -3.5f, -11.0f, 22.0f, 7.0f, 22.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition ringA = root.addOrReplaceChild("ring_a", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 6.0f, 0.0f, 0.3f, 0.0f, -0.26f));
        PartDefinition ringASpin = ringA.addOrReplaceChild("ring_a_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_0", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.2618f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_0", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_1", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_1", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.5236f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_2", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.309f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_2", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.0472f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_3", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.8326f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_3", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5708f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_4", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.35619f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_4", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.0944f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_5", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.87979f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_5", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.61799f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_6", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.40339f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_6", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.14159f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_7", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.92699f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_7", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.66519f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_8", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.45059f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_8", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.18879f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_9", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.97419f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_9", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.71239f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_10", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.49779f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_10", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.23599f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_band_11", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.0f, -0.75f, 21.21629f, 12.0f, 1.5f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.02139f, 0.0f));
        ringASpin.addOrReplaceChild("ring_a_node_11", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5f, -1.25f, 21.5f, 3.0f, 2.5f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.75959f, 0.0f));
        PartDefinition ringB = root.addOrReplaceChild("ring_b", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 6.0f, 0.0f, -0.72f, 0.55f, 0.3f));
        PartDefinition ringBSpin = ringB.addOrReplaceChild("ring_b_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_0", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offset(0.0f, 0.0f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_1", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.3927f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_2", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_3", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.1781f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_4", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5708f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_5", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.9635f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_6", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.35619f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_7", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.74889f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_8", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.14159f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_9", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.53429f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_10", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.92699f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_11", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.31969f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_12", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.71239f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_13", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.10509f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_14", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.49779f, 0.0f));
        ringBSpin.addOrReplaceChild("ring_b_dash_15", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3.0f, -0.75f, 24.75f, 6.0f, 1.5f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.89049f, 0.0f));
        PartDefinition ringC = root.addOrReplaceChild("ring_c", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 6.0f, 0.0f, 1.12f, -0.38f, 0.12f));
        PartDefinition ringCSpin = ringC.addOrReplaceChild("ring_c_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_0", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.1309f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_0", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offset(0.0f, 0.0f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_1", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.3927f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_2", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.6545f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_2", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.5236f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_3", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.9163f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_4", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.1781f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_4", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.0472f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_5", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.4399f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_6", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.7017f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_6", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5708f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_7", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.9635f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_8", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.22529f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_8", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.0944f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_9", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.48709f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_10", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.74889f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_10", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.61799f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_11", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.01069f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_12", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.27249f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_12", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.14159f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_13", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.53429f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_14", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.79609f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_14", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.66519f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_15", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.05789f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_16", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.31969f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_16", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.18879f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_17", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.58149f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_18", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.84329f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_18", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.71239f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_19", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.10509f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_20", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.36689f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_20", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.23599f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_21", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.62869f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_22", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.89049f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_node_22", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-1.0f, -1.0f, 28.25f, 2.0f, 2.0f, 2.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.75959f, 0.0f));
        ringCSpin.addOrReplaceChild("ring_c_band_23", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-4.0f, -0.5f, 28.49762f, 8.0f, 1.0f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.15229f, 0.0f));
        return LayerDefinition.create(mesh, 256, 256);
    }

    /** La naine blanche : sa sphere ("dwarf") et son anneau ("ring", qui tourne par "ring_spin"). */
    public static LayerDefinition createDwarf() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("dwarf", CubeListBuilder.create()
                .texOffs(28, 32).addBox(-5.5f, -2.0f, -2.0f, 11.0f, 4.0f, 4.0f)
                .texOffs(24, 40).addBox(-2.0f, -5.5f, -2.0f, 4.0f, 11.0f, 4.0f)
                .texOffs(0, 14).addBox(-2.0f, -2.0f, -5.5f, 4.0f, 4.0f, 11.0f)
                .texOffs(0, 29).addBox(-4.5f, -4.5f, -2.5f, 9.0f, 9.0f, 5.0f)
                .texOffs(0, 0).addBox(-4.5f, -2.5f, -4.5f, 9.0f, 5.0f, 9.0f)
                .texOffs(36, 0).addBox(-2.5f, -4.5f, -4.5f, 5.0f, 9.0f, 9.0f)
                .texOffs(30, 18).addBox(-3.5f, -3.5f, -3.5f, 7.0f, 7.0f, 7.0f), PartPose.offset(0.0f, 17.0f, 0.0f));
        PartDefinition ring = root.addOrReplaceChild("ring", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 17.0f, 0.0f, 0.5f, 0.0f, 0.34f));
        PartDefinition ringSpin = ring.addOrReplaceChild("ring_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_0", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.19635f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_1", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.58905f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_2", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.98175f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_3", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.37445f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_4", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.76715f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_5", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.15984f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_6", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.55254f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_7", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.94524f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_8", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.33794f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_9", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.73064f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_10", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.12334f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_11", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.51604f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_12", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.90874f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_13", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.30144f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_14", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.0f, -0.4f, 7.93667f, 4.0f, 0.8f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.69414f, 0.0f));
        ringSpin.addOrReplaceChild("ring_seg_15", CubeListBuilder.create()
                .texOffs(27, 2).addBox(-2.0f, -0.25f, 8.08667f, 4.0f, 0.5f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.08684f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
