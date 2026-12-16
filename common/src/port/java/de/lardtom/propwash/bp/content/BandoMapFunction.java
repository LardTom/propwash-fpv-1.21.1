package de.lardtom.propwash.bp.content;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class BandoMapFunction extends LootItemConditionalFunction {
    public static final MapCodec<BandoMapFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance).apply(instance, BandoMapFunction::new));

    private BandoMapFunction(List<LootItemCondition> conditions) {
        super(conditions);
    }

    @Override
    public LootItemFunctionType<BandoMapFunction> getType() {
        return BandoMaps.FUNCTION.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) {
            return ItemStack.EMPTY;
        }
        return BandoMaps.create(context.getLevel(), BlockPos.containing(origin)).orElse(ItemStack.EMPTY);
    }
}
