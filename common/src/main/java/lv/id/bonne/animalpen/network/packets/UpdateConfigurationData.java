package lv.id.bonne.animalpen.network.packets;


import org.jetbrains.annotations.NotNull;

import dev.architectury.networking.NetworkManager;
import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.Level;


/**
 * This is a simple packet send from client to server to indicate that animal display size is changed.
 *
 * @param position The block position that is affected.
 * @param size The new displaySize of entity.
 * @param protectedAmount The amount of animals that cannot be removed from pen.
 * @param protect Indicates if pen should be locked to the sender.
 */
public record UpdateConfigurationData(BlockPos position, long size, long protectedAmount, boolean protect) implements CustomPacketPayload
{
    /**
     * This method handles incoming packet on server.
     * @param data The incoming packet.
     * @param packetContext The packet context.
     */
    public static void handle(UpdateConfigurationData data, NetworkManager.PacketContext packetContext)
    {
        BlockPos blockPos = data.position();
        long displaySize = data.size();
        long protectedAmount = data.protectedAmount();
        boolean protect = data.protect();

        packetContext.queue(() ->
        {
            if (!packetContext.getPlayer().isWithinBlockInteractionRange(blockPos, 1.0))
            {
                // Too far from player.
                return;
            }

            Level level = packetContext.getPlayer().level();

            if (level.getBlockEntity(blockPos) instanceof AbstractAnimalPenBlockEntity animalPen)
            {
                if (animalPen.getOwner().isEmpty() ||
                    animalPen.getOwner().get().equals(packetContext.getPlayer().getUUID()))
                {
                    animalPen.setAnimalDisplaySize(displaySize);
                    animalPen.setProtectedAmount(protectedAmount);
                    // Pen can be locked only to the player who sent the packet.
                    animalPen.setOwner(protect ? packetContext.getPlayer().getUUID() : null);
                }
            }
            else
            {
                AnimalPen.LOGGER.error("Block entity not found at the position!");
            }
        });
    }


    @Override
    @NotNull
    public Type<? extends CustomPacketPayload> type()
    {
        return UpdateConfigurationData.ID;
    }


    public static final Type<UpdateConfigurationData> ID =
        new Type<>(AnimalPen.resourceOf("update_configuration"));


    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateConfigurationData> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, UpdateConfigurationData::position,
        ByteBufCodecs.VAR_LONG, UpdateConfigurationData::size,
        ByteBufCodecs.VAR_LONG, UpdateConfigurationData::protectedAmount,
        ByteBufCodecs.BOOL, UpdateConfigurationData::protect,
        UpdateConfigurationData::new
    );
}
