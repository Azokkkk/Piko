package fr.piko.stellaria.boss.leviathan;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Un anneau ou la queue du Leviathan : une partie de son corps, comme celles du dragon. Elle n'existe que par son parent, qui la
 * deplace a chaque tick : rien n'est sauve, rien n'est envoye (le client batit les siennes) et un coup qu'elle recoit est un coup
 * sur le Leviathan.
 */
public class LeviathanPart extends PartEntity<VoidLeviathan> {
    /** Cote d'une partie de gabarit 1 : un peu moins que la tete (2 x 2), pour que le premier anneau ne la depasse pas. */
    public static final float BASE_SIZE = 1.8f;
    private final EntityDimensions size;

    /** Le segment {@code index} : 0 a {@code RINGS - 1} pour les anneaux, {@code RINGS} pour la queue. */
    public LeviathanPart(VoidLeviathan parent, int index) {
        super(parent);
        float side = BASE_SIZE * LeviathanBody.scale(index);
        size = EntityDimensions.scalable(side, side);
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean isPickable() {
        return true;
    }

    /** Un coup sur la partie blesse le Leviathan. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return getParent().hurt(source, amount);
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
