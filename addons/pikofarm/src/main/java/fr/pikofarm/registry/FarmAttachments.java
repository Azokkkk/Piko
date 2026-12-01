package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.reactor.ReactorState;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Les donnees que l'addon attache aux blocs-entites des autres : l'etat du Reacteur Stellaire au Pikoium. */
public final class FarmAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
            PikoFarm.MOD_ID);
    /** Sur la BE du controleur du reacteur ; sauvegardee avec elle. */
    public static final Supplier<AttachmentType<ReactorState>> REACTOR_STATE = ATTACHMENTS.register("reactor_state",
            () -> AttachmentType.builder(() -> ReactorState.DEFAULT).serialize(ReactorState.CODEC).build());

    private FarmAttachments() {}
}
