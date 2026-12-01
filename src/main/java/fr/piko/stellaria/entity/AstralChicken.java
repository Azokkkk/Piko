package fr.piko.stellaria.entity;

import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaCreatures;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Poule astrale : la poule de Stellaria, une crete et une queue lumineuses. Elle pond au rythme de la poule, mais des oeufs d'etoile
 * (tout oeuf vanilla qu'elle lacherait est remplace) ; elle suit et se reproduit avec le petale-soleil (jamais avec les graines) et ses
 * petits sont des poules astrales.
 */
public class AstralChicken extends Chicken {
    public AstralChicken(EntityType<? extends Chicken> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // La poule vanilla suit les graines : celle-ci ne suit que le petale-soleil
        goalSelector.removeAllGoals(goal -> goal instanceof TemptGoal);
        goalSelector.addGoal(3, new TemptGoal(this, 1.0, this::isFood, false));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(StellariaBiomeBlocks.SUNPETAL_ITEM.get());
    }

    @Override
    public Chicken getBreedOffspring(ServerLevel level, AgeableMob other) {
        return StellariaCreatures.ASTRAL_CHICKEN.get().create(level);
    }

    /** La ponte vanilla passe par ici : l'oeuf devient un oeuf d'etoile (meme nombre). */
    @Nullable
    @Override
    public ItemEntity spawnAtLocation(ItemStack stack, float offsetY) {
        if (stack.is(Items.EGG)) {
            stack = new ItemStack(StellariaCreatures.STAR_EGG.get(), stack.getCount());
        }
        return super.spawnAtLocation(stack, offsetY);
    }
}
