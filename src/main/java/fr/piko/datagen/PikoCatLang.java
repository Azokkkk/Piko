package fr.piko.datagen;

import fr.piko.registry.PikoItems;

/** Textes du PikoCat : croquettes, ameliorations, messages, chapitre du Codex et page JEI (francais, anglais). */
final class PikoCatLang {
    private static final String[][] CLAWS = {
            {"Griffes de stellarite", "Stellarite Claws"},
            {"Griffes d'acier stellaire", "Stellar Steel Claws"},
            {"Griffes de nébulite", "Nebulite Claws"},
            {"Griffes d'orichalque", "Orichalcum Claws"},
            {"Griffes d'astralium", "Astralium Claws"}};

    private PikoCatLang() {}

    static void add(StellariaLang.Keys k, StellariaLang.Items i) {
        k.key("entity.piko.pikocat", "PikoCat", "PikoCat");
        i.item(PikoItems.PIKOCAT_SPAWN_EGG, "Œuf d'apparition de PikoCat", "PikoCat Spawn Egg");
        i.item(PikoItems.STELLAR_KIBBLE, "Croquettes stellaires", "Stellar Kibble");
        for (int level = 0; level < CLAWS.length; level++) {
            i.item(PikoItems.PIKOCAT_CLAWS.get(level), CLAWS[level][0], CLAWS[level][1]);
        }
        i.item(PikoItems.PIKOCAT_COLLAR, "Collier stellaire", "Stellar Collar");
        i.item(PikoItems.PIKOCAT_BELL, "Clochette", "Little Bell");
        i.item(PikoItems.PIKOCAT_GOGGLES, "Lunettes stellaires", "Stellar Goggles");
        i.item(PikoItems.PIKOCAT_PADS, "Coussinets", "Paw Pads");
        k.key("message.piko.pikocat.already", "Tu as déjà un PikoCat : %s", "You already have a PikoCat: %s");
        k.key("message.piko.pikocat.not_yours", "Ce chat n'est pas à toi", "This cat isn't yours");
        k.key("message.piko.pikocat.none", "Tu n'as pas de PikoCat", "You don't have a PikoCat");
        k.key("message.piko.pikocat.coming", "Ton PikoCat arrive !", "Your PikoCat is on its way!");
        k.key("message.piko.pikocat.missing", "Ton PikoCat est introuvable", "Your PikoCat can't be found");
        k.key("message.piko.pikocat.no_room", "Pas de place pour ton PikoCat ici", "No room for your PikoCat here");
        k.key("message.piko.pikocat.on_shoulder", "Ton PikoCat est déjà sur ton épaule", "Your PikoCat is already on your shoulder");
        k.key("command.piko.pikocat.forgotten", "PikoCat de %s oublié", "Forgot %s's PikoCat");
        k.key("command.piko.pikocat.none", "%s n'a pas de PikoCat", "%s has no PikoCat");
        k.key("command.piko.pikocat.stored", "Le PikoCat de %s est dans sa poche ou sur son épaule : il n'est pas perdu",
                "%s's PikoCat is in their pocket or on their shoulder: it isn't lost");
        k.key("tooltip.piko.pikocat_upgrade.claws", "Au sol : %s dégâts", "On the ground: %s damage");
        k.key("tooltip.piko.pikocat_upgrade.collar", "+20 PV, se soigne hors combat", "+20 health, heals out of combat");
        k.key("tooltip.piko.pikocat_upgrade.bell", "Sur l'épaule : trouve le minerai le plus proche", "On your shoulder: finds the nearest ore");
        k.key("tooltip.piko.pikocat_upgrade.goggles", "Sur l'épaule : vision nocturne", "On your shoulder: night vision");
        k.key("tooltip.piko.pikocat_upgrade.pads", "Sur l'épaule : dégâts de chute divisés par deux", "On your shoulder: halves your fall damage");
        k.key("codex.piko.pikocat.title", "PikoCat", "PikoCat");
        k.key("codex.piko.pikocat.text", "Le PikoCat est la mascotte de Piko, un seul par joueur. Fabrique des croquettes stellaires (1 poisson cru + 1 poudre de stellarite → 4) et donne-en une à ton chat apprivoisé : il devient un PikoCat, garde son nom et naît violet.\n"
                + "Ses ordres : clic droit main vide, il s'assoit ou se relève ; avec une croquette, il reprend 4 PV ; avec un colorant, il change de couleur (16 au choix) ; avec une amélioration, il la pose ; avec la clé à molette, il te les rend toutes.\n"
                + "Les améliorations : des griffes (4 à 9 dégâts selon le métal ; sans griffes, il ne se bat pas) et le collier (+20 PV, il se soigne hors combat). Sur l'épaule seulement : la clochette (le minerai le plus proche brille), les lunettes (vision nocturne) et les coussinets (dégâts de chute divisés par deux).\n"
                + "Accroupi + clic droit main vide : il monte sur ton épaule. Accroupis-toi deux fois de suite : il redescend.\n"
                + "Il ne te quitte jamais : il te suit à travers portails et téléportations. S'il est loin, accroupi + clic droit avec les croquettes (tu secoues le sachet) : il accourt d'où qu'il soit, même assis. 10 s entre deux appels.\n"
                + "À 0 PV, il ne meurt pas : il dort une minute, puis se réveille avec la moitié de ses PV.",
                "The PikoCat is Piko's mascot, one per player. Craft Stellar Kibble (1 raw fish + 1 stellarite dust → 4) and give one to your tamed cat: it becomes a PikoCat, keeps its name and starts out purple.\n"
                + "Its orders: right-click with an empty hand and it sits or stands up; with kibble, it heals 4 health; with a dye, it changes color (16 to choose from); with an upgrade, it puts it on; with the Piko Wrench, it gives them all back.\n"
                + "Upgrades: claws (4 to 9 damage depending on the metal; without claws it won't fight) and the collar (+20 health, heals out of combat). On your shoulder only: the bell (the nearest ore glows), the goggles (night vision) and the pads (half fall damage).\n"
                + "Sneak + right-click with an empty hand: it climbs onto your shoulder. Sneak twice in a row: it hops down.\n"
                + "It never leaves you: it follows you through portals and teleports. If it is far away, sneak + right-click with the kibble (you shake the bag): it runs to you from anywhere, even when sitting. 10 s between calls.\n"
                + "At 0 health it doesn't die: it sleeps for a minute, then wakes up with half its health.");
        k.key("jei.piko.info.stellar_kibble", "Donne une croquette à ton chat apprivoisé : il devient un PikoCat (un seul par joueur). Donnée au PikoCat, elle lui rend 4 PV. Accroupi + clic droit dans le vide, tu secoues le sachet : ton PikoCat accourt d'où qu'il soit. Rien n'est consommé, et il faut attendre 10 s entre deux appels.",
                "Give one to your tamed cat: it becomes a PikoCat (one per player). Fed to your PikoCat, it heals 4 health. Sneak + right-click in the air to shake the bag: your PikoCat runs to you from anywhere. Nothing is used up, and there are 10 s between calls.");
    }
}
