package de.lardtom.propwash.bp;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.network.ProtocolVersionPayload;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProtocolVersionTest {
    @Test
    void backportProtocolIsOffsetPlusMain() {
        assertEquals(ProtocolVersionPayload.BACKPORT_OFFSET + Constants.PROTOCOL_VERSION, ProtocolVersionPayload.localProtocol());
    }

    @Test
    void baseIsMainProtocol20() {
        assertEquals(20, Constants.PROTOCOL_VERSION);
        assertEquals(1020, ProtocolVersionPayload.localProtocol());
    }
}
