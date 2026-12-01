package fr.piko.client.stellaria.boss;

import fr.piko.stellaria.boss.devourer.StarDevourer;
import fr.piko.stellaria.boss.devourer.VoidEater;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie du Devoreur d'etoiles et du mangeur du vide. Le Devoreur : une gorge en entonnoir ("body", penchee vers le bas) faite de
 * plaques, sa levre ("lip_0".."lip_15"), trois rangees de dents ("teeth_a", "teeth_b", "teeth_c"), le fond de la gorge ("throat") et
 * l'oeil ("eye", "pupil"), la pointe ("tail_0".."tail_3"), quatre tentacules ("tentacle_ul", "_ur", "_dl", "_dr", sept anneaux
 * chacun et un crochet), la lumiere des souvenirs ("orb") et la gerbe de la mort ("burst"), cachees dans la gorge ; a part, le disque
 * d'accretion incline ("disk") et ses deux bandes, que le rendu fait tourner ("disk_inner_spin", "disk_outer_spin"). Texture de
 * 256 x 256. Le mangeur : une boule d'ombre ("eater") en deux machoires ("upper", "lower") et sa queue de fumee ("wisp_0".."wisp_2"),
 * sur une texture de 64 x 64.
 * FICHIER GENERE par un script : ne pas modifier a la main.
 */
public final class StarDevourerGeometry {
    /** Le rendu du Devoreur multiplie son modele par ce facteur (sa gueule de 48 px fait 6 blocs). */
    public static final float DEVOURER_SCALE = 2.0f;
    /** Le mangeur est a l'echelle 1. */
    public static final float EATER_SCALE = 1.0f;
    /** Les deux bandes du disque, que le rendu fait tourner autour de leur axe, et leur vitesse en radians par tick. */
    public static final String[] DISK_SPINS = {"disk_inner_spin", "disk_outer_spin"};
    public static final float[] DISK_SPEEDS = {0.07f, 0.028f};
    /** La couleur de la lumiere de chaque souvenir (ARGB), dans l'ordre : Archonte, Leviathan, Etoile, Chronarque. */
    public static final int[] MEMORY_COLORS = {0xFFFFD040, 0xFF40D0FF, 0xFFFF5A1A, 0xFF6FE0B0};
    /** La duree des gestes (millisecondes), relue de StarDevourer (cote commun) : les animations JSON durent autant. */
    public static final long EMERGE_MS = StarDevourer.EMERGE_MS;
    public static final long DEVOUR_MS = StarDevourer.DEVOUR_MS;
    public static final long MEMORY_MS = StarDevourer.MEMORY_MS;
    public static final long SINGULARITY_MS = StarDevourer.SINGULARITY_MS;
    public static final long EXHAUST_MS = StarDevourer.EXHAUST_MS;
    public static final long HURT_MS = StarDevourer.HURT_MS;
    /** La mort dure ce nombre de ticks de deathTime. */
    public static final int DEATH_TICKS = 40;
    /** La morsure du mangeur (millisecondes), relue de VoidEater (cote commun). */
    public static final long EATER_BITE_MS = VoidEater.BITE_MS;

    private StarDevourerGeometry() {}

