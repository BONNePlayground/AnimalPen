package lv.id.bonne.animalpen.network.packets;


import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;


/**
 * This is a simple packet send from client to server to indicate that animal display size is changed.
 */
public class UpdateConfigurationData
{
    /**
     * The encoding of the packet.
     *
     * @param position The block position that is affected.
     * @param displaySize The new displaySize of entity.
     * @param protectedAmount The amount of animals that cannot be removed from pen.
     * @param protect Indicates if pen should be locked to the sender.
     * @return packet buffer.
     */
    public static FriendlyByteBuf encode(BlockPos position,
        long displaySize,
        long protectedAmount,
        boolean protect)
    {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());

        buffer.writeBlockPos(position);
        buffer.writeLong(displaySize);
        buffer.writeLong(protectedAmount);
        buffer.writeBoolean(protect);

        return buffer;
    }


    /**
     * This method handles incoming packet on server.
     *
     * @param friendlyByteBuf The incoming packet.
     * @param packetContext The packet context.
     */
    public static void handle(FriendlyByteBuf friendlyByteBuf, NetworkManager.PacketContext packetContext)
    {
        BlockPos blockPos = friendlyByteBuf.readBlockPos();
        long displaySize = friendlyByteBuf.readLong();
        long protectedAmount = friendlyByteBuf.readLong();
        boolean protect = friendlyByteBuf.readBoolean();

        packetContext.queue(() ->
        {
            if (!PacketUtils.canReach(packetContext.getPlayer(), blockPos))
            {
                // Too far from player.
                return;
            }

            Level level = packetContext.getPlayer().getLevel();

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


    /**
     * The resource ID.
     */
    public static final ResourceLocation ID = AnimalPen.resourceOf("update_configuration");
}
