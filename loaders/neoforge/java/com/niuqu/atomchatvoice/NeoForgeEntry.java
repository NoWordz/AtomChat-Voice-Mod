package com.niuqu.atomchatvoice;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod("atomchatvoice")
public final class NeoForgeEntry {
    public NeoForgeEntry(Dist dist) {
        if(!Compatibility.available())return; VoiceServer.install();
        if (dist != Dist.CLIENT) return;
        if(Compatibility.clientAvailable()) VoiceClient.install();
    }
}
