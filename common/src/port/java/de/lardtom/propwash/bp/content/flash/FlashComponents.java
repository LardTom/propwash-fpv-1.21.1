package de.lardtom.propwash.bp.content.flash;

import de.lardtom.propwash.registry.PropwashRegistries;
import de.lardtom.propwash.registry.RegHolder;
import net.minecraft.core.component.DataComponentType;

public final class FlashComponents {
    public static final RegHolder<DataComponentType<FlashSetup>> SETUP = PropwashRegistries.component("flash_setup",
            builder -> builder.persistent(FlashSetup.CODEC).networkSynchronized(FlashSetup.STREAM_CODEC).cacheEncoding());
    public static final RegHolder<DataComponentType<PaintOrder>> ORDER = PropwashRegistries.component("paint_order",
            builder -> builder.persistent(PaintOrder.CODEC).networkSynchronized(PaintOrder.STREAM_CODEC).cacheEncoding());

    private FlashComponents() {
    }

    public static void bootstrap() {
    }
}
