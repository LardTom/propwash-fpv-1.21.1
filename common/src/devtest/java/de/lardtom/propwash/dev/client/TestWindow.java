package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.dev.SelfTest;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

public final class TestWindow {
    public static final String PROPERTY = "propwash.testwindow.background";
    public static final String MIXIN_CONFIG = "propwash.dev.mixins.json";
    private static boolean initHint;
    private static boolean mouseDetached;
    private static boolean activeForced;
    private static int grabs;
    private static int releases;

    private TestWindow() {
    }

    public static boolean requested() {
        return Boolean.getBoolean(PROPERTY) && (SelfTest.enabled() || SelfTest.smokeEnabled());
    }

    public static void beforeGlfwInit() {
        if (!requested()) {
            return;
        }
        GLFW.glfwInitHint(GLFW.GLFW_COCOA_MENUBAR, GLFW.GLFW_FALSE);
        initHint = true;
        Constants.LOG.info("[Selbsttest] Testfenster im Hintergrund: kein Dock-Symbol, keine Menüleiste, kein Fokus beim Öffnen");
    }

    public static void mouseDetached() {
        mouseDetached = true;
        Constants.LOG.info("[Selbsttest] Testfenster ohne Mausgriff: Maus und Fokus des Systems erreichen das Spiel nicht");
    }

    public static void activeForced() {
        activeForced = true;
    }

    public static void cursorMode(int mode) {
        if (mode == GLFW.GLFW_CURSOR_DISABLED) {
            grabs++;
        } else {
            releases++;
        }
    }

    public static @Nullable String failure() {
        if (!requested()) {
            return null;
        }
        if (!initHint) {
            return "Testfenster nicht im Hintergrund: " + MIXIN_CONFIG + " vor dem Start von GLFW nicht geladen";
        }
        if (!mouseDetached) {
            return "Testfenster nimmt die Maus des Systems an: Maus-Rückrufe nicht abgefangen";
        }
        if (!activeForced) {
            return "Testfenster hält sich für inaktiv: Fensterzustand nicht übernommen";
        }
        return null;
    }

    public static String summary() {
        if (!requested()) {
            return "Testfenster im Vordergrund (propwashTestWindowFront)";
        }
        return grabs + " Mausgriffe und " + releases + " Freigaben ohne Systemzeiger";
    }

    public static int grabs() {
        return grabs;
    }
}
