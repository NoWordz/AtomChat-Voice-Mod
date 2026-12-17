package com.niuqu.atomchatvoice;

import java.io.IOException;
import java.nio.file.*;

final class InputGain {
    private static final Path FILE = Path.of("config", "atomchatvoice-input-percent");
    static int load() {
        try {
            int value = Integer.parseInt(Files.readString(FILE).trim());
            if (value < 0 || value > 300) throw new IllegalArgumentException("Invalid microphone gain: " + value);
            return value;
        } catch (NoSuchFileException absent) {
            return 100;
        } catch (IOException | IllegalArgumentException failure) {
            System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING, "Using 100% input gain", failure);
            return 100;
        }
    }
    static void save(int value) throws IOException {
        if (value < 0 || value > 300) throw new IllegalArgumentException();
        Files.createDirectories(FILE.getParent());
        Files.writeString(FILE, Integer.toString(value));
    }
    // A single ceiling preserves the dynamics of a take without clipping loud syllables.
    static int applyLimited(short[] samples, int length, int percent) {
        if (percent <= 100) return apply(samples, length, percent);
        int peak = 0;
        for (int i=0; i<length; i++) peak = Math.max(peak, Math.abs((int)samples[i]));
        if (peak * percent <= 32766 * 100) return apply(samples, length, percent);
        double scale = 32766.0 / peak;
        for (int i=0; i<length; i++) samples[i] = (short)Math.round(samples[i] * scale);
        return 32766;
    }
    static int apply(short[] samples, int length, int percent) {
        int peak = 0;
        for (int i = 0; i < length; i++) {
            int scaled = samples[i] * percent / 100;
            samples[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, scaled));
            peak = Math.max(peak, Math.abs((int) samples[i]));
        }
        return peak;
    }
}
