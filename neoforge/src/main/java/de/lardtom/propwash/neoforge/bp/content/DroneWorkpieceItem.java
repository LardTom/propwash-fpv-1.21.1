package de.lardtom.propwash.neoforge.bp.content;

import de.lardtom.propwash.bp.content.line.DroneLine;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class DroneWorkpieceItem extends Item {
    public DroneWorkpieceItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DroneLine.workpieceLines(stack, tooltip::add);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return DroneLine.isWorkpiece(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * DroneLine.progress(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(DroneLine.progress(stack) / 3.0F, 1.0F, 1.0F);
    }
}
