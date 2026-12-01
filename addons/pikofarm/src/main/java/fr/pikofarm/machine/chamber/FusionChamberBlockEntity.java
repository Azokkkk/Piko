package fr.pikofarm.machine.chamber;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.ProcessingLogic;
import fr.piko.api.menu.GuiValueType;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.ChamberMath;
import fr.pikofarm.logic.ModuleEffects;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmRecipes;
import fr.pikofarm.registry.FarmTags;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * La chambre de fusion : le bloc-entite de son controleur. Il relit la forme du cube toutes les 20 ticks (et au clic
 * droit), garde le premier defaut pour l'ecran et range dans son etat de bloc si la chambre est formee et son palier, celui du coeur le
 * plus faible. Defaite, la chambre garde le palier de sa derniere forme (changer un coeur ne vide pas sa reserve) et met son cycle en
 * pause, progression gardee. Formee, elle fusionne les ADN de ses fioles modeles (jamais consommees) : un flacon et un usage du
 * catalyseur par fiole produite. Elle touche son reseau par toute sa coque ; sa reserve et sa puissance suivent {@link ChamberMath}.
 * Apres les fusions elle cherche les mutations : une chance de reussir, des modules dans ses baies ; un rate sort une matiere
 * instable dans la case des dechets. Une mutation reussie s'inscrit sur le disque du reseau et s'apprend aux joueurs proches.
 */
public class FusionChamberBlockEntity extends ShellMachineBlockEntity {
    public static final int VIAL_0 = 0;
    public static final int VIAL_1 = 1;
    public static final int VIAL_2 = 2;
    public static final int BOTTLE = 3;
    public static final int CATALYST = 4;
    public static final int OUTPUT = 5;
    public static final int WASTE = 6;
    public static final int SLOTS = 7;

    public static final int STATE_IDLE = 0;
    public static final int STATE_WORKING = 1;
    public static final int STATE_UNFORMED = 2;
    public static final int STATE_NO_RECIPE = 3;
    /** Les fioles d'une fusion, mais l'une sous sa qualite minimale (Review Focus 4). */
    public static final int STATE_QUALITY = 4;
    public static final int STATE_RESEARCH = 5;
    /** L'energie de la recette depasse la puissance des coeurs. */
    public static final int STATE_POWER = 6;
    public static final int STATE_NO_BOTTLE = 7;
    public static final int STATE_NO_CATALYST = 8;
    public static final int STATE_OUTPUT_FULL = 9;
    /** Une mutation peut rater : elle ne demarre pas tant que la case des dechets est pleine. */
    public static final int STATE_WASTE_FULL = 10;
    /** Il manque des modules dans les baies de la chambre (le diamant synthetique demande 2 modules de pression). */
    public static final int STATE_MODULE = 11;
    /** Les joueurs a cette distance du centre apprennent une mutation reussie. */
    public static final int TEACH_RANGE = 16;
    public static final int KIND_FUSION = 1;
    public static final int KIND_MUTATION = 2;

    private final ProcessingLogic logic = new ProcessingLogic();
    @Nullable
    private RandomSource random;
    private int kind;
    private int chance = 100;
    private ModuleKind lacking = ModuleKind.NONE;
    private int lackingNeed;
    private int lackingHave;
    private int state;
    private int maxProgress;
    private int cost;
    private int catalystId;
    /** La recette du cycle entame, sauvegardee : une autre recette recommence le cycle. */
    @Nullable
    private ResourceLocation working;
    /** Cote client : la progression et la duree lues a la derniere mise a jour, pour les helices. */
    private int shownProgress;
    private int shownMaxProgress;
    private long shownAt;

