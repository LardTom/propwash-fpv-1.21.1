package de.lardtom.propwash.preview.client;

import com.mojang.blaze3d.platform.Window;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.preview.PreviewShaders;
import de.lardtom.propwash.preview.PreviewBuild;
import de.lardtom.propwash.preview.PreviewFont;
import de.lardtom.propwash.preview.PreviewStamp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

public final class PreviewMark {
    public static final int TITLE_COPYRIGHT_LINE = 10;
    private static final PreviewFont.Raster RASTER = PreviewFont.raster(PreviewBuild.TEXT);
    private static long passes;
    private static long drawn;
    private static long drawnOnScreen;
    private static long drawnOnTitle;
    private static boolean announced;

    private PreviewMark() {
    }

    public static boolean enabled() {
        return PreviewBuild.ENABLED;
    }

    public static String text() {
        return PreviewBuild.TEXT;
    }

    public static void draw() {
        if (!PreviewBuild.ENABLED) {
            return;
        }
        passes++;
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        int guiScale = Math.max(1, (int) Math.round(window.getGuiScale()));
        Screen screen = minecraft.screen;
        int lift = screen instanceof TitleScreen ? TITLE_COPYRIGHT_LINE * guiScale : 0;
        PreviewStamp.Placement at = PreviewStamp.place(RASTER, width, height, lift);
        PreviewShaders.drawMark(RASTER, at, width, height);
        drawn++;
        if (screen != null) {
            drawnOnScreen++;
        }
        if (screen instanceof TitleScreen) {
            drawnOnTitle++;
        }
        if (!announced) {
            announced = true;
            Constants.LOG.info("Vorschau-Build: Wasserzeichen „{}“ über Spiel und Menüs, mit eigenem Shader aus dem Code", PreviewBuild.TEXT);
        }
    }

    public static long passes() {
        return passes;
    }

    public static long drawn() {
        return drawn;
    }

    public static long drawnOnScreen() {
        return drawnOnScreen;
    }

    public static long drawnOnTitle() {
        return drawnOnTitle;
    }
}
