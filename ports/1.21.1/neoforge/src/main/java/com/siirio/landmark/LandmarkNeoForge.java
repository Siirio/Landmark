package com.siirio.landmark;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.resources.ResourceLocation;

@Mod(Landmark.ID)
public final class LandmarkNeoForge {
    public LandmarkNeoForge(IEventBus bus) {
        Settings.load(FMLPaths.CONFIGDIR.get());
        bus.addListener((RegisterEvent event) -> {
            for (var key : Landmark.REGISTRIES) {
                if (!event.getRegistryKey().equals(key)) continue;
                Landmark.register(key, (name, entry) -> event.register(cast(key),
                        ResourceLocation.fromNamespaceAndPath(Landmark.ID, name), entry));
            }
        });
        if (FMLEnvironment.dist.isClient()) LandmarkClient.listen(bus);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> Landmark.commands(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> Landmark.server = event.getServer());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> Landmark.stopped());
    }

    @SuppressWarnings("unchecked")
    private static <T> net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<T>> cast(Object key) {
        return (net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<T>>) key;
    }
}
