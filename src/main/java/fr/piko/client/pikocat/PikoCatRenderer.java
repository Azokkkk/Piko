package fr.piko.client.pikocat;

import fr.piko.Piko;
import fr.piko.pikocat.PikoCat;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

/** Rendu du PikoCat : une texture par colorant (yeux ouverts ou fermes), griffes teintees et lueur par-dessus. */
public class PikoCatRenderer extends MobRenderer<PikoCat, PikoCatModel> {
    private static final Map<DyeColor, ResourceLocation> OPEN = new EnumMap<>(DyeColor.class);
    private static final Map<DyeColor, ResourceLocation> CLOSED = new EnumMap<>(DyeColor.class);

    static {
        for (DyeColor color : DyeColor.values()) {
            OPEN.put(color, Piko.id("textures/entity/pikocat/" + color.getSerializedName() + ".png"));
            CLOSED.put(color, Piko.id("textures/entity/pikocat/" + color.getSerializedName() + "_sleeping.png"));
        }
    }

    public PikoCatRenderer(EntityRendererProvider.Context context) {
        super(context, new PikoCatModel(context.bakeLayer(PikoCatModel.LAYER)), 0.3f);
        addLayer(new PikoCatClawsLayer(this));
        addLayer(new PikoCatGlowLayer(this));
    }

    public static ResourceLocation texture(DyeColor color, boolean eyesClosed) {
        return (eyesClosed ? CLOSED : OPEN).get(color);
    }

    /** Clignement : 3 ticks sur 80, decale d'un chat a l'autre. */
    public static boolean blinking(int seed, float age) {
        return Math.floorMod((int) age + seed * 37, 80) < 3;
    }

    /** Yeux fermes : K.O., sommeil pres du maitre, ou clignement. */
    public static boolean eyesClosed(PikoCat cat) {
        return cat.isKnockedOut() || cat.sleep.isStarted() || blinking(cat.getId(), cat.tickCount);
    }

    @Override
    public ResourceLocation getTextureLocation(PikoCat cat) {
        return texture(cat.color(), eyesClosed(cat));
    }
}
