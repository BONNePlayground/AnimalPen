//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import dev.architectury.networking.NetworkManager;
import dev.architectury.utils.Env;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.player.Player;


/**
 * Packet context of a packet that the given player sent to the server. Queued work runs at once, as tests already
 * run on the server thread. Lets tests call a packet's server handler the way the network does, without a client.
 */
public record ServerPacketContext(Player player) implements NetworkManager.PacketContext
{
    @Override
    public Player getPlayer()
    {
        return this.player;
    }


    @Override
    public void queue(Runnable runnable)
    {
        runnable.run();
    }


    @Override
    public Env getEnvironment()
    {
        return Env.SERVER;
    }


    @Override
    public RegistryAccess registryAccess()
    {
        return this.player.level().registryAccess();
    }
}
