package com.niuqu.atomchatvoice;

import com.atom.chat.api.ui.NavigationUi;
import io.github.humbleui.skija.Canvas;

import java.util.List;

final class MicrophoneSettingsPage implements NavigationUi.View {
    private List<MicrophoneSelection.Device> devices = List.of();
    private String selected;
    private long refreshed;
    private boolean saveError;

    MicrophoneSettingsPage() { refresh(); }
    private void refresh() {
        devices = MicrophoneSelection.devices();
        selected = MicrophoneSelection.selected();
        refreshed = System.currentTimeMillis();
    }

    @Override public void render(Canvas canvas, NavigationUi.Viewport viewport, NavigationUi.Context context) {
        if (System.currentTimeMillis() - refreshed > 1500) refresh();
        float y = viewport.y() - viewport.scrollY() + 26;
        context.drawLabel(canvas, context.translate("atomchatvoice.device.title"), viewport.x() + 16, y);
        y += 34;
        drawChoice(canvas, context, viewport, y, "default", context.translate("atomchatvoice.device.default"));
        y += 32;
        for (var device : devices) {
            String key = MicrophoneSelection.encode(MicrophoneSelection.key(device));
            drawChoice(canvas, context, viewport, y, key, device.name() + " — " + device.vendor());
            y += 32;
        }
        String status = saveError ? "save_error" : !selected.equals(MicrophoneSelection.DEFAULT)
                && MicrophoneSelection.resolve(selected, devices).isEmpty() ? "unavailable" : devices.isEmpty() ? "none" : null;
        if (status != null) context.drawLabel(canvas, context.translate("atomchatvoice.device." + status), viewport.x() + 16, y);
    }

    private void drawChoice(Canvas canvas, NavigationUi.Context context, NavigationUi.Viewport viewport,
                            float y, String key, String label) {
        String mark = selected.equals(key) && (key.equals(MicrophoneSelection.DEFAULT)
                || MicrophoneSelection.resolve(selected, devices).isPresent()) ? "● " : "○ ";
        context.drawLabel(canvas, mark + label, viewport.x() + 20, y);
    }

    @Override public float contentHeight(NavigationUi.Viewport viewport, NavigationUi.Context context) {
        return 108 + devices.size() * 32;
    }

    @Override public boolean clicked(NavigationUi.Viewport viewport, NavigationUi.Context context, int button) {
        if (button != 0) return false;
        float first = viewport.y() - viewport.scrollY() + 40;
        int index = (int) Math.floor((viewport.mouseY() - first) / 32);
        if (index < 0 || index > devices.size()) return false;
        String key = index == 0 ? MicrophoneSelection.DEFAULT
                : MicrophoneSelection.encode(MicrophoneSelection.key(devices.get(index - 1)));
        try { MicrophoneSelection.select(key); selected = key; saveError = false; }
        catch (java.io.IOException error) {
            saveError = true;
            System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING, "Cannot save microphone selection", error);
        }
        return true;
    }
}
