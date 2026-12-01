package fr.piko.registry;

import fr.piko.Piko;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sons Piko (fichiers .ogg dans assets/piko/sounds). */
public final class PikoSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Piko.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> NOVA_EQUIP = register("nova_equip");
    public static final DeferredHolder<SoundEvent, SoundEvent> MODULE_INSTALL = register("module_install");
    public static final DeferredHolder<SoundEvent, SoundEvent> MODULE_TOGGLE = register("module_toggle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORE_SCAN = register("ore_scan");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHIELD_HIT = register("shield_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_HUM = register("machine_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> GENERATOR_BURN = register("generator_burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> REACTOR_HUM = register("reactor_hum");
    // Stellaria : creatures, portail, teleporteur, sanctuaire, ambiance et musique
    public static final DeferredHolder<SoundEvent, SoundEvent> WHALE_SONG = register("whale_song");
    public static final DeferredHolder<SoundEvent, SoundEvent> JELLYFISH_CHIME = register("jellyfish_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> SENTINEL_HUM = register("sentinel_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> SENTINEL_SHOOT = register("sentinel_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> SENTINEL_HURT = register("sentinel_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SENTINEL_DEATH = register("sentinel_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUARDIAN_AWAKEN = register("guardian_awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUARDIAN_SHOOT = register("guardian_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUARDIAN_HURT = register("guardian_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUARDIAN_DEATH = register("guardian_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_BOLT_HIT = register("star_bolt_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_AMBIENT = register("portal_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_TRAVEL = register("portal_travel");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_OPEN = register("portal_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> TELEPORT = register("teleport");
    public static final DeferredHolder<SoundEvent, SoundEvent> SANCTUARY_UNLOCK = register("sanctuary_unlock");
    public static final DeferredHolder<SoundEvent, SoundEvent> STARS_RESCUE = register("stars_rescue");
    public static final DeferredHolder<SoundEvent, SoundEvent> STELLARIA_AMBIENT = register("stellaria_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> STELLARIA_TWINKLE = register("stellaria_twinkle");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_STELLARIA = register("music_stellaria");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_LUNAR_GARDENS = register("music_lunar_gardens");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_NEBULA_WOODS = register("music_nebula_woods");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_SUNFRUIT_ORCHARDS = register("music_sunfruit_orchards");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_SKY_REEFS = register("music_sky_reefs");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_VOID_THICKET = register("music_void_thicket");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_STARFROST_WASTES = register("music_starfrost_wastes");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_ASHEN_HEATH = register("music_ashen_heath");
    // L'Archonte : ses gestes, sa voix et sa musique de combat
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_AWAKEN = register("archon_awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_AMBIENT = register("archon_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_LANCE = register("archon_lance");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_ORB = register("archon_orb");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_SHIELD = register("archon_shield");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_TELEPORT = register("archon_teleport");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_HURT = register("archon_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHON_DEATH = register("archon_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_ARCHON = register("music_archon");
    // Le Leviathan : ses attaques, sa voix, ses cristaux et sa musique de combat
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_ROAR = register("leviathan_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_AMBIENT = register("leviathan_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_DIVE = register("leviathan_dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_BITE = register("leviathan_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_BREATH = register("leviathan_breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_WHIRLPOOL = register("leviathan_whirlpool");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_CRYSTAL = register("leviathan_crystal");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_HURT = register("leviathan_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEVIATHAN_DEATH = register("leviathan_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_LEVIATHAN = register("music_leviathan");
    // L'Etoile mourante : ses attaques, sa mort et sa musique de combat
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_ERUPTION = register("star_eruption");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_PLASMA = register("star_plasma");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DWARFS = register("star_dwarfs");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_GRAVITY = register("star_gravity");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_CHARGE = register("star_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_BLAST = register("star_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_IGNITE = register("star_ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEATH = register("star_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_DYING_STAR = register("music_dying_star");
    // Le Chronarque : ses attaques, sa mort et sa musique de combat
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_TICK = register("chronarch_tick");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_BELL = register("chronarch_bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_STASIS = register("chronarch_stasis");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_ECHO = register("chronarch_echo");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_REWIND = register("chronarch_rewind");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_DERAIL = register("chronarch_derail");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_MIDNIGHT = register("chronarch_midnight");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONARCH_DEATH = register("chronarch_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_CHRONARCH = register("music_chronarch");
    // Le Devoreur d'etoiles : ses attaques, sa mort et sa musique de combat (sons provisoires en attendant les definitifs)
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_SUCTION = register("star_devourer_suction");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_BEAM = register("star_devourer_beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_MEMORY = register("star_devourer_memory");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_EATER = register("star_devourer_eater");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_SINGULARITY = register("star_devourer_singularity");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_ERODE = register("star_devourer_erode");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_EXHAUST = register("star_devourer_exhaust");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_DEVOURER_DEATH = register("star_devourer_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_STAR_DEVOURER = register("music_star_devourer");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Piko.id(name)));
    }

    private PikoSounds() {}
}
