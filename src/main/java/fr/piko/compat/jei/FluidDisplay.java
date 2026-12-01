package fr.piko.compat.jei;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** Une recette a liquides pour JEI : objets puis liquides en entree, objets puis liquides en sortie, et une note. */
public record FluidDisplay(List<List<ItemStack>> items, List<FluidStack> fluids, List<List<ItemStack>> outItems, List<FluidStack> outFluids,
                           Component note) {}
