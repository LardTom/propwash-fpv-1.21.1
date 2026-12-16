package de.lardtom.propwash.bp.gui;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import de.lardtom.propwash.ui.client.theme.GuiLayerAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class Gfx implements GuiLayerAccess {
    private static @Nullable Gfx current;
    private static final List<Consumer<GuiGraphics>> LATE = new ArrayList<>();

    private final GuiGraphics graphics;
    private final Minecraft minecraft;
    private final Matrix3x2fStack pose = new Matrix3x2fStack(16);
    private final Deque<ScreenRectangle> scissors = new ArrayDeque<>();
    private final List<Op> shapes = new ArrayList<>();
    private final List<Op> items = new ArrayList<>();
    private final List<Op> texts = new ArrayList<>();
    private int strata;

    private Gfx(GuiGraphics graphics) {
        this.graphics = graphics;
        this.minecraft = Minecraft.getInstance();
    }

    public static Gfx of(GuiGraphics graphics) {
        Gfx gfx = current;
        if (gfx == null || gfx.graphics != graphics) {
            if (gfx != null) {
                gfx.flush();
            }
            gfx = new Gfx(graphics);
            current = gfx;
        }
        return gfx;
    }

    public GuiGraphics raw() {
        this.flush();
        return this.graphics;
    }

    public Minecraft minecraft() {
        return this.minecraft;
    }

    public int guiWidth() {
        return this.graphics.guiWidth();
    }

    public int guiHeight() {
        return this.graphics.guiHeight();
    }

    public Matrix3x2fStack pose() {
        return this.pose;
    }

    public int strata() {
        return this.strata;
    }

    public void nextStratum() {
        this.flush();
        RenderSystem.clear(GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        this.strata++;
    }

    public void blurBeforeThisStratum() {
    }

    public void enableScissor(int x0, int y0, int x1, int y1) {
        Matrix4f m = this.matrix();
        Vector2f a = corner(m, x0, y0);
        Vector2f b = corner(m, x1, y1);
        int left = (int) Math.floor(Math.min(a.x, b.x));
        int top = (int) Math.floor(Math.min(a.y, b.y));
        int right = (int) Math.ceil(Math.max(a.x, b.x));
        int bottom = (int) Math.ceil(Math.max(a.y, b.y));
        ScreenRectangle rect = new ScreenRectangle(left, top, Math.max(0, right - left), Math.max(0, bottom - top));
        ScreenRectangle outer = this.scissors.peek();
        if (outer != null) {
            ScreenRectangle cut = outer.intersection(rect);
            rect = cut != null ? cut : new ScreenRectangle(left, top, 0, 0);
        }
        this.flush();
        this.scissors.push(rect);
        this.graphics.enableScissor(rect.left(), rect.top(), rect.right(), rect.bottom());
    }

    public void disableScissor() {
        if (this.scissors.isEmpty()) {
            throw new IllegalStateException("Scissor stack underflow");
        }
        this.flush();
        this.scissors.pop();
        this.graphics.disableScissor();
    }

    public @Nullable ScreenRectangle scissor() {
        return this.scissors.peek();
    }

    @Override
    public Gfx propwash$renderState() {
        return this;
    }

    @Override
    public @Nullable ScreenRectangle propwash$scissor() {
        return this.scissors.peek();
    }

    public void addGuiElement(GuiElement element) {
        this.shape(element::draw);
    }

    public void addPicturesInPictureState(GuiElement element) {
        this.shapes.add(new Op(new Matrix4f(this.graphics.pose().last().pose()), this.scissors.peek(), element::draw));
    }

    public boolean containsPointInScissor(int x, int y) {
        ScreenRectangle rect = this.scissors.peek();
        return rect == null || rect.containsPoint(x, y);
    }

    public ScreenRectangle transformAxisAligned(ScreenRectangle rect) {
        Matrix4f m = this.matrix();
        Vector2f a = corner(m, rect.left(), rect.top());
        Vector2f b = corner(m, rect.right(), rect.bottom());
        int left = (int) Math.floor(Math.min(a.x, b.x));
        int top = (int) Math.floor(Math.min(a.y, b.y));
        return new ScreenRectangle(left, top, (int) Math.ceil(Math.max(a.x, b.x)) - left, (int) Math.ceil(Math.max(a.y, b.y)) - top);
    }

    public void horizontalLine(int x0, int x1, int y, int color) {
        if (x1 < x0) {
            int t = x0;
            x0 = x1;
            x1 = t;
        }
        this.fill(x0, y, x1 + 1, y + 1, color);
    }

    public void verticalLine(int x, int y0, int y1, int color) {
        if (y1 < y0) {
            int t = y0;
            y0 = y1;
            y1 = t;
        }
        this.fill(x, y0 + 1, x + 1, y1, color);
    }

    public void fill(int x0, int y0, int x1, int y1, int color) {
        this.fill(RenderPipelines.GUI, x0, y0, x1, y1, color);
    }

    public void fill(RenderPipeline pipeline, int x0, int y0, int x1, int y1, int color) {
        if (pipeline == RenderPipelines.GUI_INVERT) {
            return;
        }
        RenderType type = pipeline == RenderPipelines.GUI_TEXT_HIGHLIGHT ? RenderType.guiTextHighlight() : RenderType.gui();
        this.shape(g -> g.fill(type, x0, y0, x1, y1, color));
    }

    public void submitShape(Consumer<GuiGraphics> draw) {
        this.shape(draw);
    }

    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        this.shape(g -> g.fillGradient(x0, y0, x1, y1, top, bottom));
    }

    public void outline(int x, int y, int width, int height, int color) {
        this.fill(x, y, x + width, y + 1, color);
        this.fill(x, y + height - 1, x + width, y + height, color);
        this.fill(x, y + 1, x + 1, y + height - 1, color);
        this.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    public void textHighlight(int x0, int y0, int x1, int y1, boolean invertText) {
        this.fill(RenderPipelines.GUI_TEXT_HIGHLIGHT, x0, y0, x1, y1, 0xFF0000FF);
    }

    public void text(Font font, @Nullable String str, int x, int y, int color) {
        this.text(font, str, x, y, color, true);
    }

    public void text(Font font, @Nullable String str, int x, int y, int color, boolean dropShadow) {
        if (str != null) {
            this.text(font, Language.getInstance().getVisualOrder(FormattedText.of(str)), x, y, color, dropShadow);
        }
    }

    public void text(Font font, Component str, int x, int y, int color) {
        this.text(font, str, x, y, color, true);
    }

    public void text(Font font, Component str, int x, int y, int color, boolean dropShadow) {
        this.text(font, str.getVisualOrderText(), x, y, color, dropShadow);
    }

    public void text(Font font, FormattedCharSequence str, int x, int y, int color) {
        this.text(font, str, x, y, color, true);
    }

    public void text(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow) {
        if ((color >>> 24) == 0) {
            return;
        }
        this.add(this.texts, g -> g.drawString(font, str, x, y, color, dropShadow));
    }

    public void centeredText(Font font, String str, int x, int y, int color) {
        this.text(font, str, x - font.width(str) / 2, y, color);
    }

    public void centeredText(Font font, Component text, int x, int y, int color) {
        FormattedCharSequence seq = text.getVisualOrderText();
        this.text(font, seq, x - font.width(seq) / 2, y, color);
    }

    public void centeredText(Font font, FormattedCharSequence text, int x, int y, int color) {
        this.text(font, text, x - font.width(text) / 2, y, color);
    }

    public int textWithWordWrap(Font font, FormattedText text, int x, int y, int width, int color) {
        return this.textWithWordWrap(font, text, x, y, width, color, true);
    }

    public int textWithWordWrap(Font font, FormattedText text, int x, int y, int width, int color, boolean dropShadow) {
        for (FormattedCharSequence line : font.split(text, width)) {
            this.text(font, line, x, y, color, dropShadow);
            y += font.lineHeight;
        }
        return y;
    }

    public void textWithBackdrop(Font font, Component str, int x, int y, int width, int color) {
        int background = this.minecraft.options.getBackgroundColor(0.0F);
        if (background != 0) {
            this.fill(x - 2, y - 2, x + width + 2, y + font.lineHeight + 2, multiply(background, color));
        }
        this.text(font, str, x, y, color, true);
    }

    public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        this.blit(pipeline, texture, x, y, u, v, width, height, width, height, textureWidth, textureHeight, -1);
    }

    public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight, int color) {
        this.blit(pipeline, texture, x, y, u, v, width, height, width, height, textureWidth, textureHeight, color);
    }

    public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height, int srcWidth, int srcHeight, int textureWidth, int textureHeight) {
        this.blit(pipeline, texture, x, y, u, v, width, height, srcWidth, srcHeight, textureWidth, textureHeight, -1);
    }

    public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height, int srcWidth, int srcHeight, int textureWidth, int textureHeight, int color) {
        this.shape(g -> tinted(g, color, () -> g.blit(texture, x, y, width, height, u, v, srcWidth, srcHeight, textureWidth, textureHeight)));
    }

    public void blit(ResourceLocation texture, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1) {
        int t = 1 << 16;
        this.shape(g -> g.blit(texture, x0, y0, x1 - x0, y1 - y0, u0 * t, v0 * t, Math.round((u1 - u0) * t), Math.round((v1 - v0) * t), t, t));
    }

    public void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int width, int height) {
        this.blitSprite(pipeline, sprite, x, y, width, height, -1);
    }

    public void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int width, int height, float alpha) {
        this.blitSprite(pipeline, sprite, x, y, width, height, white(alpha));
    }

    public void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int width, int height, int color) {
        this.shape(g -> tinted(g, color, () -> g.blitSprite(sprite, x, y, width, height)));
    }

    public void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int spriteWidth, int spriteHeight, int textureX, int textureY, int x, int y, int width, int height) {
        this.blitSprite(pipeline, sprite, spriteWidth, spriteHeight, textureX, textureY, x, y, width, height, -1);
    }

    public void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int spriteWidth, int spriteHeight, int textureX, int textureY, int x, int y, int width, int height, int color) {
        this.shape(g -> tinted(g, color, () -> g.blitSprite(sprite, spriteWidth, spriteHeight, textureX, textureY, x, y, width, height)));
    }

    public void item(ItemStack stack, int x, int y) {
        this.add(this.items, g -> g.renderItem(stack, x, y));
    }

    public void item(ItemStack stack, int x, int y, int seed) {
        this.add(this.items, g -> g.renderItem(stack, x, y, seed));
    }

    public void item(LivingEntity owner, ItemStack stack, int x, int y, int seed) {
        this.add(this.items, g -> g.renderItem(owner, stack, x, y, seed));
    }

    public void fakeItem(ItemStack stack, int x, int y) {
        this.add(this.items, g -> g.renderFakeItem(stack, x, y));
    }

    public void fakeItem(ItemStack stack, int x, int y, int seed) {
        this.add(this.items, g -> g.renderFakeItem(stack, x, y, seed));
    }

    public void itemDecorations(Font font, ItemStack stack, int x, int y) {
        this.add(this.items, g -> g.renderItemDecorations(font, stack, x, y));
    }

    public void itemDecorations(Font font, ItemStack stack, int x, int y, @Nullable String countText) {
        this.add(this.items, g -> g.renderItemDecorations(font, stack, x, y, countText));
    }

    public void setTooltipForNextFrame(Component text, int x, int y) {
        this.setTooltipForNextFrame(this.minecraft.font, text, x, y);
    }

    public void setTooltipForNextFrame(List<FormattedCharSequence> lines, int x, int y) {
        this.setTooltipForNextFrame(this.minecraft.font, lines, DefaultTooltipPositioner.INSTANCE, x, y, false);
    }

    public void setTooltipForNextFrame(Font font, ItemStack stack, int x, int y) {
        late(g -> g.renderTooltip(font, stack, x, y));
    }

    public void setTooltipForNextFrame(Font font, List<Component> texts, Optional<TooltipComponent> image, int x, int y) {
        late(g -> g.renderTooltip(font, texts, image, x, y));
    }

    public void setTooltipForNextFrame(Font font, List<Component> texts, Optional<TooltipComponent> image, int x, int y, @Nullable ResourceLocation style) {
        this.setTooltipForNextFrame(font, texts, image, x, y);
    }

    public void setTooltipForNextFrame(Font font, Component text, int x, int y) {
        this.setTooltipForNextFrame(font, List.of(text.getVisualOrderText()), DefaultTooltipPositioner.INSTANCE, x, y, false);
    }

    public void setTooltipForNextFrame(Font font, Component text, int x, int y, @Nullable ResourceLocation style) {
        this.setTooltipForNextFrame(font, text, x, y);
    }

    public void setComponentTooltipForNextFrame(Font font, List<Component> lines, int x, int y) {
        late(g -> g.renderComponentTooltip(font, lines, x, y));
    }

    public void setComponentTooltipForNextFrame(Font font, List<Component> lines, int x, int y, @Nullable ResourceLocation style) {
        this.setComponentTooltipForNextFrame(font, lines, x, y);
    }

    public void setTooltipForNextFrame(Font font, List<? extends FormattedCharSequence> lines, int x, int y) {
        this.setTooltipForNextFrame(font, List.copyOf(lines), DefaultTooltipPositioner.INSTANCE, x, y, false);
    }

    public void setTooltipForNextFrame(Font font, List<? extends FormattedCharSequence> lines, int x, int y, @Nullable ResourceLocation style) {
        this.setTooltipForNextFrame(font, lines, x, y);
    }

    public void setTooltipForNextFrame(Font font, List<FormattedCharSequence> lines, ClientTooltipPositioner positioner, int x, int y, boolean replaceExisting) {
        if (lines.isEmpty()) {
            return;
        }
        ClientTooltipPositioner anchored = at(positioner, x, y);
        Screen screen = this.minecraft.screen;
        if (screen != null) {
            screen.setTooltipForNextRenderPass(lines, anchored, replaceExisting);
            return;
        }
        late(g -> g.renderTooltip(font, lines, anchored, x, y));
    }

    public void setTooltipForNextFrame(Font font, List<FormattedCharSequence> lines, Optional<TooltipComponent> image, ClientTooltipPositioner positioner, int x, int y, boolean replaceExisting, @Nullable ResourceLocation style) {
        this.setTooltipForNextFrame(font, lines, positioner, x, y, replaceExisting);
    }

    public void tooltip(Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner, @Nullable ResourceLocation style, boolean extraSpaceAfterFirstLine) {
        late(g -> GuiTooltips.render(g, font, lines, x, y, positioner));
    }

    public void flush() {
        if (this.shapes.isEmpty() && this.items.isEmpty() && this.texts.isEmpty()) {
            return;
        }
        Replay replay = new Replay(this.graphics);
        replay.run(this.shapes);
        replay.run(this.items);
        replay.run(this.texts);
        replay.close();
        this.shapes.clear();
        this.items.clear();
        this.texts.clear();
    }

    public static void late(Consumer<GuiGraphics> draw) {
        LATE.add(draw);
    }

    public static void endFrame(GuiGraphics graphics) {
        Gfx gfx = current;
        if (gfx != null) {
            gfx.flush();
            current = null;
        }
        if (LATE.isEmpty()) {
            return;
        }
        List<Consumer<GuiGraphics>> pending = List.copyOf(LATE);
        LATE.clear();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 400.0F);
        for (Consumer<GuiGraphics> draw : pending) {
            draw.accept(graphics);
        }
        graphics.pose().popPose();
    }

    public static int white(float alpha) {
        return Mth.floor(alpha * 255.0F) << 24 | 0xFFFFFF;
    }

    public static int multiply(int a, int b) {
        if (a == -1) {
            return b;
        }
        if (b == -1) {
            return a;
        }
        int alpha = ((a >>> 24) * (b >>> 24)) / 255;
        int red = (((a >> 16) & 0xFF) * ((b >> 16) & 0xFF)) / 255;
        int green = (((a >> 8) & 0xFF) * ((b >> 8) & 0xFF)) / 255;
        int blue = ((a & 0xFF) * (b & 0xFF)) / 255;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private void shape(Consumer<GuiGraphics> draw) {
        this.add(this.shapes, draw);
    }

    private void add(List<Op> queue, Consumer<GuiGraphics> draw) {
        queue.add(new Op(this.matrix(), this.scissors.peek(), draw));
    }

    private Matrix4f matrix() {
        Matrix4f base = new Matrix4f(this.graphics.pose().last().pose());
        Matrix3x2f p = this.pose;
        Matrix4f local = new Matrix4f()
                .m00(p.m00()).m01(p.m01())
                .m10(p.m10()).m11(p.m11())
                .m30(p.m20()).m31(p.m21());
        return base.mul(local);
    }

    private static Vector2f corner(Matrix4f m, int x, int y) {
        return new Vector2f(m.m00() * x + m.m10() * y + m.m30(), m.m01() * x + m.m11() * y + m.m31());
    }

    private static void tinted(GuiGraphics g, int color, Runnable draw) {
        if (color == -1) {
            draw.run();
            return;
        }
        g.setColor(((color >> 16) & 0xFF) / 255.0F, ((color >> 8) & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
        RenderSystem.enableBlend();
        draw.run();
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static ClientTooltipPositioner at(ClientTooltipPositioner positioner, int x, int y) {
        return (screenWidth, screenHeight, mouseX, mouseY, width, height) -> {
            Vector2ic placed = positioner.positionTooltip(screenWidth, screenHeight, x, y, width, height);
            return new Vector2i(placed.x(), placed.y());
        };
    }

    private record Op(Matrix4f matrix, @Nullable ScreenRectangle scissor, Consumer<GuiGraphics> draw) {
    }

    private static final class Replay {
        private final GuiGraphics graphics;
        private @Nullable ScreenRectangle scissor;
        private boolean clipped;

        Replay(GuiGraphics graphics) {
            this.graphics = graphics;
        }

        void run(List<Op> ops) {
            for (Op op : ops) {
                this.clip(op.scissor());
                this.graphics.pose().pushPose();
                this.graphics.pose().last().pose().set(op.matrix());
                op.draw().accept(this.graphics);
                this.graphics.pose().popPose();
            }
        }

        void close() {
            this.clip(null);
        }

        private void clip(@Nullable ScreenRectangle rect) {
            if (this.clipped && rect == this.scissor) {
                return;
            }
            if (!this.clipped && rect == null) {
                return;
            }
            if (this.clipped) {
                this.graphics.disableScissor();
                this.clipped = false;
            }
            if (rect != null) {
                this.graphics.enableScissor(rect.left(), rect.top(), rect.right(), rect.bottom());
                this.clipped = true;
            }
            this.scissor = rect;
        }
    }
}
