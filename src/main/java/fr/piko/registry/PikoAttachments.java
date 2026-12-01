package fr.piko.registry;

import com.mojang.serialization.Codec;
import fr.piko.Piko;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Donnees que Piko accroche aux blocs des autres (Minecraft compris). */
public final class PikoAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Piko.MOD_ID);

    /**
     * La fraction de point d'experience qu'un four de Minecraft garde quand le reseau prend ses points entiers ({@link fr.piko.storage.FurnaceExperience}) :
     * elle s'ajoute a ses prochaines cuissons au lieu de se perdre.
     */
    public static final Supplier<AttachmentType<Float>> FURNACE_EXPERIENCE = ATTACHMENTS.register("furnace_experience",
            () -> AttachmentType.builder(() -> 0f).serialize(Codec.FLOAT).build());

    /**
     * Le chargeur sans fil auquel un joueur est lie (un seul a la fois, comme le reseau sans fil de Flux Networks) : se lier ailleurs l'en
     * detache. Garde a la mort. Lire avec {@code hasData} d'abord : la valeur par defaut ne designe aucun chargeur.
     */
    public static final Supplier<AttachmentType<GlobalPos>> WIRELESS_CHARGER = ATTACHMENTS.register("wireless_charger",
            () -> AttachmentType.builder(() -> GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO)).serialize(GlobalPos.CODEC).copyOnDeath().build());

    private PikoAttachments() {}
}
