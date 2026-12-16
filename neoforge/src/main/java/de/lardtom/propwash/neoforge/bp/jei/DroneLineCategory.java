package de.lardtom.propwash.neoforge.bp.jei;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.line.DroneLine;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class DroneLineCategory implements IRecipeCategory<DroneLine.Example> {
    public static final RecipeType<DroneLine.Example> TYPE = RecipeType.create(Constants.MOD_ID, "drone_line", DroneLine.Example.class);
    public static final int WIDTH = 162;
    public static final int HEIGHT = 112;
    public static final int SLOT = 18;
    public static final int PARTS_X = 25;
    public static final int TEXT_Y = 40;
    public static final int TEXT_COLOR = 0xFF404040;
    private final IDrawable icon;

    public DroneLineCategory(IGuiHelper gui, ItemStack icon) {
        this.icon = gui.createDrawableItemStack(icon);
    }

    @Override
    public RecipeType<DroneLine.Example> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(DroneLine.KEY + "jei.title");
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, DroneLine.Example example, IFocusGroup focuses) {
        builder.addInputSlot(1, 11).setStandardSlotBackground().addItemStack(example.frame());
        for (int i = 0; i < example.parts().size(); i++) {
            builder.addInputSlot(PARTS_X + SLOT * i, 1).setStandardSlotBackground().addItemStack(example.parts().get(i));
        }
        for (int i = 0; i < example.accessories().size(); i++) {
            builder.addInputSlot(PARTS_X + SLOT * i, 1 + SLOT).setStandardSlotBackground().addItemStack(example.accessories().get(i));
        }
        builder.addOutputSlot(WIDTH - 19, 11).setOutputSlotBackground().addItemStack(example.drone());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, DroneLine.Example example, IFocusGroup focuses) {
        builder.addRecipeArrow().setPosition(PARTS_X + SLOT * 5 + 4, 11);
        List<FormattedText> lines = List.of(Component.translatable(DroneLine.KEY + "jei.hint"), Component.translatable(DroneLine.KEY + "jei.any"));
        builder.addText(lines, WIDTH, HEIGHT - TEXT_Y).setPosition(0, TEXT_Y).setColor(TEXT_COLOR).setShadow(false);
    }

    @Override
    public ResourceLocation getRegistryName(DroneLine.Example example) {
        return Constants.id("drone_line/" + example.id().getNamespace() + "/" + example.id().getPath());
    }
}
