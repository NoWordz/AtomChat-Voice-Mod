package com.niuqu.atomchatvoice;

import javax.sound.sampled.*;
import java.nio.*;
import java.util.function.Consumer;

/** A single capture or playback, owned by the current conversation. */
public final class AudioDevice implements VoiceDraft.Device {
    static final AudioFormat FORMAT = new AudioFormat(Recording.RATE,16,1,true,false);
    private volatile DataLine active;
    private volatile boolean closed;
    private final Consumer<Exception> failure;
    public AudioDevice(Consumer<Exception> failure) { this.failure = failure; }
    public static boolean available() {
        return AudioSystem.isLineSupported(new DataLine.Info(TargetDataLine.class, FORMAT));
    }
    private interface Task { void run() throws Exception; }
    private synchronized void launch(Task task) {
        if (started || closed) throw new IllegalStateException();
        started = true;
        Thread worker = new Thread(() -> {
            try { task.run(); }
            catch (Exception error) { if (!closed) failure.accept(error); }
            finally { close(); }
        },"AtomChat Voice audio");
        worker.setDaemon(true);
        worker.start();
    }
    private boolean started;
    private synchronized boolean activate(DataLine line) {
        if (closed) return false;
        active = line;
        line.start();
        return true;
    }
    public void capture(Recording draft, Consumer<Spectrum> update) {
        launch(() -> {
            try (var input = AudioSystem.getTargetDataLine(FORMAT)) {
                if (closed || draft.state() != Recording.State.RECORDING) return;
                input.open(FORMAT);
                if (!activate(input)) return;
                byte[] bytes = new byte[2*Spectrum.N];
                short[] samples = new short[Spectrum.N];
                while (!closed && draft.state()==Recording.State.RECORDING) {
                    int n = input.read(bytes,0,bytes.length);
                    if (closed) return;
                    if (n<=0) throw new LineUnavailableException("Input stopped");
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples,0,n/2);
                    draft.append(samples,n/2);
                    update.accept(new Spectrum(samples,n/2));
                }
            }
        });
    }
    public void play(short[] samples) {
        if (samples.length==0 || samples.length>Recording.LIMIT) throw new IllegalArgumentException();
        launch(() -> {
            try (var output = AudioSystem.getSourceDataLine(FORMAT)) {
                if (closed) return;
                output.open(FORMAT);
                if (!activate(output)) return;
                byte[] bytes = new byte[2*samples.length];
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples);
                if (output.write(bytes,0,bytes.length)==bytes.length && !closed) output.drain();
            }
        });
    }
    public synchronized void close() {
        closed = true;
        if (active != null) { active.close(); active = null; }
    }
}
