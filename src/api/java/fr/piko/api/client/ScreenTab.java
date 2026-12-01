package fr.piko.api.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Un onglet d'un {@link PikoScreen} : son nom (en infobulle) et son icone. L'onglet {@code i} montre la page {@code i + 1} du menu. */
public record ScreenTab(Component label, ItemStack icon) {}