    /** Le Devoreur. */
    public static LayerDefinition createDevourer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        addDevourerBody(root);
        addDevourerDisk(root);
        return LayerDefinition.create(mesh, 256, 256);
    }

    /** Le mangeur du vide. */
    public static LayerDefinition createEater() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        addEaterEater(root);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void addDevourerBody(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, -0.5f, 0.0f, 0.20944f, 0.0f, 0.0f));
        body.addOrReplaceChild("wall_0_0", CubeListBuilder.create()
                .texOffs(159, 45).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(0.0f, -19.0f, -6.0f, -0.52807f, 0.0f, 0.0f));
        body.addOrReplaceChild("wall_0_1", CubeListBuilder.create()
                .texOffs(24, 21).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(7.27099f, -17.55371f, -6.0f, -0.52807f, 0.0f, 0.3927f));
        body.addOrReplaceChild("wall_0_2", CubeListBuilder.create()
                .texOffs(102, 53).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(13.43503f, -13.43503f, -6.0f, -0.52807f, 0.0f, 0.7854f));
        body.addOrReplaceChild("wall_0_3", CubeListBuilder.create()
                .texOffs(119, 29).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(17.55371f, -7.27099f, -6.0f, -0.52807f, 0.0f, 1.1781f));
        body.addOrReplaceChild("wall_0_4", CubeListBuilder.create()
                .texOffs(134, 53).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(19.0f, -0.0f, -6.0f, -0.52807f, 0.0f, 1.5708f));
        body.addOrReplaceChild("wall_0_5", CubeListBuilder.create()
                .texOffs(151, 29).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(17.55371f, 7.27099f, -6.0f, -0.52807f, 0.0f, 1.9635f));
        body.addOrReplaceChild("wall_0_6", CubeListBuilder.create()
                .texOffs(207, 53).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(13.43503f, 13.43503f, -6.0f, -0.52807f, 0.0f, 2.35619f));
        body.addOrReplaceChild("wall_0_7", CubeListBuilder.create()
                .texOffs(48, 30).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(7.27099f, 17.55371f, -6.0f, -0.52807f, 0.0f, 2.74889f));
        body.addOrReplaceChild("wall_0_8", CubeListBuilder.create()
                .texOffs(24, 56).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(0.0f, 19.0f, -6.0f, -0.52807f, 0.0f, 3.14159f));
        body.addOrReplaceChild("wall_0_9", CubeListBuilder.create()
                .texOffs(175, 33).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(-7.27099f, 17.55371f, -6.0f, -0.52807f, 0.0f, 3.53429f));
        body.addOrReplaceChild("wall_0_10", CubeListBuilder.create()
                .texOffs(183, 50).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(-13.43503f, 13.43503f, -6.0f, -0.52807f, 0.0f, 3.92699f));
        body.addOrReplaceChild("wall_0_11", CubeListBuilder.create()
                .texOffs(208, 26).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(-17.55371f, 7.27099f, -6.0f, -0.52807f, 0.0f, 4.31969f));
        body.addOrReplaceChild("wall_0_12", CubeListBuilder.create()
                .texOffs(0, 52).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(-19.0f, 0.0f, -6.0f, -0.52807f, 0.0f, 4.71239f));
        body.addOrReplaceChild("wall_0_13", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(-17.55371f, -7.27099f, -6.0f, -0.52807f, 0.0f, 5.10509f));
        body.addOrReplaceChild("wall_0_14", CubeListBuilder.create()
                .texOffs(70, 53).addBox(-3.855f, -3.0f, -0.3f, 7.71f, 3.0f, 7.55f), PartPose.offsetAndRotation(-13.43503f, -13.43503f, -6.0f, -0.52807f, 0.0f, 5.49779f));
        body.addOrReplaceChild("wall_0_15", CubeListBuilder.create()
                .texOffs(87, 29).addBox(-3.855f, -3.35f, -0.3f, 7.71f, 3.35f, 7.55f), PartPose.offsetAndRotation(-7.27099f, -17.55371f, -6.0f, -0.52807f, 0.0f, 5.89049f));
        body.addOrReplaceChild("wall_1_0", CubeListBuilder.create()
                .texOffs(23, 33).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(0.0f, -15.5f, 0.0f, -0.6435f, 0.0f, 0.0f));
        body.addOrReplaceChild("wall_1_1", CubeListBuilder.create()
                .texOffs(218, 0).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(5.93159f, -14.32013f, 0.0f, -0.6435f, 0.0f, 0.3927f));
        body.addOrReplaceChild("wall_1_2", CubeListBuilder.create()
                .texOffs(103, 41).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(10.96016f, -10.96016f, 0.0f, -0.6435f, 0.0f, 0.7854f));
        body.addOrReplaceChild("wall_1_3", CubeListBuilder.create()
                .texOffs(129, 16).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(14.32013f, -5.93159f, 0.0f, -0.6435f, 0.0f, 1.1781f));
        body.addOrReplaceChild("wall_1_4", CubeListBuilder.create()
                .texOffs(135, 41).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(15.5f, -0.0f, 0.0f, -0.6435f, 0.0f, 1.5708f));
        body.addOrReplaceChild("wall_1_5", CubeListBuilder.create()
                .texOffs(161, 16).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(14.32013f, 5.93159f, 0.0f, -0.6435f, 0.0f, 1.9635f));
        body.addOrReplaceChild("wall_1_6", CubeListBuilder.create()
                .texOffs(221, 41).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(10.96016f, 10.96016f, 0.0f, -0.6435f, 0.0f, 2.35619f));
        body.addOrReplaceChild("wall_1_7", CubeListBuilder.create()
                .texOffs(63, 17).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(5.93159f, 14.32013f, 0.0f, -0.6435f, 0.0f, 2.74889f));
        body.addOrReplaceChild("wall_1_8", CubeListBuilder.create()
                .texOffs(46, 44).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(0.0f, 15.5f, 0.0f, -0.6435f, 0.0f, 3.14159f));
        body.addOrReplaceChild("wall_1_9", CubeListBuilder.create()
                .texOffs(184, 20).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(-5.93159f, 14.32013f, 0.0f, -0.6435f, 0.0f, 3.53429f));
        body.addOrReplaceChild("wall_1_10", CubeListBuilder.create()
                .texOffs(198, 38).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(-10.96016f, 10.96016f, 0.0f, -0.6435f, 0.0f, 3.92699f));
        body.addOrReplaceChild("wall_1_11", CubeListBuilder.create()
                .texOffs(209, 13).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(-14.32013f, 5.93159f, 0.0f, -0.6435f, 0.0f, 4.31969f));
        body.addOrReplaceChild("wall_1_12", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(-15.5f, 0.0f, 0.0f, -0.6435f, 0.0f, 4.71239f));
        body.addOrReplaceChild("wall_1_13", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(-14.32013f, -5.93159f, 0.0f, -0.6435f, 0.0f, 5.10509f));
        body.addOrReplaceChild("wall_1_14", CubeListBuilder.create()
                .texOffs(71, 41).addBox(-3.145f, -3.0f, -0.3f, 6.29f, 3.0f, 8.1f), PartPose.offsetAndRotation(-10.96016f, -10.96016f, 0.0f, -0.6435f, 0.0f, 5.49779f));
        body.addOrReplaceChild("wall_1_15", CubeListBuilder.create()
                .texOffs(97, 16).addBox(-3.145f, -3.35f, -0.3f, 6.29f, 3.35f, 8.1f), PartPose.offsetAndRotation(-5.93159f, -14.32013f, 0.0f, -0.6435f, 0.0f, 5.89049f));
        body.addOrReplaceChild("wall_2_0", CubeListBuilder.create()
                .texOffs(90, 100).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(0.0f, -11.0f, 6.0f, -0.68573f, 0.0f, 0.0f));
        body.addOrReplaceChild("wall_2_1", CubeListBuilder.create()
                .texOffs(138, 70).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(4.20952f, -10.16267f, 6.0f, -0.68573f, 0.0f, 0.3927f));
        body.addOrReplaceChild("wall_2_2", CubeListBuilder.create()
                .texOffs(204, 106).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(7.77817f, -7.77817f, 6.0f, -0.68573f, 0.0f, 0.7854f));
        body.addOrReplaceChild("wall_2_3", CubeListBuilder.create()
                .texOffs(182, 75).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(10.16267f, -4.20952f, 6.0f, -0.68573f, 0.0f, 1.1781f));
        body.addOrReplaceChild("wall_2_4", CubeListBuilder.create()
                .texOffs(230, 106).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(11.0f, -0.0f, 6.0f, -0.68573f, 0.0f, 1.5708f));
        body.addOrReplaceChild("wall_2_5", CubeListBuilder.create()
                .texOffs(0, 77).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(10.16267f, 4.20952f, 6.0f, -0.68573f, 0.0f, 1.9635f));
        body.addOrReplaceChild("wall_2_6", CubeListBuilder.create()
                .texOffs(0, 107).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(7.77817f, 7.77817f, 6.0f, -0.68573f, 0.0f, 2.35619f));
        body.addOrReplaceChild("wall_2_7", CubeListBuilder.create()
                .texOffs(66, 78).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(4.20952f, 10.16267f, 6.0f, -0.68573f, 0.0f, 2.74889f));
        body.addOrReplaceChild("wall_2_8", CubeListBuilder.create()
                .texOffs(160, 107).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(0.0f, 11.0f, 6.0f, -0.68573f, 0.0f, 3.14159f));
        body.addOrReplaceChild("wall_2_9", CubeListBuilder.create()
                .texOffs(92, 78).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(-4.20952f, 10.16267f, 6.0f, -0.68573f, 0.0f, 3.53429f));
        body.addOrReplaceChild("wall_2_10", CubeListBuilder.create()
                .texOffs(116, 102).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(-7.77817f, 7.77817f, 6.0f, -0.68573f, 0.0f, 3.92699f));
        body.addOrReplaceChild("wall_2_11", CubeListBuilder.create()
                .texOffs(164, 70).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(-10.16267f, 4.20952f, 6.0f, -0.68573f, 0.0f, 4.31969f));
        body.addOrReplaceChild("wall_2_12", CubeListBuilder.create()
                .texOffs(142, 102).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(-11.0f, 0.0f, 6.0f, -0.68573f, 0.0f, 4.71239f));
        body.addOrReplaceChild("wall_2_13", CubeListBuilder.create()
                .texOffs(225, 70).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(-10.16267f, -4.20952f, 6.0f, -0.68573f, 0.0f, 5.10509f));
        body.addOrReplaceChild("wall_2_14", CubeListBuilder.create()
                .texOffs(186, 102).addBox(-2.23f, -3.0f, -0.3f, 4.46f, 3.0f, 7.71f), PartPose.offsetAndRotation(-7.77817f, -7.77817f, 6.0f, -0.68573f, 0.0f, 5.49779f));
        body.addOrReplaceChild("wall_2_15", CubeListBuilder.create()
                .texOffs(40, 75).addBox(-2.23f, -3.35f, -0.3f, 4.46f, 3.35f, 7.71f), PartPose.offsetAndRotation(-4.20952f, -10.16267f, 6.0f, -0.68573f, 0.0f, 5.89049f));
        body.addOrReplaceChild("wall_3_0", CubeListBuilder.create()
                .texOffs(206, 117).addBox(-2.585f, -3.0f, -0.3f, 5.17f, 3.0f, 6.3f), PartPose.offsetAndRotation(0.0f, -6.5f, 11.5f, -0.66104f, 0.0f, 0.0f));
        body.addOrReplaceChild("wall_3_1", CubeListBuilder.create()
                .texOffs(26, 110).addBox(-2.585f, -3.35f, -0.3f, 5.17f, 3.35f, 6.3f), PartPose.offsetAndRotation(4.59619f, -4.59619f, 11.5f, -0.66104f, 0.0f, 0.7854f));
        body.addOrReplaceChild("wall_3_2", CubeListBuilder.create()
                .texOffs(0, 118).addBox(-2.585f, -3.0f, -0.3f, 5.17f, 3.0f, 6.3f), PartPose.offsetAndRotation(6.5f, -0.0f, 11.5f, -0.66104f, 0.0f, 1.5708f));
        body.addOrReplaceChild("wall_3_3", CubeListBuilder.create()
                .texOffs(52, 110).addBox(-2.585f, -3.35f, -0.3f, 5.17f, 3.35f, 6.3f), PartPose.offsetAndRotation(4.59619f, 4.59619f, 11.5f, -0.66104f, 0.0f, 2.35619f));
        body.addOrReplaceChild("wall_3_4", CubeListBuilder.create()
                .texOffs(151, 118).addBox(-2.585f, -3.0f, -0.3f, 5.17f, 3.0f, 6.3f), PartPose.offsetAndRotation(0.0f, 6.5f, 11.5f, -0.66104f, 0.0f, 3.14159f));
        body.addOrReplaceChild("wall_3_5", CubeListBuilder.create()
                .texOffs(78, 111).addBox(-2.585f, -3.35f, -0.3f, 5.17f, 3.35f, 6.3f), PartPose.offsetAndRotation(-4.59619f, 4.59619f, 11.5f, -0.66104f, 0.0f, 3.92699f));
        body.addOrReplaceChild("wall_3_6", CubeListBuilder.create()
                .texOffs(225, 120).addBox(-2.585f, -3.0f, -0.3f, 5.17f, 3.0f, 6.3f), PartPose.offsetAndRotation(-6.5f, 0.0f, 11.5f, -0.66104f, 0.0f, 4.71239f));
        body.addOrReplaceChild("wall_3_7", CubeListBuilder.create()
                .texOffs(104, 113).addBox(-2.585f, -3.35f, -0.3f, 5.17f, 3.35f, 6.3f), PartPose.offsetAndRotation(-4.59619f, -4.59619f, 11.5f, -0.66104f, 0.0f, 5.49779f));
        PartDefinition lip = body.addOrReplaceChild("lip", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, -6.0f));
        lip.addOrReplaceChild("lip_0", CubeListBuilder.create()
                .texOffs(118, 82).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(0.0f, -19.0f, 0.0f, -0.45379f, 0.0f, 0.0f));
        lip.addOrReplaceChild("lip_1", CubeListBuilder.create()
                .texOffs(148, 82).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(7.27099f, -17.55371f, 0.0f, -0.45379f, 0.0f, 0.3927f));
        lip.addOrReplaceChild("lip_2", CubeListBuilder.create()
                .texOffs(110, 92).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(13.43503f, -13.43503f, 0.0f, -0.45379f, 0.0f, 0.7854f));
        lip.addOrReplaceChild("lip_3", CubeListBuilder.create()
                .texOffs(140, 92).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(17.55371f, -7.27099f, 0.0f, -0.45379f, 0.0f, 1.1781f));
        lip.addOrReplaceChild("lip_4", CubeListBuilder.create()
                .texOffs(196, 92).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(19.0f, -0.0f, 0.0f, -0.45379f, 0.0f, 1.5708f));
        lip.addOrReplaceChild("lip_5", CubeListBuilder.create()
                .texOffs(220, 96).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(17.55371f, 7.27099f, 0.0f, -0.45379f, 0.0f, 1.9635f));
        lip.addOrReplaceChild("lip_6", CubeListBuilder.create()
                .texOffs(0, 97).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(13.43503f, 13.43503f, 0.0f, -0.45379f, 0.0f, 2.35619f));
        lip.addOrReplaceChild("lip_7", CubeListBuilder.create()
                .texOffs(164, 97).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(7.27099f, 17.55371f, 0.0f, -0.45379f, 0.0f, 2.74889f));
        lip.addOrReplaceChild("lip_8", CubeListBuilder.create()
                .texOffs(30, 100).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(0.0f, 19.0f, 0.0f, -0.45379f, 0.0f, 3.14159f));
        lip.addOrReplaceChild("lip_9", CubeListBuilder.create()
                .texOffs(60, 100).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(-7.27099f, 17.55371f, 0.0f, -0.45379f, 0.0f, 3.53429f));
        lip.addOrReplaceChild("lip_10", CubeListBuilder.create()
                .texOffs(202, 82).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(-13.43503f, 13.43503f, 0.0f, -0.45379f, 0.0f, 3.92699f));
        lip.addOrReplaceChild("lip_11", CubeListBuilder.create()
                .texOffs(226, 86).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(-17.55371f, 7.27099f, 0.0f, -0.45379f, 0.0f, 4.31969f));
        lip.addOrReplaceChild("lip_12", CubeListBuilder.create()
                .texOffs(20, 87).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(-19.0f, 0.0f, 0.0f, -0.45379f, 0.0f, 4.71239f));
        lip.addOrReplaceChild("lip_13", CubeListBuilder.create()
                .texOffs(172, 87).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(-17.55371f, -7.27099f, 0.0f, -0.45379f, 0.0f, 5.10509f));
        lip.addOrReplaceChild("lip_14", CubeListBuilder.create()
                .texOffs(50, 90).addBox(-4.15f, -3.4f, -5.0f, 8.3f, 3.4f, 5.6f), PartPose.offsetAndRotation(-13.43503f, -13.43503f, 0.0f, -0.45379f, 0.0f, 5.49779f));
        lip.addOrReplaceChild("lip_15", CubeListBuilder.create()
                .texOffs(80, 90).addBox(-4.15f, -3.7f, -5.0f, 8.3f, 3.7f, 5.6f), PartPose.offsetAndRotation(-7.27099f, -17.55371f, 0.0f, -0.45379f, 0.0f, 5.89049f));
        PartDefinition teethA = lip.addOrReplaceChild("teeth_a", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        teethA.addOrReplaceChild("teeth_a_0", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(3.92052f, -19.70979f, -2.24699f, 0.5236f, 0.0f, 0.19635f));
        teethA.addOrReplaceChild("teeth_a_1", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(11.1647f, -16.70915f, -2.24699f, 0.5236f, 0.0f, 0.58905f));
        teethA.addOrReplaceChild("teeth_a_2", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(16.70915f, -11.1647f, -2.24699f, 0.5236f, 0.0f, 0.98175f));
        teethA.addOrReplaceChild("teeth_a_3", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(19.70979f, -3.92052f, -2.24699f, 0.5236f, 0.0f, 1.37445f));
        teethA.addOrReplaceChild("teeth_a_4", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(19.70979f, 3.92052f, -2.24699f, 0.5236f, 0.0f, 1.76715f));
        teethA.addOrReplaceChild("teeth_a_5", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(16.70915f, 11.1647f, -2.24699f, 0.5236f, 0.0f, 2.15984f));
        teethA.addOrReplaceChild("teeth_a_6", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(11.1647f, 16.70915f, -2.24699f, 0.5236f, 0.0f, 2.55254f));
        teethA.addOrReplaceChild("teeth_a_7", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(3.92052f, 19.70979f, -2.24699f, 0.5236f, 0.0f, 2.94524f));
        teethA.addOrReplaceChild("teeth_a_8", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(-3.92052f, 19.70979f, -2.24699f, 0.5236f, 0.0f, 3.33794f));
        teethA.addOrReplaceChild("teeth_a_9", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(-11.1647f, 16.70915f, -2.24699f, 0.5236f, 0.0f, 3.73064f));
        teethA.addOrReplaceChild("teeth_a_10", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(-16.70915f, 11.1647f, -2.24699f, 0.5236f, 0.0f, 4.12334f));
        teethA.addOrReplaceChild("teeth_a_11", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(-19.70979f, 3.92052f, -2.24699f, 0.5236f, 0.0f, 4.51604f));
        teethA.addOrReplaceChild("teeth_a_12", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(-19.70979f, -3.92052f, -2.24699f, 0.5236f, 0.0f, 4.90874f));
        teethA.addOrReplaceChild("teeth_a_13", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(-16.70915f, -11.1647f, -2.24699f, 0.5236f, 0.0f, 5.30144f));
        teethA.addOrReplaceChild("teeth_a_14", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 3.53f, 2.6f)
                .texOffs(130, 16).addBox(-0.806f, 2.47f, -0.806f, 1.61f, 2.34f, 1.61f)
                .texOffs(127, 0).addBox(-0.416f, 4.55f, -0.416f, 0.83f, 1.95f, 0.83f), PartPose.offsetAndRotation(-11.1647f, -16.70915f, -2.24699f, 0.5236f, 0.0f, 5.69414f));
        teethA.addOrReplaceChild("teeth_a_15", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1.3f, -0.8f, -1.3f, 2.6f, 2.98f, 2.6f)
                .texOffs(31, 15).addBox(-0.806f, 1.98f, -0.806f, 1.61f, 1.87f, 1.61f)
                .texOffs(135, 0).addBox(-0.416f, 3.64f, -0.416f, 0.83f, 1.56f, 0.83f), PartPose.offsetAndRotation(-3.92052f, -19.70979f, -2.24699f, 0.5236f, 0.0f, 6.08684f));
        PartDefinition teethB = body.addOrReplaceChild("teeth_b", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        teethB.addOrReplaceChild("teeth_b_0", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(0.0f, -16.66667f, -2.0f, 0.66323f, 0.0f, 0.0f));
        teethB.addOrReplaceChild("teeth_b_1", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(6.37806f, -15.39799f, -2.0f, 0.66323f, 0.0f, 0.3927f));
        teethB.addOrReplaceChild("teeth_b_2", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(11.78511f, -11.78511f, -2.0f, 0.66323f, 0.0f, 0.7854f));
        teethB.addOrReplaceChild("teeth_b_3", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(15.39799f, -6.37806f, -2.0f, 0.66323f, 0.0f, 1.1781f));
        teethB.addOrReplaceChild("teeth_b_4", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(16.66667f, -0.0f, -2.0f, 0.66323f, 0.0f, 1.5708f));
        teethB.addOrReplaceChild("teeth_b_5", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(15.39799f, 6.37806f, -2.0f, 0.66323f, 0.0f, 1.9635f));
        teethB.addOrReplaceChild("teeth_b_6", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(11.78511f, 11.78511f, -2.0f, 0.66323f, 0.0f, 2.35619f));
        teethB.addOrReplaceChild("teeth_b_7", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(6.37806f, 15.39799f, -2.0f, 0.66323f, 0.0f, 2.74889f));
        teethB.addOrReplaceChild("teeth_b_8", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(0.0f, 16.66667f, -2.0f, 0.66323f, 0.0f, 3.14159f));
        teethB.addOrReplaceChild("teeth_b_9", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(-6.37806f, 15.39799f, -2.0f, 0.66323f, 0.0f, 3.53429f));
        teethB.addOrReplaceChild("teeth_b_10", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(-11.78511f, 11.78511f, -2.0f, 0.66323f, 0.0f, 3.92699f));
        teethB.addOrReplaceChild("teeth_b_11", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(-15.39799f, 6.37806f, -2.0f, 0.66323f, 0.0f, 4.31969f));
        teethB.addOrReplaceChild("teeth_b_12", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(-16.66667f, 0.0f, -2.0f, 0.66323f, 0.0f, 4.71239f));
        teethB.addOrReplaceChild("teeth_b_13", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(-15.39799f, -6.37806f, -2.0f, 0.66323f, 0.0f, 5.10509f));
        teethB.addOrReplaceChild("teeth_b_14", CubeListBuilder.create()
                .texOffs(111, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.9f, 2.2f)
                .texOffs(60, 21).addBox(-0.682f, 1.9f, -0.682f, 1.36f, 1.8f, 1.36f)
                .texOffs(192, 0).addBox(-0.352f, 3.5f, -0.352f, 0.7f, 1.5f, 0.7f), PartPose.offsetAndRotation(-11.78511f, -11.78511f, -2.0f, 0.66323f, 0.0f, 5.49779f));
        teethB.addOrReplaceChild("teeth_b_15", CubeListBuilder.create()
                .texOffs(143, 29).addBox(-1.1f, -0.8f, -1.1f, 2.2f, 2.48f, 2.2f)
                .texOffs(0, 28).addBox(-0.682f, 1.52f, -0.682f, 1.36f, 1.44f, 1.36f)
                .texOffs(220, 0).addBox(-0.352f, 2.8f, -0.352f, 0.7f, 1.2f, 0.7f), PartPose.offsetAndRotation(-6.37806f, -15.39799f, -2.0f, 0.66323f, 0.0f, 5.89049f));
        PartDefinition teethC = body.addOrReplaceChild("teeth_c", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        teethC.addOrReplaceChild("teeth_c_0", CubeListBuilder.create()
                .texOffs(207, 16).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.48f, 1.8f)
                .texOffs(175, 29).addBox(-0.558f, 1.52f, -0.558f, 1.12f, 1.44f, 1.12f)
                .texOffs(250, 0).addBox(-0.288f, 2.8f, -0.288f, 0.58f, 1.2f, 0.58f), PartPose.offsetAndRotation(3.42935f, -12.79852f, 3.0f, 0.80285f, 0.0f, 0.2618f));
        teethC.addOrReplaceChild("teeth_c_1", CubeListBuilder.create()
                .texOffs(184, 20).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.14f, 1.8f)
                .texOffs(0, 32).addBox(-0.558f, 1.22f, -0.558f, 1.12f, 1.15f, 1.12f)
                .texOffs(223, 2).addBox(-0.288f, 2.24f, -0.288f, 0.58f, 0.96f, 0.58f), PartPose.offsetAndRotation(9.36916f, -9.36916f, 3.0f, 0.80285f, 0.0f, 0.7854f));
        teethC.addOrReplaceChild("teeth_c_2", CubeListBuilder.create()
                .texOffs(207, 16).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.48f, 1.8f)
                .texOffs(175, 29).addBox(-0.558f, 1.52f, -0.558f, 1.12f, 1.44f, 1.12f)
                .texOffs(250, 0).addBox(-0.288f, 2.8f, -0.288f, 0.58f, 1.2f, 0.58f), PartPose.offsetAndRotation(12.79852f, -3.42935f, 3.0f, 0.80285f, 0.0f, 1.309f));
        teethC.addOrReplaceChild("teeth_c_3", CubeListBuilder.create()
                .texOffs(184, 20).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.14f, 1.8f)
                .texOffs(0, 32).addBox(-0.558f, 1.22f, -0.558f, 1.12f, 1.15f, 1.12f)
                .texOffs(223, 2).addBox(-0.288f, 2.24f, -0.288f, 0.58f, 0.96f, 0.58f), PartPose.offsetAndRotation(12.79852f, 3.42935f, 3.0f, 0.80285f, 0.0f, 1.8326f));
        teethC.addOrReplaceChild("teeth_c_4", CubeListBuilder.create()
                .texOffs(207, 16).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.48f, 1.8f)
                .texOffs(175, 29).addBox(-0.558f, 1.52f, -0.558f, 1.12f, 1.44f, 1.12f)
                .texOffs(250, 0).addBox(-0.288f, 2.8f, -0.288f, 0.58f, 1.2f, 0.58f), PartPose.offsetAndRotation(9.36916f, 9.36916f, 3.0f, 0.80285f, 0.0f, 2.35619f));
        teethC.addOrReplaceChild("teeth_c_5", CubeListBuilder.create()
                .texOffs(184, 20).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.14f, 1.8f)
                .texOffs(0, 32).addBox(-0.558f, 1.22f, -0.558f, 1.12f, 1.15f, 1.12f)
                .texOffs(223, 2).addBox(-0.288f, 2.24f, -0.288f, 0.58f, 0.96f, 0.58f), PartPose.offsetAndRotation(3.42935f, 12.79852f, 3.0f, 0.80285f, 0.0f, 2.87979f));
        teethC.addOrReplaceChild("teeth_c_6", CubeListBuilder.create()
                .texOffs(207, 16).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.48f, 1.8f)
                .texOffs(175, 29).addBox(-0.558f, 1.52f, -0.558f, 1.12f, 1.44f, 1.12f)
                .texOffs(250, 0).addBox(-0.288f, 2.8f, -0.288f, 0.58f, 1.2f, 0.58f), PartPose.offsetAndRotation(-3.42935f, 12.79852f, 3.0f, 0.80285f, 0.0f, 3.40339f));
        teethC.addOrReplaceChild("teeth_c_7", CubeListBuilder.create()
                .texOffs(184, 20).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.14f, 1.8f)
                .texOffs(0, 32).addBox(-0.558f, 1.22f, -0.558f, 1.12f, 1.15f, 1.12f)
                .texOffs(223, 2).addBox(-0.288f, 2.24f, -0.288f, 0.58f, 0.96f, 0.58f), PartPose.offsetAndRotation(-9.36916f, 9.36916f, 3.0f, 0.80285f, 0.0f, 3.92699f));
        teethC.addOrReplaceChild("teeth_c_8", CubeListBuilder.create()
                .texOffs(207, 16).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.48f, 1.8f)
                .texOffs(175, 29).addBox(-0.558f, 1.52f, -0.558f, 1.12f, 1.44f, 1.12f)
                .texOffs(250, 0).addBox(-0.288f, 2.8f, -0.288f, 0.58f, 1.2f, 0.58f), PartPose.offsetAndRotation(-12.79852f, 3.42935f, 3.0f, 0.80285f, 0.0f, 4.45059f));
        teethC.addOrReplaceChild("teeth_c_9", CubeListBuilder.create()
                .texOffs(184, 20).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.14f, 1.8f)
                .texOffs(0, 32).addBox(-0.558f, 1.22f, -0.558f, 1.12f, 1.15f, 1.12f)
                .texOffs(223, 2).addBox(-0.288f, 2.24f, -0.288f, 0.58f, 0.96f, 0.58f), PartPose.offsetAndRotation(-12.79852f, -3.42935f, 3.0f, 0.80285f, 0.0f, 4.97419f));
        teethC.addOrReplaceChild("teeth_c_10", CubeListBuilder.create()
                .texOffs(207, 16).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.48f, 1.8f)
                .texOffs(175, 29).addBox(-0.558f, 1.52f, -0.558f, 1.12f, 1.44f, 1.12f)
                .texOffs(250, 0).addBox(-0.288f, 2.8f, -0.288f, 0.58f, 1.2f, 0.58f), PartPose.offsetAndRotation(-9.36916f, -9.36916f, 3.0f, 0.80285f, 0.0f, 5.49779f));
        teethC.addOrReplaceChild("teeth_c_11", CubeListBuilder.create()
                .texOffs(184, 20).addBox(-0.9f, -0.8f, -0.9f, 1.8f, 2.14f, 1.8f)
                .texOffs(0, 32).addBox(-0.558f, 1.22f, -0.558f, 1.12f, 1.15f, 1.12f)
                .texOffs(223, 2).addBox(-0.288f, 2.24f, -0.288f, 0.58f, 0.96f, 0.58f), PartPose.offsetAndRotation(-3.42935f, -12.79852f, 3.0f, 0.80285f, 0.0f, 6.02139f));
        body.addOrReplaceChild("throat", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-9.96364f, -6.576f, 0.0f, 19.92727f, 13.152f, 1.0f)
                .texOffs(42, 0).addBox(-6.576f, -9.96364f, 0.06f, 13.152f, 19.92727f, 1.0f)
                .texOffs(72, 0).addBox(-7.57236f, -7.57236f, 0.12f, 15.14473f, 15.14473f, 1.0f), PartPose.offset(0.0f, 0.0f, 8.0f));
        PartDefinition eye = body.addOrReplaceChild("eye", CubeListBuilder.create()
                .texOffs(130, 113).addBox(-6.0f, -4.0f, -1.0f, 12.0f, 8.0f, 2.0f)
                .texOffs(186, 115).addBox(-4.0f, -6.0f, -0.94f, 8.0f, 12.0f, 2.0f)
                .texOffs(155, 0).addBox(-3.0f, -3.0f, -1.5f, 6.0f, 6.0f, 0.6f), PartPose.offset(0.0f, 0.0f, 6.4f));
        eye.addOrReplaceChild("pupil", CubeListBuilder.create()
                .texOffs(106, 0).addBox(-0.8f, -2.5f, -0.5f, 1.6f, 5.0f, 0.5f), PartPose.offset(0.0f, 0.0f, -1.5f));
        body.addOrReplaceChild("orb", CubeListBuilder.create()
                .texOffs(103, 138).addBox(-2.5f, -2.5f, -2.5f, 5.0f, 5.0f, 5.0f)
                .texOffs(184, 16).addBox(-4.5f, -1.0f, -1.0f, 9.0f, 2.0f, 2.0f)
                .texOffs(66, 75).addBox(-1.0f, -4.5f, -0.96f, 2.0f, 9.0f, 2.0f)
                .texOffs(120, 16).addBox(-0.96f, -0.96f, -3.0f, 1.92f, 1.92f, 6.0f), PartPose.offset(0.0f, 0.0f, 12.0f));
        PartDefinition burst = body.addOrReplaceChild("burst", CubeListBuilder.create()
                .texOffs(211, 0).addBox(-1.5f, -1.5f, -1.5f, 3.0f, 3.0f, 3.0f), PartPose.offset(0.0f, 0.0f, 12.3f));
        burst.addOrReplaceChild("burst_ray_0", CubeListBuilder.create()
                .texOffs(86, 23).addBox(-4.5f, -0.5f, -0.5f, 9.0f, 1.0f, 1.0f)
                .texOffs(252, 8).addBox(-0.48f, -4.5f, -0.48f, 0.96f, 9.0f, 0.96f)
                .texOffs(127, 0).addBox(-0.46f, -0.46f, -2.6f, 0.92f, 0.92f, 5.2f), PartPose.offset(0.0f, 0.0f, 0.0f));
        burst.addOrReplaceChild("burst_ray_1", CubeListBuilder.create()
                .texOffs(86, 23).addBox(-4.5f, -0.5f, -0.5f, 9.0f, 1.0f, 1.0f)
                .texOffs(252, 8).addBox(-0.48f, -4.5f, -0.48f, 0.96f, 9.0f, 0.96f)
                .texOffs(127, 0).addBox(-0.46f, -0.46f, -2.6f, 0.92f, 0.92f, 5.2f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.7854f));
        burst.addOrReplaceChild("burst_ray_2", CubeListBuilder.create()
                .texOffs(86, 23).addBox(-4.5f, -0.5f, -0.5f, 9.0f, 1.0f, 1.0f)
                .texOffs(252, 8).addBox(-0.48f, -4.5f, -0.48f, 0.96f, 9.0f, 0.96f)
                .texOffs(127, 0).addBox(-0.46f, -0.46f, -2.6f, 0.92f, 0.92f, 5.2f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.7854f, 0.0f, -0.7854f));
        PartDefinition tail0 = body.addOrReplaceChild("tail_0", CubeListBuilder.create()
                .texOffs(159, 57).addBox(-3.0f, -3.0f, -0.4f, 6.0f, 6.0f, 6.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 15.5f, 0.24435f, 0.0f, 0.0f));
        PartDefinition tail1 = tail0.addOrReplaceChild("tail_1", CubeListBuilder.create()
                .texOffs(233, 58).addBox(-2.1f, -2.1f, -0.4f, 4.2f, 4.2f, 5.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 5.8f, 0.38397f, 0.0f, 0.0f));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail_2", CubeListBuilder.create()
                .texOffs(152, 16).addBox(-1.4f, -1.4f, -0.4f, 2.8f, 2.8f, 4.9f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.8f, 0.45379f, 0.0f, 0.0f));
        tail2.addOrReplaceChild("tail_3", CubeListBuilder.create()
                .texOffs(23, 15).addBox(-0.8f, -0.8f, -0.4f, 1.6f, 1.6f, 3.9f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.3f, 0.48869f, 0.0f, 0.0f));
        PartDefinition tentacleUl0 = body.addOrReplaceChild("tentacle_ul_0", CubeListBuilder.create()
                .texOffs(162, 0).addBox(-3.3f, -7.5f, -3.3f, 6.6f, 8.3f, 6.6f), PartPose.offsetAndRotation(9.63823f, -8.08744f, 7.0f, -0.87266f, 0.0f, 0.87266f));
        PartDefinition tentacleUl1 = tentacleUl0.addOrReplaceChild("tentacle_ul_1", CubeListBuilder.create()
                .texOffs(98, 64).addBox(-2.95f, -7.0f, -2.95f, 5.9f, 7.8f, 5.9f), PartPose.offsetAndRotation(0.0f, -7.5f, 0.0f, 0.17453f, 0.0f, 0.0f));
        PartDefinition tentacleUl2 = tentacleUl1.addOrReplaceChild("tentacle_ul_2", CubeListBuilder.create()
                .texOffs(122, 64).addBox(-2.55f, -6.5f, -2.55f, 5.1f, 7.3f, 5.1f), PartPose.offsetAndRotation(0.0f, -7.0f, 0.0f, 0.24435f, 0.0f, 0.0f));
        PartDefinition tentacleUl3 = tentacleUl2.addOrReplaceChild("tentacle_ul_3", CubeListBuilder.create()
                .texOffs(179, 129).addBox(-2.2f, -6.0f, -2.2f, 4.4f, 6.8f, 4.4f), PartPose.offsetAndRotation(0.0f, -6.5f, 0.0f, 0.27925f, 0.0f, 0.0f));
        PartDefinition tentacleUl4 = tentacleUl3.addOrReplaceChild("tentacle_ul_4", CubeListBuilder.create()
                .texOffs(173, 141).addBox(-1.85f, -5.5f, -1.85f, 3.7f, 6.3f, 3.7f), PartPose.offsetAndRotation(0.0f, -6.0f, 0.0f, 0.31416f, 0.0f, 0.0f));
        PartDefinition tentacleUl5 = tentacleUl4.addOrReplaceChild("tentacle_ul_5", CubeListBuilder.create()
                .texOffs(243, 69).addBox(-1.5f, -5.0f, -1.5f, 3.0f, 5.8f, 3.0f), PartPose.offsetAndRotation(0.0f, -5.5f, 0.0f, 0.34907f, 0.0f, 0.0f));
        PartDefinition tentacleUl6 = tentacleUl5.addOrReplaceChild("tentacle_ul_6", CubeListBuilder.create()
                .texOffs(244, 117).addBox(-1.15f, -4.5f, -1.15f, 2.3f, 5.3f, 2.3f), PartPose.offsetAndRotation(0.0f, -5.0f, 0.0f, 0.38397f, 0.0f, 0.0f));
        tentacleUl6.addOrReplaceChild("tentacle_ul_claw", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-0.7f, -4.0f, -0.7f, 1.4f, 4.6f, 1.4f), PartPose.offsetAndRotation(0.0f, -4.5f, 0.0f, 0.66323f, 0.0f, 0.0f));
        PartDefinition tentacleUr0 = body.addOrReplaceChild("tentacle_ur_0", CubeListBuilder.create()
                .texOffs(190, 0).addBox(-3.3f, -7.5f, -3.3f, 6.6f, 8.3f, 6.6f), PartPose.offsetAndRotation(-9.63823f, -8.08744f, 7.0f, -0.87266f, 0.0f, -0.87266f));
        PartDefinition tentacleUr1 = tentacleUr0.addOrReplaceChild("tentacle_ur_1", CubeListBuilder.create()
                .texOffs(209, 64).addBox(-2.95f, -7.0f, -2.95f, 5.9f, 7.8f, 5.9f), PartPose.offsetAndRotation(0.0f, -7.5f, 0.0f, 0.17453f, 0.0f, 0.0f));
        PartDefinition tentacleUr2 = tentacleUr1.addOrReplaceChild("tentacle_ur_2", CubeListBuilder.create()
                .texOffs(24, 67).addBox(-2.55f, -6.5f, -2.55f, 5.1f, 7.3f, 5.1f), PartPose.offsetAndRotation(0.0f, -7.0f, 0.0f, 0.24435f, 0.0f, 0.0f));
        PartDefinition tentacleUr3 = tentacleUr2.addOrReplaceChild("tentacle_ur_3", CubeListBuilder.create()
                .texOffs(60, 130).addBox(-2.2f, -6.0f, -2.2f, 4.4f, 6.8f, 4.4f), PartPose.offsetAndRotation(0.0f, -6.5f, 0.0f, 0.27925f, 0.0f, 0.0f));
        PartDefinition tentacleUr4 = tentacleUr3.addOrReplaceChild("tentacle_ur_4", CubeListBuilder.create()
                .texOffs(54, 142).addBox(-1.85f, -5.5f, -1.85f, 3.7f, 6.3f, 3.7f), PartPose.offsetAndRotation(0.0f, -6.0f, 0.0f, 0.31416f, 0.0f, 0.0f));
        PartDefinition tentacleUr5 = tentacleUr4.addOrReplaceChild("tentacle_ur_5", CubeListBuilder.create()
                .texOffs(243, 142).addBox(-1.5f, -5.0f, -1.5f, 3.0f, 5.8f, 3.0f), PartPose.offsetAndRotation(0.0f, -5.5f, 0.0f, 0.34907f, 0.0f, 0.0f));
        PartDefinition tentacleUr6 = tentacleUr5.addOrReplaceChild("tentacle_ur_6", CubeListBuilder.create()
                .texOffs(92, 145).addBox(-1.15f, -4.5f, -1.15f, 2.3f, 5.3f, 2.3f), PartPose.offsetAndRotation(0.0f, -5.0f, 0.0f, 0.38397f, 0.0f, 0.0f));
        tentacleUr6.addOrReplaceChild("tentacle_ur_claw", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-0.7f, -4.0f, -0.7f, 1.4f, 4.6f, 1.4f), PartPose.offsetAndRotation(0.0f, -4.5f, 0.0f, 0.66323f, 0.0f, 0.0f));
        PartDefinition tentacleDl0 = body.addOrReplaceChild("tentacle_dl_0", CubeListBuilder.create()
                .texOffs(106, 0).addBox(-3.3f, -7.5f, -3.3f, 6.6f, 8.3f, 6.6f), PartPose.offsetAndRotation(9.91461f, 7.74614f, 7.0f, -0.76794f, 0.0f, 2.23402f));
        PartDefinition tentacleDl1 = tentacleDl0.addOrReplaceChild("tentacle_dl_1", CubeListBuilder.create()
                .texOffs(50, 61).addBox(-2.95f, -7.0f, -2.95f, 5.9f, 7.8f, 5.9f), PartPose.offsetAndRotation(0.0f, -7.5f, 0.0f, 0.17453f, 0.0f, 0.0f));
        PartDefinition tentacleDl2 = tentacleDl1.addOrReplaceChild("tentacle_dl_2", CubeListBuilder.create()
                .texOffs(185, 61).addBox(-2.55f, -6.5f, -2.55f, 5.1f, 7.3f, 5.1f), PartPose.offsetAndRotation(0.0f, -7.0f, 0.0f, 0.24435f, 0.0f, 0.0f));
        PartDefinition tentacleDl3 = tentacleDl2.addOrReplaceChild("tentacle_dl_3", CubeListBuilder.create()
                .texOffs(236, 21).addBox(-2.2f, -6.0f, -2.2f, 4.4f, 6.8f, 4.4f), PartPose.offsetAndRotation(0.0f, -6.5f, 0.0f, 0.27925f, 0.0f, 0.0f));
        PartDefinition tentacleDl4 = tentacleDl3.addOrReplaceChild("tentacle_dl_4", CubeListBuilder.create()
                .texOffs(76, 140).addBox(-1.85f, -5.5f, -1.85f, 3.7f, 6.3f, 3.7f), PartPose.offsetAndRotation(0.0f, -6.0f, 0.0f, 0.31416f, 0.0f, 0.0f));
        PartDefinition tentacleDl5 = tentacleDl4.addOrReplaceChild("tentacle_dl_5", CubeListBuilder.create()
                .texOffs(241, 0).addBox(-1.5f, -5.0f, -1.5f, 3.0f, 5.8f, 3.0f), PartPose.offsetAndRotation(0.0f, -5.5f, 0.0f, 0.34907f, 0.0f, 0.0f));
        PartDefinition tentacleDl6 = tentacleDl5.addOrReplaceChild("tentacle_dl_6", CubeListBuilder.create()
                .texOffs(244, 40).addBox(-1.15f, -4.5f, -1.15f, 2.3f, 5.3f, 2.3f), PartPose.offsetAndRotation(0.0f, -5.0f, 0.0f, 0.38397f, 0.0f, 0.0f));
        tentacleDl6.addOrReplaceChild("tentacle_dl_claw", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-0.7f, -4.0f, -0.7f, 1.4f, 4.6f, 1.4f), PartPose.offsetAndRotation(0.0f, -4.5f, 0.0f, 0.66323f, 0.0f, 0.0f));
        PartDefinition tentacleDr0 = body.addOrReplaceChild("tentacle_dr_0", CubeListBuilder.create()
                .texOffs(134, 0).addBox(-3.3f, -7.5f, -3.3f, 6.6f, 8.3f, 6.6f), PartPose.offsetAndRotation(-9.91461f, 7.74614f, 7.0f, -0.76794f, 0.0f, -2.23402f));
        PartDefinition tentacleDr1 = tentacleDr0.addOrReplaceChild("tentacle_dr_1", CubeListBuilder.create()
                .texOffs(0, 63).addBox(-2.95f, -7.0f, -2.95f, 5.9f, 7.8f, 5.9f), PartPose.offsetAndRotation(0.0f, -7.5f, 0.0f, 0.17453f, 0.0f, 0.0f));
        PartDefinition tentacleDr2 = tentacleDr1.addOrReplaceChild("tentacle_dr_2", CubeListBuilder.create()
                .texOffs(74, 64).addBox(-2.55f, -6.5f, -2.55f, 5.1f, 7.3f, 5.1f), PartPose.offsetAndRotation(0.0f, -7.0f, 0.0f, 0.24435f, 0.0f, 0.0f));
        PartDefinition tentacleDr3 = tentacleDr2.addOrReplaceChild("tentacle_dr_3", CubeListBuilder.create()
                .texOffs(110, 126).addBox(-2.2f, -6.0f, -2.2f, 4.4f, 6.8f, 4.4f), PartPose.offsetAndRotation(0.0f, -6.5f, 0.0f, 0.27925f, 0.0f, 0.0f));
        PartDefinition tentacleDr4 = tentacleDr3.addOrReplaceChild("tentacle_dr_4", CubeListBuilder.create()
                .texOffs(123, 140).addBox(-1.85f, -5.5f, -1.85f, 3.7f, 6.3f, 3.7f), PartPose.offsetAndRotation(0.0f, -6.0f, 0.0f, 0.31416f, 0.0f, 0.0f));
        PartDefinition tentacleDr5 = tentacleDr4.addOrReplaceChild("tentacle_dr_5", CubeListBuilder.create()
                .texOffs(94, 41).addBox(-1.5f, -5.0f, -1.5f, 3.0f, 5.8f, 3.0f), PartPose.offsetAndRotation(0.0f, -5.5f, 0.0f, 0.34907f, 0.0f, 0.0f));
        PartDefinition tentacleDr6 = tentacleDr5.addOrReplaceChild("tentacle_dr_6", CubeListBuilder.create()
                .texOffs(126, 41).addBox(-1.15f, -4.5f, -1.15f, 2.3f, 5.3f, 2.3f), PartPose.offsetAndRotation(0.0f, -5.0f, 0.0f, 0.38397f, 0.0f, 0.0f));
        tentacleDr6.addOrReplaceChild("tentacle_dr_claw", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-0.7f, -4.0f, -0.7f, 1.4f, 4.6f, 1.4f), PartPose.offsetAndRotation(0.0f, -4.5f, 0.0f, 0.66323f, 0.0f, 0.0f));
    }

    private static void addDevourerDisk(PartDefinition root) {
        PartDefinition disk = root.addOrReplaceChild("disk", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.5f, 3.0f, 0.15708f, 0.0f, -0.12217f));
        PartDefinition diskInnerSpin = disk.addOrReplaceChild("disk_inner_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_0", CubeListBuilder.create()
                .texOffs(147, 136).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.1309f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_1", CubeListBuilder.create()
                .texOffs(26, 121).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.3927f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_2", CubeListBuilder.create()
                .texOffs(28, 137).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.6545f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_3", CubeListBuilder.create()
                .texOffs(56, 122).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.9163f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_4", CubeListBuilder.create()
                .texOffs(216, 138).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.1781f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_5", CubeListBuilder.create()
                .texOffs(125, 123).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.4399f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_6", CubeListBuilder.create()
                .texOffs(147, 136).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.7017f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_7", CubeListBuilder.create()
                .texOffs(26, 121).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.9635f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_8", CubeListBuilder.create()
                .texOffs(28, 137).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.22529f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_9", CubeListBuilder.create()
                .texOffs(56, 122).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.48709f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_10", CubeListBuilder.create()
                .texOffs(216, 138).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.74889f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_11", CubeListBuilder.create()
                .texOffs(125, 123).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.01069f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_12", CubeListBuilder.create()
                .texOffs(147, 136).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.27249f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_13", CubeListBuilder.create()
                .texOffs(26, 121).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.53429f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_14", CubeListBuilder.create()
                .texOffs(28, 137).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.79609f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_15", CubeListBuilder.create()
                .texOffs(56, 122).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.05789f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_16", CubeListBuilder.create()
                .texOffs(216, 138).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.31969f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_17", CubeListBuilder.create()
                .texOffs(125, 123).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.58149f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_18", CubeListBuilder.create()
                .texOffs(147, 136).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.84329f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_19", CubeListBuilder.create()
                .texOffs(26, 121).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.10509f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_20", CubeListBuilder.create()
                .texOffs(28, 137).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.36689f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_21", CubeListBuilder.create()
                .texOffs(56, 122).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.62869f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_22", CubeListBuilder.create()
                .texOffs(216, 138).addBox(-4.66f, -0.9f, 30.0f, 9.32f, 1.8f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.89049f, 0.0f));
        diskInnerSpin.addOrReplaceChild("disk_inner_23", CubeListBuilder.create()
                .texOffs(125, 123).addBox(-4.66f, -1.15f, 30.0f, 9.32f, 2.3f, 5.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.15229f, 0.0f));
        PartDefinition diskOuterSpin = disk.addOrReplaceChild("disk_outer_spin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        diskOuterSpin.addOrReplaceChild("disk_outer_0", CubeListBuilder.create()
                .texOffs(232, 13).addBox(-3.5f, -0.33f, 37.66f, 7.0f, 1.4f, 4.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.1851f, 0.05857f));
        diskOuterSpin.addOrReplaceChild("disk_outer_1", CubeListBuilder.create()
                .texOffs(80, 124).addBox(-4.2f, -1.18f, 37.34f, 8.4f, 2.0f, 6.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.51455f, 0.04367f));
        diskOuterSpin.addOrReplaceChild("disk_outer_2", CubeListBuilder.create()
                .texOffs(32, 45).addBox(-3.0f, -0.21f, 36.94f, 6.0f, 1.2f, 4.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.74498f, 0.04636f));
        diskOuterSpin.addOrReplaceChild("disk_outer_3", CubeListBuilder.create()
                .texOffs(193, 135).addBox(-3.8f, -1.22f, 36.51f, 7.6f, 1.7f, 5.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.12126f, 0.04015f));
        diskOuterSpin.addOrReplaceChild("disk_outer_4", CubeListBuilder.create()
                .texOffs(0, 144).addBox(-3.5f, -1.14f, 37.82f, 7.0f, 1.4f, 4.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.42927f, -0.00968f));
        diskOuterSpin.addOrReplaceChild("disk_outer_5", CubeListBuilder.create()
                .texOffs(149, 128).addBox(-4.2f, -1.54f, 37.27f, 8.4f, 2.0f, 6.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.68651f, -0.02011f));
        diskOuterSpin.addOrReplaceChild("disk_outer_6", CubeListBuilder.create()
                .texOffs(0, 89).addBox(-3.0f, -1.09f, 38.29f, 6.0f, 1.2f, 4.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.995f, -0.03814f));
        diskOuterSpin.addOrReplaceChild("disk_outer_7", CubeListBuilder.create()
                .texOffs(0, 136).addBox(-3.8f, -0.24f, 36.95f, 7.6f, 1.7f, 5.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.39629f, -0.02274f));
        diskOuterSpin.addOrReplaceChild("disk_outer_8", CubeListBuilder.create()
                .texOffs(24, 144).addBox(-3.5f, -1.14f, 38.6f, 7.0f, 1.4f, 4.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 2.64292f, 0.00071f));
        diskOuterSpin.addOrReplaceChild("disk_outer_9", CubeListBuilder.create()
                .texOffs(30, 129).addBox(-4.2f, -0.3f, 37.84f, 8.4f, 2.0f, 6.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.01359f, -0.0152f));
        diskOuterSpin.addOrReplaceChild("disk_outer_10", CubeListBuilder.create()
                .texOffs(86, 17).addBox(-3.0f, -1.06f, 38.74f, 6.0f, 1.2f, 4.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.33274f, -0.03247f));
        diskOuterSpin.addOrReplaceChild("disk_outer_11", CubeListBuilder.create()
                .texOffs(224, 130).addBox(-3.8f, -1.51f, 38.16f, 7.6f, 1.7f, 5.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.57235f, -0.01642f));
        diskOuterSpin.addOrReplaceChild("disk_outer_12", CubeListBuilder.create()
                .texOffs(139, 143).addBox(-3.5f, -1.49f, 38.34f, 7.0f, 1.4f, 4.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.96385f, -0.05914f));
        diskOuterSpin.addOrReplaceChild("disk_outer_13", CubeListBuilder.create()
                .texOffs(200, 127).addBox(-4.2f, -1.15f, 36.51f, 8.4f, 2.0f, 6.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.24683f, -0.01562f));
        diskOuterSpin.addOrReplaceChild("disk_outer_14", CubeListBuilder.create()
                .texOffs(72, 30).addBox(-3.0f, 0.13f, 37.58f, 6.0f, 1.2f, 4.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.50976f, 0.04644f));
        diskOuterSpin.addOrReplaceChild("disk_outer_15", CubeListBuilder.create()
                .texOffs(80, 132).addBox(-3.8f, -0.38f, 36.58f, 7.6f, 1.7f, 5.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 4.82979f, -0.03496f));
        diskOuterSpin.addOrReplaceChild("disk_outer_16", CubeListBuilder.create()
                .texOffs(189, 143).addBox(-3.5f, -0.9f, 38.0f, 7.0f, 1.4f, 4.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.19158f, 0.05548f));
        diskOuterSpin.addOrReplaceChild("disk_outer_17", CubeListBuilder.create()
                .texOffs(0, 128).addBox(-4.2f, -1.03f, 37.26f, 8.4f, 2.0f, 6.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.48478f, 0.0284f));
        diskOuterSpin.addOrReplaceChild("disk_outer_18", CubeListBuilder.create()
                .texOffs(236, 34).addBox(-3.0f, -0.5f, 38.73f, 6.0f, 1.2f, 4.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 5.83941f, 0.04799f));
        diskOuterSpin.addOrReplaceChild("disk_outer_19", CubeListBuilder.create()
                .texOffs(124, 132).addBox(-3.8f, -0.19f, 37.15f, 7.6f, 1.7f, 5.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 6.07966f, 0.02269f));
    }

    private static void addEaterEater(PartDefinition root) {
        PartDefinition eater = root.addOrReplaceChild("eater", CubeListBuilder.create(), PartPose.offset(0.0f, 18.0f, 0.0f));
        eater.addOrReplaceChild("upper", CubeListBuilder.create()
                .texOffs(28, 55).addBox(-5.0f, -2.0f, -5.0f, 10.0f, 2.0f, 4.0f)
                .texOffs(46, 11).addBox(-2.0f, -5.0f, -5.0f, 4.0f, 5.0f, 4.0f)
                .texOffs(28, 11).addBox(-2.0f, -2.0f, -8.0f, 4.0f, 2.0f, 10.0f)
                .texOffs(26, 46).addBox(-4.0f, -4.0f, -5.5f, 8.0f, 4.0f, 5.0f)
                .texOffs(32, 0).addBox(-4.0f, -2.5f, -7.0f, 8.0f, 2.5f, 8.0f)
                .texOffs(26, 23).addBox(-2.5f, -4.0f, -7.0f, 5.0f, 4.0f, 8.0f)
                .texOffs(28, 35).addBox(-3.5f, -3.5f, -6.5f, 7.0f, 3.5f, 7.0f)
                .texOffs(0, 0).addBox(-3.4f, -0.2f, -7.4f, 0.8f, 1.4f, 0.8f)
                .texOffs(0, 0).addBox(-1.4f, -0.2f, -8.4f, 0.8f, 1.4f, 0.8f)
                .texOffs(0, 0).addBox(0.6f, -0.2f, -8.4f, 0.8f, 1.4f, 0.8f)
                .texOffs(0, 0).addBox(2.6f, -0.2f, -7.4f, 0.8f, 1.4f, 0.8f)
                .texOffs(4, 0).addBox(-2.2f, -3.4f, -7.5f, 1.0f, 1.0f, 0.5f)
                .texOffs(4, 0).addBox(1.2f, -3.4f, -7.5f, 1.0f, 1.0f, 0.5f), PartPose.offset(0.0f, 0.0f, 3.0f));
        eater.addOrReplaceChild("lower", CubeListBuilder.create()
                .texOffs(0, 55).addBox(-5.0f, 0.0f, -5.0f, 10.0f, 2.0f, 4.0f)
                .texOffs(18, 11).addBox(-2.0f, 0.0f, -5.0f, 4.0f, 5.0f, 4.0f)
                .texOffs(0, 11).addBox(-2.0f, 0.0f, -8.0f, 4.0f, 2.0f, 10.0f)
                .texOffs(0, 46).addBox(-4.0f, 0.0f, -5.5f, 8.0f, 4.0f, 5.0f)
                .texOffs(0, 0).addBox(-4.0f, 0.0f, -7.0f, 8.0f, 2.5f, 8.0f)
                .texOffs(0, 23).addBox(-2.5f, 0.0f, -7.0f, 5.0f, 4.0f, 8.0f)
                .texOffs(0, 35).addBox(-3.5f, 0.0f, -6.5f, 7.0f, 3.5f, 7.0f)
                .texOffs(0, 0).addBox(-2.9f, -1.2f, -7.3f, 0.8f, 1.4f, 0.8f)
                .texOffs(0, 0).addBox(-0.9f, -1.2f, -8.3f, 0.8f, 1.4f, 0.8f)
                .texOffs(0, 0).addBox(0.1f, -1.2f, -8.3f, 0.8f, 1.4f, 0.8f)
                .texOffs(0, 0).addBox(2.1f, -1.2f, -7.3f, 0.8f, 1.4f, 0.8f), PartPose.offset(0.0f, 0.0f, 3.0f));
        PartDefinition wisp0 = eater.addOrReplaceChild("wisp_0", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-1.5f, -1.5f, -0.3f, 3.0f, 3.0f, 4.3f), PartPose.offset(0.0f, 0.0f, 4.4f));
        PartDefinition wisp1 = wisp0.addOrReplaceChild("wisp_1", CubeListBuilder.create()
                .texOffs(52, 20).addBox(-1.0f, -1.0f, -0.3f, 2.0f, 2.0f, 3.8f), PartPose.offset(0.0f, 0.0f, 3.8f));
        wisp1.addOrReplaceChild("wisp_2", CubeListBuilder.create()
                .texOffs(18, 23).addBox(-0.6f, -0.6f, -0.3f, 1.2f, 1.2f, 3.3f), PartPose.offset(0.0f, 0.0f, 3.3f));
    }
}
