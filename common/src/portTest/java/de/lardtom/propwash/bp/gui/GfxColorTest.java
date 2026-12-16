package de.lardtom.propwash.bp.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class GfxColorTest {
    @Test
    void whiteMatchesArgbWhite() {
        assertEquals(0xFFFFFFFF, Gfx.white(1.0F));
        assertEquals(0x00FFFFFF, Gfx.white(0.0F));
        assertEquals(0x7FFFFFFF, Gfx.white(0.5F));
    }

    @Test
    void multiplyMatchesArgbMultiply() {
        assertEquals(0xFF000000, Gfx.multiply(0xFF000000, 0xFFFFFFFF));
        assertEquals(0x80FFFFFF, Gfx.multiply(0x80FFFFFF, 0xFFFFFFFF));
        assertEquals(0x40404040, Gfx.multiply(0x80808080, 0x80808080));
    }

    @Test
    void pipelinesAreDistinct() {
        assertNotSame(RenderPipelines.GUI, RenderPipelines.GUI_TEXTURED);
        assertEquals("gui_textured", RenderPipelines.GUI_TEXTURED.name());
    }
}
