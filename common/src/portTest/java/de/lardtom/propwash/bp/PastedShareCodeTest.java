package de.lardtom.propwash.bp;

import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.ui.NumberEntry;
import de.lardtom.propwash.ui.TunePresets;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PastedShareCodeTest {
    private static final String PW1 = "PW1-04002-GR11D-K74SB-5EDT7-JV35B-WTG22-3KEHG-P6TTZ-6CR02-2KD68-S30DT-Z64VK-AC010-SR3AC-AZ6DH-022V1-DSGPR-VV7BX-S62RV-50446-4DKKB-WRK6C-1G000-H23NQ";
    private static final String PW2 = "PW26Nnq88PGI91DMWZEsVC2rZlP7Bq2a9GosBZmpxkOa4zvubUYHqScfmnw6XhX43iVl";
    private static final String PW3 = "PW3-02lVAldkcxCBH";
    private static final String PW3_CREATIVE = "PW3-EHLnypnqZNwoVbqH8KmXnE0rHpxeoX61bTFAAgbGT9IqeYDYwBEsQdbq2w4mpfZOJElgDYhkSUbolwBCgEnfqIm8v";
    private static final String PWD1 = "PWD1-FctBCoQwDADAex4Taqs9LOQtkkpl3aUmpFHx9-J1YAr3iqtxq3R9RXTOE5TX1ETpd3RvYlXZvH90SHMssO3VfGO8-aKYxilDExfD_0kxhwDvxMUp4BATPA";
    private static final double MIN = 0.0;
    private static final double MAX = 100.0;

    private static List<String> pasted() {
        List<String> out = new ArrayList<>();
        for (String code : List.of(PW1, PW2, PW3, PW3_CREATIVE, PWD1)) {
            out.add(code);
            out.add("  " + code + "\n");
            out.add(code.substring(0, code.length() / 2));
        }
        return out;
    }

    @Test
    void presetPanelRejectsShareCodes() {
        for (String code : pasted()) {
            assertTrue(assertDoesNotThrow(() -> TunePresets.decode(code)).isEmpty(), code);
        }
    }

    @Test
    void paintScreenRejectsShareCodes() {
        for (String code : pasted()) {
            assertTrue(assertDoesNotThrow(() -> DronePaint.fromText(code)).isEmpty(), code);
        }
    }

    @Test
    void numberEditorKeepsOnlyANumberInRange() {
        for (String code : pasted()) {
            for (boolean decimals : new boolean[] {true, false}) {
                NumberEntry entry = new NumberEntry("", '.', decimals, true);
                assertDoesNotThrow(() -> entry.insert(code), code);
                String text = entry.text();
                assertTrue(text.length() <= NumberEntry.MAX_LENGTH, code);
                assertTrue(text.matches(decimals ? "-?[0-9]*[.]?[0-9]*" : "-?[0-9]*"), text);
                NumberEntry.Result result = assertDoesNotThrow(() -> entry.evaluate(MIN, MAX), code);
                assertNotNull(result.status(), code);
                if (result.usable()) {
                    assertTrue(result.value() >= MIN && result.value() <= MAX, text);
                } else {
                    assertTrue(Double.isNaN(result.value()), text);
                }
            }
        }
    }
}
