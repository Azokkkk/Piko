package fr.piko.armor;

import com.mojang.serialization.Codec;
import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.nova.NovaModule;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Modules installes sur une piece d'armure (niveau par module) et ceux que le joueur a desactives. */
public record NovaModules(Map<String, Integer> levels, Set<String> disabled) {
    public static final NovaModules EMPTY = new NovaModules(Map.of(), Set.of());

    public static final Codec<NovaModules> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("levels", Map.of()).forGetter(NovaModules::levels),
            Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("disabled", Set.of())
                    .forGetter(NovaModules::disabled)
    ).apply(instance, NovaModules::new));

    public static final StreamCodec<ByteBuf, NovaModules> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public NovaModules {
        levels = Map.copyOf(levels);
        disabled = Set.copyOf(disabled);
    }

    /** La cle d'un module dans le composant : sans espace de noms pour Piko (comme avant le lot A7c), en entier pour un addon. */
    public static String key(ResourceLocation id) {
        return id.getNamespace().equals(Piko.MOD_ID) ? id.getPath() : id.toString();
    }

    /** L'identifiant d'une cle du composant ; null pour une cle qui n'en est pas un. */
    @Nullable
    public static ResourceLocation id(String key) {
        return key.indexOf(':') < 0 ? ResourceLocation.tryBuild(Piko.MOD_ID, key) : ResourceLocation.tryParse(key);
    }

    public int level(ResourceLocation module) {
        return levels.getOrDefault(key(module), 0);
    }

    public int level(ModuleType type) {
        return level(type.key());
    }

    public boolean installed(ResourceLocation module) {
        return level(module) > 0;
    }

    public boolean installed(ModuleType type) {
        return installed(type.key());
    }

    public boolean enabled(ResourceLocation module) {
        return installed(module) && !disabled.contains(key(module));
    }

    public boolean enabled(ModuleType type) {
        return enabled(type.key());
    }

    public NovaModules withLevel(ResourceLocation module, int level) {
        String key = key(module);
        Map<String, Integer> copy = new HashMap<>(levels);
        Set<String> off = new HashSet<>(disabled);
        if (level <= 0) {
            copy.remove(key);
            off.remove(key);
        } else {
            copy.put(key, level);
        }
        return new NovaModules(copy, off);
    }

    public NovaModules withLevel(ModuleType type, int level) {
        return withLevel(type.key(), level);
    }

    public NovaModules toggled(ResourceLocation module) {
        String key = key(module);
        Set<String> off = new HashSet<>(disabled);
        if (!off.remove(key)) {
            off.add(key);
        }
        return new NovaModules(levels, off);
    }

    public NovaModules toggled(ModuleType type) {
        return toggled(type.key());
    }

    /** Modules installes et connus du registre, dans son ordre (celui de l'enumeration pour Piko). */
    public List<Holder<NovaModule>> installedModules() {
        if (levels.isEmpty()) {
            return List.of();
        }
        return PikoRegistries.NOVA_MODULES.holders().filter(holder -> installed(holder.key().location()))
                .<Holder<NovaModule>>map(h -> h).toList();
    }

    /** Cles des modules installes que le registre ne connait pas (addon retire) : gardes tels quels, ils ne tournent pas. */
    public List<String> unknown() {
        return levels.keySet().stream().filter(key -> {
            ResourceLocation id = id(key);
            return id == null || !PikoRegistries.NOVA_MODULES.containsKey(id);
        }).sorted().toList();
    }

    /** Modules de Piko installes, dans l'ordre de {@link ModuleType}. */
    public List<ModuleType> installedTypes() {
        return java.util.Arrays.stream(ModuleType.values()).filter(this::installed).toList();
    }
}
