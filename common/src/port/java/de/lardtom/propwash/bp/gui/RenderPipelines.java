package de.lardtom.propwash.bp.gui;

public final class RenderPipelines {
    public static final RenderPipeline GUI = new RenderPipeline("gui");
    public static final RenderPipeline GUI_TEXTURED = new RenderPipeline("gui_textured");
    public static final RenderPipeline GUI_INVERT = new RenderPipeline("gui_invert");
    public static final RenderPipeline GUI_TEXT_HIGHLIGHT = new RenderPipeline("gui_text_highlight");

    private RenderPipelines() {
    }
}
