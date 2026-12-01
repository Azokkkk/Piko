package fr.piko.client.stellaria.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.client.renderer.texture.OverlayTexture;
import org.junit.jupiter.api.Test;

/**
 * Le voile du Devoreur d'etoiles : le blanc de la charge de la supernova passe devant le rouge des coups (les joueurs le frappent pendant
 * toute la charge, et l'avertissement doit se voir) ; le rouge des coups reste le reste du temps ; mourant, aucun voile.
 */
class StarDevourerOverlayTest {
    private static final int RED = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(true));

    private static int white(float progress) {
        return OverlayTexture.pack(OverlayTexture.u(progress), OverlayTexture.v(false));
    }

    @Test
    void theSupernovaWhiteningWinsOverTheHurtFlash() {
        assertEquals(white(0.5f), StarDevourerRenderer.overlay(0.5f, true, false));
        assertEquals(white(0.95f), StarDevourerRenderer.overlay(0.95f, true, false));
    }

    @Test
    void theWhiteningShowsWhenNotHurt() {
        assertEquals(white(0.5f), StarDevourerRenderer.overlay(0.5f, false, false));
    }

    /**
     * Au tout debut de la charge (moins de 1/15, ses 7 premiers ticks), OverlayTexture.u arrondit le blanc a 0 : le voile prend alors le
     * premier cran de blanc, pour que l'avertissement se voie des le premier tick, touche ou non, au lieu de ne rien montrer du tout.
     */
    @Test
    void theChargeShowsFromItsFirstTick() {
        int faint = OverlayTexture.pack(1, OverlayTexture.v(false));
        assertEquals(0, OverlayTexture.u(0.03f));
        assertEquals(faint, StarDevourerRenderer.overlay(0.03f, true, false));
        assertEquals(faint, StarDevourerRenderer.overlay(0.03f, false, false));
        assertEquals(faint, StarDevourerRenderer.overlay(0.001f, true, false));
    }

    @Test
    void theHurtFlashStaysOutsideTheCharge() {
        assertEquals(RED, StarDevourerRenderer.overlay(0, true, false));
        assertEquals(OverlayTexture.NO_OVERLAY, StarDevourerRenderer.overlay(0, false, false));
    }

    @Test
    void dyingHasNoOverlay() {
        assertEquals(OverlayTexture.NO_OVERLAY, StarDevourerRenderer.overlay(0, true, true));
        assertEquals(OverlayTexture.NO_OVERLAY, StarDevourerRenderer.overlay(0.5f, true, true));
    }
}
