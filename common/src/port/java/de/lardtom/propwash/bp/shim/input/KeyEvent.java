package de.lardtom.propwash.bp.shim.input;

public record KeyEvent(int key, int scancode, int modifiers) implements InputWithModifiers {
    @Override
    public int input() {
        return this.key;
    }
}
