package lv.id.bonne.animalpen.client.fabric;


import java.util.List;
import java.util.function.Supplier;

import lv.id.bonne.animalpen.client.AnimalPenClient;
import lv.id.bonne.animalpen.client.WaterTankColor;
import lv.id.bonne.animalpen.events.CommonClientEvents;
import lv.id.bonne.animalpen.registries.AnimalPenBlockRegistry;
import lv.id.bonne.animalpen.client.screens.renderer.pip.DecorationGUIRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.level.block.Block;


public final class AnimalPenFabricClient implements ClientModInitializer
{
    @Override
    public void onInitializeClient()
    {
        AnimalPenClient.init();

        BlockColorRegistry.register(List.of(new WaterTankColor()),
            AnimalPenBlockRegistry.AQUARIUMS.values().stream().map(Supplier::get).toArray(Block[]::new));

        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
            CommonClientEvents.onRightClickBlock(player, world, hit.getBlockPos()));

        PictureInPictureRendererRegistry.register(ctx -> new DecorationGUIRenderer(ctx.bufferSource()));
    }
}
