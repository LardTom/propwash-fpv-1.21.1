package de.lardtom.propwash.bp.shim.input;

public record MouseButtonInfo(int button, int modifiers) implements InputWithModifiers {
    @Override
    public int input() {
        return this.button;
    }
}
