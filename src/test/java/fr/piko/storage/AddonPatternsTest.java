package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.autocraft.PatternStack;
import fr.piko.api.autocraft.PatternType;
import fr.piko.api.autocraft.PikoPattern;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

class AddonPatternsTest {
    private static final PatternType TYPE = new PatternType();

    private static PikoPattern pattern(PatternType type, List<PatternStack> inputs, List<PatternStack> outputs) {
        return new PikoPattern() {
            @Override
            public PatternType type() {
                return type;
            }

            @Override
            public List<PatternStack> inputs() {
                return inputs;
            }

            @Override
            public List<PatternStack> outputs() {
                return outputs;
            }
        };
    }

    private static Optional<ProcessingPattern> read(PikoPattern pattern) {
        return AddonPatterns.toProcessing(pattern, type -> type == TYPE);
    }

    private static PatternStack ore(long count) {
        return new PatternStack.Item(new ItemStack(Items.IRON_ORE), count);
    }

    private static final List<PatternStack> RAW_IRON = List.of(new PatternStack.Item(new ItemStack(Items.RAW_IRON), 1));

    @Test
    void convertsToProcessing() {
        ProcessingPattern read = read(pattern(TYPE, List.of(ore(2), new PatternStack.Fluid(new FluidStack(Fluids.WATER, 1), 1000)), RAW_IRON))
                .orElseThrow();
        assertEquals(List.of(new CraftingMemory.Contents.Entry(CraftKey.of(new ItemStack(Items.IRON_ORE)), 2),
                new CraftingMemory.Contents.Entry(CraftKey.of(new FluidStack(Fluids.WATER, 1)), 1000)), read.inputEntries());
        assertEquals(List.of(new CraftingMemory.Contents.Entry(CraftKey.of(new ItemStack(Items.RAW_IRON)), 1)), read.outputEntries());
    }

    @Test
    void unregisteredTypeIsEmpty() {
        assertTrue(read(pattern(new PatternType(), List.of(ore(1)), RAW_IRON)).isEmpty());
        assertTrue(read(pattern(null, List.of(ore(1)), RAW_IRON)).isEmpty());
        assertTrue(read(null).isEmpty());
    }

    @Test
    void emptyOutputsAreEmpty() {
        assertTrue(read(pattern(TYPE, List.of(ore(1)), List.of())).isEmpty());
    }

    @Test
    void nonPositiveAmountIsEmpty() {
        assertTrue(read(pattern(TYPE, List.of(ore(0)), RAW_IRON)).isEmpty());
        assertTrue(read(pattern(TYPE, List.of(ore(-3)), RAW_IRON)).isEmpty());
        assertTrue(read(pattern(TYPE, List.of(ore(1)), List.of(new PatternStack.Chemical(net.minecraft.resources.ResourceLocation.parse("mekanism:oxygen"), 0))))
                .isEmpty());
    }

    @Test
    void emptyStackIsEmpty() {
        assertTrue(read(pattern(TYPE, List.of(new PatternStack.Item(ItemStack.EMPTY, 1)), RAW_IRON)).isEmpty());
        assertTrue(read(pattern(TYPE, List.of(new PatternStack.Fluid(FluidStack.EMPTY, 1000)), RAW_IRON)).isEmpty());
    }

    @Test
    void nullListOrElementIsEmpty() {
        assertTrue(read(pattern(TYPE, null, RAW_IRON)).isEmpty());
        assertTrue(read(pattern(TYPE, List.of(ore(1)), null)).isEmpty());
        assertTrue(read(pattern(TYPE, Arrays.asList(ore(1), null), RAW_IRON)).isEmpty());
        assertTrue(read(pattern(TYPE, List.of(new PatternStack.Item(null, 1)), RAW_IRON)).isEmpty());
    }

    @Test
    void tooManyInputsIsEmpty() {
        List<PatternStack> ten = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ten.add(ore(1));
        }
        assertTrue(read(pattern(TYPE, ten, RAW_IRON)).isEmpty());
        assertTrue(read(pattern(TYPE, ten.subList(0, 9), RAW_IRON)).isPresent());
    }

    @Test
    void overTheCapIsEmpty() {
        assertTrue(read(pattern(TYPE, List.of(ore(64L * 64 + 1)), RAW_IRON)).isEmpty());
        assertTrue(read(pattern(TYPE, List.of(ore(64L * 64)), RAW_IRON)).isPresent());
    }

    @Test
    void throwingHashCodeDoesNotEscape() {
        PikoPattern broken = new PikoPattern() {
            @Override
            public PatternType type() {
                return TYPE;
            }

            @Override
            public List<PatternStack> inputs() {
                throw new IllegalStateException("addon fautif");
            }

            @Override
            public List<PatternStack> outputs() {
                return RAW_IRON;
            }

            @Override
            public int hashCode() {
                throw new IllegalStateException("hashCode fautif");
            }
        };
        assertTrue(read(broken).isEmpty());
    }

    @Test
    void throwingPatternIsEmpty() {
        PikoPattern broken = new PikoPattern() {
            @Override
            public PatternType type() {
                return TYPE;
            }

            @Override
            public List<PatternStack> inputs() {
                throw new IllegalStateException("addon fautif");
            }

            @Override
            public List<PatternStack> outputs() {
                return RAW_IRON;
            }
        };
        assertTrue(read(broken).isEmpty());
    }
}
