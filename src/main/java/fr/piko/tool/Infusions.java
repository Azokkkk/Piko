package fr.piko.tool;

import com.mojang.serialization.Codec;
import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.infusion.InfusionCombo;
import fr.piko.api.infusion.InfusionType;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Les impregnations d'un outil ou d'une piece d'armure stellaire (composant d'objet), par identifiant, dans l'ordre ou elles ont ete
 * appliquees. Un identifiant inconnu (addon retire, retour en arriere) est garde, occupe sa case et se reecrit sans changement.
 * Celles de Piko s'ecrivent sans espace de noms ({@code "celerity"}), comme avant un jar plus ancien les relit encore.
 */
public record Infusions(List<ResourceLocation> ids) {
    public static final Infusions EMPTY = new Infusions(List.of());
    public static final Codec<Infusions> CODEC = Codec.STRING.listOf().xmap(
            strings -> new Infusions(strings.stream().map(Infusions::read).filter(Objects::nonNull).toList()),
            infusions -> infusions.ids().stream().map(Infusions::write).toList());
    public static final StreamCodec<ByteBuf, Infusions> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public Infusions {
        ids = List.copyOf(ids);
    }

    public static Infusions of(Infusion... infusions) {
        return new Infusions(Arrays.stream(infusions).map(Infusion::key).toList());
    }

    /** Une chaine sans espace de noms est de Piko ; une chaine qui n'est pas un identifiant n'a jamais ete ecrite : elle est ignoree. */
    @Nullable
    private static ResourceLocation read(String text) {
        return text.indexOf(':') < 0 ? ResourceLocation.tryBuild(Piko.MOD_ID, text) : ResourceLocation.tryParse(text);
    }

    private static String write(ResourceLocation id) {
        return id.getNamespace().equals(Piko.MOD_ID) ? id.getPath() : id.toString();
    }

    public boolean has(Infusion infusion) {
        return ids.contains(infusion.key());
    }

    public boolean has(ResourceLocation id) {
        return ids.contains(id);
    }

    public boolean active(Combo combo) {
        return combo.active(this);
    }

    public boolean active(InfusionCombo combo) {
        return combo.active(ids);
    }

    public Infusions with(Infusion infusion) {
        return with(infusion.key());
    }

    public Infusions with(ResourceLocation id) {
        List<ResourceLocation> more = new ArrayList<>(ids);
        more.add(id);
        return new Infusions(more);
    }

    /** Cases prises, inconnues comprises. */
    public int size() {
        return ids.size();
    }

    /** Les impregnations connues du registre, dans l'ordre de l'objet. */
    public List<Holder<InfusionType>> known() {
        List<Holder<InfusionType>> out = new ArrayList<>();
        for (ResourceLocation id : ids) {
            PikoRegistries.INFUSIONS.getHolder(id).ifPresent(out::add);
        }
        return out;
    }

    /**
     * Les combinaisons actives, dans l'ordre du registre. Une combinaison dont une moitie est inconnue (son addon est retire) reste
     * inerte : l'impregnation inconnue ne fait rien en attendant son retour.
     */
    public List<Holder<InfusionCombo>> activeCombos() {
        if (ids.size() < 2) {
            return List.of();
        }
        return PikoRegistries.INFUSION_COMBOS.holders()
                .filter(holder -> holder.value().active(ids) && PikoRegistries.INFUSIONS.containsKey(holder.value().first())
                        && PikoRegistries.INFUSIONS.containsKey(holder.value().second()))
                .<Holder<InfusionCombo>>map(h -> h).toList();
    }

    /** Portee en plus : Portee +1,5, Bras long +2. */
    public double reach() {
        return (has(Infusion.REACH) ? 1.5 : 0) + (active(Combo.LONG_ARM) ? 2 : 0);
    }
}
