package fr.piko.tool;

import fr.piko.registry.PikoTags;
import java.util.function.Supplier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Niveaux des outils Piko. On commence en stellarite a l'etabli ;
 * l'autel d'impregnation fait monter d'un niveau avec 432 mB du metal suivant, ou 3 de ses lingots. L'armure stellaire suit les memes niveaux.
 * Les objets rangent l'identifiant du palier (key(), voir fr.piko.api.tool.PikoToolTiers) ; l'ordre de cette liste sert au palier suivant,
 * aux tableaux de l'armure et au rendu, et doit rester celui de PikoToolTiers.LEGACY_ORDER.
 */
public enum ToolTier {
    STELLARITE("stellarite", 900, 7f, 2.5f, BlockTags.INCORRECT_FOR_IRON_TOOL, 1, 0xFF9F8CF0),
    STELLAR_STEEL("stellar_steel", 1600, 8f, 3f, BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 2, 0xFFB0A4E8),
    NEBULITE("nebulite", 2200, 10f, 3.5f, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 3, 0xFFE86FFF),
    ORICHALCUM("orichalcum", 3000, 11f, 4f, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 3, 0xFFFFB347),
    ASTRALIUM("astralium", 5000, 14f, 5f, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 4, 0xFFE8F8FF),
    // Paliers de boss : etiquettes de blocs mal minables propres a Piko (piko:incorrect_for_*_tool), vides tant qu'aucun bloc n'est reserve
    ARDENT_CELESTIUM("ardent_celestium", 6500, 16f, 6f, PikoTags.Blocks.INCORRECT_FOR_ARDENT_TOOL, 4, 0xFFFF8A5C),
    AURORIUM("aurorium", 8500, 18f, 7f, PikoTags.Blocks.INCORRECT_FOR_AURORIUM_TOOL, 5, 0xFF6CFFB8),
    // Palier 8 : il reprend l'etiquette de l'aurorium (vide), donc il recolte tout ce que mine un outil Piko ; son rang 7 se range tel quel dans les objets
    ABYSSIUM("abyssium", 11000, 20f, 8f, PikoTags.Blocks.INCORRECT_FOR_AURORIUM_TOOL, 5, 0xFF5B3FD8);

    /** Les griffes du PikoCat s'arretent a l'astralium : leur niveau est range sur 3 bits (PikoCatUpgrades.MAX_CLAWS = 5). */
    public static final int CLAW_TIERS = 5;

    private final String id;
    private final int durability;
    private final float speed;
    private final float attackBonus;
    private final TagKey<Block> incorrectBlocks;
    private final int infusionSlots;
    private final int color;

    ToolTier(String id, int durability, float speed, float attackBonus, TagKey<Block> incorrectBlocks, int infusionSlots, int color) {
        this.id = id;
        this.durability = durability;
        this.speed = speed;
        this.attackBonus = attackBonus;
        this.incorrectBlocks = incorrectBlocks;
        this.infusionSlots = infusionSlots;
        this.color = color;
    }

    public String id() {
        return id;
    }

    /** L'identifiant sauvegarde dans les objets : piko:<id>. */
    public net.minecraft.resources.ResourceLocation key() {
        return fr.piko.Piko.id(id);
    }

    /** Le palier de cet identifiant, ou null s'il est inconnu. */
    @javax.annotation.Nullable
    public static ToolTier byKey(net.minecraft.resources.ResourceLocation key) {
        for (ToolTier tier : values()) {
            if (tier.key().equals(key)) {
                return tier;
            }
        }
        return null;
    }

    public int durability() {
        return durability;
    }

    public float speed() {
        return speed;
    }

    public float attackBonus() {
        return attackBonus;
    }

    public TagKey<Block> incorrectBlocks() {
        return incorrectBlocks;
    }

    public int infusionSlots() {
        return infusionSlots;
    }

    public int color() {
        return color;
    }

    public String translationKey() {
        return "tool.piko.tier." + id;
    }

    /** Niveau suivant, ou null au sommet. */
    public ToolTier next() {
        return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null;
    }

    /** Lingot qui repare l'outil a l'enclume. */
    public Item repairItem() {
        return REPAIR[ordinal()].get();
    }

    private static final Supplier<Item>[] REPAIR = repairItems();

    @SuppressWarnings("unchecked")
    private static Supplier<Item>[] repairItems() {
        return new Supplier[] {
                () -> fr.piko.registry.PikoItems.STELLARITE_INGOT.get(), () -> fr.piko.registry.PikoItems.STELLAR_STEEL_INGOT.get(),
                () -> fr.piko.registry.PikoItems.NEBULITE_INGOT.get(), () -> fr.piko.registry.PikoItems.ORICHALCUM_INGOT.get(),
                () -> fr.piko.registry.PikoItems.ASTRALIUM_INGOT.get(), () -> fr.piko.registry.PikoItems.ARDENT_CELESTIUM_INGOT.get(),
                () -> fr.piko.registry.PikoItems.AURORIUM_INGOT.get(), () -> fr.piko.registry.PikoItems.ABYSSIUM_INGOT.get()};
    }

    /** Metal en fusion qui fait monter a ce niveau (null pour la stellarite, fabriquee a l'etabli). */
    public fr.piko.fluid.PikoFluid metal() {
        return switch (this) {
            case STELLARITE -> null;
            case STELLAR_STEEL -> fr.piko.fluid.PikoFluid.MOLTEN_STELLAR_STEEL;
            case NEBULITE -> fr.piko.fluid.PikoFluid.MOLTEN_NEBULITE;
            case ORICHALCUM -> fr.piko.fluid.PikoFluid.MOLTEN_ORICHALCUM;
            case ASTRALIUM -> fr.piko.fluid.PikoFluid.MOLTEN_ASTRALIUM;
            case ARDENT_CELESTIUM -> fr.piko.fluid.PikoFluid.MOLTEN_ARDENT_CELESTIUM;
            case AURORIUM -> fr.piko.fluid.PikoFluid.MOLTEN_AURORIUM;
            case ABYSSIUM -> fr.piko.fluid.PikoFluid.MOLTEN_ABYSSIUM;
        };
    }

    /** Palier auquel ce lingot fait monter a l'autel (3 lingots valent les 432 mB fondus), ou null : la stellarite ne s'obtient pas a l'autel. */
    @javax.annotation.Nullable
    public static ToolTier forIngot(net.minecraft.world.item.ItemStack stack) {
        for (ToolTier tier : values()) {
            if (tier.metal() != null && stack.is(tier.repairItem())) {
                return tier;
            }
        }
        return null;
    }

    public static ToolTier byOrdinal(int ordinal) {
        return values()[Math.max(0, Math.min(values().length - 1, ordinal))];
    }
}
