package com.siirio.landmark;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.RegisterEvent;

@Mod(Landmark.ID)
public final class LandmarkForge {
    public LandmarkForge(FMLJavaModLoadingContext context) {
        var bus = context.getModEventBus();
        Settings.load(FMLPaths.CONFIGDIR.get());
        bus.addListener((RegisterEvent event) -> {
            for (var key : Landmark.REGISTRIES) {
                if (!event.getRegistryKey().equals(key)) continue;
                Landmark.register(key, (name, entry) -> event.register(cast(key),
                        ResourceLocation.fromNamespaceAndPath(Landmark.ID, name), entry));
            }
        });
        if (FMLEnvironment.dist.isClient()) LandmarkClient.listen(bus);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> Landmark.commands(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> Landmark.server = event.getServer());
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> Landmark.stopped());
    }

    @SuppressWarnings("unchecked")
    private static <T> net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<T>> cast(Object key) {
        return (net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<T>>) key;
    }
}