    public FusionChamberBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.FUSION_CHAMBER.get(), pos, state, SLOTS, ChamberMath.capacity(MachineTier.BASE),
                2 * ChamberMath.maxPower(MachineTier.BASE));
    }

    // --- la forme ---

    /** Le cube de la chambre : controleurs de chambre ou de fabricateur, coeurs de tout palier. */
    @Override
    protected ChamberStructure.Result checkShape(Direction facing) {
        return ChamberStructure.check(level, worldPosition, facing);
    }

    @Override
    protected void onFormed() {
        FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.CHAMBER_FORMED, null);
    }

    /** La reserve et l'entree suivent le palier de la chambre (ChamberMath) et le condensateur ; l'energie au-dela d'une reserve reduite est perdue. */
    @Override
    protected void refreshCapacity() {
        double factor = effects().capacityFactor();
        int capacity = (int) Math.round(ChamberMath.capacity(tier()) * factor);
        int input = (int) Math.round(2.0 * ChamberMath.maxPower(tier()) * factor);
        if (capacity != energy.getMaxEnergyStored()) {
            energy.resize(capacity, input);
            setChanged();
        }
    }

    /** Le hasard des mutations : celui du monde, ou un hasard choisi (tests). */
    public void useRandom(RandomSource random) {
        this.random = random;
    }

    // --- les cases ---

    @Override
    protected boolean isInputSlot(int slot) {
        return slot < OUTPUT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT || slot == WASTE;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case VIAL_0, VIAL_1, VIAL_2 -> DnaVialItem.dna(stack).isPresent();
            case BOTTLE -> stack.is(Items.GLASS_BOTTLE);
            case CATALYST -> stack.is(FarmTags.Items.CATALYSTS);
            default -> false;
        };
    }

    public int state() {
        return state;
    }

    /** La progression du cycle en cours, en ticks. */
    public int fusionProgress() {
        return logic.getProgress();
    }

    // --- le travail ---

    private ChamberInput input() {
        return new ChamberInput(List.of(items.getStackInSlot(VIAL_0), items.getStackInSlot(VIAL_1), items.getStackInSlot(VIAL_2)));
    }

    /**
     * La recette active qui prend exactement ces fioles, fusions d'abord, puis mutations ; sinon une qui prendrait leurs ressources a une
     * autre qualite (pour l'ecran).
     */
    private Optional<RecipeHolder<? extends ChamberRecipe>> find(List<Dna> dna, boolean ignoreQuality) {
        if (level == null) {
            return Optional.empty();
        }
        List<RecipeHolder<? extends ChamberRecipe>> all = new ArrayList<>(level.getRecipeManager().getAllRecipesFor(FarmRecipes.DNA_FUSION_TYPE.get()));
        all.addAll(level.getRecipeManager().getAllRecipesFor(FarmRecipes.DNA_MUTATION_TYPE.get()));
        for (RecipeHolder<? extends ChamberRecipe> holder : all) {
            ChamberRecipe recipe = holder.value();
            if (recipe.active() && (ignoreQuality ? recipe.sameResources(dna) : recipe.matches(dna))) {
                return Optional.of(holder);
            }
        }
        return Optional.empty();
    }

    @Override
    protected void work() {
        List<Dna> dna = input().dna();
        catalystId = 0;
        cost = 0;
        kind = 0;
        chance = 100;
        lacking = ModuleKind.NONE;
        if (!formed()) {
            // defaite : le cycle attend, rien n'est pris
            state = STATE_UNFORMED;
            setLit(false);
            return;
        }
        if (dna.isEmpty()) {
            state = STATE_IDLE;
            setLit(false);
            return;
        }
        Optional<RecipeHolder<? extends ChamberRecipe>> found = find(dna, false);
        if (found.isEmpty()) {
            state = find(dna, true).isPresent() ? STATE_QUALITY : STATE_NO_RECIPE;
            setLit(false);
            return;
        }
        ChamberRecipe recipe = found.get().value();
        kind = recipe instanceof DnaMutationRecipe ? KIND_MUTATION : KIND_FUSION;
        if (!found.get().id().equals(working)) {
            working = found.get().id();
            logic.setProgress(0);
        }
        ModuleEffects effects = effects();
        maxProgress = Math.max(1, (int) Math.round(recipe.ticks() / effects.speedFactor()));
        cost = Math.max(1, (int) Math.round(recipe.energy() * effects.energyFactor()));
        Optional<Item> catalyst = recipe.catalyst().flatMap(BuiltInRegistries.ITEM::getOptional);
        catalystId = catalyst.map(i -> BuiltInRegistries.ITEM.getId(i) + 1).orElse(0);
        // le risque de rater : 0 pour une fusion ; les modules de stabilite le baissent
        double risk = recipe.chance() >= 1 ? 0 : ChamberMath.mutationFailure(recipe.chance(), moduleCount(ModuleKind.STABILITY));
        chance = (int) Math.round((1 - risk) * 100);
        for (ModuleKind module : ModuleKind.MODULES) {
            int need = recipe.modules().getOrDefault(module, 0);
            int have = need > 0 ? moduleCount(module) : 0;
            if (have < need) {
                lacking = module;
                lackingNeed = need;
                lackingHave = have;
                break;
            }
        }
        boolean canRun = false;
        if (!research().has(recipe.research())) {
            state = STATE_RESEARCH;
        } else if (lacking != ModuleKind.NONE) {
            state = STATE_MODULE;
        } else if (cost > ChamberMath.maxPower(tier())) {
            state = STATE_POWER;
        } else if (!items.getStackInSlot(BOTTLE).is(Items.GLASS_BOTTLE)) {
            state = STATE_NO_BOTTLE;
        } else if (recipe.catalyst().isPresent() && (catalyst.isEmpty() || !items.getStackInSlot(CATALYST).is(catalyst.get()))) {
            state = STATE_NO_CATALYST;
        } else if (!fits(OUTPUT, recipe.resultDna(dna))) {
            state = STATE_OUTPUT_FULL;
        } else if (risk > 0 && !items.getStackInSlot(WASTE).isEmpty()) {
            state = STATE_WASTE_FULL;
        } else {
            state = STATE_WORKING;
            canRun = true;
        }
        ProcessingLogic.TickResult result = canRun ? logic.tick(energy.getEnergyStored(), cost, maxProgress, true)
                : new ProcessingLogic.TickResult(0, false);
        if (result.energyUsed() > 0) {
            energy.forceExtract(result.energyUsed());
            setChanged();
        }
        if (result.completed()) {
            complete(found.get(), dna, risk);
        }
        setLit(result.energyUsed() > 0);
        // les helices suivent la progression : une mise a jour par seconde de travail
        if (level != null && level.getGameTime() % CHECK_TICKS == 0 && state == STATE_WORKING) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** La fiole produite tient-elle dans sa case ? (une fiole ne s'empile pas : la case doit etre vide, ou de la meme fiole non pleine) */
    private boolean fits(int slot, Dna made) {
        ItemStack held = items.getStackInSlot(slot);
        ItemStack vial = DnaVialItem.of(made);
        return held.isEmpty() || ItemStack.isSameItemSameComponents(held, vial) && held.getCount() < held.getMaxStackSize();
    }

    /** Un cycle fini : un flacon et un usage du catalyseur ; une fiole produite, ou (mutation ratee) une matiere instable. */
    private void complete(RecipeHolder<? extends ChamberRecipe> holder, List<Dna> dna, double risk) {
        ChamberRecipe recipe = holder.value();
        items.extractItem(BOTTLE, 1, false);
        if (recipe.catalyst().isPresent()) {
            ItemStack catalyst = items.getStackInSlot(CATALYST).copy();
            if (catalyst.isDamageableItem()) {
                catalyst.setDamageValue(catalyst.getDamageValue() + 1);
                if (catalyst.getDamageValue() >= catalyst.getMaxDamage()) {
                    catalyst = ItemStack.EMPTY;
                }
            } else {
                catalyst.shrink(1);
            }
            items.setStackInSlot(CATALYST, catalyst);
        }
        RandomSource dice = random != null ? random : level.random;
        if (risk > 0 && dice.nextDouble() < risk) {
            // le rate : la matiere instable va dans la case des dechets, vide au demarrage
            items.setStackInSlot(WASTE, new ItemStack(FarmItems.UNSTABLE_MATTER.get()));
        } else {
            ItemStack made = DnaVialItem.of(recipe.resultDna(dna));
            ItemStack held = items.getStackInSlot(OUTPUT);
            if (held.isEmpty()) {
                items.setStackInSlot(OUTPUT, made);
            } else {
                held.grow(1);
                items.setStackInSlot(OUTPUT, held);
            }
            if (recipe instanceof DnaMutationRecipe) {
                discovered(holder);
                FarmAdvancements.awardNear(level, center(), FarmAdvancements.FIRST_MUTATION, null);
            } else {
                FarmAdvancements.awardNear(level, center(), FarmAdvancements.FIRST_FUSION, null);
            }
        }
        cycleCompleted();
        setChanged();
    }

    /** Une mutation reussie : notee sur le disque du reseau, apprise aux joueurs a 16 blocs du centre. */
    private void discovered(RecipeHolder<?> holder) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        FarmNetwork.recordMutation(level, networkReach(), holder.id());
        teach(holder, center(), server.players());
    }

    /** Donne la recette aux joueurs a {@link #TEACH_RANGE} blocs de la place ; rend combien l'ont apprise (ceux qui la savaient deja non). */
    public static int teach(RecipeHolder<?> recipe, BlockPos at, Collection<? extends ServerPlayer> players) {
        Vec3 center = Vec3.atCenterOf(at);
        int taught = 0;
        for (ServerPlayer player : players) {
            try {
                if (player.distanceToSqr(center) <= TEACH_RANGE * TEACH_RANGE && player.awardRecipes(List.of(recipe)) > 0) {
                    taught++;
                }
            } catch (RuntimeException e) {
                PikoFarm.LOGGER.debug("PikoFarm : mutation non apprise a {}", player.getGameProfile().getName(), e);
            }
        }
        return taught;
    }

    /** Un joueur qui ouvre la chambre recoit les mutations deja notees sur le disque de son reseau. */
    private void teachDisk(ServerPlayer player) {
        if (level == null) {
            return;
        }
        List<RecipeHolder<?>> known = new ArrayList<>();
        for (ResourceLocation id : FarmNetwork.research(level, networkReach()).mutations()) {
            level.getRecipeManager().byKey(id).ifPresent(known::add);
        }
        if (!known.isEmpty()) {
            try {
                player.awardRecipes(known);
            } catch (RuntimeException e) {
                PikoFarm.LOGGER.debug("PikoFarm : mutations du disque non apprises a {}", player.getGameProfile().getName(), e);
            }
        }
    }

    // --- l'ecran ---

    @Override
    protected int progress() {
        return logic.getProgress();
    }

    @Override
    protected int maxProgress() {
        return maxProgress;
    }

    @Override
    protected int energyPerTick() {
        return state == STATE_WORKING ? cost : 0;
    }

    @Override
    public int guiValue(Holder<GuiValueType> value) {
        if (value.is(FarmGuiValues.CHAMBER_STATE.getKey())) {
            return state;
        }
        if (value.is(FarmGuiValues.CATALYST.getKey())) {
            return catalystId;
        }
        if (value.is(FarmGuiValues.CHAMBER_POWER.getKey())) {
            return ChamberMath.maxPower(tier());
        }
        if (value.is(FarmGuiValues.CHAMBER_COST.getKey())) {
            return cost;
        }
        if (value.is(FarmGuiValues.CHAMBER_KIND.getKey())) {
            return kind;
        }
        if (value.is(FarmGuiValues.CHAMBER_CHANCE.getKey())) {
            return chance;
        }
        if (value.is(FarmGuiValues.CHAMBER_MODULE.getKey())) {
            return lacking.ordinal();
        }
        if (value.is(FarmGuiValues.CHAMBER_MODULE_NEED.getKey())) {
            return lackingNeed;
        }
        if (value.is(FarmGuiValues.CHAMBER_MODULE_HAVE.getKey())) {
            return lackingHave;
        }
        return super.guiValue(value);
    }

    /** Cote client : la progression du cycle, de 0 a 1, estimee depuis la derniere mise a jour (les helices se rejoignent). */
    public float shownFraction(float partialTick) {
        if (shownMaxProgress <= 0 || level == null) {
            return 0;
        }
        float elapsed = getBlockState().getOptionalValue(FusionChamberBlock.LIT).orElse(false)
                ? Math.max(0, level.getGameTime() - shownAt) + partialTick : 0;
        return Math.min(1, (shownProgress + elapsed) / shownMaxProgress);
    }

    // --- la sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("progress", logic.getProgress());
        if (working != null) {
            tag.putString("working", working.toString());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logic.setProgress(Math.max(0, tag.getInt("progress")));
        working = tag.contains("working", Tag.TAG_STRING) ? ResourceLocation.tryParse(tag.getString("working")) : null;
        // la mise a jour du client : la progression pour les helices (le defaut, ShellMachineBlockEntity)
        if (tag.contains("shown_progress", Tag.TAG_INT)) {
            shownProgress = tag.getInt("shown_progress");
            shownMaxProgress = tag.getInt("shown_max");
            shownAt = level != null ? level.getGameTime() : 0;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("shown_progress", logic.getProgress());
        tag.putInt("shown_max", maxProgress);
        return tag;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        if (player instanceof ServerPlayer server) {
            teachDisk(server);
        }
        return new FusionChamberMenu(id, inventory, this);
    }
}
