package fr.pikofarm.machine.fabricator;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.ProcessingLogic;
import fr.piko.api.menu.GuiValueType;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.ModuleEffects;
import fr.pikofarm.logic.SynthesisMath;
import fr.pikofarm.machine.chamber.ChamberStructure;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.chamber.ShellMachineBlockEntity;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmTags;
import fr.pikofarm.research.ResearchTree;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le fabricateur Piko : le cube de la chambre de fusion, mais de vingt coeurs stellaires (palier ultime exige). Il fait ce que le
 * synthetiseur ne fait pas, le rang IV, en deux marches au choix des fioles modeles (jamais consommees) :
 * <ul>
 *   <li>une seule fiole de rang IV : la synthese, qui prend la matiere de la definition et un usage de son catalyseur et donne le
 *   materiau (un de plus tous les N cycles si la definition a {@code bonus_every}) ;</li>
 *   <li>les fioles d'alliage quantique, de netherite et de cristal synthetique, plus un flacon : l'ADN de Pikoium, a la qualite de la
 *   plus basse des trois (spec 9.3).</li>
 * </ul>
 * Il faut la Technologie Piko sur le reseau. Il touche son reseau et prend son energie par toute sa coque ; defait, il met son cycle en
 * pause, progression gardee. Il ne rate jamais : il n'a pas de case de dechets.
 */
public class PikoFabricatorBlockEntity extends ShellMachineBlockEntity {
    public static final int VIAL_0 = 0;
    public static final int VIAL_1 = 1;
    public static final int VIAL_2 = 2;
    public static final int MATTER = 3;
    public static final int CATALYST = 4;
    public static final int BOTTLE = 5;
    public static final int OUTPUT = 6;
    public static final int SLOTS = 7;

    /** 400 000 FE de reserve ; l'entree en prend deux fois l'energie d'un tick de travail. */
    public static final int CAPACITY = 400_000;
    public static final int ENERGY_PER_TICK = 50_000;
    public static final int SYNTHESIS_TICKS = 400;
    /** 1 000 000 FE en 20 ticks pour l'ADN de Pikoium (spec 9.3). */
    public static final int PIKOIUM_TICKS = 20;
    public static final ResourceLocation PIKOIUM = PikoFarm.id("pikoium");
    /** Les trois ressources de l'ADN de Pikoium, dans n'importe quel ordre. */
    public static final Set<ResourceLocation> PIKOIUM_PARTS = Set.of(PikoFarm.id("quantum_alloy"), PikoFarm.id("netherite"),
            PikoFarm.id("synthetic_crystal"));
    public static final int RANK = 4;

    public static final int STATE_IDLE = 0;
    public static final int STATE_WORKING = 1;
    public static final int STATE_UNFORMED = 2;
    /** Des fioles, mais ni une seule de rang IV, ni les trois du Pikoium. */
    public static final int STATE_NO_RECIPE = 3;
    public static final int STATE_RESEARCH = 4;
    public static final int STATE_NO_MATTER = 5;
    public static final int STATE_NO_CATALYST = 6;
    public static final int STATE_NO_BOTTLE = 7;
    public static final int STATE_OUTPUT_FULL = 8;
    public static final int KIND_SYNTHESIS = 1;
    public static final int KIND_PIKOIUM = 2;

    private final ProcessingLogic logic = new ProcessingLogic();
    private int state;
    private int kind;
    private int maxProgress;
    private int cost;
    private int catalystId;
    private int matterNeeded;
    /** Les syntheses finies, pour le bonus des definitions ({@code bonus_every}). */
    private int cycles;
    /** Le travail du cycle entame (la ressource synthetisee, ou le Pikoium), sauvegarde : un autre travail recommence le cycle. */
    @Nullable
    private String working;
    /** Cote client : la progression et la duree lues a la derniere mise a jour, pour la sphere. */
    private int shownProgress;
    private int shownMaxProgress;
    private long shownAt;

    /** Ce que demandent les fioles : la marche, sa cle de travail, ce qui sort, et la definition d'une synthese. */
    private record Plan(int kind, String key, ItemStack made, @Nullable ResourceDefinition definition) {}

