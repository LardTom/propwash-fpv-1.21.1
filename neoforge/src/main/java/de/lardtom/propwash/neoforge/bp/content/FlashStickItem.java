package de.lardtom.propwash.neoforge.bp.content;

import de.lardtom.propwash.bp.content.flash.FlashSticks;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class FlashStickItem extends Item {
    public FlashStickItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FlashSticks.stickLines(stack, tooltip::add);
    }
}
