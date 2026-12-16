package de.lardtom.propwash.bp.content.flash;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PaintSlot;
import de.lardtom.propwash.content.paint.PaintCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record PaintOrder(DronePaint open, int total) {
    public static final Codec<PaintOrder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PaintCodecs.CODEC.fieldOf("open").forGetter(PaintOrder::open),
            Codec.intRange(0, PaintSlot.COUNT).fieldOf("total").forGetter(PaintOrder::total)
    ).apply(instance, PaintOrder::new));
    public static final StreamCodec<ByteBuf, PaintOrder> STREAM_CODEC = StreamCodec.composite(
            PaintCodecs.STREAM_CODEC, PaintOrder::open,
            ByteBufCodecs.VAR_INT, PaintOrder::total,
            PaintOrder::new);

    public PaintOrder {
        open = open == null ? DronePaint.DEFAULT : open;
        total = Math.max(total, open.count());
    }

    public int done() {
        return this.total - this.open.count();
    }

    public boolean finished() {
        return this.open.isDefault();
    }
}
