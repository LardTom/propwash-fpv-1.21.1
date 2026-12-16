package de.lardtom.propwash.bp.content.flash;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.content.paint.PaintCodecs;
import de.lardtom.propwash.core.FlightTune;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record FlashSetup(Component name, ResourceLocation frame, FlightTune tune, DronePaint paint) {
    public static final Codec<FlashSetup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.optionalFieldOf("name", Component.empty()).forGetter(FlashSetup::name),
            ResourceLocation.CODEC.fieldOf("frame").forGetter(FlashSetup::frame),
            FlightTune.CODEC.optionalFieldOf("tune", FlightTune.EMPTY).forGetter(FlashSetup::tune),
            PaintCodecs.CODEC.optionalFieldOf("paint", DronePaint.DEFAULT).forGetter(FlashSetup::paint)
    ).apply(instance, FlashSetup::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlashSetup> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC, FlashSetup::name,
            ResourceLocation.STREAM_CODEC, FlashSetup::frame,
            FlightTune.STREAM_CODEC, FlashSetup::tune,
            PaintCodecs.STREAM_CODEC, FlashSetup::paint,
            FlashSetup::new);

    public FlashSetup {
        name = name == null ? Component.empty() : name;
        tune = tune == null ? FlightTune.EMPTY : tune;
        paint = paint == null ? DronePaint.DEFAULT : paint;
    }

    public FlashSetup withPaint(DronePaint plan) {
        return new FlashSetup(this.name, this.frame, this.tune, plan);
    }
}
