package fr.piko.storage;

import fr.piko.machine.ExperienceHolder;
import fr.piko.registry.PikoAttachments;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.lang.reflect.Field;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/**
 * L'experience des cuissons que le reseau tire : celle du four electrique ({@link ExperienceHolder}) et celle des fours de Minecraft (four,
 * haut fourneau, fumoir, et ceux des mods qui en heritent). Seuls les points entiers partent, et seulement s'ils tiennent tous dans les disques
 * d'experience : sinon tout reste dans le four, ou le joueur le reprendra a la main. La fraction reste aussi, pour les cuissons suivantes.
 */
public final class FurnaceExperience {
    // un compte de points flottant (0,1 x 10) peut tomber juste sous l'entier : on lui accorde cette marge
    private static final double EPSILON = 1e-4;
    // les recettes cuites depuis la derniere prise, et combien de fois : Minecraft en tire l'XP quand le joueur prend la sortie
    private static final Field RECIPES_USED = ObfuscationReflectionHelper.findField(AbstractFurnaceBlockEntity.class, "recipesUsed");

    private FurnaceExperience() {}

    /** L'experience que ce bloc doit encore, en points (fraction comprise) ; 0 pour un bloc qui n'en garde pas. */
    public static double pending(Level level, @Nullable BlockEntity blockEntity) {
        if (blockEntity instanceof ExperienceHolder holder) {
            return holder.storedExperience();
        }
        if (blockEntity instanceof AbstractFurnaceBlockEntity furnace) {
            double total = furnace.getData(PikoAttachments.FURNACE_EXPERIENCE);
            for (Object2IntMap.Entry<ResourceLocation> used : recipesUsed(furnace).object2IntEntrySet()) {
                total += used.getIntValue() * (double) experienceOf(level, used.getKey());
            }
            return total;
        }
        return 0;
    }

    /** Le reseau vient de tirer la sortie du bloc en {@code pos} : ses points entiers vont aux disques d'experience, s'ils y tiennent tous. */
    public static void collect(Level level, BlockPos pos, StorageNetwork network) {
        if (network.experienceCapacity() <= network.experience()) {
            return; // pas de disque d'experience, ou plus de place : rien a lire
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        double pending = pending(level, blockEntity);
        long whole = (long) Math.floor(pending + EPSILON);
        if (whole < 1 || network.insertExperience(whole, true) < whole) {
            return;
        }
        network.insertExperience(whole, false);
        float rest = (float) Math.max(0, pending - whole);
        if (blockEntity instanceof ExperienceHolder holder) {
            holder.setStoredExperience(rest);
        } else if (blockEntity instanceof AbstractFurnaceBlockEntity furnace) {
            recipesUsed(furnace).clear();
            furnace.setData(PikoAttachments.FURNACE_EXPERIENCE, rest);
            furnace.setChanged();
        }
    }

    /** Le joueur prend la sortie a la main (ou casse la machine) : les points entiers tombent en orbes en {@code at}, la fraction reste. */
    public static void pop(ServerLevel level, Vec3 at, ExperienceHolder holder) {
        double pending = holder.storedExperience();
        int whole = (int) Math.min(Integer.MAX_VALUE, Math.floor(pending + EPSILON));
        if (whole < 1) {
            return;
        }
        ExperienceOrb.award(level, at, whole);
        holder.setStoredExperience((float) Math.max(0, pending - whole));
    }

    private static float experienceOf(Level level, ResourceLocation recipe) {
        return level.getRecipeManager().byKey(recipe)
                .map(holder -> holder.value() instanceof AbstractCookingRecipe cooking ? cooking.getExperience() : 0f)
                .orElse(0f);
    }

    @SuppressWarnings("unchecked")
    private static Object2IntOpenHashMap<ResourceLocation> recipesUsed(AbstractFurnaceBlockEntity furnace) {
        try {
            return (Object2IntOpenHashMap<ResourceLocation>) RECIPES_USED.get(furnace);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Piko : recettes du four illisibles", e);
        }
    }
}
