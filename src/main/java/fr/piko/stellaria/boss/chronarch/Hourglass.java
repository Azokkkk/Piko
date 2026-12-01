package fr.piko.stellaria.boss.chronarch;

import fr.piko.stellaria.boss.StellariaBoss;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Un sablier du rembobinage ({@link ChronarchRewind}), pose sur un socle du Cadran pendant la canalisation. Il se brise en
 * {@link ChronarchRewind#HITS} coups d'un vrai joueur (lui-meme ou son projectile, comme le credit des boss :
 * {@link StellariaBoss#creditedPlayer}) ; ni un faux joueur, ni une fleche sans tireur, ni une explosion ne le touchent. Brise, il le dit a son
 * Chronarque ({@link ChronarchRewind#onBroken}), qui le reforme ({@link #reform}) si la fenetre se ferme avant que tous le soient.
 * <p>
 * Les coups recus et l'etat brise sont envoyes aux clients (le rendu de la tache suivante les montre). Il ne bouge pas, ne se pousse pas,
 * n'est jamais sauve, et disparait des que son Chronarque ne le compte plus parmi ses aides ({@link Chronarch#owns}) ou n'est plus dans le
 * niveau.
 */
public class Hourglass extends Entity {
    private static final EntityDataAccessor<Integer> DATA_HITS = SynchedEntityData.defineId(Hourglass.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BROKEN = SynchedEntityData.defineId(Hourglass.class, EntityDataSerializers.BOOLEAN);

    /** Son Chronarque, par son UUID ; en memoire seulement (il n'est jamais sauve). */
    @Nullable
    private UUID chronarch;

    public Hourglass(EntityType<? extends Hourglass> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_HITS, 0);
        builder.define(DATA_BROKEN, false);
    }

    /** Le lie a ce Chronarque (avant d'entrer dans le niveau). */
    void bind(UUID chronarch) {
        this.chronarch = chronarch;
    }

    /** Les coups recus depuis qu'il est entier, de 0 a {@link ChronarchRewind#HITS}. */
    public int hits() {
        return entityData.get(DATA_HITS);
    }

    /** Il est brise : il a recu ses {@link ChronarchRewind#HITS} coups, et ne compte plus les suivants jusqu'a ce qu'il se reforme. */
    public boolean broken() {
        return entityData.get(DATA_BROKEN);
    }

    /** Il se reforme : entier, sans coup recu, avec un tintement et un peu de lumiere. */
    public void reform() {
        entityData.set(DATA_HITS, 0);
        entityData.set(DATA_BROKEN, false);
        if (level() instanceof ServerLevel server) {
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5f, 1.2f);
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        }
    }

    /** Son Chronarque, s'il est dans le niveau et le compte encore parmi ses aides ; sinon rien. */
    @Nullable
    private Chronarch owner(ServerLevel server) {
        return chronarch != null && server.getEntity(chronarch) instanceof Chronarch owner && owner.owns(getUUID()) ? owner : null;
    }

    /**
     * Un coup d'un vrai joueur (credite comme sur un boss, a 48 blocs ou moins de son Chronarque) compte : au troisieme, il se brise et le
     * dit au rembobinage. Le reste ne le touche pas : joueur creatif ou spectateur, faux joueur, projectile sans tireur, degat sans source, ou sablier deja brise.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || broken()) {
            return false;
        }
        Chronarch owner = owner(server);
        UUID credited = owner == null ? null : StellariaBoss.creditedPlayer(server, source, owner.position());
        if (credited == null) {
            return false;
        }
        // comme partout ailleurs dans ce combat, un creatif ou un spectateur est epargne : il ne brise pas un sablier
        Player player = server.getPlayerByUUID(credited);
        if (player == null || player.isCreative() || player.isSpectator()) {
            return false;
        }
        int hits = Math.min(hits() + 1, ChronarchRewind.HITS);
        entityData.set(DATA_HITS, hits);
        if (hits < ChronarchRewind.HITS) {
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 1.5f, 1f);
            server.sendParticles(ParticleTypes.CRIT, getX(), getY(0.5), getZ(), 6, 0.3, 0.5, 0.3, 0.1);
            return true;
        }
        entityData.set(DATA_BROKEN, true);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2f, 0.8f);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), getX(), getY(0.5), getZ(), 24,
                0.3, 0.6, 0.3, 0.1);
        owner.rewind().onBroken(this);
        return true;
    }

    /** Il disparait des que son Chronarque n'est plus dans le niveau ou ne le compte plus parmi ses aides. */
    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && owner(server) == null) {
            discard();
        }
    }

    /** Jamais sauve : son Chronarque le refait (un rembobinage relu repart avec des sabliers neufs). */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /** On le vise et on le frappe ; une fleche le touche. */
    @Override
    public boolean isPickable() {
        return !isRemoved();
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
