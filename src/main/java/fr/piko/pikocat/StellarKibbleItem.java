package fr.piko.pikocat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Croquettes stellaires : apprivoisent un chat, nourrissent le PikoCat et servent de sachet a secouer. */
public class StellarKibbleItem extends Item {
    public StellarKibbleItem(Properties properties) {
        super(properties);
    }

    /** Accroupi, on secoue le sachet : le PikoCat accourt d'ou qu'il soit. Rien n'est consomme ; 10 s entre deux appels. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer owner) {
            PikoCatRecall.request(owner);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.8f, 1.2f);
        player.getCooldowns().addCooldown(this, PikoCatRecall.CALL_COOLDOWN);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
