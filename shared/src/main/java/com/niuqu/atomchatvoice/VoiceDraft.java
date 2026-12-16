package com.niuqu.atomchatvoice;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/** A single composer draft. The owner includes the connection and exact destination. */
public final class VoiceDraft implements AutoCloseable {
    interface Device extends AutoCloseable {
        void capture(Recording recording, Consumer<Spectrum> meter);
        void play(short[] pcm);
        void close();
    }
    public static final class Permission { private Permission() {} }
    private final Function<Consumer<Exception>, Device> factory;
    private Object owner;
    private Permission pending;
    private Recording recording;
    private Device device;
    private volatile long generation;
    private volatile Spectrum spectrum;
    private Exception failure;

    public VoiceDraft() { this(AudioDevice::new); }
    VoiceDraft(Function<Consumer<Exception>, Device> factory) { this.factory = factory; }
    public synchronized Permission request(Object destination, boolean available) {
        changedTo(destination);
        if (!available || recording != null) return null;
        owner = Objects.requireNonNull(destination);
        failure = null;
        return pending = new Permission();
    }
    public synchronized boolean confirm(Permission ticket, Object destination) {
        if (ticket == null || ticket != pending) return false;
        changedTo(destination);
        if (pending == null) return false;
        pending = null;
        recording = new Recording();
        long id = ++generation;
        try {
            device = factory.apply(error -> failed(id, error, true));
            device.capture(recording, sample -> meter(id, sample));
            return recording != null;
        } catch (RuntimeException error) {
            failed(id, error, true);
            return false;
        }
    }
    private synchronized void meter(long id, Spectrum sample) {
        if (generation == id) spectrum = sample;
    }
    private synchronized void failed(long id, Exception error, boolean input) {
        if (generation != id) return;
        failure = error;
        if (input) close();
        else releaseDevice();
    }
    public synchronized Exception failure() { return failure; }
    public Spectrum spectrum() { return spectrum; }
    public synchronized int samples() { return recording == null ? 0 : recording.size(); }
    public synchronized boolean previewReady() {
        return recording != null && recording.state() == Recording.State.PREVIEW;
    }
    public synchronized void changedTo(Object current) {
        if (!Objects.equals(owner, current)) close();
    }
    public synchronized void stop() {
        if (recording == null || previewReady()) return;
        recording.stop();
        if (!previewReady()) close();
        else releaseDevice();
    }
    public synchronized boolean idle() { return recording==null && pending==null; }
    public synchronized void listen() {
        if (!previewReady()) return;
        releaseDevice();
        long id = ++generation;
        try {
            device = factory.apply(error -> failed(id, error, false));
            device.play(recording.preview());
        } catch (RuntimeException error) { failed(id, error, false); }
    }
    synchronized short[] preview(){return previewReady()?recording.preview():null;}
    public synchronized short[] send(Object destination) {
        changedTo(destination);
        if (!previewReady()) return null;
        short[] pcm = recording.send();
        close();
        return pcm;
    }
    private void releaseDevice() {
        generation++;
        Device old = device;
        device = null;
        if (old != null) old.close();
    }
    public synchronized void close() {
        owner = null;
        pending = null;
        spectrum = null;
        if (recording != null) recording.cancel();
        recording = null;
        releaseDevice();
    }
}
