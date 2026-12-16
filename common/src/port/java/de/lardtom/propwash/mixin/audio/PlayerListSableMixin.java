package de.lardtom.propwash.mixin.audio;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.lardtom.propwash.audio.DroneHearing;
import de.lardtom.propwash.drone.QuadcopterEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PlayerList.class, priority = 1100)
public abstract class PlayerListSableMixin {
    @WrapOperation(method = "broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 propwash$hearPosition(ServerPlayer player, Operation<Vec3> original, @Local(argsOnly = true, ordinal = 0) double x,
                                       @Local(argsOnly = true, ordinal = 1) double y, @Local(argsOnly = true, ordinal = 2) double z) {
        QuadcopterEntity drone = DroneHearing.closer(player, x, y, z);
        return drone != null ? drone.position() : original.call(player);
    }
}
