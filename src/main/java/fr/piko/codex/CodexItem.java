package fr.piko.codex;

import fr.piko.Piko;
import fr.piko.registry.PikoItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Le Codex de Piko : le guide en jeu, chapitre par chapitre. Donne une fois, a la premiere connexion. */
@EventBusSubscriber(modid = Piko.MOD_ID)
public class CodexItem extends Item {
    private static final String RECEIVED = "piko_codex_received";

    public CodexItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            fr.piko.client.screen.CodexScreen.open();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.piko.codex.desc").withStyle(ChatFormatting.GRAY));
    }

    /** Premier passage dans un monde : le joueur recoit le Codex (le drapeau survit a la mort, rangé dans PlayerPersisted). */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(RECEIVED)) {
            return;
        }
        persisted.putBoolean(RECEIVED, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        ItemStack codex = new ItemStack(PikoItems.CODEX.get());
        if (!player.getInventory().add(codex)) {
            player.drop(codex, false);
        }
    }
}
