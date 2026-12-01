package fr.piko.storage;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.fluids.FluidStack;

/** Contenu d'un disque de liquides : liquides et gaz, chacun avec sa quantite en mB, sans limite de types. */
public record FluidDiskContents(List<FluidStack> fluids) {
    public static final FluidDiskContents EMPTY = new FluidDiskContents(List.of());
    public static final Codec<FluidDiskContents> CODEC = FluidStack.CODEC.listOf().xmap(FluidDiskContents::new, FluidDiskContents::fluids);
    public static final StreamCodec<RegistryFriendlyByteBuf, FluidDiskContents> STREAM_CODEC =
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()).map(FluidDiskContents::new, FluidDiskContents::fluids);

    public record Insertion(FluidDiskContents contents, int accepted) {}

    public record Extraction(FluidDiskContents contents, int extracted) {}

    public FluidDiskContents {
        fluids = List.copyOf(fluids);
    }

    public long total() {
        return fluids.stream().mapToLong(FluidStack::getAmount).sum();
    }

    public int amount(FluidStack template) {
        return fluids.stream().filter(f -> FluidStack.isSameFluidSameComponents(f, template)).mapToInt(FluidStack::getAmount).sum();
    }

    /** Ajoute jusqu'a {@code stack.getAmount()} mB, dans la limite de la contenance. */
    public Insertion insert(FluidStack stack, long capacity) {
        int room = (int) Math.max(0, Math.min(Integer.MAX_VALUE, capacity - total()));
        int accepted = Math.min(room, stack.getAmount());
        if (accepted <= 0) {
            return new Insertion(this, 0);
        }
        List<FluidStack> out = new ArrayList<>();
        boolean merged = false;
        for (FluidStack f : fluids) {
            if (!merged && FluidStack.isSameFluidSameComponents(f, stack)) {
                out.add(f.copyWithAmount(f.getAmount() + accepted));
                merged = true;
            } else {
                out.add(f.copy());
            }
        }
        if (!merged) {
            out.add(stack.copyWithAmount(accepted));
        }
        return new Insertion(new FluidDiskContents(out), accepted);
    }

    public Extraction extract(FluidStack template, int amount) {
        List<FluidStack> out = new ArrayList<>();
        int taken = 0;
        for (FluidStack f : fluids) {
            if (taken < amount && FluidStack.isSameFluidSameComponents(f, template)) {
                int part = Math.min(amount - taken, f.getAmount());
                taken += part;
                if (f.getAmount() > part) {
                    out.add(f.copyWithAmount(f.getAmount() - part));
                }
            } else {
                out.add(f.copy());
            }
        }
        return new Extraction(taken == 0 ? this : new FluidDiskContents(out), taken);
    }

    // FluidStack n'a pas d'egalite par valeur : on compare liquide, composants et quantite
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof FluidDiskContents that) || fluids.size() != that.fluids.size()) {
            return false;
        }
        for (int i = 0; i < fluids.size(); i++) {
            if (!FluidStack.matches(fluids.get(i), that.fluids.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 1;
        for (FluidStack f : fluids) {
            hash = 31 * hash + FluidStack.hashFluidAndComponents(f) * 17 + f.getAmount();
        }
        return hash;
    }
}
