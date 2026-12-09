package lv.id.bonne.animalpen.network.packets;


import java.util.function.Supplier;

import dev.architectury.networking.NetworkManager;
import lv.id.bonne.animalpen.client.AnimalPenClient;
import net.fabricmc.api.EnvType;
import net.minecraft.network.FriendlyByteBuf;


/**
 * This is validation packet to check if player received all data from it.
 */
public record AnimalInteractionSyncEndPacket()
{
    public static void encode(AnimalInteractionSyncEndPacket pkt, FriendlyByteBuf buf)
    {
    }


    public static AnimalInteractionSyncEndPacket decode(FriendlyByteBuf buf)
    {
        return new AnimalInteractionSyncEndPacket();
    }


    public static void handle(AnimalInteractionSyncEndPacket pkt, Supplier<NetworkManager.PacketContext> ctx)
    {
        if (ctx.get().getEnv() == EnvType.SERVER) return;

        ctx.get().queue(AnimalPenClient::handleInteractionSyncEnd);
    }
}