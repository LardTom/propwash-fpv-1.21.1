package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.client.ClientEvents;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class SelfTestRunner {
    public static final String WORLD_NAME = "Propwash Selftest";
    private static final long WATCHDOG_MILLIS = 20L * 60L * 1000L;
    private static final long SMOKE_WATCHDOG_MILLIS = 5L * 60L * 1000L;
    private static final long EXIT_GRACE_MILLIS = 120L * 1000L;
    private static final int GLOBAL_TIMEOUT_TICKS = 20 * 60 * 15;
    private static final int TITLE_TIMEOUT_TICKS = 20 * 120;
    private static final int CREATE_TIMEOUT_TICKS = 20 * 60;
    private static final int WORLD_TIMEOUT_TICKS = 20 * 180;
    private static final int LEAVE_TIMEOUT_TICKS = 20 * 60;
    private static final int SETTLE_TICKS = 40;
    private static final String LOAD_WARNINGS_SCREEN = "net.neoforged.neoforge.client.gui.LoadingErrorScreen";

    private enum Phase { WAIT_TITLE, WAIT_CREATE, WAIT_WORLD, SETTLE, RUN, WAIT_LEFT, FINISH, DONE }

    private static Phase phase = Phase.WAIT_TITLE;
    private static int totalTicks;
    private static int phaseTicks;
    private static List<SelfTest.Step> steps = List.of();
    private static int stepIndex;
    private static int stepTicks;
    private static Map<String, Object> stepState = SelfTest.newState();
    private static final List<String> FAILURES = new ArrayList<>();
    private static int passed;
    private static boolean smoke;
    private static boolean installed;
    private static volatile boolean finished;
    private static volatile long finishedAt;

    private SelfTestRunner() {
    }

    public static void install() {
        if (SelfTest.enabled()) {
            start(false);
        }
    }

    public static void installSmoke() {
        if (SelfTest.smokeEnabled()) {
            start(true);
        }
    }

    private static void start(boolean smokeMode) {
        if (installed) {
            return;
        }
        installed = true;
        smoke = smokeMode;
        Constants.LOG.info("[Selbsttest] {} aktiv ({})", smoke ? "Rauchtest" : "Selbsttest", Services.PLATFORM.getPlatformName());
        ClientEvents.TICK_END.register(SelfTestRunner::tick);
        long timeout = smoke ? SMOKE_WATCHDOG_MILLIS : WATCHDOG_MILLIS;
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(timeout);
            } catch (InterruptedException e) {
                return;
            }
            if (!finished) {
                Constants.LOG.error("{} FAIL Watchdog: Client hängt (Phase {})", marker(), phase);
                SelfTest.writeResult("FAIL Watchdog: Client hängt in Phase " + phase);
                Runtime.getRuntime().halt(3);
            }
        }, "Propwash-Selftest-Watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
        Thread exitGuard = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException e) {
                    return;
                }
                long done = finishedAt;
                if (done > 0L && System.currentTimeMillis() - done > EXIT_GRACE_MILLIS) {
                    Constants.LOG.error("{} Spiel beendet sich nach dem Ergebnis nicht, beende den Prozess", marker());
                    Runtime.getRuntime().halt(0);
                }
            }
        }, "Propwash-Selftest-Exit");
        exitGuard.setDaemon(true);
        exitGuard.start();
    }

    private static String marker() {
        return smoke ? "PROPWASH SMOKE" : "PROPWASH SELFTEST";
    }

    private static void tick(Minecraft mc) {
        totalTicks++;
        phaseTicks++;
        try {
            if (totalTicks > GLOBAL_TIMEOUT_TICKS && phase.ordinal() < Phase.WAIT_LEFT.ordinal()) {
                FAILURES.add("Zeitüberschreitung in Phase " + phase + " (Screen: " + screenName(mc) + ")");
                leaveWorld(mc);
            }
            switch (phase) {
                case WAIT_TITLE -> waitTitle(mc);
                case WAIT_CREATE -> waitCreate(mc);
                case WAIT_WORLD -> waitWorld(mc);
                case SETTLE -> {
                    if (phaseTicks >= SETTLE_TICKS) {
                        steps = smoke ? List.of() : SelfTest.selectedSteps();
                        Constants.LOG.info("[Selbsttest] Welt betreten, {}", smoke ? "Rauchtest ohne Schritte" : "starte " + steps.size() + " Schritte");
                        startStep(0);
                        setPhase(Phase.RUN);
                    }
                }
                case RUN -> {
                    if (runStep(mc)) {
                        leaveWorld(mc);
                    }
                }
                case WAIT_LEFT -> {
                    if (mc.level == null && mc.player == null && mc.getSingleplayerServer() == null && phaseTicks > 5) {
                        Constants.LOG.info("[Selbsttest] Welt verlassen nach {} Ticks", phaseTicks);
                        setPhase(Phase.FINISH);
                    } else if (phaseTicks > LEAVE_TIMEOUT_TICKS) {
                        FAILURES.add("Welt nicht verlassen (Screen: " + screenName(mc) + ")");
                        setPhase(Phase.FINISH);
                    }
                }
                case FINISH -> finish(mc);
                case DONE -> {
                }
            }
        } catch (Throwable t) {
            Constants.LOG.error("[Selbsttest] Fehler im Runner (Phase {})", phase, t);
            if (phase.ordinal() < Phase.WAIT_LEFT.ordinal()) {
                FAILURES.add("Runner-Fehler in Phase " + phase + ": " + t);
                leaveWorld(mc);
            } else if (phase.ordinal() < Phase.FINISH.ordinal()) {
                FAILURES.add("Runner-Fehler in Phase " + phase + ": " + t);
                setPhase(Phase.FINISH);
            } else if (phase != Phase.DONE) {
                setPhase(Phase.DONE);
                mc.stop();
            }
        }
    }

    private static void waitTitle(Minecraft mc) {
        if (mc.screen instanceof TitleScreen && phaseTicks > 10) {
            if (!smoke) {
                SelfTest.writeSteps(Services.PLATFORM.getPlatformName());
            }
            if (!smoke && SelfTest.listOnly()) {
                Constants.LOG.info("[Selbsttest] Liste: {} Schritte in {}, keine Welt", SelfTest.registeredCount(), SelfTest.STEPS_FILE);
                finished = true;
                SelfTest.writeResult("PASS Liste: " + SelfTest.registeredCount() + " Schritte in " + SelfTest.STEPS_FILE);
                finishedAt = System.currentTimeMillis();
                setPhase(Phase.DONE);
                mc.stop();
                return;
            }
            if (!smoke && SelfTest.selectedSteps().isEmpty()) {
                FAILURES.add("Filter '" + SelfTest.filter() + "' passt auf keinen Schritt (Liste: " + SelfTest.STEPS_FILE + ")");
                setPhase(Phase.FINISH);
                return;
            }
            deleteOldWorlds(mc);
            Constants.LOG.info("[Selbsttest] öffne die Welterstellung");
            CreateWorldScreen.openFresh(mc, new TitleScreen());
            setPhase(Phase.WAIT_CREATE);
        } else if (phaseTicks % 20 == 0 && continueAfterLoadWarnings(mc.screen)) {
            Constants.LOG.warn("[Selbsttest] Warnungen beim Laden der Mods übergangen (nur Warnungen, keine Fehler)");
        } else if (phaseTicks > TITLE_TIMEOUT_TICKS) {
            FAILURES.add("Titelbildschirm nicht erreicht, aktueller Screen: " + screenName(mc));
            setPhase(Phase.FINISH);
        }
    }

    private static void waitCreate(Minecraft mc) {
        if (mc.screen instanceof CreateWorldScreen screen) {
            WorldCreationUiState ui = screen.getUiState();
            ui.setName(WORLD_NAME);
            Holder<WorldPreset> flat = ui.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT);
            ui.setWorldType(new WorldCreationUiState.WorldTypeEntry(flat));
            ui.setSeed("1");
            ui.setGenerateStructures(false);
            ui.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
            GameRules rules = ui.getGameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            Constants.LOG.info("[Selbsttest] lege Welt '{}' an", ui.getTargetFolder());
            if (!pressButton(screen, Component.translatable("selectWorld.create").getString())) {
                throw new IllegalStateException("Knopf 'selectWorld.create' nicht gefunden");
            }
            setPhase(Phase.WAIT_WORLD);
        } else if (phaseTicks > CREATE_TIMEOUT_TICKS) {
            FAILURES.add("Welterstellung nicht geöffnet, aktueller Screen: " + screenName(mc));
            setPhase(Phase.FINISH);
        }
    }

    private static void waitWorld(Minecraft mc) {
        Screen screen = mc.screen;
        if (screen instanceof ConfirmScreen confirm && phaseTicks % 20 == 0) {
            Constants.LOG.info("[Selbsttest] bestätige {}", confirm.getTitle().getString());
            pressButton(confirm, CommonComponents.GUI_YES.getString());
        }
        if (mc.player != null && mc.level != null && screen == null) {
            Constants.LOG.info("[Selbsttest] Welt geladen nach {} Ticks", phaseTicks);
            setPhase(Phase.SETTLE);
        } else if (phaseTicks > WORLD_TIMEOUT_TICKS) {
            FAILURES.add("Welt nicht geladen, aktueller Screen: " + screenName(mc));
            leaveWorld(mc);
        }
    }

    private static void leaveWorld(Minecraft mc) {
        setPhase(Phase.WAIT_LEFT);
        if (mc.level != null) {
            Constants.LOG.info("[Selbsttest] verlasse die Welt");
            mc.tell(() -> {
                boolean local = mc.isLocalServer();
                if (mc.level != null) {
                    mc.level.disconnect();
                }
                if (local) {
                    mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
                } else {
                    mc.disconnect();
                }
                mc.setScreen(new TitleScreen());
            });
        }
    }

    private static void deleteOldWorlds(Minecraft mc) {
        Path saves = mc.getLevelSource().getBaseDir();
        if (!Files.isDirectory(saves)) {
            return;
        }
        try (Stream<Path> worlds = Files.list(saves)) {
            for (Path world : worlds.filter(p -> p.getFileName().toString().startsWith(WORLD_NAME)).toList()) {
                try (Stream<Path> files = Files.walk(world)) {
                    for (Path p : files.sorted(Comparator.reverseOrder()).toList()) {
                        Files.deleteIfExists(p);
                    }
                }
            }
        } catch (IOException e) {
            Constants.LOG.warn("[Selbsttest] alte Welten nicht gelöscht: {}", e.toString());
        }
    }

    private static boolean pressButton(Screen screen, String text) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof Button button && text.equals(button.getMessage().getString())) {
                button.onPress();
                return true;
            }
        }
        return false;
    }

    private static void startStep(int index) {
        stepIndex = index;
        stepTicks = 0;
        stepState = SelfTest.newState();
        if (index < steps.size()) {
            Constants.LOG.info("[Selbsttest] Schritt {}/{}: {}", index + 1, steps.size(), steps.get(index).name());
        }
    }

    private static boolean runStep(Minecraft mc) {
        if (stepIndex >= steps.size()) {
            return true;
        }
        SelfTest.Step step = steps.get(stepIndex);
        SelfTest.StepResult result;
        try {
            result = step.body().tick(new Context(stepTicks, mc.getSingleplayerServer(), stepState, step.name()));
        } catch (Throwable t) {
            Constants.LOG.error("[Selbsttest] Schritt '{}' warf", step.name(), t);
            result = SelfTest.StepResult.fail("Ausnahme: " + t);
        }
        stepTicks++;
        switch (result.status()) {
            case PASS -> {
                passed++;
                Constants.LOG.info("[Selbsttest] PASS {} ({} Ticks)", step.name(), stepTicks);
                startStep(stepIndex + 1);
            }
            case FAIL -> {
                FAILURES.add(step.name() + ": " + result.message());
                Constants.LOG.error("[Selbsttest] FAIL {}: {}", step.name(), result.message());
                startStep(stepIndex + 1);
            }
            case PENDING -> {
                if (stepTicks >= step.maxTicks()) {
                    FAILURES.add(step.name() + ": Zeitüberschreitung nach " + step.maxTicks() + " Ticks");
                    Constants.LOG.error("[Selbsttest] FAIL {}: Zeitüberschreitung", step.name());
                    startStep(stepIndex + 1);
                }
            }
        }
        return stepIndex >= steps.size();
    }

    private static void finish(Minecraft mc) {
        finished = true;
        String window = TestWindow.failure();
        if (window != null) {
            FAILURES.add(window);
        }
        Constants.LOG.info("[Selbsttest] {}", TestWindow.summary());
        String result;
        if (smoke && FAILURES.isEmpty()) {
            result = "PASS";
            Constants.LOG.info("PROPWASH SMOKE PASS (Welt angelegt, betreten und verlassen, {})", Services.PLATFORM.getPlatformName());
        } else if (!smoke && FAILURES.isEmpty() && passed > 0) {
            String filter = SelfTest.filter();
            result = filter == null ? "PASS" : "PASS gefiltert: " + passed + " von " + SelfTest.registeredCount() + " Schritten (" + filter + ")";
            Constants.LOG.info("PROPWASH SELFTEST PASS ({} Schritte, {})", passed, Services.PLATFORM.getPlatformName());
        } else {
            if (!smoke && passed == 0 && FAILURES.isEmpty()) {
                FAILURES.add("keine Schritte ausgeführt");
            }
            result = "FAIL " + String.join(" | ", FAILURES);
            Constants.LOG.error("{} {} ({})", marker(), result, Services.PLATFORM.getPlatformName());
        }
        SelfTest.writeResult(result);
        finishedAt = System.currentTimeMillis();
        setPhase(Phase.DONE);
        Constants.LOG.info("[Selbsttest] beende das Spiel");
        mc.stop();
    }

    private static void setPhase(Phase next) {
        phase = next;
        phaseTicks = 0;
    }

    private static boolean continueAfterLoadWarnings(@Nullable Screen screen) {
        if (screen == null || !LOAD_WARNINGS_SCREEN.equals(screen.getClass().getName())) {
            return false;
        }
        try {
            Field errors = screen.getClass().getDeclaredField("modLoadErrors");
            errors.setAccessible(true);
            Field next = screen.getClass().getDeclaredField("nextScreen");
            next.setAccessible(true);
            if (errors.get(screen) instanceof List<?> list && list.isEmpty() && next.get(screen) instanceof Screen target) {
                Minecraft.getInstance().setScreen(target);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Constants.LOG.warn("[Selbsttest] Lade-Warnungen nicht übergehbar ({})", e.toString());
        }
        return false;
    }

    private static String screenName(Minecraft mc) {
        Screen s = mc.screen;
        return s == null ? "keiner" : s.getClass().getName();
    }

    private record Context(int tick, @Nullable MinecraftServer server, Map<String, Object> state, String name) implements SelfTest.StepContext {
        @Override
        public void log(String message) {
            Constants.LOG.info("[Selbsttest] {}: {}", this.name, message);
        }
    }
}
