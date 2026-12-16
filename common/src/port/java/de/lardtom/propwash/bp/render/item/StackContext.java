package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonObject;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class StackContext implements ItemContext {
    private final ItemStack stack;
    private final String display;
    private final ItemModelData.@Nullable Values values;

    public StackContext(ItemStack stack, ItemDisplayContext context) {
        this.stack = stack;
        this.display = context.getSerializedName();
        this.values = ItemModelData.values(stack);
    }

    @Override
    public String displayContext() {
        return this.display;
    }

    @Override
    public @Nullable String customString(int index) {
        return this.values == null ? null : this.values.string(index);
    }

    @Override
    public @Nullable Integer customColor(int index) {
        return this.values == null ? null : this.values.color(index);
    }

    @Override
    public float customFloat(int index) {
        return this.values == null ? 0.0F : this.values.number(index);
    }

    @Override
    public boolean customFlag(int index) {
        return this.values != null && this.values.flag(index);
    }

    @Override
    public @Nullable Object component(String id) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse(id));
        if (type == null) {
            return null;
        }
        Object value = this.stack.get(type);
        if (value == null || value instanceof Number || value instanceof Boolean || value instanceof String) {
            return value;
        }
        return value.toString();
    }

    @Override
    public float range(String property, JsonObject params) {
        ItemModelData.RangeProperty getter = ItemModelData.range(property);
        return getter == null ? 0.0F : getter.get(this.stack, params);
    }

    @Override
    public boolean condition(String property, JsonObject params) {
        ItemModelData.ConditionProperty getter = ItemModelData.condition(property);
        return getter != null && getter.get(this.stack, params);
    }

    @Override
    public @Nullable String select(String property, JsonObject params) {
        ItemModelData.SelectProperty getter = ItemModelData.select(property);
        return getter == null ? null : getter.get(this.stack, params);
    }
}
