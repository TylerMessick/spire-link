package com.messickmedia.spirelink;

import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(SpireLink.MODID)
public class SpireLink {
    public static final String MODID = "spirelink";
    public static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    public static final ResourceKey<Level> SPIRE = ResourceKey.create(Registries.DIMENSION, id("spire"));

    public SpireLink(IEventBus modBus, ModContainer container) {
        ModRegistries.register(modBus);
        modBus.addListener(Net::register);
        modBus.addListener(ModRegistries::attributes);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        NeoForge.EVENT_BUS.register(Events.class);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public static boolean inSpire(Level level) {
        return level.dimension() == SPIRE;
    }
}
