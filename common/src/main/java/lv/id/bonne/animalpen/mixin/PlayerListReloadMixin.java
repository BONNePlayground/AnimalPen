package lv.id.bonne.animalpen.mixin;


import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

import lv.id.bonne.animalpen.events.CommonEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;


/**
 * This mixin sends animal interactions to all players after datapacks are reloaded,
 * the same way as vanilla sends tags and recipes.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListReloadMixin
{
    @Shadow
    public abstract List<ServerPlayer> getPlayers();


    @Inject(method = "reloadResources", at = @At("TAIL"))
    private void animalPen$syncInteractionsOnReload(CallbackInfo ci)
    {
        this.getPlayers().forEach(CommonEvents::onPlayerJoin);
    }
}
