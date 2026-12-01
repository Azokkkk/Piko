package fr.piko.client;

import fr.piko.Piko;
import fr.piko.client.screen.PikoGui;
import fr.piko.energy.EnergyHelper;
import fr.piko.item.MachineTierKitItem;
import fr.piko.api.machine.MachineTier;
import fr.piko.machine.ProcessingMachineBlock;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.BulkDiskItem;
import fr.piko.storage.DiskStore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Infobulles Piko : energie stockee (blocs demontes, batteries, armure), palier d'une machine demontee, liquide d'un reservoir, aide des tuyaux. */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class PikoTooltips {
    private PikoTooltips() {}

    /** Objets de Stellaria qui ont une ligne d'aide (cle de l'objet + .desc). */
    private static final java.util.function.Supplier<java.util.Set<net.minecraft.world.item.Item>> DESCRIBED =
            com.google.common.base.Suppliers.memoize(() -> java.util.Set.of(PikoItems.STELLAR_PORTAL_CONTROLLER.get(),
                    PikoItems.STELLAR_PORTAL_FRAME.get(), PikoItems.TELEPORTER.get(), PikoItems.SUMMONING_CRYSTAL.get(),
                    PikoItems.GUARDIAN_CORE.get(), PikoItems.STAR_JELLY.get(), PikoItems.STELLAR_ALTAR.get(), PikoItems.CELESTIUM_INGOT.get(),
                    PikoItems.SANCTUARY_KEY.get(), PikoItems.ASTROLABE.get(), PikoItems.STELLAR_SCEPTER.get(), PikoItems.SANCTUARY_DOOR.get()));

    // un addon fautif ne fait pas tomber l'info-bulle : la ligne manque, c'est tout
    private static void addonDiskLine(ItemTooltipEvent event, net.minecraft.world.item.ItemStack stack, fr.piko.api.storage.PikoDiskItem disk) {
        try {
            var type = disk.diskType();
            var kindId = type == null ? null : fr.piko.api.PikoRegistries.RESOURCE_KINDS.getKey(type.kind());
            if (kindId == null) {
                return;
            }
            var summary = fr.piko.storage.DiskStore.summary(stack);
            event.getToolTip().add(Component.translatable("gui.piko.resource_storage", fr.piko.api.storage.ResourceKind.tabName(kindId),
                    PikoGui.grouped(summary.total()), PikoGui.grouped(Math.max(0, disk.capacity(stack)))).withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.translatable("tooltip.piko.disk_types", summary.types()).withStyle(ChatFormatting.GRAY));
        } catch (RuntimeException error) {
            // rien : l'info-bulle reste celle de l'addon
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        // l'objet d'un module Nova d'addon : la meme description que ceux de Piko (fr.piko.armor.ModuleItem)
        if (!(stack.getItem() instanceof fr.piko.armor.ModuleItem)) {
            fr.piko.api.nova.NovaModule.forItem(stack).ifPresent(module -> fr.piko.armor.ModuleItem.describe(
                    module.unwrapKey().orElseThrow().location(), module.value(), event.getToolTip()));
        }
        IEnergyStorage storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (storage != null && stack.getItem().builtInRegistryHolder().key().location().getNamespace().equals(Piko.MOD_ID)) {
            event.getToolTip().add(Component.translatable("gui.piko.energy",
                    EnergyHelper.format(storage.getEnergyStored()), EnergyHelper.format(storage.getMaxEnergyStored()))
                    .withStyle(ChatFormatting.AQUA));
        } else if (stack.has(PikoDataComponents.ENERGY.get())) {
            event.getToolTip().add(Component.translatable("gui.piko.stored_energy",
                    EnergyHelper.format(stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0))).withStyle(ChatFormatting.AQUA));
        }
        // un disque d'addon : son type de ressource, ce qu'il tient et sa capacite (le resume vient du serveur)
        if (stack.getItem() instanceof fr.piko.api.storage.PikoDiskItem disk) {
            addonDiskLine(event, stack, disk);
        }
        // une batterie : son debit, et le reglage de ses faces s'il a ete change
        if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof fr.piko.battery.BatteryBlock battery) {
            event.getToolTip().add(Component.translatable("tooltip.piko.battery.rate", PikoGui.grouped(battery.tier().rate()))
                    .withStyle(ChatFormatting.GRAY));
            if (stack.has(PikoDataComponents.ENERGY_FACES.get())) {
                event.getToolTip().add(Component.translatable("tooltip.piko.battery.faces").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        // une machine demontee au-dessus du palier de base garde son palier dans l'etat de bloc de l'objet
        if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ProcessingMachineBlock machine
                && stack.has(DataComponents.BLOCK_STATE)) {
            MachineTier tier = stack.get(DataComponents.BLOCK_STATE).get(MachineTier.PROPERTY);
            if (tier != null && tier != MachineTier.BASE) {
                // l'assembleur de circuits n'a pas de colonnes : son palier lui donne des lots, pas des traitements
                String key = machine.kind().columns() ? "tooltip.piko.machine_tier" : "tooltip.piko.machine_tier.lots";
                event.getToolTip().add(Component.translatable(key, MachineTierKitItem.tierName(tier), tier.processes())
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        if (DESCRIBED.get().contains(stack.getItem())) {
            event.getToolTip().add(Component.translatable(stack.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        }
        if (stack.is(PikoItems.ASTROLABE.get())) {
            event.getToolTip().add(Component.translatable("tooltip.piko.astrolabe.target", fr.piko.stellaria.AstrolabeItem.displayName(fr.piko.stellaria.AstrolabeItem.target(stack)))
                    .withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.translatable("tooltip.piko.astrolabe.cycle").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.is(PikoItems.DEUTERIUM_FUSION_CELL.get())) {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable("item.piko.deuterium_fusion_cell.desc")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        if (stack.is(PikoItems.TANK.get()) || stack.is(PikoItems.GAS_TANK.get())) {
            SimpleFluidContent content = stack.getOrDefault(PikoDataComponents.FLUID.get(), SimpleFluidContent.EMPTY);
            event.getToolTip().add((content.isEmpty() ? Component.translatable("tooltip.piko.tank.empty")
                    : Component.translatable("tooltip.piko.tank", content.copy().getHoverName(), PikoGui.grouped(content.getAmount()),
                    PikoGui.grouped(stack.is(PikoItems.GAS_TANK.get()) ? TankBlockEntity.GAS_CAPACITY : TankBlockEntity.CAPACITY)))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (stack.getItem() instanceof BulkDiskItem) {
            bulkDisk(stack, event.getToolTip());
        }
        if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof PipeBlock) {
            event.getToolTip().add(Component.translatable("tooltip.piko.pipe").withStyle(ChatFormatting.GRAY));
        }
        mystical(stack, event.getToolTip());
    }

    /**
     * Graines de Mystical Agriculture (compat/mystical) : ce que donnent les essences de Piko, la graine de base des graines d'astralium, et la
     * graine stellaire de fabrication, qui ne sert a rien sans lui.
     */
    private static void mystical(net.minecraft.world.item.ItemStack stack, java.util.List<Component> tooltip) {
        if (stack.is(PikoItems.STELLAR_SEED_BASE.get())) {
            tooltip.add(fr.piko.compat.mystical.MysticalCompat.isLoaded()
                    ? Component.translatable("item.piko.stellar_seed_base.desc").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("tooltip.piko.needs_mystical").withStyle(ChatFormatting.RED));
            return;
        }
        var id = stack.getItem().builtInRegistryHolder().key().location();
        if (!id.getNamespace().equals(fr.piko.compat.mystical.MysticalCompat.MOD_ID) || !id.getPath().startsWith("piko_")) {
            return;
        }
        for (var crop : fr.piko.compat.mystical.PikoCrops.ALL) {
            if (id.getPath().equals(crop.essencePath())) {
                tooltip.add(Component.translatable("tooltip.piko.mystical.essence", crop.essences(), crop.count(),
                        crop.result().get().getDescription()).withStyle(ChatFormatting.GRAY));
            } else if (id.getPath().equals(crop.seedsPath()) && crop.stellar()) {
                tooltip.add(Component.translatable("tooltip.piko.mystical.stellar_seeds").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
    }

    /** Le disque massif : ce qu'il garde et combien (« Terre : 1 254 302 »), son objet choisi, et s'il doit se vider avant d'accepter le nouveau. */
    private static void bulkDisk(net.minecraft.world.item.ItemStack stack, java.util.List<Component> tooltip) {
        var chosen = BulkDiskItem.chosen(stack);
        var content = BulkDiskItem.content(stack);
        if (!content.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.piko.bulk_disk.content", content.getHoverName(),
                    PikoGui.grouped(DiskStore.summary(stack).total())).withStyle(ChatFormatting.AQUA));
        }
        if (chosen.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.piko.bulk_disk.none").withStyle(ChatFormatting.RED));
        } else if (BulkDiskItem.mismatched(stack)) {
            tooltip.add(Component.translatable("tooltip.piko.bulk_disk.changed", chosen.getHoverName()).withStyle(ChatFormatting.GOLD));
        } else if (content.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.piko.bulk_disk.chosen", chosen.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.piko.bulk_disk.help").withStyle(ChatFormatting.DARK_GRAY));
    }
}
