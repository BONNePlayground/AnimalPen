package lv.id.bonne.animalpen.network.packets;


import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;


/**
 * Shared checks for packets that are sent from client to server.
 */
final class PacketUtils
{
    /**
     * This method checks if player is close enough to the block to interact with it.
     * It must be called before accessing block, so client cannot load or modify far away pens.
     *
     * @param player The player who sent the packet.
     * @param blockPos The block position from the packet.
     * @return {@code true} if player is close enough, {@code false} otherwise.
     */
    static boolean canReach(Player player, BlockPos blockPos)
    {
        return player != null &&
            player.getLevel().isLoaded(blockPos) &&
            player.distanceToSqr(Vec3.atCenterOf(blockPos)) <= MAX_DISTANCE_SQR;
    }


    /**
     * Max squared distance between player and block. The same as vanilla containers use.
     */
    private static final double MAX_DISTANCE_SQR = 64.0;
}
