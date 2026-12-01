package fr.piko.network;

import net.minecraft.resources.ResourceLocation;
import fr.piko.Piko;
import fr.piko.armor.ModuleType;
import fr.piko.armor.NovaArmorEffects;
import fr.piko.armor.NovaArmorItem;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoSounds;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> serveur : active/desactive un module d'une piece d'armure portee. */
public record ToggleModulePayload(EquipmentSlot slot, ResourceLocation module) implements CustomPacketPayload {
    public static final Type<ToggleModulePayload> TYPE = new Type<>(Piko.id("toggle_module"));
    public static final StreamCodec<ByteBuf, ToggleModulePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> EquipmentSlot.values()[i], EquipmentSlot::ordinal), ToggleModulePayload::slot,
            ResourceLocation.STREAM_CODEC, ToggleModulePayload::module,
            ToggleModulePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ToggleModulePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> toggle(context.player(), payload));
    }

    /** Bascule le module sur la piece portee, s'il y est installe ; sinon rien. */
    public static void toggle(net.minecraft.world.entity.player.Player player, ToggleModulePayload payload) {
        ItemStack stack = NovaArmorEffects.nova(player, payload.slot());
        if (!stack.isEmpty() && NovaArmorItem.modules(stack).installed(payload.module())) {
            stack.set(PikoDataComponents.MODULES.get(), NovaArmorItem.modules(stack).toggled(payload.module()));
            player.level().playSound(null, player.blockPosition(), PikoSounds.MODULE_TOGGLE.get(), SoundSource.PLAYERS, 0.6f, 1.2f);
        }
    }
}
