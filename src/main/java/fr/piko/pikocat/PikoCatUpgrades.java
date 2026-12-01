package fr.piko.pikocat;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Ameliorations posees sur un PikoCat : griffes (0 = aucune, 1..5 = palier d'outil + 1) et quatre accessoires.
 * Tient dans un entier pour le reseau ; un tag nomme pour la sauvegarde.
 */
public record PikoCatUpgrades(int claws, boolean collar, boolean bell, boolean goggles, boolean pads) {
    public enum Slot { CLAWS, COLLAR, BELL, GOGGLES, PADS }

    public static final PikoCatUpgrades EMPTY = new PikoCatUpgrades(0, false, false, false, false);
    /** Degats d'attaque selon le niveau des griffes (indice = claws). */
    public static final float[] CLAW_DAMAGE = {0f, 4f, 5f, 6f, 7f, 9f};
    public static final int MAX_CLAWS = CLAW_DAMAGE.length - 1;

    public static final StreamCodec<ByteBuf, PikoCatUpgrades> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(PikoCatUpgrades::unpack, PikoCatUpgrades::pack);

    public PikoCatUpgrades {
        claws = claws < 0 || claws > MAX_CLAWS ? 0 : claws;
    }

    public int get(Slot slot) {
        return switch (slot) {
            case CLAWS -> claws;
            case COLLAR -> collar ? 1 : 0;
            case BELL -> bell ? 1 : 0;
            case GOGGLES -> goggles ? 1 : 0;
            case PADS -> pads ? 1 : 0;
        };
    }

    public PikoCatUpgrades with(Slot slot, int value) {
        boolean on = value > 0;
        return switch (slot) {
            case CLAWS -> new PikoCatUpgrades(value, collar, bell, goggles, pads);
            case COLLAR -> new PikoCatUpgrades(claws, on, bell, goggles, pads);
            case BELL -> new PikoCatUpgrades(claws, collar, on, goggles, pads);
            case GOGGLES -> new PikoCatUpgrades(claws, collar, bell, on, pads);
            case PADS -> new PikoCatUpgrades(claws, collar, bell, goggles, on);
        };
    }

    public float clawDamage() {
        return CLAW_DAMAGE[claws];
    }

    /** Bits 0-2 griffes, 3 collier, 4 clochette, 5 lunettes, 6 coussinets. */
    public int pack() {
        return claws | (collar ? 1 << 3 : 0) | (bell ? 1 << 4 : 0) | (goggles ? 1 << 5 : 0) | (pads ? 1 << 6 : 0);
    }

    public static PikoCatUpgrades unpack(int bits) {
        return new PikoCatUpgrades(bits & 7, (bits & 1 << 3) != 0, (bits & 1 << 4) != 0, (bits & 1 << 5) != 0, (bits & 1 << 6) != 0);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("claws", claws);
        tag.putBoolean("collar", collar);
        tag.putBoolean("bell", bell);
        tag.putBoolean("goggles", goggles);
        tag.putBoolean("pads", pads);
        return tag;
    }

    public static PikoCatUpgrades load(CompoundTag tag) {
        return new PikoCatUpgrades(tag.getInt("claws"), tag.getBoolean("collar"), tag.getBoolean("bell"), tag.getBoolean("goggles"),
                tag.getBoolean("pads"));
    }

    /** Les objets poses, rendus quand on retire les ameliorations a la cle. */
    public List<ItemStack> asItems() {
        List<ItemStack> items = new ArrayList<>();
        for (Slot slot : Slot.values()) {
            ItemStack stack = PikoCatUpgradeItem.stackOf(slot, get(slot));
            if (!stack.isEmpty()) {
                items.add(stack);
            }
        }
        return items;
    }
}
