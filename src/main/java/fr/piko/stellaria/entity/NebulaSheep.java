package fr.piko.stellaria.entity;

import fr.piko.Piko;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.StellariaCreatures;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Mouton nebuleux : un mouton de Stellaria. Sa laine est a lui (jamais teinte), il la rend en cinq teintes de nebuleuse quand on le
 * tond (a la main comme au distributeur), broute l'herbe des iles sans l'abimer, et ne se reproduit qu'avec les siens, aux lunebaies.
 */
public class NebulaSheep extends Sheep {
    /** Les laines qu'un mouton nebuleux donne, tirees au hasard une par une. */
    public static final List<Item> WOOLS = List.of(Items.PINK_WOOL, Items.MAGENTA_WOOL, Items.PURPLE_WOOL, Items.LIGHT_BLUE_WOOL, Items.CYAN_WOOL);
    /** Butin avec sa laine : la table du type ne donne que la viande (mouton tondu), comme pour les moutons vanilla. */
    public static final ResourceKey<LootTable> FLEECE_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Piko.id("entities/nebula_sheep_fleece"));

    public NebulaSheep(EntityType<? extends Sheep> type, Level level) {
        super(type, level);
    }

    /** L'herbe vanilla et les quatre herbes de Stellaria : les seules que le mouton broute. */
    public static boolean canGrazeOn(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(PikoBlocks.STELLAR_GRASS.get()) || state.is(StellariaBiomeBlocks.MOONLIT_GRASS.get())
                || state.is(StellariaBiomeBlocks.NEBULA_GRASS.get()) || state.is(StellariaBiomeBlocks.SUNLIT_GRASS.get());
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Le brout vanilla changerait l'herbe en terre et les moutons ne suivent que les lunebaies
        goalSelector.removeAllGoals(goal -> goal instanceof EatBlockGoal || goal instanceof TemptGoal);
        goalSelector.addGoal(3, new TemptGoal(this, 1.1, stack -> stack.is(StellariaBiomeBlocks.MOONBERRIES.get()), false));
        goalSelector.addGoal(5, new GrazeGoal(this));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(StellariaBiomeBlocks.MOONBERRIES.get());
    }

    @Nullable
    @Override
    public Sheep getBreedOffspring(ServerLevel level, AgeableMob other) {
        return StellariaCreatures.NEBULA_SHEEP.get().create(level);
    }

    /** Le colorant ne fait rien (la laine garde ses teintes) et reste dans la main : on consomme le clic avant qu'il l'atteigne. */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).getItem() instanceof DyeItem) {
            return InteractionResult.CONSUME;
        }
        return super.mobInteract(player, hand);
    }

    /**
     * Le chemin commun de la tonte : les ciseaux du joueur (IShearable#onSheared) et ceux du distributeur passent par la, qui capture les
     * objets lances par {@code spawnAtLocation}. 1 a 3 laines, chacune tiree dans {@link #WOOLS}.
     */
    @Override
    public void shear(SoundSource category) {
        level().playSound(null, this, SoundEvents.SHEEP_SHEAR, category, 1.0F, 1.0F);
        setSheared(true);
        int count = 1 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            var drop = spawnAtLocation(WOOLS.get(random.nextInt(WOOLS.size())), 1);
            if (drop != null) {
                drop.setDeltaMovement(drop.getDeltaMovement().add((random.nextFloat() - random.nextFloat()) * 0.1F, random.nextFloat() * 0.05F,
                        (random.nextFloat() - random.nextFloat()) * 0.1F));
            }
        }
    }

    @Override
    public ResourceKey<LootTable> getDefaultLootTable() {
        return isSheared() ? getType().getDefaultLootTable() : FLEECE_LOOT;
    }

    /** Pas de couleur au hasard : la laine ne change jamais. */
    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                        @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        setColor(DyeColor.WHITE);
        return data;
    }

    /**
     * Brouter sans abimer : la meme cadence que le goal vanilla et le meme signal (evenement 10) pour la tete qui se baisse, mais le
     * bloc reste ce qu'il est (les iles ne perdent jamais leur herbe) ; {@code ate()} fait repousser la laine.
     */
    public static class GrazeGoal extends Goal {
        private static final int EAT_ANIMATION_TICKS = 40;
        private final NebulaSheep sheep;
        private int eatAnimationTick;

        public GrazeGoal(NebulaSheep sheep) {
            this.sheep = sheep;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        /** Le mouton se tient sur une herbe qu'il broute. */
        public boolean canGraze() {
            BlockPos below = sheep.blockPosition().below();
            return canGrazeOn(sheep.level().getBlockState(below));
        }

        @Override
        public boolean canUse() {
            return sheep.getRandom().nextInt(sheep.isBaby() ? 50 : 1000) == 0 && canGraze();
        }

        @Override
        public void start() {
            eatAnimationTick = adjustedTickDelay(EAT_ANIMATION_TICKS);
            sheep.level().broadcastEntityEvent(sheep, (byte) 10);
            sheep.getNavigation().stop();
        }

        @Override
        public void stop() {
            eatAnimationTick = 0;
        }

        @Override
        public boolean canContinueToUse() {
            return eatAnimationTick > 0;
        }

        @Override
        public void tick() {
            eatAnimationTick = Math.max(0, eatAnimationTick - 1);
            if (eatAnimationTick == adjustedTickDelay(4) && canGraze()) {
                sheep.ate();
            }
        }
    }
}
