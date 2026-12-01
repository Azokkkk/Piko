package fr.piko.test;

import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/** Aides communes aux tests du Leviathan du neant : ou naissent ses Leviathans dans la boite d'un test, et un Leviathan neuf. */
final class LeviathanTestKit {
    private LeviathanTestKit() {}

    /**
     * Ou naissent les Leviathans des tests : dans la boite de {@code empty7} (7 x 7 x 7), pas de {@code empty} (3 x 3 x 3, dont ce point
     * est a un bloc dehors). Le lanceur ne garde charges que les chunks de la boite du test : quand la boite est au bord de son chunk,
     * un Leviathan ajoute de l'autre cote n'est pas suivi par le niveau tant que ce chunk n'est pas accessible, ni lui ni ses parties
     * ({@code getEntityOrPart} ne les trouve pas, sans qu'il soit retire). Les tests qui le cherchent par son numero prennent donc
     * {@code empty7}, comme ceux de l'Archonte, et {@link #leviathan} verifie que le niveau le suit.
     */
    static final BlockPos BOSS = new BlockPos(3, 2, 3);

    /** Un Leviathan neuf a {@link #BOSS}, qui doit etre suivi par le niveau (sinon le test n'est pas isole, voir {@link #BOSS}). */
    static VoidLeviathan leviathan(GameTestHelper helper) {
        VoidLeviathan leviathan = helper.spawn(PikoEntities.VOID_LEVIATHAN.get(), BOSS);
        helper.assertTrue(helper.getLevel().getEntity(leviathan.getUUID()) == leviathan,
                "le niveau suit le Leviathan, donc son chunk est charge ; pas le cas en " + leviathan.blockPosition());
        return leviathan;
    }
}
