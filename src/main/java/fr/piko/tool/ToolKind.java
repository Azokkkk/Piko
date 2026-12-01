package fr.piko.tool;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * Sortes d'outils Piko : blocs mines, degats et vitesse d'attaque de base, zone (3 = 3x3) et usure.
 * Le marteau et l'excavatrice minent en 3x3 et ont deux fois plus de durabilite.
 */
public enum ToolKind {
    PICKAXE("pickaxe", BlockTags.MINEABLE_WITH_PICKAXE, 1f, -2.8f, 1, 1),
    AXE("axe", BlockTags.MINEABLE_WITH_AXE, 5f, -3.0f, 1, 1),
    SHOVEL("shovel", BlockTags.MINEABLE_WITH_SHOVEL, 1.5f, -3.0f, 1, 1),
    SWORD("sword", null, 3f, -2.4f, 1, 1),
    HAMMER("hammer", BlockTags.MINEABLE_WITH_PICKAXE, 5f, -3.4f, 3, 2),
    EXCAVATOR("excavator", BlockTags.MINEABLE_WITH_SHOVEL, 3f, -3.2f, 3, 2);

    private final String id;
    private final TagKey<Block> mineable;
    private final float baseDamage;
    private final float attackSpeed;
    private final int area;
    private final int durabilityFactor;

    ToolKind(String id, TagKey<Block> mineable, float baseDamage, float attackSpeed, int area, int durabilityFactor) {
        this.id = id;
        this.mineable = mineable;
        this.baseDamage = baseDamage;
        this.attackSpeed = attackSpeed;
        this.area = area;
        this.durabilityFactor = durabilityFactor;
    }

    public String id() {
        return id;
    }

    /** Blocs que l'outil mine vite (null pour l'epee). */
    public TagKey<Block> mineable() {
        return mineable;
    }

    public float baseDamage() {
        return baseDamage;
    }

    public float attackSpeed() {
        return attackSpeed;
    }

    public int area() {
        return area;
    }

    public int durabilityFactor() {
        return durabilityFactor;
    }
}
