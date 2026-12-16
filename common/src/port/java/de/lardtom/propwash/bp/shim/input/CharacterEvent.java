package de.lardtom.propwash.bp.shim.input;

import net.minecraft.util.StringUtil;

public record CharacterEvent(int codepoint, int modifiers) {
    public CharacterEvent(int codepoint) {
        this(codepoint, 0);
    }

    public String codepointAsString() {
        return Character.toString(this.codepoint);
    }

    public boolean isAllowedChatCharacter() {
        return this.codepoint <= Character.MAX_VALUE && StringUtil.isAllowedChatCharacter((char) this.codepoint);
    }
}
