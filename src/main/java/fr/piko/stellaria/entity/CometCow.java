package fr.piko.stellaria.entity;

import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaCreatures;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Vache-comete : la vache de Stellaria, une traînee de comete sur le dos. Un seau sur un adulte donne du lait d'etoile ; elle suit et
 * se reproduit avec la fougere nebuleuse (jamais avec le ble) et ses petits sont des vaches-cometes.
 */
public class CometCow extends Cow {
    public CometCow(EntityType<? extends Cow> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // La vache vanilla suit le ble : celle-ci ne suit que la fougere nebuleuse
        goalSelector.removeAllGoals(goal -> goal instanceof TemptGoal);
        goalSelector.addGoal(3, new TemptGoal(this, 1.25, this::isFood, false));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(StellariaBiomeBlocks.NEBULA_FERN_ITEM.get());
    }

    @Nullable
    @Override
    public Cow getBreedOffspring(ServerLevel level, AgeableMob other) {
        return StellariaCreatures.COMET_COW.get().create(level);
    }

    /** La traite passe avant celle de la vache vanilla : un seau sur un adulte devient un seau de lait d'etoile (un seul seau d'une pile). */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.BUCKET) && !isBaby()) {
            player.playSound(SoundEvents.COW_MILK, 1.0F, 1.0F);
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, StellariaCreatures.STAR_MILK_BUCKET.get().getDefaultInstance()));
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }
}
