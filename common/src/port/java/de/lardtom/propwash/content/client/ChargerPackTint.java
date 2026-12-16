package de.lardtom.propwash.content.client;

import de.lardtom.propwash.bp.shim.data.ARGB;
import de.lardtom.propwash.build.BatteryType;
import de.lardtom.propwash.content.BatteryChargerBlockEntity;
import de.lardtom.propwash.content.Batteries;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public record ChargerPackTint(int bay) {
    public static final BatteryType FALLBACK = BatteryType.B6S_1300;
    public static final BlockColor COLOR = ChargerPackTint::color;

    public static List<ChargerPackTint> layers() {
        List<ChargerPackTint> layers = new ArrayList<>();
        for (int bay = 0; bay < BatteryChargerBlockEntity.SLOTS; bay++) {
            layers.add(new ChargerPackTint(bay));
        }
        return layers;
    }

    public static int colorOf(BatteryType type) {
        return ARGB.opaque(Batteries.packColor(type));
    }

    public int color(BlockState state) {
        return colorOf(FALLBACK);
    }

    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof BatteryChargerBlockEntity charger) {
            return colorOf(Batteries.typeOf(charger.getItem(this.bay)).orElse(FALLBACK));
        }
        return this.color(state);
    }

    private static int color(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        if (tintIndex < 0 || tintIndex >= BatteryChargerBlockEntity.SLOTS) {
            return -1;
        }
        ChargerPackTint tint = new ChargerPackTint(tintIndex);
        return level == null || pos == null ? tint.color(state) : tint.colorInWorld(state, level, pos);
    }
}
