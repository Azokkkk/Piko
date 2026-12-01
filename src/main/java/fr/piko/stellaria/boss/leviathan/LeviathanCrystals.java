package fr.piko.stellaria.boss.leviathan;

import static fr.piko.stellaria.boss.leviathan.VoidLeviathan.CRYSTAL_HEAL;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.AbyssLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Les cristaux de l'abime d'un Leviathan, en seconde phase : un objet par Leviathan, appele par {@link VoidLeviathan}. Comme les
 * sentinelles de l'Archonte, un cristal lie est cherche par son UUID : un cristal introuvable n'est pas casse, son chunk est peut-etre
 * decharge ; il garde son UUID, ne soigne pas, et sera cherche de nouveau. Un cristal decharge avec son chunk n'est plus qu'un UUID ;
 * relu, c'est un autre objet. Seul un cristal retire pour de bon (brise, efface) est oublie. Les UUID sont gardes en NBT.
 */
final class LeviathanCrystals {
    /** Le soin et le suivi se font toutes les 20 ticks. */
    static final int STEP = 20;

    private final VoidLeviathan boss;
    /** Ses cristaux pas encore vus brises, par UUID (gardes en NBT). */
    private final Set<UUID> ids = new LinkedHashSet<>();
    /** Ceux deja trouves dans le niveau (pas en NBT) : leur bris ou leur retrait se lit sur eux, meme hors des chunks charges. */
    private final Map<UUID, AbyssCrystal> found = new HashMap<>();

    LeviathanCrystals(VoidLeviathan boss) {
        this.boss = boss;
    }

    /** Les UUID de ses cristaux lies, charges ou non. */
    Set<UUID> ids() {
        return Collections.unmodifiableSet(ids);
    }

    /** Ses cristaux lies, trouves dans le niveau et vivants. */
    List<AbyssCrystal> loaded() {
        List<AbyssCrystal> loaded = new ArrayList<>();
        for (UUID id : ids) {
            AbyssCrystal crystal = found.get(id);
            if (crystal != null && crystal.isAlive()) {
                loaded.add(crystal);
            }
        }
        return loaded;
    }

    /**
     * Fait naitre un cristal au-dessus de chaque socle de l'abime (nord, est, sud, ouest), lie au Leviathan, avec le son des cristaux et
     * un eclat de particules. Rien ne naitrait de plus : les cristaux d'avant sont d'abord retires.
     */
    void raise(ServerLevel server) {
        dismiss();
        boss.playSound(PikoSounds.LEVIATHAN_CRYSTAL.get(), 2f, 1f);
        for (BlockPos pedestal : AbyssLayout.pedestals(boss.altar())) {
            AbyssCrystal crystal = PikoEntities.ABYSS_CRYSTAL.get().create(server);
            if (crystal == null) {
                continue;
            }
            Vec3 spot = Vec3.atBottomCenterOf(pedestal.above());
            crystal.moveTo(spot.x, spot.y, spot.z, 0, 0);
            crystal.bindTo(boss.getUUID());
            crystal.setBeamTarget(boss.getId());
            if (server.addFreshEntity(crystal)) {
                ids.add(crystal.getUUID());
                found.put(crystal.getUUID(), crystal);
                server.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 1, spot.z, 30, 0.5, 0.8, 0.5, 0.15);
            }
        }
    }

    /**
     * Toutes les {@link #STEP} ticks : chaque cristal lie est cherche par son UUID, puis le Leviathan regagne
     * {@link VoidLeviathan#CRYSTAL_HEAL} de ses PV max par cristal lie, charge et vivant, par la regle du repos ({@code heal}, qui ne
     * depasse jamais les PV max). Un cristal pas charge ne soigne pas, et n'est pas compte pour casse.
     */
    void heal(ServerLevel server) {
        track(server);
        int count = 0;
        for (AbyssCrystal crystal : found.values()) {
            if (crystal.isAlive() && boss.getUUID().equals(crystal.boundTo())) {
                count++;
            }
        }
        if (count > 0) {
            boss.heal(boss.getMaxHealth() * CRYSTAL_HEAL * count);
        }
    }

    /**
     * Cherche chaque cristal lie par son UUID. Trouve, il est garde, et oublie des qu'il est brise ou retire pour de bon. Introuvable, il
     * n'est pas casse : son chunk est peut-etre decharge. Decharge avec son chunk, il reviendra (un autre objet, le meme UUID).
     */
    private void track(ServerLevel server) {
        Iterator<UUID> it = ids.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            AbyssCrystal crystal = found.get(id);
            if (crystal != null && crystal.isRemoved()) {
                if (crystal.getRemovalReason().shouldDestroy()) {
                    it.remove();
                    found.remove(id);
                    continue;
                }
                found.remove(id);
                crystal = null;
            }
            if (crystal == null && server.getEntity(id) instanceof AbyssCrystal loaded && loaded.isAlive()) {
                found.put(id, loaded);
            }
        }
    }

    /** Retire ses cristaux (au repos, a sa mort, quand il disparait) : ceux qu'il a trouves, et ceux qu'il suit dans le niveau. */
    void dismiss() {
        found.values().forEach(AbyssCrystal::discard);
        if (boss.level() instanceof ServerLevel server) {
            for (UUID id : ids) {
                if (server.getEntity(id) instanceof AbyssCrystal crystal) {
                    crystal.discard();
                }
            }
        }
        forget();
    }

    private void forget() {
        ids.clear();
        found.clear();
    }

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (UUID id : ids) {
            list.add(NbtUtils.createUUID(id));
        }
        tag.put("crystals", list);
    }

    void load(CompoundTag tag) {
        forget();
        for (Tag id : tag.getList("crystals", Tag.TAG_INT_ARRAY)) {
            ids.add(NbtUtils.loadUUID(id));
        }
    }
}
