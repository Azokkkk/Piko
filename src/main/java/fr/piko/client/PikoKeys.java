package fr.piko.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.piko.Piko;
import fr.piko.client.armor.NovaHud;
import fr.piko.client.armor.NovaModulesScreen;
import fr.piko.network.OpenWirelessTerminalPayload;
import fr.piko.network.OreScanPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Touches de l'armure Nova : ] = modules, [ = HUD, N = scanner de minerais. Ni M ni H : FTB Chunks (carte des
 * revendications), le menu d'un serveur et le HUD de Mekanism les prennent deja dans un pack.
 * <p>
 * La touche du terminal sans fil n'a pas de touche par defaut : le joueur la choisit dans les options. Le pack a deja AE2WTLib, qui a ses
 * propres touches de terminal, et beaucoup de lettres sont prises : une touche donnee d'office risquerait d'en doubler une.
 */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class PikoKeys {
    public static final String CATEGORY = "key.categories.piko";
    public static final KeyMapping MODULES = key("key.piko.modules", GLFW.GLFW_KEY_RIGHT_BRACKET);
    public static final KeyMapping HUD = key("key.piko.hud", GLFW.GLFW_KEY_LEFT_BRACKET);
    public static final KeyMapping SCAN = key("key.piko.scan", GLFW.GLFW_KEY_N);
    /** Ouvre le terminal sans fil porte (accessoire, main, seconde main, barre, inventaire : {@code WirelessTerminals}). */
    public static final KeyMapping WIRELESS_TERMINAL = new KeyMapping("key.piko.wireless_terminal", KeyConflictContext.IN_GAME,
            InputConstants.UNKNOWN, CATEGORY);

    private PikoKeys() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        while (MODULES.consumeClick()) {
            mc.setScreen(new NovaModulesScreen());
        }
        while (HUD.consumeClick()) {
            NovaHud.visible = !NovaHud.visible;
            mc.player.displayClientMessage(Component.translatable(NovaHud.visible ? "message.piko.hud_on" : "message.piko.hud_off"), true);
        }
        while (SCAN.consumeClick()) {
            PacketDistributor.sendToServer(OreScanPayload.INSTANCE);
        }
        while (WIRELESS_TERMINAL.consumeClick()) {
            PacketDistributor.sendToServer(OpenWirelessTerminalPayload.INSTANCE);
        }
    }
}
