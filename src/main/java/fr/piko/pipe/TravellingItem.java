package fr.piko.pipe;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Objet qui traverse un tuyau : entre par {@code from}, sort par {@code to} quand {@code progress} atteint 1.
 * {@code steps} : directions restantes de tuyau en tuyau ; ensuite livraison a {@code target}.
 */
public final class TravellingItem {
    /** Un inventaire et la face par laquelle on y entre (ou d'ou l'objet a ete aspire). */
    public record Target(BlockPos pos, Direction side) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("pos", pos.asLong());
            tag.putByte("side", (byte) side.get3DDataValue());
            return tag;
        }

        static Target load(CompoundTag tag) {
            return new Target(BlockPos.of(tag.getLong("pos")), Direction.from3DDataValue(tag.getByte("side")));
        }
    }

    public ItemStack stack;
    public Direction from;
    public Direction to;
    public float progress;
    public final Deque<Direction> steps;
    public Target target;
    public final Target source;

    public TravellingItem(ItemStack stack, Direction from, Direction to, float progress, Deque<Direction> steps, Target target, Target source) {
        this.stack = stack;
        this.from = from;
        this.to = to;
        this.progress = progress;
        this.steps = steps;
        this.target = target;
        this.source = source;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("stack", stack.save(registries));
        tag.putByte("from", (byte) from.get3DDataValue());
        tag.putByte("to", (byte) to.get3DDataValue());
        tag.putFloat("progress", progress);
        tag.putByteArray("steps", steps.stream().map(d -> (byte) d.get3DDataValue()).collect(
                java.io.ByteArrayOutputStream::new, java.io.ByteArrayOutputStream::write, (a, b) -> a.writeBytes(b.toByteArray())).toByteArray());
        tag.put("target", target.save());
        tag.put("source", source.save());
        return tag;
    }

    public static TravellingItem load(CompoundTag tag, HolderLookup.Provider registries) {
        Deque<Direction> steps = new ArrayDeque<>();
        for (byte b : tag.getByteArray("steps")) {
            steps.add(Direction.from3DDataValue(b));
        }
        return new TravellingItem(ItemStack.parseOptional(registries, tag.getCompound("stack")),
                Direction.from3DDataValue(tag.getByte("from")), Direction.from3DDataValue(tag.getByte("to")), tag.getFloat("progress"),
                steps, Target.load(tag.getCompound("target")), Target.load(tag.getCompound("source")));
    }
}
