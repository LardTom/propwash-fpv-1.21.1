package de.lardtom.propwash.bp.content.flash;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.content.paint.PaintCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record FlashStickC2S(int containerId, Action action, DronePaint paint) implements CustomPacketPayload {
    public static final Type<FlashStickC2S> TYPE = new Type<>(Constants.id("flash_stick"));
    public static final StreamCodec<ByteBuf, FlashStickC2S> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FlashStickC2S::containerId,
            ByteBufCodecs.idMapper(index -> Action.values()[Math.floorMod(index, Action.values().length)], Action::ordinal), FlashStickC2S::action,
            PaintCodecs.STREAM_CODEC, FlashStickC2S::paint,
            FlashStickC2S::new);

    public enum Action {
        SAVE, LOAD, PASTE
    }

    @Override
    public Type<FlashStickC2S> type() {
        return TYPE;
    }
}
