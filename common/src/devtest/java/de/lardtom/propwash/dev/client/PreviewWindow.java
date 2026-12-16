package de.lardtom.propwash.dev.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFWNativeCocoa;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.macosx.ObjCRuntime;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class PreviewWindow {
    private static volatile @Nullable String lastTitle;
    private static volatile int titles;
    private static volatile @Nullable CompletableFuture<Frame> request;

    private PreviewWindow() {
    }

    public static void title(String title) {
        lastTitle = title;
        titles++;
    }

    public static @Nullable String lastTitle() {
        return lastTitle;
    }

    public static int titles() {
        return titles;
    }

    public static CompletableFuture<Frame> requestFrame() {
        CompletableFuture<Frame> wanted = new CompletableFuture<>();
        request = wanted;
        return wanted;
    }

    public static void afterBlit() {
        CompletableFuture<Frame> wanted = request;
        if (wanted == null) {
            return;
        }
        request = null;
        Window window = Minecraft.getInstance().getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        ByteBuffer buffer = MemoryUtil.memAlloc(width * height * 4);
        try {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
            GL11.glReadBuffer(GL11.GL_BACK);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
            int[] rgb = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int at = ((height - 1 - y) * width + x) * 4;
                    rgb[y * width + x] = (buffer.get(at) & 0xFF) << 16 | (buffer.get(at + 1) & 0xFF) << 8 | buffer.get(at + 2) & 0xFF;
                }
            }
            wanted.complete(new Frame(width, height, rgb));
        } catch (RuntimeException e) {
            wanted.completeExceptionally(e);
        } finally {
            MemoryUtil.memFree(buffer);
        }
    }

    public static CompletableFuture<String> captureWindow(Path file) {
        if (!Minecraft.ON_OSX) {
            return CompletableFuture.completedFuture("kein macOS");
        }
        long nsWindow = GLFWNativeCocoa.glfwGetCocoaWindow(Minecraft.getInstance().getWindow().getWindow());
        long number = JNI.invokePPP(nsWindow, ObjCRuntime.sel_getUid("windowNumber"), ObjCRuntime.getLibrary().getFunctionAddress("objc_msgSend"));
        return CompletableFuture.supplyAsync(() -> {
            try {
                Files.createDirectories(file.getParent());
                Process process = new ProcessBuilder("/usr/sbin/screencapture", "-x", "-o", "-l" + number, file.toString())
                        .redirectErrorStream(true).start();
                if (!process.waitFor(20, TimeUnit.SECONDS)) {
                    process.destroy();
                    return "screencapture hängt";
                }
                return process.exitValue() == 0 && Files.size(file) > 0 ? "Fenster " + number + " → " + file
                        : "screencapture Exit " + process.exitValue() + ": " + new String(process.getInputStream().readAllBytes());
            } catch (Exception e) {
                return "screencapture: " + e;
            }
        });
    }

    public record Frame(int width, int height, int[] rgb) {
        public int get(int x, int y) {
            return this.rgb[y * this.width + x];
        }
    }
}
