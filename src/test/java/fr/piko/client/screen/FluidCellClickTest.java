package fr.piko.client.screen;

import static fr.piko.client.screen.FluidCellClick.Action.FILL_OR_EMPTY;
import static fr.piko.client.screen.FluidCellClick.Action.NOTHING;
import static fr.piko.client.screen.FluidCellClick.Action.OPEN_PLAN;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

/** La decision d'un clic sur la grille de l'onglet liquides : quel bouton, Ctrl, la main, et si la case est fabricable. */
class FluidCellClickTest {
    private static final int LEFT = GLFW.GLFW_MOUSE_BUTTON_LEFT;

    @Test
    void ctrlClickWithAContainerInHandOpensThePlanAndLeavesTheContainerAlone() {
        // le conteneur n'est ni rempli ni vide : l'action est « ouvrir le plan », pas « remplir ou vider »
        assertEquals(OPEN_PLAN, FluidCellClick.of(LEFT, true, false, true));
    }

    @Test
    void aContainerWithoutCtrlFillsOrEmptiesEvenOnACraftableFluid() {
        assertEquals(FILL_OR_EMPTY, FluidCellClick.of(LEFT, false, false, true));
        assertEquals(FILL_OR_EMPTY, FluidCellClick.of(LEFT, false, false, false));
    }

    @Test
    void ctrlOnAFluidTheNetworkCannotCraftStillFillsOrEmpties() {
        assertEquals(FILL_OR_EMPTY, FluidCellClick.of(LEFT, true, false, false));
    }

    @Test
    void anEmptyHandOnACraftableFluidOpensThePlanWithOrWithoutCtrl() {
        assertEquals(OPEN_PLAN, FluidCellClick.of(LEFT, false, true, true));
        assertEquals(OPEN_PLAN, FluidCellClick.of(LEFT, true, true, true));
    }

    @Test
    void anEmptyHandOnAFluidTheNetworkCannotCraftDoesNothing() {
        assertEquals(NOTHING, FluidCellClick.of(LEFT, false, true, false));
        assertEquals(NOTHING, FluidCellClick.of(LEFT, true, true, false));
    }

    @Test
    void everyOtherButtonDoesNothingWhateverTheStateOfTheClick() {
        // le clic droit, le clic milieu et les boutons du bord : jamais le plan, jamais un conteneur
        for (int button : new int[] {GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, 3, 4, 7}) {
            for (boolean ctrl : new boolean[] {false, true}) {
                for (boolean handEmpty : new boolean[] {false, true}) {
                    for (boolean craftable : new boolean[] {false, true}) {
                        assertEquals(NOTHING, FluidCellClick.of(button, ctrl, handEmpty, craftable),
                                "bouton " + button + ", Ctrl " + ctrl + ", main vide " + handEmpty + ", fabricable " + craftable);
                    }
                }
            }
        }
    }
}
