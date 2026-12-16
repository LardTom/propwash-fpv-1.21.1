package de.lardtom.propwash.bp.content;

import de.lardtom.propwash.build.PartIndex;
import de.lardtom.propwash.build.PartInfo;
import de.lardtom.propwash.input.client.KeyDefaults;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExcludedPartsTest {
    private static final List<Path> DATA = List.of(Path.of("src/converted/resources"), Path.of("src/port/resources"),
            Path.of("../neoforge/src/main/resources"), Path.of("../fabric/src/main/resources"));

    @Test
    void partDataStaysForGoldenAndCalibration() {
        PartIndex.ensureBuiltins();
        for (String key : ExcludedParts.KEYS) {
            PartInfo part = PartIndex.byKey(key).orElseThrow(() -> new AssertionError("Teile-Daten fehlen: " + key));
            assertTrue(part.builtin(), key);
            assertTrue(ExcludedParts.excluded(part), key);
        }
    }

    @Test
    void onlyExcludedBuiltinPartsAreFiltered() {
        PartIndex.ensureBuiltins();
        List<PartInfo> builtin = PartIndex.all().stream().filter(PartInfo::builtin).toList();
        List<PartInfo> items = builtin.stream().filter(part -> !ExcludedParts.excluded(part)).toList();
        assertEquals(builtin.size() - ExcludedParts.KEYS.size(), items.size());
        assertTrue(items.stream().noneMatch(part -> ExcludedParts.KEYS.contains(part.key())));
        assertTrue(ExcludedParts.excluded(ResourceLocation.fromNamespaceAndPath("propwash", "action_cam_light")));
        assertTrue(ExcludedParts.excluded("propwash", "led_strip_paint"));
        assertFalse(ExcludedParts.excluded("justmoreparts", "led_strip"));
        assertFalse(ExcludedParts.excluded("propwash", "goggles_analog"));
    }

    @Test
    void noRecipeAdvancementLootOrTagNamesThem() throws IOException {
        for (Path root : DATA) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(root)) {
                for (Path file : walk.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".json")).toList()) {
                    String path = file.toString().replace('\\', '/');
                    if (path.contains("/lang/") || path.contains("/propwash_parts/")) {
                        continue;
                    }
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    for (String key : ExcludedParts.KEYS) {
                        assertFalse(text.contains("propwash:" + key), file + " nennt propwash:" + key);
                    }
                }
            }
        }
    }

    @Test
    void modesTabHasNoRecordRow() throws ClassNotFoundException {
        Class<?> rows = Class.forName("de.lardtom.propwash.input.client.screen.ModesTab$Row");
        for (Object row : rows.getEnumConstants()) {
            assertFalse(((Enum<?>) row).name().equals("RECORD"), "Modi-Tab zeigt noch die Aufnahme (Action-Cam)");
        }
        assertEquals("key.propwash.action_cam_record", KeyDefaults.ACTION_CAM_RECORD.mappingName());
    }
}