    public PikoFabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.PIKO_FABRICATOR.get(), pos, state, SLOTS, CAPACITY, 2 * ENERGY_PER_TICK);
    }

    // --- la forme ---

    /** Le cube de la chambre aux vingt coeurs stellaires : un coeur plus faible est nomme (Review Focus 4). */
    @Override
    protected ChamberStructure.Result checkShape(Direction facing) {
        return ChamberStructure.check(level, worldPosition, facing, block -> block instanceof FusionChamberBlock, MachineTier.ULTIMATE);
    }

    /** Le fabricateur n'a qu'un palier : la reserve suit seulement le condensateur ; l'energie au-dela d'une reserve reduite est perdue. */
    @Override
    protected void refreshCapacity() {
        double factor = effects().capacityFactor();
        int capacity = (int) Math.round(CAPACITY * factor);
        int input = (int) Math.round(2.0 * ENERGY_PER_TICK * factor);
        if (capacity != energy.getMaxEnergyStored()) {
            energy.resize(capacity, input);
            setChanged();
        }
    }

    // --- les cases ---

    @Override
    protected boolean isInputSlot(int slot) {
        return slot < OUTPUT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case VIAL_0, VIAL_1, VIAL_2 -> DnaVialItem.dna(stack).isPresent();
            case MATTER -> stack.is(FarmItems.RAW_MATTER.get());
            case CATALYST -> stack.is(FarmTags.Items.CATALYSTS);
            case BOTTLE -> stack.is(Items.GLASS_BOTTLE);
            default -> false;
        };
    }

    public int state() {
        return state;
    }

    /** La progression du cycle en cours, en ticks. */
    public int fabricationProgress() {
        return logic.getProgress();
    }

    // --- le travail ---

    private List<Dna> vials() {
        List<Dna> dna = new ArrayList<>(3);
        for (int slot = VIAL_0; slot <= VIAL_2; slot++) {
            DnaVialItem.dna(items.getStackInSlot(slot)).ifPresent(dna::add);
        }
        return dna;
    }

    /** La marche que demandent ces fioles, ou rien : une seule fiole de rang IV active, ou les trois fioles du Pikoium. */
    @Nullable
    private static Plan plan(List<Dna> dna) {
        if (dna.size() == 1) {
            ResourceLocation resource = dna.get(0).resource();
            ResourceCatalog catalog = ResourceCatalog.get();
            Optional<ResourceDefinition> definition = catalog.definition(resource);
            ItemStack product = catalog.product(resource);
            if (definition.isPresent() && definition.get().rank() == RANK && !product.isEmpty()) {
                return new Plan(KIND_SYNTHESIS, resource.toString(), product, definition.get());
            }
            return null;
        }
        Set<ResourceLocation> resources = new HashSet<>();
        int lowest = Dna.MAX_QUALITY;
        for (Dna d : dna) {
            resources.add(d.resource());
            lowest = Math.min(lowest, d.quality());
        }
        if (dna.size() == 3 && resources.equals(PIKOIUM_PARTS)) {
            return new Plan(KIND_PIKOIUM, PIKOIUM.toString(), DnaVialItem.of(new Dna(PIKOIUM, lowest)), null);
        }
        return null;
    }

    @Override
    protected void work() {
        catalystId = 0;
        cost = 0;
        kind = 0;
        matterNeeded = 0;
        if (!formed()) {
            // defait : le cycle attend, rien n'est pris
            state = STATE_UNFORMED;
            setLit(false);
            return;
        }
        List<Dna> dna = vials();
        if (dna.isEmpty()) {
            state = STATE_IDLE;
            setLit(false);
            return;
        }
        Plan plan = plan(dna);
        if (plan == null) {
            state = STATE_NO_RECIPE;
            setLit(false);
            return;
        }
        kind = plan.kind();
        if (!plan.key().equals(working)) {
            working = plan.key();
            logic.setProgress(0);
        }
        ModuleEffects effects = effects();
        int ticks = kind == KIND_PIKOIUM ? PIKOIUM_TICKS : SYNTHESIS_TICKS;
        maxProgress = Math.max(1, (int) Math.round(ticks / effects.speedFactor()));
        cost = Math.max(1, (int) Math.round(ENERGY_PER_TICK * effects.energyFactor()));
        ItemStack made = made(plan);
        boolean canRun = false;
        if (!research().has(ResearchTree.PIKO_TECHNOLOGY)) {
            state = STATE_RESEARCH;
        } else if (kind == KIND_SYNTHESIS) {
            ResourceDefinition definition = plan.definition();
            Optional<Item> catalyst = BuiltInRegistries.ITEM.getOptional(definition.catalyst());
            catalystId = catalyst.map(i -> BuiltInRegistries.ITEM.getId(i) + 1).orElse(0);
            matterNeeded = definition.matter();
            if (items.getStackInSlot(MATTER).getCount() < definition.matter()) {
                state = STATE_NO_MATTER;
            } else if (catalyst.isEmpty() || !items.getStackInSlot(CATALYST).is(catalyst.get())) {
                state = STATE_NO_CATALYST;
            } else if (!fits(made)) {
                state = STATE_OUTPUT_FULL;
            } else {
                state = STATE_WORKING;
                canRun = true;
            }
        } else if (!items.getStackInSlot(BOTTLE).is(Items.GLASS_BOTTLE)) {
            state = STATE_NO_BOTTLE;
        } else if (!fits(made)) {
            state = STATE_OUTPUT_FULL;
        } else {
            state = STATE_WORKING;
            canRun = true;
        }
        // hors marche, le cycle ne bouge pas : la progression reste (tick() la remettrait a zero)
        ProcessingLogic.TickResult result = canRun ? logic.tick(energy.getEnergyStored(), cost, maxProgress, true)
                : new ProcessingLogic.TickResult(0, false);
        if (result.energyUsed() > 0) {
            energy.forceExtract(result.energyUsed());
            setChanged();
        }
        if (result.completed()) {
            complete(plan, made);
        }
        setLit(result.energyUsed() > 0);
        // la sphere suit la progression : une mise a jour par seconde de travail
        if (level != null && level.getGameTime() % CHECK_TICKS == 0 && state == STATE_WORKING) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Ce que donne le prochain cycle : la fiole de Pikoium, ou le materiau et le bonus de sa definition. */
    private ItemStack made(Plan plan) {
        if (plan.definition() == null) {
            return plan.made().copy();
        }
        int bonus = SynthesisMath.bonus(cycles, 1, plan.definition().bonusEvery().orElse(0));
        return plan.made().copyWithCount(plan.made().getCount() + bonus);
    }

    /** Le produit tient-il dans la sortie ? (vide, ou le meme objet avec la place qu'il faut) */
    private boolean fits(ItemStack made) {
        ItemStack held = items.getStackInSlot(OUTPUT);
        if (held.isEmpty()) {
            return made.getCount() <= made.getMaxStackSize();
        }
        return ItemStack.isSameItemSameComponents(held, made) && held.getCount() + made.getCount() <= held.getMaxStackSize();
    }

    /** Un cycle fini : la synthese prend sa matiere et un usage du catalyseur, le Pikoium un flacon ; le produit sort. */
    private void complete(Plan plan, ItemStack made) {
        if (plan.kind() == KIND_SYNTHESIS) {
            items.extractItem(MATTER, plan.definition().matter(), false);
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
            cycles++;
        } else {
            items.extractItem(BOTTLE, 1, false);
        }
        ItemStack held = items.getStackInSlot(OUTPUT);
        if (held.isEmpty()) {
            items.setStackInSlot(OUTPUT, made);
        } else {
            items.setStackInSlot(OUTPUT, held.copyWithCount(held.getCount() + made.getCount()));
        }
        cycleCompleted();
        // le premier Pikoium : son ADN, ou son lingot
        if (plan.kind() == KIND_PIKOIUM || PIKOIUM.toString().equals(plan.key())) {
            FarmAdvancements.awardNear(level, center(), FarmAdvancements.FIRST_PIKOIUM, null);
        }
        setChanged();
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
        if (value.is(FarmGuiValues.FABRICATOR_STATE.getKey())) {
            return state;
        }
        if (value.is(FarmGuiValues.FABRICATOR_KIND.getKey())) {
            return kind;
        }
        if (value.is(FarmGuiValues.CATALYST.getKey())) {
            return catalystId;
        }
        if (value.is(FarmGuiValues.MATTER.getKey())) {
            return matterNeeded;
        }
        if (value.is(FarmGuiValues.CHAMBER_COST.getKey())) {
            return cost;
        }
        return super.guiValue(value);
    }

    /** Cote client : la progression du cycle, de 0 a 1, estimee depuis la derniere mise a jour (la sphere se charge). */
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
        tag.putInt("cycles", cycles);
        if (working != null) {
            tag.putString("working", working);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logic.setProgress(Math.max(0, tag.getInt("progress")));
        cycles = Math.max(0, tag.getInt("cycles"));
        working = tag.contains("working", Tag.TAG_STRING) ? tag.getString("working") : null;
        // la mise a jour du client : la progression pour la sphere (le defaut, ShellMachineBlockEntity)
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
        return new PikoFabricatorMenu(id, inventory, this);
    }
}
