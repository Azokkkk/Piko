package fr.piko.storage;

import fr.piko.energy.EnergyItems;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Terminal sans fil : accroupi + clic droit sur un ordinateur central pour le relier ; clic droit dans le vide pour ouvrir le reseau a distance,
 * ou la touche d'ouverture, le terminal etant n'importe ou sur le joueur, case d'accessoire comprise ({@link WirelessTerminals}).
 * La portee se compte depuis l'ordinateur central ({@value #RANGE} blocs) ou un point d'acces sans fil du meme reseau, et une carte de portee
 * l'etend a toute la dimension ou a toutes les dimensions ({@link WirelessReach}). Batterie de 200 000 FE, 10 FE/t tant qu'il est ouvert
 * (plus par la carte).
 */
public class WirelessTerminalItem extends Item {
    public static final int CAPACITY = 200_000;
    public static final int RATE = 2_000;
    public static final int COST_PER_TICK = 10;
    public static final int RANGE = 64;

    public WirelessTerminalItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static int energy(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0);
    }

    @Nullable
    public static GlobalPos link(ItemStack stack) {
        return stack.get(PikoDataComponents.WIRELESS_LINK.get());
    }

    /** Ce qui empeche d'ouvrir le reseau (cle de message, voir {@link WirelessReach.Reach#problem}), ou null si tout va bien. */
    @Nullable
    public static String problem(ItemStack stack, Player player) {
        return WirelessReach.of(stack, player).problem();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof StorageControllerBlockEntity)) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide) {
            BlockPos pos = context.getClickedPos();
            context.getItemInHand().set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(context.getLevel().dimension(), pos));
            player.displayClientMessage(Component.translatable("message.piko.wireless.linked", pos.getX(), pos.getY(), pos.getZ()), true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && !tryOpen(serverPlayer, TerminalLocator.of(player.getInventory(), hand), stack)) {
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * Ouvre ce terminal, porte en {@code where} ({@code stack} est la pile qui s'y trouve) : le chemin du clic droit, de la touche
     * d'ouverture et du clic molette. Le terminal simple qui n'atteint pas son reseau refuse, avec un message rouge dans la barre d'action :
     * {@code false}. Le terminal de fabrication s'ouvre toujours.
     */
    public boolean tryOpen(ServerPlayer player, TerminalLocator where, ItemStack stack) {
        WirelessReach.Reach reach = WirelessReach.of(stack, player);
        if (reach.problem() != null && !opensWithoutNetwork()) {
            player.displayClientMessage(WirelessReach.message(reach).copy().withStyle(ChatFormatting.RED), true);
            return false;
        }
        GlobalPos link = link(stack);
        open(player, where, link != null ? link.pos() : BlockPos.ZERO, stack.getHoverName());
        return true;
    }

    /**
     * Ouvre le terminal sans fil porte en {@code where}, comme {@link #tryOpen} : {@code false} s'il n'y a pas de terminal sans fil a cet
     * emplacement, ou s'il refuse.
     */
    public static boolean openFrom(ServerPlayer player, TerminalLocator where) {
        ItemStack stack = where.get(player);
        return stack.getItem() instanceof WirelessTerminalItem terminal && terminal.tryOpen(player, where, stack);
    }

    /** S'ouvrirait-il la ou il est ? Toujours pour le terminal de fabrication ; seulement relie, a portee et charge pour le terminal simple. */
    public boolean opens(ItemStack stack, Player player) {
        return opensWithoutNetwork() || problem(stack, player) == null;
    }

    /**
     * S'ouvre-t-il sans reseau (non relie, hors de portee, decharge) ? Le terminal simple refuse, avec un message rouge ; le terminal de
     * fabrication s'ouvre quand meme, comme dans AE2, car sa grille sert encore avec l'inventaire seul.
     */
    protected boolean opensWithoutNetwork() {
        return false;
    }

    /**
     * Ouvre le menu de ce terminal, relie au reseau du bloc {@code pos} ({@link BlockPos#ZERO} s'il n'est pas relie), porte en {@code where}
     * (case d'inventaire ou accessoire).
     */
    protected void open(ServerPlayer player, TerminalLocator where, BlockPos pos, Component title) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new TerminalMenu(id, inventory, pos, where), title),
                buf -> TerminalMenu.write(buf, pos, where));
    }

    /**
     * La liaison et la portee (celle des sources, ou celle de sa carte) : la ligne d'energie est celle de {@code PikoTooltips}, qui l'ajoute a
     * tout objet Piko qui a la capacite d'energie (les deux terminaux sans fil l'ont, rechargeables au Chargeur). La redire ici la montrait
     * deux fois.
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos link = link(stack);
        tooltip.add(link == null ? Component.translatable("tooltip.piko.wireless.unlinked").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.piko.wireless.link", link.pos().getX(), link.pos().getY(), link.pos().getZ())
                .withStyle(ChatFormatting.AQUA));
        int card = WirelessReach.card(stack);
        tooltip.add(card == 0 ? Component.translatable("tooltip.piko.wireless.range", RANGE).withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.piko.wireless.card." + card).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * energy(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.5f + 0.25f * (1f - (float) energy(stack) / CAPACITY), 0.8f, 1f);
    }

    /** Une recharge ne change que l'energie : ni l'animation de la main ni le minage en cours ne repartent ({@link EnergyItems}). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean changed) {
        return changed || !EnergyItems.onlyEnergyChanged(from, to);
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack from, ItemStack to) {
        return !EnergyItems.onlyEnergyChanged(from, to);
    }
}
