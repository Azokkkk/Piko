package fr.piko.client.stellaria.boss;

import fr.piko.Piko;
import fr.piko.stellaria.boss.devourer.VoidEater;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.neoforged.neoforge.client.entity.animation.json.AnimationHolder;

/**
 * Modele du mangeur du vide, la boule d'ombre a deux machoires (geometrie generee par script) : le vol en
 * boucle (les machoires qui claquent doucement, la queue de fumee qui ondule), et la morsure par-dessus quand il s'accroche a sa proie.
 */
public class VoidEaterModel extends HierarchicalModel<VoidEater> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("void_eater"), "main");
    private static final AnimationHolder FLY = getAnimation(Piko.id("void_eater/fly"));
    private static final AnimationHolder BITE = getAnimation(Piko.id("void_eater/bite"));

    private final ModelPart root;

    public VoidEaterModel(ModelPart root) {
        this.root = root;
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(VoidEater eater, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        animate(eater.flyAnimation, FLY, ageInTicks);
        animate(eater.biteAnimation, BITE, ageInTicks);
    }
}
