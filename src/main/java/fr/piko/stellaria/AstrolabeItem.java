package fr.piko.stellaria;

import fr.piko.api.PikoRegistries;
import fr.piko.api.stellaria.AstrolabeTarget;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Astrolabe : donne la direction et la distance de sa cible la plus proche (le sanctuaire stellaire, l'Abime, ou une cible d'addon), dans la
 * dimension de cette cible. Accroupi, un clic droit passe a la cible suivante du registre {@code piko:astrolabe_target}. Une cible inconnue
 * (addon retire) est gardee, et ne cherche rien.
 */
public class AstrolabeItem extends Item {
    private static final String[] DIRECTIONS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};

    public AstrolabeItem(Properties properties) {
        super(properties);
    }

    /** La cible d'un astrolabe, connue ou non : le sanctuaire tant qu'il n'a pas de composant. */
    public static ResourceLocation target(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.ASTROLABE_TARGET.get(), PikoAstrolabeTarget.SANCTUARY.key());
    }

    /** L'entree du registre de cette cible, vide si elle est inconnue (son addon est absent). */
    public static Optional<Holder.Reference<AstrolabeTarget>> holder(ResourceLocation id) {
        return PikoRegistries.ASTROLABE_TARGETS.getHolder(id);
    }

    /** Son nom dans les textes (« le sanctuaire », « l'Abime ») ; une cible inconnue montre son addon. */
    public static Component displayName(ResourceLocation id) {
        return holder(id).isPresent() ? Component.translatable(AstrolabeTarget.translationKey(id))
                : Component.translatable("tooltip.piko.astrolabe.unknown", id.getNamespace());
    }

    /** La cible suivante dans l'ordre du registre, en boucle ; d'une cible inconnue, la premiere. */
    static ResourceLocation next(ResourceLocation id) {
        List<ResourceLocation> ids = PikoRegistries.ASTROLABE_TARGETS.holders().map(h -> h.key().location()).toList();
        int index = ids.indexOf(id);
        return ids.get(index < 0 ? 0 : (index + 1) % ids.size());
    }

    /** L'astrolabe lit-il cette cible dans le ciel de ce monde ? */
    public static boolean readsSkyHere(Holder<AstrolabeTarget> target, Level level) {
        return target.value().readsIn(level.dimension());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.success(stack);
        }
        ResourceLocation id = target(stack);
        if (player.isShiftKeyDown()) {
            ResourceLocation next = next(id);
            stack.set(PikoDataComponents.ASTROLABE_TARGET.get(), next);
            player.displayClientMessage(Component.translatable("message.piko.astrolabe.target", displayName(next)), true);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.2f);
            return InteractionResultHolder.success(stack);
        }
        Holder<AstrolabeTarget> target = holder(id).orElse(null);
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.piko.astrolabe.unknown", id.getNamespace()), true);
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, 40);
        if (!readsSkyHere(target, level)) {
            boolean stellaria = Stellaria.LEVEL.equals(target.value().dimension());
            player.displayClientMessage(Component.translatable(stellaria ? "message.piko.astrolabe.wrong_dimension"
                    : "message.piko.astrolabe.wrong_dimension_any", displayName(id)), true);
            return InteractionResultHolder.fail(stack);
        }
        BlockPos found = find(server, player.blockPosition(), target);
        if (found == null) {
            player.displayClientMessage(Component.translatable("message.piko.astrolabe.none", displayName(id)), true);
            return InteractionResultHolder.fail(stack);
        }
        double dx = found.getX() + 0.5 - player.getX(), dz = found.getZ() + 0.5 - player.getZ();
        int distance = (int) Math.sqrt(dx * dx + dz * dz);
        player.displayClientMessage(Component.translatable("message.piko.astrolabe.found", displayName(id), distance,
                Component.translatable("direction.piko." + direction(dx, dz))), true);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
        return InteractionResultHolder.success(stack);
    }

    /** Le sanctuaire le plus proche (coin nord-ouest de sa grille), ou null. */
    public static BlockPos find(ServerLevel level, BlockPos from) {
        return find(level, from, holder(PikoAstrolabeTarget.SANCTUARY.key()).orElseThrow());
    }

    /**
     * La cible la plus proche, ou null : le point que montre sa cible ({@link AstrolabeTarget#aim}). Rien a chercher si le monde a ete
     * cree sans structures : la recherche parcourrait alors tout le rayon pour rien.
     */
    public static BlockPos find(ServerLevel level, BlockPos from, Holder<AstrolabeTarget> target) {
        if (!level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            return null;
        }
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var holder = structures.getHolder(target.value().structure());
        if (holder.isEmpty()) {
            return null;
        }
        var result = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder.get()), from,
                target.value().searchRadius(), false);
        return result == null ? null : aim(level, target, result.getFirst());
    }

    /**
     * Le point que montre l'astrolabe pour cette cible, d'apres la position trouvee par la recherche de structure ; la position telle
     * quelle si le rappel de l'addon leve.
     */
    public static BlockPos aim(ServerLevel level, Holder<AstrolabeTarget> target, BlockPos located) {
        var aim = target.value().aim();
        return fr.piko.addon.AddonCalls.get(aim, "aim", () -> aim.aim(level, located), located);
    }

    /** Une des 8 directions (sud = +Z, comme la boussole de Minecraft). */
    static String direction(double dx, double dz) {
        double angle = Math.toDegrees(Math.atan2(-dx, dz));
        int index = (int) Math.floorMod(Math.round(angle / 45), 8);
        return DIRECTIONS[index];
    }
}
