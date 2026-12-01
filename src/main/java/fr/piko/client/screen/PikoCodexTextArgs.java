package fr.piko.client.screen;

import fr.piko.Piko;
import fr.piko.api.PikoApi;
import fr.piko.api.client.CodexTextArgs;
import fr.piko.client.PikoKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Les arguments des textes du Codex de Piko : les touches telles que le joueur les a reglees, l'acier tel que ce monde le fait. */
public final class PikoCodexTextArgs {
    public static void register() {
        CodexTextArgs.register(PikoApi.id("start"), () -> new Object[] {Component.keybind("key.ponder.ponder"),
                Component.translatable(steelHint())});
        CodexTextArgs.register(PikoApi.id("armor"), () -> new Object[] {PikoKeys.MODULES.getTranslatedKeyMessage(),
                PikoKeys.HUD.getTranslatedKeyMessage(), PikoKeys.SCAN.getTranslatedKeyMessage()});
        // les graines de Mystical Agriculture ne se decrivent en detail que s'il est la
        CodexTextArgs.register(PikoApi.id("compat"), () -> new Object[] {Component.translatable(
                fr.piko.compat.mystical.MysticalCompat.isLoaded() ? "codex.piko.mystical.loaded" : "codex.piko.mystical.absent")});
    }

    /** Un serveur peut retirer l'acier du haut fourneau : le Codex ne doit pas l'annoncer alors. */
    private static String steelHint() {
        Minecraft mc = Minecraft.getInstance();
        boolean blasting = mc.level != null && mc.level.getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "steel_ingot_from_blasting")).isPresent();
        return blasting ? "codex.piko.steel.blasting" : "codex.piko.steel.elsewhere";
    }

    private PikoCodexTextArgs() {}
}
