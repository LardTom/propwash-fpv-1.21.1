package de.lardtom.propwash.dev;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.platform.Services;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class SelfTest {
    public static final String PROPERTY = "propwash.selftest";
    public static final String SMOKE_PROPERTY = "propwash.smoketest";
    public static final String ONLY_PROPERTY = "propwash.selftest.only";
    public static final String LIST_PROPERTY = "propwash.selftest.list";
    public static final String RESULT_FILE = "propwash-selftest-result.txt";
    public static final String STEPS_FILE = "propwash-selftest-steps.md";
    private static final List<Step> STEPS = new ArrayList<>();

    private SelfTest() {
    }

    public static boolean enabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    public static boolean smokeEnabled() {
        return Boolean.getBoolean(SMOKE_PROPERTY);
    }

    public static boolean listOnly() {
        return Boolean.getBoolean(LIST_PROPERTY);
    }

    public static @Nullable String filter() {
        String only = System.getProperty(ONLY_PROPERTY);
        return only == null || only.isBlank() ? null : only.trim();
    }

    public static void step(String name, int maxTicks, StepBody body) {
        STEPS.add(new Step(name, maxTicks, body));
    }

    public static int registeredCount() {
        return STEPS.size();
    }

    public static List<Step> selectedSteps() {
        String only = filter();
        if (only == null) {
            return List.copyOf(STEPS);
        }
        List<String> include = new ArrayList<>();
        List<String> exclude = new ArrayList<>();
        for (String part : only.split(",")) {
            String prefix = part.trim();
            if (prefix.startsWith("!")) {
                exclude.add(prefix.substring(1).trim());
            } else if (!prefix.isEmpty()) {
                include.add(prefix);
            }
        }
        List<Step> out = new ArrayList<>();
        for (Step step : STEPS) {
            boolean in = include.isEmpty() || include.stream().anyMatch(step.name()::startsWith);
            boolean excluded = exclude.stream().anyMatch(step.name()::startsWith);
            if (in && !excluded) {
                out.add(step);
            }
        }
        return out;
    }

    public static String describe(String platform) {
        StringBuilder text = new StringBuilder();
        text.append("# Propwash-Selbsttest (").append(platform).append(")\n\n");
        text.append(String.format(Locale.ROOT, "%d Schritte%s\n\n", STEPS.size(), filter() == null ? "" : ", Filter " + filter()));
        int index = 1;
        for (Step step : STEPS) {
            text.append(index++).append(". ").append(step.name()).append(" (höchstens ").append(step.maxTicks()).append(" Ticks)\n");
        }
        return text.toString();
    }

    public static void writeResult(String result) {
        try {
            Files.writeString(Services.PLATFORM.getGameDir().resolve(RESULT_FILE), result + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Constants.LOG.error("[Selbsttest] Ergebnisdatei nicht geschrieben", e);
        }
    }

    public static void writeSteps(String platform) {
        try {
            Files.writeString(Services.PLATFORM.getGameDir().resolve(STEPS_FILE), describe(platform), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Constants.LOG.warn("[Selbsttest] Schrittliste nicht geschrieben: {}", e.toString());
        }
    }

    public static Map<String, Object> newState() {
        return new HashMap<>();
    }

    @FunctionalInterface
    public interface StepBody {
        StepResult tick(StepContext ctx);
    }

    public interface StepContext {
        int tick();

        @Nullable MinecraftServer server();

        Map<String, Object> state();

        void log(String message);

        default CompletableFuture<Void> onServer(Consumer<MinecraftServer> action) {
            MinecraftServer server = this.server();
            if (server == null) {
                return CompletableFuture.failedFuture(new IllegalStateException("kein integrierter Server"));
            }
            return server.submit(() -> action.accept(server));
        }
    }

    public record Step(String name, int maxTicks, StepBody body) {
    }

    public enum Status { PASS, FAIL, PENDING }

    public record StepResult(Status status, String message) {
        public static StepResult pass() {
            return new StepResult(Status.PASS, "");
        }

        public static StepResult fail(String message) {
            return new StepResult(Status.FAIL, message);
        }

        public static StepResult pending() {
            return new StepResult(Status.PENDING, "");
        }

        public static StepResult check(boolean ok, String message) {
            return ok ? pass() : fail(message);
        }
    }
}
