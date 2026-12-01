package fr.piko.stellaria.boss.chronarch;

import fr.piko.stellaria.boss.HelperOwner;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Une aiguille du Cadran, telle qu'on la voit : un repere pose au centre, au niveau ou l'on se tient, que le client fait tourner. Son boss
 * garde l'etat et touche les joueurs : le Chronarque ({@link DialHands}), ou le Devoreur d'etoiles pour l'aiguille fantome de son souvenir
 * ({@link #isGhost}, translucide). Elle ne recoit que sa longueur, sa periode, son angle de depart et le tick ou il valait, et
 * {@link #angleAt} fait le meme calcul des deux cotes. Elle ne se touche pas, ne se pousse pas, n'est jamais sauvee, et disparait des que
 * son maitre ne la compte plus parmi ses aides ({@link HelperOwner#owns}) ou n'est plus dans le niveau.
 */
public class DialHand extends Entity {
    private static final EntityDataAccessor<Float> DATA_LENGTH = SynchedEntityData.defineId(DialHand.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_PERIOD = SynchedEntityData.defineId(DialHand.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ANGLE0 = SynchedEntityData.defineId(DialHand.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> DATA_TICK0 = SynchedEntityData.defineId(DialHand.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> DATA_GHOST = SynchedEntityData.defineId(DialHand.class, EntityDataSerializers.BOOLEAN);

    /** Son maitre, par son UUID ; en memoire seulement (elle n'est jamais sauvee). */
    @Nullable
    private UUID owner;

    public DialHand(EntityType<? extends DialHand> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LENGTH, DialHands.Kind.LONG.length());
        builder.define(DATA_PERIOD, DialHands.longPeriod(Chronarch.Phase.FIRST));
        builder.define(DATA_ANGLE0, 0f);
        builder.define(DATA_TICK0, 0L);
        builder.define(DATA_GHOST, false);
    }

    /** La lie a ce maitre, un boss qui a des aides (avant d'entrer dans le niveau). */
    public void bind(UUID owner) {
        this.owner = owner;
    }

    /**
     * Sa longueur, sa periode, son angle {@code angle0} au tick {@code tick0} : envoyes aux clients. Une periode de 0 la tient immobile a
     * {@code angle0}.
     */
    public void setDial(float length, int period, float angle0, long tick0) {
        entityData.set(DATA_LENGTH, length);
        entityData.set(DATA_PERIOD, period);
        entityData.set(DATA_ANGLE0, angle0);
        entityData.set(DATA_TICK0, tick0);
    }

    /** L'aiguille fantome du Devoreur d'etoiles (translucide), ou une aiguille du Chronarque : envoye aux clients. */
    public void setGhost(boolean ghost) {
        entityData.set(DATA_GHOST, ghost);
    }

    public boolean isGhost() {
        return entityData.get(DATA_GHOST);
    }

    /** Sa longueur, en blocs depuis le centre : 20 pour la grande, 12 pour la petite, 19,5 pour la fantome. */
    public float length() {
        return entityData.get(DATA_LENGTH);
    }

    /** Un tour, en ticks. */
    public int period() {
        return entityData.get(DATA_PERIOD);
    }

    /** Son angle au tick {@code gameTime} (radians, 0 au nord, dans le sens des aiguilles d'une montre) : le calcul du Chronarque. */
    public float angleAt(long gameTime) {
        return angleAt((double) gameTime);
    }

    /** Son angle au temps {@code time}, en ticks de jeu avec leur fraction (le rendu y ajoute la fraction du tick). */
    public float angleAt(double time) {
        return DialHands.angleAt(entityData.get(DATA_ANGLE0), entityData.get(DATA_TICK0), period(), time);
    }

    /** Elle disparait des que son maitre n'est plus dans le niveau ou ne la compte plus parmi ses aides. */
    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server
                && !(owner != null && server.getEntity(owner) instanceof HelperOwner boss && boss.owns(getUUID()))) {
            discard();
        }
    }

    /** Vue de loin : sa boite de rendu couvre tout son tour, sa longueur de chaque cote du centre. */
    @Override
    public AABB getBoundingBoxForCulling() {
        double length = length();
        return new AABB(getX() - length, getY() - 0.5, getZ() - length, getX() + length, getY() + 1.5, getZ() + length);
    }

    /**
     * Vue d'aussi loin que sa boite de rendu le permet (la regle de Minecraft, avec la taille de cette boite et non celle de sa boite de
     * collision, minuscule) : une aiguille de 20 blocs ne disparait pas quand on s'eloigne de son axe.
     */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double size = getBoundingBoxForCulling().getSize() * 64.0 * getViewScale();
        return distance < size * size;
    }

    /** Jamais sauvee : son maitre la refait, ou son souvenir est fini. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
