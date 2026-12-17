package com.niuqu.atomchatvoice;

import javax.sound.sampled.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Local duplex stream. No draft, encoder or network connection. */
final class InputMonitor implements AutoCloseable {
    private volatile boolean closed;
    private volatile TargetDataLine input;
    private volatile SourceDataLine output;
    volatile int gain;
    volatile int peak;
    volatile boolean failed;

    InputMonitor(String key, int gain) {
        this.gain = gain;
        Thread worker = new Thread(() -> run(key), "Voice microphone test");
        worker.setDaemon(true);
        worker.start();
    }

    private void run(String key) {
        try (TargetDataLine mic = MicrophoneSelection.targetLine(key);
             SourceDataLine speaker = AudioSystem.getSourceDataLine(AudioDevice.FORMAT)) {
            if (closed) return;
            mic.open(AudioDevice.FORMAT, 3840);
            speaker.open(AudioDevice.FORMAT, 3840);
            input = mic;
            output = speaker;
            if (closed) return;
            speaker.start();
            mic.start();
            byte[] bytes = new byte[960];
            short[] pcm = new short[480];
            var buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            while (!closed) {
                int n = mic.read(bytes, 0, bytes.length);
                if (n <= 0) throw new LineUnavailableException("Microphone stopped");
                buffer.clear().get(pcm, 0, n / 2);
                peak = InputGain.applyLimited(pcm, n / 2, gain);
                buffer.clear().put(pcm, 0, n / 2);
                for (int offset = 0; !closed && offset < n;) {
                    int written = speaker.write(bytes, offset, n - offset);
                    if (written <= 0) throw new LineUnavailableException("Output stopped");
                    offset += written;
                }
            }
        } catch (Exception | LinkageError error) {
            if (!closed) {
                failed = true;
                System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING, "Microphone test failed", error);
            }
        } finally { peak = 0; }
    }

    @Override public void close() {
        closed = true;
        if (output != null) output.close();
        if (input != null) input.close();
    }
}
