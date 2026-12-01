package fr.piko.tool;

import fr.piko.addon.AddonCalls;
import fr.piko.api.infusion.InfusionCombo;
import fr.piko.api.infusion.InfusionEffect;
import fr.piko.api.infusion.InfusionType;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import fr.piko.Piko;
import fr.piko.registry.PikoItems;
import java.util.Iterator;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Effets des impregnations qui ne passent pas par des enchantements : Autofonte (et Forge d'etoiles, et l'XP de la cuisson),
 * Tresor stellaire, Aimant (en dernier : il ramasse le resultat final), Hypervitesse, Coupe-Monde. La casse en chaine (Abatteur, Filon,
 * Eboulement) est dans {@link ChainMining}. Tous lisent les impregnations qui jouent ({@link Devouring#effective}) : un objet devore n'en
 * fait jouer aucune, celles des addons comprises.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class InfusionEffects {
    private InfusionEffects() {}

    /**
     * Les rappels des impregnations connues de l'objet, dans son ordre, puis ceux des combinaisons actives (registres de l'API). Celles
     * de Piko n'en ont pas : leurs effets sont ecrits ci-dessous et dans les objets. Un rappel qui leve est journalise une fois
     * ({@code what} nomme le rappel) et n'empeche pas les suivants.
     */
    public static void each(Infusions infusions, String what, Consumer<InfusionEffect> action) {
        if (infusions.size() == 0) {
            return;
        }
        for (Holder<InfusionType> type : infusions.known()) {
            InfusionEffect effect = type.value().effect();
            if (effect != InfusionEffect.NONE) {
                AddonCalls.run(effect, what, () -> action.accept(effect));
            }
        }
        for (Holder<InfusionCombo> combo : infusions.activeCombos()) {
            InfusionEffect effect = combo.value().effect();
            if (effect != InfusionEffect.NONE) {
                AddonCalls.run(effect, what, () -> action.accept(effect));
            }
        }
    }

    @SubscribeEvent
    public static void onDrops(BlockDropsEvent event) {
        ItemStack tool = event.getTool();
        if (!(tool.getItem() instanceof PikoToolItem)) {
            return;
        }
        Infusions infusions = Devouring.effective(tool);
        each(infusions, "onDrops", effect -> effect.onDrops(event, tool));
        ServerLevel level = event.getLevel();
        if (infusions.has(Infusion.AUTOSMELT)) {
            boolean ore = event.getState().is(Tags.Blocks.ORES);
            // l'XP qu'aurait donnee le four, objet par objet : seulement ce qui est cuit, pas les lingots du bonus de la Forge d'etoiles
            float experience = 0;
            for (ItemEntity drop : event.getDrops()) {
                ItemStack stack = drop.getItem();
                Optional<RecipeHolder<SmeltingRecipe>> recipe = level.getRecipeManager()
                        .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level);
                if (recipe.isEmpty()) {
                    continue;
                }
                ItemStack cooked = recipe.get().value().getResultItem(level.registryAccess()).copy();
                int count = cooked.getCount() * stack.getCount();
                cooked.setCount(ore && infusions.active(Combo.STAR_FORGE) ? starForge(count, level.random.nextBoolean()) : count);
                drop.setItem(cooked);
                experience += stack.getCount() * recipe.get().value().getExperience();
            }
            // en orbes, en plus de celle du bloc (un minerai de diamant garde la sienne) : meme avec l'Aimant, elles viennent seules au joueur
            int orbs = smeltingExperience(experience, level.random.nextFloat());
            if (orbs > 0) {
                event.setDroppedExperience(event.getDroppedExperience() + orbs);
            }
        }
        if (infusions.active(Combo.STAR_TREASURE) && event.getState().is(BlockTags.BASE_STONE_OVERWORLD) && level.random.nextFloat() < 0.01f) {
            var pos = event.getPos();
            event.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(PikoItems.NEBULA_CRYSTAL.get())));
        }
        if (infusions.has(Infusion.MAGNET) && event.getBreaker() instanceof Player player) {
            for (Iterator<ItemEntity> it = event.getDrops().iterator(); it.hasNext(); ) {
                ItemEntity drop = it.next();
                ItemStack stack = drop.getItem().copy();
                player.getInventory().add(stack);
                if (stack.isEmpty()) {
                    it.remove();
                } else {
                    drop.setItem(stack);
                }
            }
        }
    }

    /**
     * Forge d'etoiles : une fois et demie ce que l'Autofonte tire d'un minerai, le demi-lingot de reste une fois sur deux.
     * Au double, avec Fortune III, la pioche rendait plus de lingots que l'injecteur chimique, sans machine ni energie.
     */
    static int starForge(int smelted, boolean roundUp) {
        return smelted + smelted / 2 + (smelted % 2 == 1 && roundUp ? 1 : 0);
    }

    /**
     * L'XP d'une cuisson, arrondie comme au four ({@code AbstractFurnaceBlockEntity.createExperience}) : la partie entiere, plus 1 avec la
     * probabilite de la partie decimale. {@code roll} est un tirage dans [0, 1) : 9 fers bruts (6,3 points) donnent 6, ou 7 trois fois sur dix.
     */
    static int smeltingExperience(float experience, float roll) {
        int whole = Mth.floor(experience);
        float fraction = Mth.frac(experience);
        return whole + (fraction > 0 && roll < fraction ? 1 : 0);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        ItemStack tool = event.getEntity().getMainHandItem();
        if (!(tool.getItem() instanceof PikoToolItem)) {
            return;
        }
        Infusions infusions = Devouring.effective(tool);
        each(infusions, "breakSpeed", effect -> effect.breakSpeed(event, tool));
        if (infusions.active(Combo.HYPERSPEED)
                && PikoToolItem.energy(tool) >= Infusion.OVERCHARGE_COST) {
            event.setNewSpeed(event.getNewSpeed() * 3);
        }
    }

    /**
     * Coupe-Monde : un modificateur de degats calcule a chaque lecture des attributs de l'epee (il suit son palier). Il s'ajoute a Tranchant
     * (decision du 23 novembre 2026). Le composant d'attributs de l'outil, lui, ne change pas : retirer l'impregnation ou revenir a un jar
     * d'avant ne laisse rien derriere.
     * <p>
     * Devore ({@link Devouring}), l'objet perd ici ce que ses impregnations ecrivent dans son composant d'attributs (la portee de l'Allonge et
     * du Bras long, la vitesse de l'Elan) : le composant garde ces statistiques ecrites, elles reviennent a la fin de la marque. Ni Coupe-Monde
     * ni les attributs d'addon ne s'ajoutent.
     */
    @SubscribeEvent
    public static void onAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof UpgradableGear)) {
            return;
        }
        if (Devouring.isDevoured(stack)) {
            event.removeModifier(Attributes.BLOCK_INTERACTION_RANGE, ToolStats.REACH_ID);
            event.removeModifier(Attributes.MOVEMENT_SPEED, fr.piko.armor.StellarArmorStats.STRIDE_ID);
        }
        Infusions infusions = Devouring.effective(stack);
        each(infusions, "attributes", effect -> effect.attributes(event));
        if (!(stack.getItem() instanceof PikoToolItem tool) || !infusions.has(Infusion.WORLD_CLEAVER)) {
            return;
        }
        ToolTier tier = ToolStats.tier(stack);
        // le poing (1) compte, comme dans les degats affiches par l'infobulle
        float bonus = worldCleaverBonus(1 + ToolStats.attackDamage(tool.kind(), tier));
        if (bonus > 0) {
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(ToolStats.WORLD_CLEAVER_ID, bonus, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
    }

    /**
     * Degats en plus de Coupe-Monde : 25 % des degats de l'epee (poing compris), en plus de Tranchant : une epee en abyssium (50) gagne 12,5,
     * et 15,5 avec Tranchant V (qui donne 3 de son cote).
     */
    static float worldCleaverBonus(float swordDamage) {
        return Math.max(0f, swordDamage * Infusion.WORLD_CLEAVER_BONUS);
    }
}
