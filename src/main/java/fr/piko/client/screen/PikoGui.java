package fr.piko.client.screen;

import fr.piko.compat.mekanism.MekanismCompatClient;
import fr.piko.storage.craft.CraftKey;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Dessin des interfaces Piko : les outils « ardoise » de l'API ({@link fr.piko.api.client.PikoGui}, dont cette classe herite, si bien que
 * {@code PikoGui.panel} ou {@code PikoGui.ACCENT} s'ecrivent comme avant), plus ceux qui dependent des ressources de fabrication de Piko.
 */
public final class PikoGui extends fr.piko.api.client.PikoGui {
    private PikoGui() {}

    /** La langue que le joueur a choisie pour le jeu ; la langue neutre si le client n'est pas la (tests). */
    private static Locale gameLocale() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? Locale.ROOT : locale(minecraft.getLanguageManager().getSelected());
    }

    /**
     * La quantite d'une ressource de fabrication pour un ecran : un objet en nombre, un liquide en « n mB » (la meme traduction que
     * {@link CraftKey#amountText}), les milliers groupes selon la langue du jeu.
     */
    public static Component amount(CraftKey key, long amount) {
        return amount(key, amount, gameLocale());
    }

    /** Comme {@link #amount(CraftKey, long)}, pour la langue {@code locale}. */
    public static Component amount(CraftKey key, long amount, Locale locale) {
        String text = grouped(amount, locale);
        return key.inMillibuckets() ? Component.translatable("gui.piko.craft.mb", text) : Component.literal(text);
    }

    /**
     * Ce que le moniteur de fabrication ecrit sous l'icone : l'abrege de la quantite pour un objet ({@link #shortCount}) ; pour un liquide,
     * les mB en dessous d'un seau (« 750 mB », comme les autres ecrans), puis les seaux abreges et un « B » (« 12B »).
     */
    public static Component amountText(CraftKey key, long amount) {
        if (key.inMillibuckets()) {
            return amount < 1000 ? key.amountText(amount) : Component.literal(shortCount(amount / 1000) + "B");
        }
        return Component.literal(shortCount(amount));
    }

    /**
     * Le nombre au coin d'une case, pour un texte a l'echelle {@code scale} : abrege comme au terminal (« 1.5k ») quand il est reduit, et a
     * trois signes ({@link FluidLabel#compact}, « 1K ») quand il ne l'est pas (l'echelle d'interface 1, ou rien n'est plus petit que 1) :
     * il tient alors dans les 16 pixels de la case. L'infobulle dit le nombre exact.
     */
    public static String cellCount(long count, float scale) {
        return scale >= 1 ? FluidLabel.compact(count) : shortCount(count);
    }

    /**
     * Une ressource de fabrication dans une case de 16x16 : un objet comme dans l'inventaire, un liquide par {@link #fluid}, un produit chimique
     * par sa texture de Mekanism (comme dans le terminal).
     */
    public static void key(GuiGraphics g, CraftKey key, int x, int y) {
        switch (key) {
            case CraftKey.ItemKey item -> g.renderItem(item.stack().stack(), x, y);
            case CraftKey.FluidKey fluid -> fluid(g, fluid.template(), x, y);
            case CraftKey.ChemicalKey chemical -> MekanismCompatClient.render(g, chemical.id(), x, y);
        }
    }

    /** L'infobulle d'une ressource de fabrication : celle de l'objet, ou le nom du liquide ou du produit chimique. */
    public static List<Component> tooltip(CraftKey key) {
        return switch (key) {
            case CraftKey.ItemKey item -> Screen.getTooltipFromItem(Minecraft.getInstance(), item.stack().stack());
            case CraftKey.FluidKey fluid -> List.of(fluid.name());
            case CraftKey.ChemicalKey chemical -> List.of(chemical.name());
        };
    }
}
