package de.lardtom.propwash.dev;

import com.mojang.authlib.GameProfile;
import de.lardtom.propwash.mixin.dev.PlayerListAccessor;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class TestPilots {
    private TestPilots() {
    }

    static ServerPlayer join(MinecraftServer server, ServerLevel level, String name, Vec3 at) {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(("propwash-smoke-" + name).getBytes(StandardCharsets.UTF_8)), name);
        ServerPlayer player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        player.connection = new ServerGamePacketListenerImpl(server, connection, player, CommonListenerCookie.createInitial(profile, false));
        player.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        ((PlayerListAccessor) server.getPlayerList()).propwash$playersByUuid().put(player.getUUID(), player);
        return player;
    }

    static void leave(ServerPlayer player) {
        ((PlayerListAccessor) player.server.getPlayerList()).propwash$playersByUuid().remove(player.getUUID());
    }
}
