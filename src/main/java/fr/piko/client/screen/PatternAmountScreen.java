package fr.piko.client.screen;

import fr.piko.client.armor.NovaWidgets;
import fr.piko.network.PatternEncoderAmountPayload;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.craft.CraftKey;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Saisie exacte de la quantite d'une case de traitement de l'encodeur, ouverte par un clic milieu : l'icone et le nom de la ressource,
 * un champ de chiffres prerempli (objets en unites, liquides en mB), des boutons de reglage et le maximum de la cle. « Valider » (ou
 * Entree depuis le champ) envoie la quantite, sauf si le champ est vide (« Valider » est alors grise) ; « Annuler » (ou Echap) revient a
 * l'encodeur sans rien changer. Le menu de l'encodeur reste ouvert cote
 * serveur pendant la saisie : on y revient par {@code setScreen(parent)}, jamais en fermant le menu (ce qui ferait tomber l'objet porte).
 */
public class PatternAmountScreen extends Screen {
    private static final int W = 190;
    private static final int H = 128;
    private static final int[] ITEM_DELTAS = {-100, -10, -1, 1, 10, 100};
    private static final int[] FLUID_DELTAS = {-1000, -100, 100, 1000};

    private final PatternEncoderScreen parent;
    private final int slot;
    private final CraftKey key;
    private final long max;
    private final boolean fluid;
    private EditBox box;
    private PikoButton confirmButton;
    /** Ce que le champ contient ; garde quand l'ecran est reconstruit (redimensionnement). */
    private String text;

    public PatternAmountScreen(PatternEncoderScreen parent, int slot, CraftKey key, long amount) {
        super(Component.translatable("gui.piko.encoder.amount.title"));
        this.parent = parent;
        this.slot = slot;
        this.key = key;
        this.max = ProcessingPattern.maxAmount(key);
        this.fluid = key.inMillibuckets();
        this.text = Long.toString(Mth.clamp(amount, 0, max));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        box = addRenderableWidget(new EditBox(font, x + 11, y + 45, 70, 10, key.name()));
        box.setBordered(false);
        box.setTextColor(PikoGui.TEXT);
        box.setMaxLength(Long.toString(max).length());
        box.setFilter(value -> value.chars().allMatch(c -> c >= '0' && c <= '9'));
        box.setValue(text);
        box.setHighlightPos(0); // tout est selectionne : taper remplace la quantite
        box.setResponder(value -> {
            // une quantite au-dessus du maximum de la cle est ramenee au maximum
            if (!value.isEmpty() && Long.parseLong(value) > max) {
                box.setValue(Long.toString(max));
                return;
            }
            text = value;
            // un champ vide n'est pas une quantite : « Valider » est grise (taper 0 vide la case, c'est un choix)
            if (confirmButton != null) {
                confirmButton.active = !value.isEmpty();
            }
        });
        setInitialFocus(box);
        int[] deltas = fluid ? FLUID_DELTAS : ITEM_DELTAS;
        int buttonWidth = fluid ? 38 : 26;
        int gap = fluid ? 4 : 2;
        int start = x + (W - (deltas.length * buttonWidth + (deltas.length - 1) * gap)) / 2;
        for (int i = 0; i < deltas.length; i++) {
            int delta = deltas[i];
            addRenderableWidget(new PikoButton(start + i * (buttonWidth + gap), y + 86, buttonWidth, 14,
                    Component.literal(delta > 0 ? "+" + delta : Integer.toString(delta)), b -> setAmount(amount() + delta)));
        }
        addRenderableWidget(new PikoButton(x + 10, y + 106, 80, 16, Component.translatable("gui.piko.encoder.amount.cancel"), b -> onClose()));
        confirmButton = addRenderableWidget(new PikoButton(x + W - 90, y + 106, 80, 16, Component.translatable("gui.piko.encoder.amount.confirm"), b -> confirm()));
        confirmButton.active = !text.isEmpty();
    }

    @Override
    public boolean isPauseScreen() {
        return false; // le serveur solo continue : l'encodeur n'attend pas
    }

    /** Annuler, Echap : retour a l'encodeur, sans rien envoyer et sans fermer son menu. */
    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    /** La quantite saisie, 0 si le champ est vide (les boutons « + » et « - » partent de 0). */
    private long amount() {
        return text.isEmpty() ? 0 : Math.min(Long.parseLong(text), max);
    }

    private void setAmount(long value) {
        box.setValue(Long.toString(Mth.clamp(value, 0, max)));
    }

    /** Un champ vide ne valide rien ; un 0 saisi valide (la case est videe). */
    private void confirm() {
        if (text.isEmpty()) {
            return;
        }
        PacketDistributor.sendToServer(new PatternEncoderAmountPayload(parent.getMenu().containerId, slot, amount()));
        minecraft.setScreen(parent);
    }

    @Override
    public void tick() {
        super.tick();
        // la case a ete videe ou changee (par un autre joueur, ou par la molette ailleurs) : la quantite ne vaudrait plus pour cette ressource
        if (parent.getMenu().processingCell(slot).filter(entry -> entry.key().equals(key)).isEmpty()) {
            onClose();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Entree valide depuis le champ ; si un bouton a le focus (Annuler, un reglage), c'est le bouton qui agit
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && box.isFocused()) {
            confirm();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        PikoGui.panel(g, x, y, W, H);
        g.drawCenteredString(font, title, x + W / 2, y + 7, PikoGui.ACCENT);
        PikoGui.slot(g, x + 8, y + 20, PikoGui.ACCENT);
        PikoGui.key(g, key, x + 9, y + 21);
        NovaWidgets.scaledText(g, font, key.name(), x + 32, y + 26, W - 40, PikoGui.ACCENT, 1f);
        PikoGui.field(g, x + 8, y + 42, 76, 14);
        if (fluid) {
            g.drawString(font, Component.translatable("gui.piko.encoder.amount.unit"), x + 90, y + 46, PikoGui.TEXT_DIM, false);
        }
        NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.encoder.amount.max", key.amountText(max)), x + 8, y + 62, W - 16, PikoGui.TEXT_DIM, 1f);
        NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.encoder.amount.zero"), x + 8, y + 72, W - 16, PikoGui.TEXT_DIM, 1f);
    }
}
