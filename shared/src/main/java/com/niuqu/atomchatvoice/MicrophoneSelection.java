package com.niuqu.atomchatvoice;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import javax.sound.sampled.LineUnavailableException;

/** Stable per-client microphone selection, independent of mixer enumeration order. */
final class MicrophoneSelection {
    static final String DEFAULT = "default";
    record Device(String name, String vendor, String description, String version, Mixer.Info mixer) {
        Device(String name, String vendor, String description, String version) { this(name, vendor, description, version, null); }
        static Device of(Mixer.Info info) { return new Device(info.getName(), info.getVendor(), info.getDescription(), info.getVersion(), info); }
    }
    private MicrophoneSelection() {}
    static final java.nio.file.Path PREFERENCE = java.nio.file.Path.of("config", "atomchatvoice-microphone");
    static String selected() {
        try { return java.nio.file.Files.readString(PREFERENCE).trim(); }
        catch (java.nio.file.NoSuchFileException absent) { return DEFAULT; }
        catch (java.io.IOException error) {
            System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING, "Cannot read microphone preference", error);
            return "";
        }
    }
    private static volatile String blocked;
    static synchronized void select(String key) throws java.io.IOException {
        java.nio.file.Files.createDirectories(PREFERENCE.getParent());
        java.nio.file.Files.writeString(PREFERENCE, key == null || key.isBlank() ? DEFAULT : key);
        blocked = null;
    }

    static List<Device> devices() {
        var result = new ArrayList<Device>();
        var info = new DataLine.Info(TargetDataLine.class, AudioDevice.FORMAT);
        for (Mixer.Info mixer : AudioSystem.getMixerInfo()) {
            try { if (AudioSystem.getMixer(mixer).isLineSupported(info)) result.add(Device.of(mixer)); }
            catch (RuntimeException | LinkageError ignored) { /* a disappearing or broken mixer is omitted */ }
        }
        return List.copyOf(result);
    }
    static String key(Device device) { return String.join("\u0000", device.name(), device.vendor(), device.description(), device.version()); }
    static synchronized Optional<Device> resolve(String selected, List<Device> devices) {
        if (selected == null || selected.equals(DEFAULT)) return Optional.empty();
        String key = decode(selected).orElse(null);
        var matches = devices.stream().filter(device -> key(device).equals(key)).limit(2).toList();
        // A previously ambiguous device must not become eligible just because its twin disappeared.
        if (matches.size() != 1) blocked = selected;
        return selected.equals(blocked) ? Optional.empty() : Optional.of(matches.get(0));
    }
    static String next(String selected, List<Device> devices) {
        var current = resolve(selected, devices);
        if (current.isEmpty() && !DEFAULT.equals(selected)) return DEFAULT;
        var keys = devices.stream().map(MicrophoneSelection::key).toList();
        for (int i = current.map(devices::indexOf).orElse(-1) + 1; i < keys.size(); i++) {
            String candidate = keys.get(i);
            if (keys.indexOf(candidate) == keys.lastIndexOf(candidate)) return encode(candidate);
        }
        return DEFAULT;
    }
    static TargetDataLine targetLine(String selected) throws LineUnavailableException {
        if (selected == null || selected.equals(DEFAULT)) return AudioSystem.getTargetDataLine(AudioDevice.FORMAT);
        var device = resolve(selected, devices()).orElseThrow(() -> new LineUnavailableException("Selected microphone is unavailable"));
        return (TargetDataLine) AudioSystem.getMixer(device.mixer()).getLine(new DataLine.Info(TargetDataLine.class, AudioDevice.FORMAT));
    }
    static String encode(String value) { return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8)); }
    static Optional<String> decode(String value) {
        if (value == null || value.equals(DEFAULT)) return Optional.empty();
        try { return Optional.of(new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)); }
        catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
}
