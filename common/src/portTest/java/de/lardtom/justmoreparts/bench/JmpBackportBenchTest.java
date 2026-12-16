package de.lardtom.justmoreparts.bench;

import de.lardtom.justmoreparts.preset.JmpPresets;
import de.lardtom.propwash.api.build.BuildCheck;
import de.lardtom.propwash.api.build.BuildSpec;
import de.lardtom.propwash.api.build.BuildStats;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JmpBackportBenchTest {
    private static final String[] DEADCAT_8S = {"lr_7_deadcat", "stack_30_8s_100a", "m2807_1100", "p178_40_2b_cfn", "digital_lr"};
    private static final String[] XCLASS_13H = {"xclass_13_h", "stack_30_8s_100a", "m4214_400", "p330_60_3b_cfn", "digital_lr"};

    record Corridor(double massMin, double massMax, double twMin, double twMax, double hoverMin, double hoverMax, double hoverTimeMin,
                    double hoverTimeMax, double cruiseMin, double cruiseMax, double topMin, double topMax, double propsMax) {
    }

    private static Corridor corridor(String preset) {
        return switch (preset) {
            case "lr7_8s" -> new Corridor(800, 950, 9, 13, 18, 25, 15, 23, 9, 14, 130, 170, 10);
            case "xclass13h_8s" -> new Corridor(1600, 3400, 5, 9, 25, 40, 12, 26, 8, 18, 100, 140, 20);
            default -> throw new IllegalArgumentException(preset);
        };
    }

    private static BuildSpec spec(String[] parts, String battery) {
        return Bench.spec(parts[0], parts[1], parts[2], parts[3], parts[4], battery);
    }

    private static Set<String> warnings(BuildSpec spec) {
        Set<String> out = new LinkedHashSet<>(Bench.check(spec).warnings());
        out.addAll(Bench.stats(spec).warnings());
        return Bench.withoutEscHeat(out, spec);
    }

    private static void range(List<String> out, String what, double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            out.add(String.format(Locale.ROOT, "%s %.2f außerhalb %.2f..%.2f", what, value, min, max));
        }
    }

    @Test
    void exactlyTheTwoBackportPresetsShareStackAndVideo() {
        assertEquals(List.of("lr7_8s", "xclass13h_8s"), JmpPresets.ALL.stream().map(JmpPresets.Entry::path).toList());
        for (JmpPresets.Entry entry : JmpPresets.ALL) {
            assertEquals("stack_30_8s_100a", entry.stack(), entry.path());
            assertEquals("digital_lr", entry.video(), entry.path());
        }
    }

    @Test
    void presetsStayInsideTheTargetCorridors() {
        List<String> failures = new ArrayList<>();
        System.out.println(Bench.header());
        for (JmpPresets.Entry entry : JmpPresets.ALL) {
            BuildSpec spec = entry.build();
            System.out.println(Bench.row(entry.path(), spec));
            BuildCheck check = Bench.check(spec);
            if (!check.known() || !check.buildable()) {
                failures.add(entry.path() + " nicht baubar " + check.unknownParts() + check.problems());
                continue;
            }
            BuildStats s = Bench.stats(spec);
            Corridor c = corridor(entry.path());
            List<String> out = new ArrayList<>();
            range(out, "Masse", s.massGrams(), c.massMin(), c.massMax());
            range(out, "T/W", s.thrustToWeight(), c.twMin(), c.twMax());
            range(out, "Schwebegas", s.hoverThrottlePercent(), c.hoverMin(), c.hoverMax());
            range(out, "Schweben", s.hoverFlightTimeMin(), c.hoverTimeMin(), c.hoverTimeMax());
            range(out, "Reise", s.cruiseFlightTimeMin(), c.cruiseMin(), c.cruiseMax());
            range(out, "Topspeed", s.topSpeedKmh(), c.topMin(), c.topMax());
            if (!(s.propsInViewPercent() < c.propsMax())) {
                out.add(String.format(Locale.ROOT, "Props im Bild %.1f %%", s.propsInViewPercent()));
            }
            Set<String> warnings = warnings(spec);
            if (!warnings.isEmpty()) {
                out.add("Warnungen " + warnings);
            }
            if (!out.isEmpty()) {
                failures.add(entry.path() + " " + out);
            }
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    @Test
    void eightCellPacksOnTheBackportFrames() {
        assertTrue(warnings(spec(DEADCAT_8S, "b8s_2200")).isEmpty(), "7″ mit 100-A-Stack und 8S 2200: keine Warnung");
        assertTrue(warnings(spec(XCLASS_13H, "b8s_5000")).isEmpty(), "13″ H-Frame mit 8S 5000: keine Warnung");
        assertTrue(Bench.stats(spec(XCLASS_13H, "b8s_5000")).hoverFlightTimeMin() >= 12.0);
        assertTrue(warnings(spec(XCLASS_13H, "b8s_2200")).contains("battery_undersized"));
        BuildCheck heavy = Bench.check(spec(DEADCAT_8S, "b8s_5000"));
        assertFalse(heavy.buildable(), "8S 5000 (987 g) passt nicht auf den 7″ (Akku ≤ 650 g)");
        BuildStats light = Bench.stats(spec(DEADCAT_8S, "b8s_2200"));
        BuildStats big = Bench.stats(spec(XCLASS_13H, "b8s_5000"));
        assertTrue(light.massGrams() < big.massGrams() && light.thrustToWeight() > big.thrustToWeight());
    }
}
