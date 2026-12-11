//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;


/**
 * Creates server players for tests. They are not added to the level or player list, but have a detached
 * connection, so code that sends packets to them only queues those packets.
 */
public final class TestPlayers
{
    private TestPlayers()
    {
    }


    /**
     * Creates a survival server player that stands next to the test pen.
     *
     * @param helper the game test helper
     * @param name the player name, at most 16 characters
     * @return new server player
     */
    public static ServerPlayer create(GameTestHelper helper, String name)
    {
        return create(helper.getLevel(), helper.absolutePos(PenFixture.PLAYER_POS), name);
    }


    /**
     * Creates a survival server player that stands at given absolute position.
     *
     * @param level the level
     * @param standPos absolute position where player stands
     * @param name the player name, at most 16 characters
     * @return new server player
     */
    public static ServerPlayer create(ServerLevel level, BlockPos standPos, String name)
    {
        UUID uuid = UUID.nameUUIDFromBytes(("animal_pen_gametest:" + name).getBytes(StandardCharsets.UTF_8));

        GameProfile profile = new GameProfile(uuid, name);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        // Like GameTestHelper.makeMockServerPlayerInLevel: the listener needs a channel with its protocols set.
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        channel.attr(Connection.ATTRIBUTE_SERVERBOUND_PROTOCOL).set(ConnectionProtocol.PLAY.codec(PacketFlow.SERVERBOUND));
        channel.attr(Connection.ATTRIBUTE_CLIENTBOUND_PROTOCOL).set(ConnectionProtocol.PLAY.codec(PacketFlow.CLIENTBOUND));

        new ServerGamePacketListenerImpl(level.getServer(),
            connection,
            player,
            CommonListenerCookie.createInitial(profile));

        player.moveTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5, 0.0F, 0.0F);

        return player;
    }
}
