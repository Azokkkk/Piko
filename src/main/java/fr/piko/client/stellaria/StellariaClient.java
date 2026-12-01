package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.client.stellaria.boss.AbyssCrystalRenderer;
import fr.piko.client.stellaria.boss.ArchonGeometry;
import fr.piko.client.stellaria.boss.ArchonModel;
import fr.piko.client.stellaria.boss.ArchonRenderer;
import fr.piko.client.stellaria.boss.ChronarchGeometry;
import fr.piko.client.stellaria.boss.ChronarchModel;
import fr.piko.client.stellaria.boss.ChronarchRenderer;
import fr.piko.client.stellaria.boss.ChronoEchoRenderer;
import fr.piko.client.stellaria.boss.DialHandRenderer;
import fr.piko.client.stellaria.boss.DyingStarGeometry;
import fr.piko.client.stellaria.boss.DyingStarModel;
import fr.piko.client.stellaria.boss.DyingStarRenderer;
import fr.piko.client.stellaria.boss.HourglassRenderer;
import fr.piko.client.stellaria.boss.LeviathanGeometry;
import fr.piko.client.stellaria.boss.LeviathanModel;
import fr.piko.client.stellaria.boss.LeviathanRenderer;
import fr.piko.client.stellaria.boss.StarDevourerGeometry;
import fr.piko.client.stellaria.boss.StarDevourerModel;
import fr.piko.client.stellaria.boss.StarDevourerRenderer;
import fr.piko.client.stellaria.boss.VoidEaterModel;
import fr.piko.client.stellaria.boss.VoidEaterRenderer;
import fr.piko.client.stellaria.boss.WhiteDwarfRenderer;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoParticles;
import fr.piko.stellaria.Stellaria;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** Ciel de Stellaria et rendu de ses creatures. */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class StellariaClient {
    private StellariaClient() {}

    @SubscribeEvent
    public static void effects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(Stellaria.EFFECTS, new StellariaSkyEffects());
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(StarJellyfishModel.LAYER, StarJellyfishModel::createLayer);
        event.registerLayerDefinition(CloudfishModel.LAYER, CloudfishModel::createLayer);
        event.registerLayerDefinition(VoidProwlerModel.LAYER, VoidProwlerModel::createLayer);
        event.registerLayerDefinition(FrostSpectreModel.LAYER, FrostSpectreModel::createLayer);
        event.registerLayerDefinition(ScoriaGolemModel.LAYER, ScoriaGolemModel::createLayer);
        event.registerLayerDefinition(StellarGuardianModel.LAYER, StellarGuardianModel::createLayer);
        event.registerLayerDefinition(StellarSentinelModel.LAYER, StellarSentinelModel::createLayer);
        event.registerLayerDefinition(ArchonModel.LAYER, ArchonGeometry::createLayer);
        event.registerLayerDefinition(LeviathanModel.HEAD, LeviathanGeometry::createHead);
        event.registerLayerDefinition(LeviathanModel.RING, LeviathanGeometry::createRing);
        event.registerLayerDefinition(LeviathanModel.TAIL, LeviathanGeometry::createTail);
        event.registerLayerDefinition(DyingStarModel.LAYER, DyingStarGeometry::createStar);
        event.registerLayerDefinition(DyingStarModel.DWARF_LAYER, DyingStarGeometry::createDwarf);
        event.registerLayerDefinition(ChronarchModel.LAYER, ChronarchGeometry::createChronarch);
        event.registerLayerDefinition(ChronarchModel.LONG_HAND_LAYER, ChronarchGeometry::createLongHand);
        event.registerLayerDefinition(ChronarchModel.SHORT_HAND_LAYER, ChronarchGeometry::createShortHand);
        event.registerLayerDefinition(ChronarchModel.HOURGLASS_LAYER, ChronarchGeometry::createHourglass);
        event.registerLayerDefinition(StarDevourerModel.LAYER, StarDevourerGeometry::createDevourer);
        event.registerLayerDefinition(VoidEaterModel.LAYER, StarDevourerGeometry::createEater);
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(PikoParticles.STARDUST.get(), StardustParticle.Provider::new);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PikoEntities.STAR_JELLYFISH.get(), StarJellyfishRenderer::new);
        event.registerEntityRenderer(PikoEntities.METEORITE.get(), MeteoriteRenderer::new);
        event.registerEntityRenderer(PikoEntities.STELLAR_GUARDIAN.get(), StellarGuardianRenderer::new);
        event.registerEntityRenderer(PikoEntities.ARCHON.get(), ArchonRenderer::new);
        event.registerEntityRenderer(PikoEntities.VOID_LEVIATHAN.get(), LeviathanRenderer::new);
        event.registerEntityRenderer(PikoEntities.DYING_STAR.get(), DyingStarRenderer::new);
        event.registerEntityRenderer(PikoEntities.WHITE_DWARF.get(), WhiteDwarfRenderer::new);
        event.registerEntityRenderer(PikoEntities.CHRONARCH.get(), ChronarchRenderer::new);
        event.registerEntityRenderer(PikoEntities.DIAL_HAND.get(), DialHandRenderer::new);
        event.registerEntityRenderer(PikoEntities.HOURGLASS.get(), HourglassRenderer::new);
        event.registerEntityRenderer(PikoEntities.ECHO.get(), ChronoEchoRenderer::new);
        event.registerEntityRenderer(PikoEntities.STAR_DEVOURER.get(), StarDevourerRenderer::new);
        event.registerEntityRenderer(PikoEntities.VOID_EATER.get(), VoidEaterRenderer::new);
        event.registerEntityRenderer(PikoEntities.ABYSS_CRYSTAL.get(), AbyssCrystalRenderer::new);
        event.registerEntityRenderer(PikoEntities.STAR_BOLT.get(), context -> new ThrownItemRenderer<>(context, 1.4f, true));
        event.registerEntityRenderer(PikoEntities.PRAYER_ORB.get(), context -> new ThrownItemRenderer<>(context, 1.6f, true));
        event.registerEntityRenderer(PikoEntities.SENTINEL.get(), StellarSentinelRenderer::new);
        event.registerEntityRenderer(PikoEntities.SKY_WHALE.get(), SkyWhaleRenderer::new);
        event.registerEntityRenderer(PikoEntities.MOON_RABBIT.get(), MoonRabbitRenderer::new);
        event.registerEntityRenderer(PikoEntities.STELLAR_MERCHANT.get(), StellarMerchantRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaCreatures.NEBULA_SHEEP.get(), NebulaSheepRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaCreatures.COMET_COW.get(), CometCowRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaCreatures.ASTRAL_CHICKEN.get(), AstralChickenRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaCreatures.CLOUDFISH_ENTITY.get(), CloudfishRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaMonsters.VOID_PROWLER.get(), VoidProwlerRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaMonsters.FROST_SPECTRE.get(), FrostSpectreRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaMonsters.SCORIA_GOLEM.get(), ScoriaGolemRenderer::new);
        event.registerEntityRenderer(fr.piko.registry.StellariaMonsters.FROST_SHARD_ENTITY.get(), context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.5f, true));
        event.registerEntityRenderer(fr.piko.registry.StellariaCreatures.STAR_EGG_ENTITY.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
    }
}
