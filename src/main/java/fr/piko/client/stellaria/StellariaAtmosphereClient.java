package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.StellariaAtmosphere;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Suit le biome sous la camera et fond l'atmosphere de Stellaria (teinte du ciel, brume) de l'un a l'autre. Les classes graphiques ne
 * sont touchees que dans les evenements : {@link #nextState} reste une methode pure, testable sans jeu.
 */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class StellariaAtmosphereClient {
    private static final float TICK_SECONDS = 0.05f;
    private static StellariaAtmosphere state = StellariaAtmosphere.NEUTRAL;

    private StellariaAtmosphereClient() {}

    /** L'etat courant, lu par le rendu du ciel. */
    public static StellariaAtmosphere state() {
        return state;
    }

    /** Hors de Stellaria : retour d'un coup au neutre. Dedans : un pas vers l'atmosphere du biome. */
    public static StellariaAtmosphere nextState(StellariaAtmosphere current, boolean inStellaria, ResourceKey<Biome> biome, float seconds) {
        if (!inStellaria) {
            return StellariaAtmosphere.NEUTRAL;
        }
        return StellariaAtmosphere.approach(current, StellariaAtmosphere.of(biome), seconds);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || !level.dimension().equals(Stellaria.LEVEL)) {
            state = StellariaAtmosphere.NEUTRAL;
            return;
        }
        BlockPos at = minecraft.gameRenderer.getMainCamera().isInitialized() ? minecraft.gameRenderer.getMainCamera().getBlockPosition()
                : minecraft.player.blockPosition();
        ResourceKey<Biome> biome = level.getBiome(at).unwrapKey().orElse(null);
        state = nextState(state, true, biome, TICK_SECONDS);
    }

    /**
     * La brume de terrain se rapproche (ou s'eloigne) selon le biome. Seulement la brume d'air : l'eau, la lave, la neige poudreuse, la
     * cecite et les tenebres gardent la leur. Il faut annuler l'evenement pour que NeoForge applique les distances.
     */
    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        float scale = state.fogScale();
        if (scale == 1f || event.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN
                || event.getType() != net.minecraft.world.level.material.FogType.NONE) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().equals(Stellaria.LEVEL)) {
            return;
        }
        if (event.getCamera().getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) {
            return;
        }
        event.setNearPlaneDistance(event.getNearPlaneDistance() * scale);
        event.setFarPlaneDistance(event.getFarPlaneDistance() * scale);
        event.setCanceled(true);
    }
}
