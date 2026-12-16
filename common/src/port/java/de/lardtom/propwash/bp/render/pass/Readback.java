package de.lardtom.propwash.bp.render.pass;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import de.lardtom.propwash.Constants;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

public final class Readback {
    public static final int BYTES_PER_PIXEL = 4;
    private static final int MAX_POLLS = 240;
    private static final List<Pending> PENDING = new ArrayList<>();
    private static boolean gpuBroken;
    private static long gpuReads;
    private static long classicReads;

    private Readback() {
    }

    public static void read(RenderTarget source, int x, int y, int width, int height, Consumer<byte @Nullable []> sink) {
        int bytes = width * height * BYTES_PER_PIXEL;
        if (width <= 0 || height <= 0) {
            sink.accept(null);
            return;
        }
        if (!gpuBroken) {
            PENDING.add(issue(source.frameBufferId, x, y, width, height, bytes, sink));
            gpuReads++;
            return;
        }
        classicReads++;
        sink.accept(classic(source.frameBufferId, x, y, width, height, bytes));
    }

    public static void poll() {
        if (PENDING.isEmpty()) {
            return;
        }
        List<Runnable> done = new ArrayList<>();
        Iterator<Pending> iterator = PENDING.iterator();
        while (iterator.hasNext()) {
            Pending pending = iterator.next();
            boolean signaled = GL32.glGetSynci(pending.fence, GL32.GL_SYNC_STATUS, null) == GL32.GL_SIGNALED;
            if (!signaled && ++pending.polls < MAX_POLLS) {
                continue;
            }
            iterator.remove();
            byte[] data = signaled ? map(pending) : null;
            GlStateManager._glDeleteBuffers(pending.buffer);
            GL32.glDeleteSync(pending.fence);
            done.add(() -> pending.sink.accept(data));
        }
        done.forEach(Runnable::run);
    }

    public static int pending() {
        return PENDING.size();
    }

    public static long gpuReads() {
        return gpuReads;
    }

    public static long classicReads() {
        return classicReads;
    }

    public static boolean gpuBroken() {
        return gpuBroken;
    }

    private static Pending issue(int framebuffer, int x, int y, int width, int height, int bytes, Consumer<byte @Nullable []> sink) {
        PassDraw.touch();
        int buffer = GlStateManager._glGenBuffers();
        GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
        GlStateManager._glBufferData(GL21.GL_PIXEL_PACK_BUFFER, bytes, GL15.GL_STREAM_READ);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
        GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, BYTES_PER_PIXEL);
        GlStateManager._readPixels(x, y, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
        long fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        return new Pending(buffer, fence, bytes, sink);
    }

    private static byte @Nullable [] map(Pending pending) {
        GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pending.buffer);
        try {
            ByteBuffer mapped = GL30.glMapBufferRange(GL21.GL_PIXEL_PACK_BUFFER, 0L, pending.bytes, GL30.GL_MAP_READ_BIT);
            if (mapped == null) {
                broken("Puffer nicht lesbar");
                return null;
            }
            byte[] data = new byte[pending.bytes];
            mapped.get(0, data);
            GlStateManager._glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
            return data;
        } finally {
            GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        }
    }

    private static byte @Nullable [] classic(int framebuffer, int x, int y, int width, int height, int bytes) {
        ByteBuffer buffer = MemoryUtil.memAlloc(bytes);
        PassDraw.touch();
        try {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, BYTES_PER_PIXEL);
            GlStateManager._readPixels(x, y, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
            byte[] data = new byte[bytes];
            buffer.get(0, data);
            return data;
        } catch (RuntimeException exception) {
            Constants.LOG.warn("Bild-Pass: Rücklesen fehlgeschlagen ({})", exception.toString());
            return null;
        } finally {
            MemoryUtil.memFree(buffer);
        }
    }

    private static void broken(String detail) {
        if (!gpuBroken) {
            gpuBroken = true;
            Constants.LOG.warn("Bild-Pass: Rücklesen über die GPU fehlgeschlagen ({}), lese ab jetzt klassisch", detail);
        }
    }

    private static final class Pending {
        private final int buffer;
        private final long fence;
        private final int bytes;
        private final Consumer<byte @Nullable []> sink;
        private int polls;

        private Pending(int buffer, long fence, int bytes, Consumer<byte @Nullable []> sink) {
            this.buffer = buffer;
            this.fence = fence;
            this.bytes = bytes;
            this.sink = sink;
        }
    }
}
