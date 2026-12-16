package de.lardtom.propwash.bp.gui.scene;

public final class BlockDisplayContext {
    private static final BlockDisplayContext DEFAULT = new BlockDisplayContext();

    private BlockDisplayContext() {
    }

    public static BlockDisplayContext create() {
        return DEFAULT;
    }
}
