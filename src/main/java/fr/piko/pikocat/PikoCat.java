package fr.piko.pikocat;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.pikocat.PikoCatUpgrade;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoParticles;
import fr.piko.stellaria.StellariaAdvancements;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Le PikoCat : chat stellaire, un seul par joueur. Sa couleur, ses ameliorations et son K.O. sont synchronises ;
 * ce qu'il fait vient de son metier ({@link PikoCatJob}), le compagnon par defaut.
 */
public class PikoCat extends TamableAnimal {
    public static final int BASE_HEALTH = 16, COLLAR_HEALTH = 20, KNOCKOUT_TICKS = 1200;
    public static final double SPEED = 0.3;
    public static final byte EVENT_ATTACK = 70, EVENT_JOY = 71, EVENT_STRETCH = 72;
    private static final ResourceLocation COLLAR_MODIFIER = Piko.id("pikocat_collar");
    private static final EntityDataAccessor<Byte> DATA_COLOR = SynchedEntityData.defineId(PikoCat.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_UPGRADES = SynchedEntityData.defineId(PikoCat.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_KNOCKOUT = SynchedEntityData.defineId(PikoCat.class, EntityDataSerializers.INT);
    // Durees des animations d'un coup, en millisecondes (fichiers assets/piko/neoforge/animations/entity/pikocat)
    private static final long SIT_DOWN_MS = 500, STAND_UP_MS = 400, GROOM_MS = 2400, STRETCH_MS = 1600, ATTACK_MS = 600, JOY_MS = 1000;
    private static final double OWNER_SLEEP_RANGE = 8;
    // Collier : 1 PV toutes les 60 ticks, s'il n'a pas ete blesse depuis 100 ticks
    private static final int REGEN_INTERVAL = 60, REGEN_CALM = 100;
    // Sa position va dans la fiche du registre toutes les 5 s (et a chaque dechargement)
    private static final int TRACK_INTERVAL = 100;

    private PikoCatJob job;
    /** Les ameliorations d'addon : gardees cote serveur, avec celles de Piko dans le tag {@code upgrades}. */
    private AddonUpgrades addonUpgrades = AddonUpgrades.EMPTY;
    private int lastHurtTick = -REGEN_CALM, regenTicks;
    private boolean killed; // vrai pendant un /kill, le seul coup qui le tue vraiment

    // Client : etats d'animation, lus par PikoCatModel
    public final AnimationState idle = new AnimationState();
    public final AnimationState sitDown = new AnimationState();
    public final AnimationState sitting = new AnimationState();
    public final AnimationState standUp = new AnimationState();
    public final AnimationState groom = new AnimationState();
    public final AnimationState sleep = new AnimationState();
    public final AnimationState attack = new AnimationState();
    public final AnimationState stretch = new AnimationState();
    public final AnimationState joy = new AnimationState();
    private boolean wasSitting;

    public PikoCat(EntityType<? extends PikoCat> type, Level level) {
        super(type, level);
        job = PikoCatJobs.create(PikoCatJobs.COMPANION);
        if (!level.isClientSide) {
            job.start(this);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, BASE_HEALTH).add(Attributes.MOVEMENT_SPEED, SPEED)
                .add(Attributes.ATTACK_DAMAGE, 0).add(Attributes.FOLLOW_RANGE, 16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COLOR, (byte) DyeColor.PURPLE.getId());
        builder.define(DATA_UPGRADES, 0);
        builder.define(DATA_KNOCKOUT, 0);
    }

    // ------------------------------------------------------------------------------------------- donnees

    public DyeColor color() {
        return DyeColor.byId(entityData.get(DATA_COLOR));
    }

    public void setColor(DyeColor color) {
        entityData.set(DATA_COLOR, (byte) color.getId());
    }

    /** Les ameliorations d'addon posees sur lui, connues ou non (serveur seulement). */
    public AddonUpgrades addonUpgrades() {
        return addonUpgrades;
    }

    public void setAddonUpgrades(AddonUpgrades upgrades) {
        addonUpgrades = upgrades;
    }

    /** Une fois par seconde, cote serveur : chaque amelioration d'addon du registre recoit son niveau sur ce chat (0 sans elle). */
    public void tickAddonUpgrades() {
        PikoRegistries.PIKOCAT_UPGRADES.holders().forEach(holder -> {
            ResourceLocation id = holder.key().location();
            if (!id.getNamespace().equals(Piko.MOD_ID)) {
                var effect = holder.value().effect();
                fr.piko.addon.AddonCalls.run(effect, "tick", () -> effect.tick(this, addonUpgrades.level(holder)));
            }
        });
    }

    public PikoCatUpgrades upgrades() {
        return PikoCatUpgrades.unpack(entityData.get(DATA_UPGRADES));
    }

    /** Pose les ameliorations : PV max (+20 avec le collier) et degats de base des griffes suivent. */
    public void setUpgrades(PikoCatUpgrades upgrades) {
        entityData.set(DATA_UPGRADES, upgrades.pack());
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.removeModifier(COLLAR_MODIFIER);
            if (upgrades.collar()) {
                health.addPermanentModifier(new AttributeModifier(COLLAR_MODIFIER, COLLAR_HEALTH, AttributeModifier.Operation.ADD_VALUE));
            }
            if (getHealth() > getMaxHealth()) {
                setHealth(getMaxHealth());
            }
        }
        AttributeInstance damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.setBaseValue(upgrades.clawDamage());
        }
    }

