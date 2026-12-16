package com.niuqu.atomchatvoice;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("atomchatvoice")
public final class ForgeEntry {
    public ForgeEntry() {
        if(!Compatibility.available())return; VoiceServer.install();
        if (FMLEnvironment.dist.isClient() && Compatibility.clientAvailable()) VoiceClient.install();
    }
}
