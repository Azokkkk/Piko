package fr.piko.client;

import fr.piko.Piko;
import fr.piko.PikoClientConfig;
import fr.piko.network.WirelessPickPayload;
import fr.piko.storage.WirelessTerminalItem;
import fr.piko.storage.WirelessTerminals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Le clic molette (« Choisir le bloc ») avec un terminal sans fil sur soi (#21), cote client. NeoForge leve
 * {@link InputEvent.InteractionKeyMappingTriggered} au debut de {@code Minecraft.pickBlock()}, avant que l'objet du bloc soit calcule ;
 * l'annuler arrete le choix de bloc vanilla.
 * <p>
 * La touche n'est prise qu'en survie (ni creatif ni spectateur), sur un bloc, quand l'objet de ce bloc n'est pas deja dans l'inventaire et
 * qu'un terminal sans fil relie est porte (accessoire ou inventaire, {@link WirelessTerminals}). Dans ce cas le vanilla ne fait rien : la
 * prendre ne retire rien au joueur, meme si le serveur refuse ensuite (hors de portee, reseau eteint ; il le dit). Partout ailleurs, le
 * vanilla garde la touche. Le reglage client {@code wirelessPickBlock} coupe le tout.
 */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class WirelessPickBlock {
    private WirelessPickBlock() {}

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isPickBlock() || !PikoClientConfig.WIRELESS_PICK_BLOCK.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || player.isSpectator() || player.getAbilities().instabuild
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        if (state.isAir()) {
            return;
        }
        ItemStack picked = state.getCloneItemStack(hit, mc.level, hit.getBlockPos(), player);
        if (picked.isEmpty() || player.getInventory().findSlotMatchingItem(picked) != -1) {
            return; // le vanilla le choisit dans la barre ou l'y amene
        }
        if (WirelessTerminals.find(player, stack -> WirelessTerminalItem.link(stack) != null) == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        PacketDistributor.sendToServer(new WirelessPickPayload(picked.copyWithCount(1)));
    }
}
