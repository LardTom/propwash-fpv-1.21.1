package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.bp.shim.input.InputWithModifiers;
import de.lardtom.propwash.bp.shim.input.ShimButton;
import de.lardtom.propwash.bp.shim.input.ShimScreen;
import de.lardtom.propwash.bp.shim.input.ShimSlider;
import de.lardtom.propwash.ui.client.theme.Palette;
import de.lardtom.propwash.ui.client.theme.ThemeDraw;
import de.lardtom.propwash.ui.client.theme.ThemeText;
import de.lardtom.propwash.ui.client.theme.ThemedScreen;
import de.lardtom.propwash.ui.client.widget.FlatButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class ThemeProbeScreen extends ShimScreen implements ThemedScreen {
    int pressed;

    public ThemeProbeScreen() {
        super(Component.literal("Theme"));
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 100;
        int y = 40;
        this.addRenderableWidget(Button.builder(Component.literal("Vanilla-Knopf"), b -> {
        }).bounds(x, y, 200, 20).build());
        this.addRenderableWidget(Checkbox.builder(Component.literal("Ankreuzen"), this.font).pos(x, y + 24).selected(true).build());
        this.addRenderableWidget(CycleButton.onOffBuilder(true).create(x, y + 48, 200, 20, Component.literal("Schalter")));
        EditBox box = new EditBox(this.font, x, y + 72, 200, 20, Component.literal("Feld"));
        box.setValue("Text im Feld");
        this.addRenderableWidget(box);
        this.addRenderableWidget(new AbstractSliderButton(x, y + 96, 200, 20, Component.literal("Regler: 40 %"), 0.4) {
            @Override
            protected void updateMessage() {
            }

            @Override
            protected void applyValue() {
            }
        });
        this.addRenderableWidget(new ShimSlider(x, y + 144, 98, 20, Component.literal("Shim"), 0.7) {
            @Override
            protected void updateMessage() {
            }

            @Override
            protected void applyValue() {
            }
        });
        this.addRenderableWidget(new ShimButton(x + 102, y + 144, 98, 20, Component.literal("Shim-Knopf")) {
            @Override
            public void onPress(InputWithModifiers input) {
                ThemeProbeScreen.this.pressed++;
            }

            @Override
            protected void extractContents(Gfx g, int mouseX, int mouseY, float a) {
                this.extractDefaultSprite(g);
                g.centeredText(ThemeProbeScreen.this.font, this.getMessage(), this.getX() + this.getWidth() / 2, this.getY() + 6, 0xFFFFFFFF);
            }

            @Override
            protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput output) {
            }
        });
        this.addRenderableWidget(new FlatButton(x, y + 120, 98, 20, Component.literal("Flach"), FlatButton.Style.PRIMARY, () -> {
        }));
        this.addRenderableWidget(new FlatButton(x + 102, y + 120, 98, 20, Component.literal("Gefahr"), FlatButton.Style.DANGER, () -> {
        }));
    }

    @Override
    public void extractBackground(Gfx g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, Palette.BACKGROUND);
        ThemeDraw.panel(g, this.width / 2 - 110, 30, this.width / 2 + 110, 200);
    }

    @Override
    public void extractRenderState(Gfx g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        ThemeText.text(g, this.font, this.title, this.width / 2 - 100, 18, Palette.TEXT);
    }
}