    public int knockoutTicks() {
        return entityData.get(DATA_KNOCKOUT);
    }

    public boolean isKnockedOut() {
        return knockoutTicks() > 0;
    }

    public void knockOutFor(int ticks) {
        entityData.set(DATA_KNOCKOUT, Math.max(0, ticks));
    }

    /** Il ne se bat qu'avec des griffes, et pas pendant son sommeil. */
    public boolean canFight() {
        return upgrades().claws() > 0 && !isKnockedOut();
    }

    public PikoCatJob job() {
        return job;
    }

    /** Change de metier : l'ancien retire ses goals, le nouveau pose les siens. Un identifiant inconnu donne le compagnon. */
    public void setJob(ResourceLocation id) {
        PikoCatJob next = PikoCatJobs.create(id);
        if (next.id().equals(job.id())) {
            return;
        }
        if (!level().isClientSide) {
            job.stop(this);
            next.start(this);
        }
        job = next;
    }

    public GoalSelector goals() {
        return goalSelector;
    }

    public GoalSelector targets() {
        return targetSelector;
    }

    // ------------------------------------------------------------------------------------------- sauvegarde

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("color", color().getSerializedName());
        CompoundTag upgradesTag = upgrades().save();
        addonUpgrades.save(upgradesTag);
        tag.put("upgrades", upgradesTag);
        CompoundTag jobTag = new CompoundTag();
        jobTag.putString("id", job.id().toString());
        jobTag.put("data", job.save());
        tag.put("job", jobTag);
        tag.putInt("KnockoutTicks", knockoutTicks());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setColor(DyeColor.byName(tag.getString("color"), DyeColor.PURPLE));
        setUpgrades(PikoCatUpgrades.load(tag.getCompound("upgrades")));
        addonUpgrades = AddonUpgrades.load(tag.getCompound("upgrades"));
        CompoundTag jobTag = tag.getCompound("job");
        // Sauvegarde d'avant les metiers : pas d'identifiant, compagnon sans avertissement
        String rawId = jobTag.getString("id");
        ResourceLocation id = rawId.isEmpty() ? null : ResourceLocation.tryParse(rawId);
        setJob(id == null ? PikoCatJobs.COMPANION : id);
        job.load(jobTag.getCompound("data"));
        knockOutFor(tag.getInt("KnockoutTicks"));
    }

    // ------------------------------------------------------------------------------------------- ordres

    /**
     * Les ordres du maitre (main vide, accroupi pour l'epaule, amelioration, cle, colorant, croquette) ; un PikoCat sans maitre s'adopte avec une
     * croquette. Les autres joueurs n'y changent rien.
     */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isTame()) {
            if (!stack.is(PikoItems.STELLAR_KIBBLE.get())) {
                return super.mobInteract(player, hand);
            }
            if (level().isClientSide) {
                return InteractionResult.SUCCESS;
            }
            // Une machine (faux joueur) n'adopte pas : un chat a un vrai maitre
            return player instanceof ServerPlayer serverPlayer && !serverPlayer.isFakePlayer() && PikoCatService.adopt(this, serverPlayer, stack)
                    ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        if (!player.getUUID().equals(getOwnerUUID())) {
            if (!level().isClientSide && isOrder(stack)) {
                player.displayClientMessage(Component.translatable("message.piko.pikocat.not_yours"), true);
            }
            return InteractionResult.PASS;
        }
        if (stack.isEmpty() && player.isSecondaryUseActive()) {
            // Accroupi, main vide : sur l'epaule (meme endormi, il y finit sa sieste)
            if (level().isClientSide) {
                return InteractionResult.SUCCESS;
            }
            return player instanceof ServerPlayer serverPlayer && !serverPlayer.isFakePlayer() && PikoCatShoulder.mount(this, serverPlayer)
                    ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        if (level().isClientSide) {
            return stack.isEmpty() || isOrder(stack) ? InteractionResult.SUCCESS : super.mobInteract(player, hand);
        }
        if (stack.isEmpty()) {
            setOrderedToSit(!isOrderedToSit());
            jumping = false;
            navigation.stop();
            setTarget(null);
            playSound(SoundEvents.CAT_PURR, 1f, getVoicePitch());
            return InteractionResult.CONSUME;
        }
        if (stack.getItem() instanceof PikoCatUpgradeItem upgrade) {
            return install(player, stack, upgrade);
        }
        PikoCatUpgrade.Found addon = PikoCatUpgrade.forItem(stack).orElse(null);
        if (addon != null && isAddon(addon)) {
            return installAddon(player, stack, addon);
        }
        if (stack.is(PikoItems.WRENCH.get())) {
            PikoCatUpgrades installed = upgrades();
            List<ItemStack> addonItems = addonUpgrades.asItems();
            if (installed.equals(PikoCatUpgrades.EMPTY) && addonItems.isEmpty()) {
                return InteractionResult.PASS;
            }
            setUpgrades(PikoCatUpgrades.EMPTY);
            // celles dont l'addon est absent restent sur le chat : leur objet n'existe pas
            addonUpgrades = addonUpgrades.onlyUnknown();
            installed.asItems().forEach(item -> PikoCatService.giveBack(player, item));
            addonItems.forEach(item -> PikoCatService.giveBack(player, item));
            return InteractionResult.CONSUME;
        }
        if (stack.getItem() instanceof DyeItem dye) {
            if (dye.getDyeColor() == color()) {
                return InteractionResult.PASS;
            }
            setColor(dye.getDyeColor());
            stack.consume(1, player);
            level().broadcastEntityEvent(this, EVENT_JOY);
            return InteractionResult.CONSUME;
        }
        if (stack.is(PikoItems.STELLAR_KIBBLE.get())) {
            if (getHealth() >= getMaxHealth()) {
                return InteractionResult.PASS;
            }
            heal(4);
            stack.consume(1, player);
            level().broadcastEntityEvent(this, EVENT_JOY);
            return InteractionResult.CONSUME;
        }
        return super.mobInteract(player, hand);
    }

    /** Une amelioration d'un addon (celles de Piko passent par leurs objets). */
    private static boolean isAddon(PikoCatUpgrade.Found found) {
        return !found.upgrade().unwrapKey().orElseThrow().location().getNamespace().equals(Piko.MOD_ID);
    }

    /** Pose l'amelioration d'addon tenue ; un autre niveau deja pose revient au joueur (aux pieds s'il est plein). */
    private InteractionResult installAddon(Player player, ItemStack stack, PikoCatUpgrade.Found found) {
        ResourceLocation id = found.upgrade().unwrapKey().orElseThrow().location();
        int previous = addonUpgrades.level(id);
        if (previous == found.level()) {
            return InteractionResult.PASS;
        }
        addonUpgrades = addonUpgrades.with(id, found.level());
        stack.consume(1, player);
        PikoCatService.giveBack(player, found.upgrade().value().stackOf(Math.min(previous, found.upgrade().value().maxLevel())));
        level().broadcastEntityEvent(this, EVENT_JOY);
        return InteractionResult.CONSUME;
    }

    /** Un objet qui donne un ordre au PikoCat (le reste suit le comportement vanilla). */
    private static boolean isOrder(ItemStack stack) {
        return stack.getItem() instanceof PikoCatUpgradeItem || PikoCatUpgrade.forItem(stack).isPresent() || stack.is(PikoItems.WRENCH.get()) || stack.getItem() instanceof DyeItem
                || stack.is(PikoItems.STELLAR_KIBBLE.get());
    }

    /** Pose l'amelioration tenue ; celle de meme sorte deja posee revient au joueur (aux pieds s'il est plein). */
    private InteractionResult install(Player player, ItemStack stack, PikoCatUpgradeItem upgrade) {
        PikoCatUpgrades installed = upgrades();
        int previous = installed.get(upgrade.slot());
        if (previous == upgrade.level()) {
            return InteractionResult.PASS;
        }
        setUpgrades(installed.with(upgrade.slot(), upgrade.level()));
        stack.consume(1, player);
        PikoCatService.giveBack(player, PikoCatUpgradeItem.stackOf(upgrade.slot(), previous));
        level().broadcastEntityEvent(this, EVENT_JOY);
        if (upgrade.slot() == PikoCatUpgrades.Slot.CLAWS && upgrade.level() == PikoCatUpgrades.MAX_CLAWS && player instanceof ServerPlayer serverPlayer) {
            StellariaAdvancements.award(serverPlayer, "pikocat_astralium");
        }
        return InteractionResult.CONSUME;
    }

    // ------------------------------------------------------------------------------------------- combat et sommeil

    /** Endormi, rien ne le blesse, sauf /kill. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        killed = source.is(DamageTypes.GENERIC_KILL);
        if (isKnockedOut() && !killed) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            lastHurtTick = tickCount;
        }
        return hurt;
    }

    /** A 0 PV, il s'endort une minute au lieu de mourir ; seul /kill le tue, ce qui libere sa fiche (ses ameliorations tombent). */
    @Override
    public void die(DamageSource source) {
        if (source.is(DamageTypes.GENERIC_KILL)) {
            if (!level().isClientSide) {
                forgetRecord();
                upgrades().asItems().forEach(this::spawnAtLocation);
                addonUpgrades.asItems().forEach(this::spawnAtLocation);
                setUpgrades(PikoCatUpgrades.EMPTY);
                addonUpgrades = AddonUpgrades.EMPTY;
            }
            super.die(source);
            return;
        }
        setHealth(1);
        knockOutFor(KNOCKOUT_TICKS);
        setTarget(null);
        stopRiding();
        getNavigation().stop();
    }

    /** Libere la fiche du maitre, si c'est bien ce chat-ci qu'elle designe. */
    private void forgetRecord() {
        UUID owner = getOwnerUUID();
        if (owner != null && getServer() != null) {
            PikoCatRegistry registry = PikoCatRegistry.get(getServer());
            if (registry.get(owner).map(record -> record.catId().equals(getUUID())).orElse(false)) {
                registry.forget(owner);
            }
        }
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || isKnockedOut();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !isKnockedOut() && super.canBeSeenAsEnemy();
    }

    /** Comme le loup : ni creeper, ni ghast, ni les compagnons du meme maitre ; et jamais sans griffes. */
    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (!canFight() || target instanceof Creeper || target instanceof Ghast || target instanceof ArmorStand) {
            return false;
        }
        if (target instanceof TamableAnimal tamed && tamed.isTame() && tamed.getOwnerUUID() != null && tamed.getOwnerUUID().equals(owner.getUUID())) {
            return false;
        }
        if (target instanceof Player player && owner instanceof Player master && !master.canHarmPlayer(player)) {
            return false;
        }
        return !(target instanceof AbstractHorse horse && horse.isTamed());
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!canFight()) {
            return false;
        }
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            level().broadcastEntityEvent(this, EVENT_ATTACK);
        }
        return hit;
    }

    /** Serveur : compte a rebours du sommeil (reveil a mi-PV, en s'etirant) et soin du collier hors combat. */
    private void serverTick() {
        if (tickCount % 20 == 0) {
            tickAddonUpgrades();
        }
        if (tickCount % TRACK_INTERVAL == 0) {
            PikoCatService.track(this);
        }
        if (isKnockedOut()) {
            int left = knockoutTicks() - 1;
            knockOutFor(left);
            if (left == 0) {
                // Au moins la moitie : des croquettes donnees pendant son sommeil ne sont pas perdues
                setHealth(Math.max(getHealth(), getMaxHealth() / 2));
                level().broadcastEntityEvent(this, EVENT_STRETCH);
            }
            return;
        }
        boolean calm = upgrades().collar() && getTarget() == null && tickCount - lastHurtTick >= REGEN_CALM && getHealth() < getMaxHealth();
        if (!calm) {
            regenTicks = 0;
        } else if (++regenTicks >= REGEN_INTERVAL) {
            regenTicks = 0;
            heal(1);
        }
    }

    // ------------------------------------------------------------------------------------------- registre

    @Override
    public void setOrderedToSit(boolean orderedToSit) {
        super.setOrderedToSit(orderedToSit);
        if (!level().isClientSide && isAddedToLevel()) {
            PikoCatService.track(this);
        }
    }

    /**
     * Sortie du monde : au dechargement de son chunk, le jeu l'appelle avant de le retirer, et sa derniere position va dans la
     * fiche ; apres un discard (poche, epaule), il est deja retire et la fiche ne bouge pas.
     */
    @Override
    public void onRemovedFromLevel() {
        if (!level().isClientSide) {
            PikoCatService.track(this);
        }
        super.onRemovedFromLevel();
    }

    /** Le vide ne le prend pas : il rejoint son maitre (ou sa poche s'il est hors ligne). */
    @Override
    protected void onBelowWorld() {
        if (level().isClientSide) {
            super.onBelowWorld();
        } else {
            PikoCatService.rescueFromVoid(this);
        }
    }

    // ------------------------------------------------------------------------------------------- animal

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isTame() && random.nextInt(4) == 0 ? SoundEvents.CAT_PURR : SoundEvents.CAT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        // Le « dernier soupir » d'un K.O. n'est qu'un cri : il s'endort
        return killed ? SoundEvents.CAT_DEATH : SoundEvents.CAT_HURT;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.25f;
    }

    // ------------------------------------------------------------------------------------------- client

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            serverTick();
        } else {
            updateAnimations();
            if (walkAnimation.isMoving() && random.nextFloat() < 0.05f) {
                // Une etoile part du bout de la queue
                float yaw = yBodyRot * Mth.DEG_TO_RAD;
                level().addParticle(PikoParticles.STARDUST.get(), getX() + Mth.sin(yaw) * 0.45, getY() + 0.6, getZ() - Mth.cos(yaw) * 0.45,
                        0, 0.01, 0);
            }
        }
    }

    private void updateAnimations() {
        boolean asleep = isKnockedOut() || ownerSleepingNearby();
        sleep.animateWhen(asleep, tickCount);
        boolean sits = !asleep && isInSittingPose();
        if (sits && !wasSitting) {
            standUp.stop();
            sitDown.start(tickCount);
        } else if (!sits && wasSitting) {
            sitDown.stop();
            sitting.stop();
            groom.stop();
            if (!asleep) {
                standUp.start(tickCount);
            }
        }
        wasSitting = sits;
        if (sits) {
            if (sitDown.isStarted() && sitDown.getAccumulatedTime() >= SIT_DOWN_MS) {
                sitDown.stop();
                sitting.startIfStopped(tickCount);
            }
            if (sitting.isStarted() && !groom.isStarted() && random.nextInt(600) == 0) {
                groom.start(tickCount);
            }
        }
        idle.animateWhen(!asleep && !sits && !walkAnimation.isMoving(), tickCount);
        if (idle.isStarted() && !stretch.isStarted() && random.nextInt(1200) == 0) {
            stretch.start(tickCount);
        }
        stopAfter(standUp, STAND_UP_MS);
        stopAfter(groom, GROOM_MS);
        stopAfter(stretch, STRETCH_MS);
        stopAfter(attack, ATTACK_MS);
        stopAfter(joy, JOY_MS);
    }

    private static void stopAfter(AnimationState state, long millis) {
        if (state.isStarted() && state.getAccumulatedTime() >= millis) {
            state.stop();
        }
    }

    /** Le maitre dort a moins de 8 blocs (vu du client) : le chat dort aussi. */
    private boolean ownerSleepingNearby() {
        LivingEntity owner = getOwner();
        return owner instanceof Player player && player.isSleeping() && player.distanceToSqr(this) < OWNER_SLEEP_RANGE * OWNER_SLEEP_RANGE;
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_ATTACK -> attack.start(tickCount);
            case EVENT_JOY -> joy.start(tickCount);
            case EVENT_STRETCH -> stretch.start(tickCount);
            default -> super.handleEntityEvent(id);
        }
    }
}
