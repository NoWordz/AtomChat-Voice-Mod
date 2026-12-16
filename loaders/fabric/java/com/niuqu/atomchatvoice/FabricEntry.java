package com.niuqu.atomchatvoice;

import net.fabricmc.api.ClientModInitializer;

public final class FabricEntry implements net.fabricmc.api.ModInitializer, ClientModInitializer {
    public void onInitialize() { if(!Compatibility.available())return; VoiceServer.install(); }
    @Override
    public void onInitializeClient() {
        if(Compatibility.clientAvailable()) VoiceClient.install();
    }
}
