package fr.pikofarm.registry;

import fr.piko.api.advancement.PikoAdvancements;
import fr.pikofarm.PikoFarm;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Les progres de PikoFarm, accordes par le code sous la racine de Piko. */
public final class FarmAdvancements {
    public static final ResourceLocation FIRST_DNA = PikoFarm.id("first_dna");
    public static final ResourceLocation DNA_SERVER = PikoFarm.id("dna_server");
    public static final ResourceLocation FIRST_RESEARCH = PikoFarm.id("first_research");
    public static final ResourceLocation FIRST_SYNTHESIS = PikoFarm.id("first_synthesis");
    public static final ResourceLocation NETWORK_SYNTHESIS = PikoFarm.id("network_synthesis");
    // le lot 2
    public static final ResourceLocation RANK_TWO = PikoFarm.id("rank_two");
    public static final ResourceLocation FIRST_SEQUENCING = PikoFarm.id("first_sequencing");
    public static final ResourceLocation FIRST_GENERATED_CATALYST = PikoFarm.id("first_generated_catalyst");
    public static final ResourceLocation FIRST_RECYCLING = PikoFarm.id("first_recycling");
    // le lot 3
    public static final ResourceLocation CHAMBER_FORMED = PikoFarm.id("chamber_formed");
    public static final ResourceLocation FIRST_FUSION = PikoFarm.id("first_fusion");
    public static final ResourceLocation FIRST_MUTATION = PikoFarm.id("first_mutation");
    public static final ResourceLocation RANK_THREE = PikoFarm.id("rank_three");
    // le lot 4
    public static final ResourceLocation PIKO_TECHNOLOGY = PikoFarm.id("piko_technology");
    public static final ResourceLocation FIRST_PIKOIUM = PikoFarm.id("first_pikoium");
    public static final ResourceLocation PIKOIUM_REACTOR = PikoFarm.id("pikoium_reactor");
    public static final ResourceLocation FACTORY_FORMED = PikoFarm.id("factory_formed");
    private static final double NEAR = 16;

    private FarmAdvancements() {}

    /** Au joueur {@code who} s'il est en ligne, et a tous les joueurs a 16 blocs de {@code pos}. Ne leve jamais. */
    public static void awardNear(@Nullable Level level, BlockPos pos, ResourceLocation id, @Nullable UUID who) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        try {
            for (ServerPlayer player : server.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(NEAR))) {
                PikoAdvancements.award(player, id);
            }
            if (who != null && server.getServer().getPlayerList().getPlayer(who) instanceof ServerPlayer player) {
                PikoAdvancements.award(player, id);
            }
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.debug("PikoFarm : progres {} non accorde", id, e);
        }
    }
}
