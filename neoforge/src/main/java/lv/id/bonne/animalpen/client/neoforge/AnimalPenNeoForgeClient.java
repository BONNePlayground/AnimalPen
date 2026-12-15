package lv.id.bonne.animalpen.client.neoforge;


import java.util.List;
import java.util.function.Supplier;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.client.AnimalPenClient;
import lv.id.bonne.animalpen.client.WaterTankColor;
import lv.id.bonne.animalpen.client.screens.renderer.pip.DecorationGUIRenderer;
import lv.id.bonne.animalpen.client.screens.renderer.state.DecorationGUIRenderState;
import lv.id.bonne.animalpen.config.screen.AnimalPenConfigScreen;
import lv.id.bonne.animalpen.events.CommonClientEvents;
import lv.id.bonne.animalpen.registries.AnimalPenBlockRegistry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.client.core.registries.ClientRegistries;


@EventBusSubscriber(modid = AnimalPen.MOD_ID, value = Dist.CLIENT)
public class AnimalPenNeoForgeClient
{
    @SubscribeEvent
    public static void init(FMLClientSetupEvent event)
    {
        AnimalPenClient.init();

        if (!ModList.get().isLoaded("cloth_config"))
        {
            return;
        }

        ModLoadingContext.get().registerExtensionPoint(
            IConfigScreenFactory.class,
            () -> (arg, screen) -> AnimalPenConfigScreen.createConfigScreen(screen)
        );
    }


    @SubscribeEvent
    public static void onRegister(RegisterEvent event)
    {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helper ->
            AnimalPenClient.registerBlockEntityRenderers(helper::register));
    }


    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e)
    {
        InteractionResult result =
            CommonClientEvents.onRightClickBlock(e.getEntity(), e.getLevel(), e.getPos());

        if (result != InteractionResult.PASS)
        {
            // Consume the click, so it is not processed again for the off hand or by block use.
            e.setCanceled(true);
            e.setCancellationResult(result);
        }
    }


    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.BlockTintSources event)
    {
        event.register(
            List.of(new WaterTankColor()),
            AnimalPenBlockRegistry.AQUARIUMS.values().stream().map(Supplier::get).toArray(Block[]::new)
        );
    }


    @SubscribeEvent
    public static void onRegisterPip(RegisterPictureInPictureRenderersEvent event)
    {
        event.register(DecorationGUIRenderState.class, DecorationGUIRenderer::new);
    }
}