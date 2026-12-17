package com.niuqu.atomchatvoice;

import com.atom.chat.api.ui.NavigationUi;

public class PanelTest {
    public static void main(String[] args) throws Exception {
        assert Compatibility.clientAvailable();
        var down = new java.util.concurrent.atomic.AtomicBoolean();
        NavigationUi.panelKeyRegistrar((name, code) -> {
            assert name.equals("key.atomchatvoice.settings") && code == 86;
            return () -> down.getAndSet(false);
        });
        VoiceClient.install();
        assert NavigationUi.pollShortcut(key -> key == 86, true) == null;
        down.set(true);
        assert NavigationUi.pollShortcut(key -> key == 86, false) == null;
        assert NavigationUi.pollShortcut(key -> key == 86, true) == null;
        down.set(false);
        NavigationUi.pollShortcut(key -> false, true);
        down.set(true);
        String id = NavigationUi.pollShortcut(key -> false, true);
        assert "atomchatvoice:settings".equals(id);
        assert NavigationUi.page(id) == null;
        try (var panel = NavigationUi.createPanel(id)) {
            var controls = panel.controls();
            controls.get(4).click().run();
            controls.get(5).click().run();
            assert InputGain.load() == 110;
            controls.get(4).click().run();
            assert InputGain.load() == 100;
            assert controls.get(7).label().get().contains("start");
        }
        short[] data = {20000, -20000, 1000};
        assert InputGain.apply(data, 3, 200) == 32768;
        assert data[0] == 32767 && data[1] == -32768 && data[2] == 2000;
        Recording quiet = new Recording(50);
        short[] tone = AudioTest.tone(1000, 16000);
        quiet.append(tone, tone.length);
        quiet.stop();
        assert quiet.preview()[12] == 8000;
    }
}
