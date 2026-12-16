package de.lardtom.propwash.bp.shim.input;

import com.mojang.blaze3d.platform.InputConstants;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputShimTest {
    @Test
    void selectionAndConfirmationUseGlfwKeys() {
        assertTrue(new KeyEvent(InputConstants.KEY_RETURN, 0, 0).isSelection());
        assertTrue(new KeyEvent(InputConstants.KEY_SPACE, 0, 0).isSelection());
        assertTrue(new KeyEvent(InputConstants.KEY_NUMPADENTER, 0, 0).isConfirmation());
        assertFalse(new KeyEvent(InputConstants.KEY_SPACE, 0, 0).isConfirmation());
        assertFalse(new KeyEvent(40, 0, 0).isSelection());
        assertTrue(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0).isEscape());
        assertTrue(new KeyEvent(InputConstants.KEY_TAB, 0, 0).isCycleFocus());
    }

    @Test
    void arrowsUseGlfwKeys() {
        assertTrue(new KeyEvent(InputConstants.KEY_LEFT, 0, 0).isLeft());
        assertTrue(new KeyEvent(InputConstants.KEY_RIGHT, 0, 0).isRight());
        assertTrue(new KeyEvent(InputConstants.KEY_UP, 0, 0).isUp());
        assertTrue(new KeyEvent(InputConstants.KEY_DOWN, 0, 0).isDown());
        assertFalse(new KeyEvent(80, 0, 0).isLeft());
    }

    @Test
    void modifiersUseGlfwBits() {
        KeyEvent shift = new KeyEvent(InputConstants.KEY_A, 0, InputWithModifiers.MOD_SHIFT);
        KeyEvent control = new KeyEvent(InputConstants.KEY_A, 0, InputWithModifiers.MOD_CONTROL);
        KeyEvent alt = new KeyEvent(InputConstants.KEY_A, 0, InputWithModifiers.MOD_ALT);
        assertTrue(shift.hasShiftDown());
        assertFalse(shift.hasControlDown());
        assertTrue(control.hasControlDown());
        assertTrue(alt.hasAltDown());
        assertFalse(alt.hasShiftDown());
    }

    @Test
    void shortcutsFollowPlatformQuirk() {
        int command = Inputs.MAC_OS ? InputWithModifiers.MOD_SUPER : InputWithModifiers.MOD_CONTROL;
        assertTrue(new KeyEvent(InputConstants.KEY_C, 0, command).isCopy());
        assertTrue(new KeyEvent(InputConstants.KEY_V, 0, command).isPaste());
        assertTrue(new KeyEvent(InputConstants.KEY_X, 0, command).isCut());
        assertTrue(new KeyEvent(InputConstants.KEY_A, 0, command).isSelectAll());
        assertFalse(new KeyEvent(InputConstants.KEY_C, 0, command | InputWithModifiers.MOD_SHIFT).isCopy());
        assertFalse(new KeyEvent(InputConstants.KEY_C, 0, 0).isCopy());
    }

    @Test
    void mouseEventCarriesButtonAndModifiers() {
        MouseButtonEvent event = new MouseButtonEvent(3.5, 7.25, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, InputWithModifiers.MOD_SHIFT));
        assertEquals(InputConstants.MOUSE_BUTTON_RIGHT, event.button());
        assertEquals(InputConstants.MOUSE_BUTTON_RIGHT, event.input());
        assertTrue(event.hasShiftDown());
        assertEquals(3.5, event.x());
        assertEquals(7.25, event.y());
        assertEquals(0, InputConstants.MOUSE_BUTTON_LEFT);
    }

    @Test
    void characterEvent() {
        CharacterEvent event = new CharacterEvent('ß');
        assertEquals("ß", event.codepointAsString());
        assertTrue(event.isAllowedChatCharacter());
        assertFalse(new CharacterEvent(0x1F600).isAllowedChatCharacter());
        assertFalse(new CharacterEvent('§').isAllowedChatCharacter());
    }

    @Test
    void doubleClickNeedsSameButtonQuickly() {
        Inputs.physicalPress(InputConstants.MOUSE_BUTTON_LEFT, 0);
        Inputs.physicalPress(InputConstants.MOUSE_BUTTON_LEFT, 0);
        assertTrue(Inputs.doubleClick());
        Inputs.physicalPress(InputConstants.MOUSE_BUTTON_RIGHT, 0);
        assertFalse(Inputs.doubleClick());
    }
}
