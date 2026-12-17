package com.niuqu.atomchatvoice;

import com.atom.chat.api.ui.NavigationUi;
import com.atom.chat.api.ui.NavigationUi.Control;
import java.io.IOException;
import java.util.List;

final class MicrophoneSettingsPage implements NavigationUi.Panel {
    private String selected = MicrophoneSelection.selected();
    private List<MicrophoneSelection.Device> devices = MicrophoneSelection.devices();
    private long refreshed = System.nanoTime();
    private int gain = InputGain.load();
    private boolean saveError;
    private InputMonitor monitor;

    @Override public String title() { return "atomchatvoice.title"; }
    @Override public List<Control> controls() {
        return List.of(
            new Control(0, 0, 1, () -> title() + "|", null),
            new Control(1, 0, 1, this::device, this::nextDevice),
            new Control(2, 0, 1, () -> "atomchatvoice.gain|  " + gain + "%", null),
            new Control(3, 0, 3, () -> "-10%", () -> adjust(gain - 10)),
            new Control(3, 1, 3, () -> "100%", () -> adjust(100)),
            new Control(3, 2, 3, () -> "+10%", () -> adjust(gain + 10)),
            new Control(4, 0, 1, this::meter, null),
            new Control(5, 0, 1, () -> running() ? "atomchatvoice.stop|" : "atomchatvoice.start|", this::toggle),
            new Control(6, 0, 1, this::status, null));
    }
    private boolean running() { return monitor != null && !monitor.failed; }
    private String status() {
        if (saveError) return "atomchatvoice.device.save_error|";
        if (monitor != null && monitor.failed) return "atomchatvoice.test_error|";
        if (devices.isEmpty()) return "atomchatvoice.device.none|";
        return "atomchatvoice.headphones|";
    }
    private String meter() {
        int peak = running() ? monitor.peak : 0;
        int bars = peak == 0 ? 0 : Math.max(0, Math.min(20, 20 + (int) Math.floor(20 * Math.log10(peak / 32768.0) / 3)));
        return "atomchatvoice.level|  " + "#".repeat(bars) + "-".repeat(20 - bars) + "  " + Math.round(peak / 327.68) + "%";
    }
    private String device() {
        if (System.nanoTime() - refreshed > 1500000000L) {
            devices = MicrophoneSelection.devices();
            refreshed = System.nanoTime();
        }
        if (selected.equals(MicrophoneSelection.DEFAULT)) return "atomchatvoice.device.default|  >";
        return MicrophoneSelection.resolve(selected, devices)
                .map(d -> "atomchatvoice.device.title|: " + d.name() + "  >")
                .orElse("atomchatvoice.device.unavailable|");
    }
    private void nextDevice() {
        close();
        String next = MicrophoneSelection.next(selected, devices);
        try {
            MicrophoneSelection.select(next);
            selected = next;
            saveError = false;
        } catch (IOException error) { report(error); }
    }
    private void adjust(int percent) {
        int next = Math.max(0, Math.min(300, percent));
        try {
            InputGain.save(next);
            gain = next;
            if (monitor != null) monitor.gain = gain;
            saveError = false;
        } catch (IOException error) { report(error); }
    }
    private void report(IOException error) {
        saveError = true;
        System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING, "Cannot save microphone settings", error);
    }
    private void toggle() {
        boolean start = !running();
        close();
        if (start) monitor = new InputMonitor(selected, gain);
    }
    @Override public void close() {
        if (monitor != null) monitor.close();
        monitor = null;
    }
}
