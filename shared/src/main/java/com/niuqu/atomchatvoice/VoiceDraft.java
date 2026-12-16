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
    private final LiveWave history=new LiveWave();
    private double ceiling=-24;
    synchronized float waveform(byte[] target,long now){return history.read(target,now);}
    synchronized AudioDevice output(){return previewReady() && device instanceof AudioDevice d && !d.finished()?d:null;}
    private Exception failure;
    private Thread processing;
    private byte[] packet;
    private short[] decoded;
    synchronized byte[] packet(){return packet;}
    private void prepare(){
        if(processing!=null || packet!=null)return;
        releaseDevice();
        long id=generation;
        Recording take=recording;
        processing=new Thread(()->{
            try {
                short[] pcm=take.preview();
                VoiceAudio.clean(pcm);
                byte[] bytes=Codec.pack(pcm);
                short[] preview=Codec.unpack(bytes);
                synchronized(this){
                    if(generation!=id)return;
                    packet=bytes;
                    decoded=preview;
                    processing=null;
                }
            }catch(RuntimeException | LinkageError e){
                failed(id,new IllegalStateException("Voice processing failed",e),true);
            }
        },"AtomChat Voice processing");
        processing.setDaemon(true);
        processing.start();
    }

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
        if (generation != id) return;
        spectrum = sample;
        ceiling=Math.max(-24,Math.max(ceiling-.35,20*Math.log10(Math.max(.00001,sample.rms))));
        int value=Codec.level(sample.rms,ceiling);
        history.push(value,System.nanoTime());
    }
    private synchronized void failed(long id, Exception error, boolean input) {
        if (generation != id) return;
        System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING,"Voice draft failed",error);
        failure = error;
        if (input) close();
        else releaseDevice();
    }
    public synchronized Exception failure() { return failure; }
    public Spectrum spectrum() { return spectrum; }
    public synchronized int samples() { return recording == null ? 0 : recording.size(); }
    public synchronized boolean previewReady() {
        if(recording!=null && recording.state()==Recording.State.PREVIEW)prepare();
        return packet!=null;
    }
    public synchronized void changedTo(Object current) {
        if (!Objects.equals(owner, current)) close();
    }
    public synchronized void stop() {
        if (recording == null || previewReady()) return;
        recording.stop();
        if (recording.state()==Recording.State.PREVIEW) prepare();
        else close();
    }
    public synchronized boolean idle() { return recording==null && pending==null; }
    synchronized void stopListening(){if(previewReady())releaseDevice();}
    public synchronized void listen() {
        if (!previewReady()) return;
        AudioDevice current=output();
        if(current!=null && current.playingClip()){current.toggle();return;}
        releaseDevice();
        long id = ++generation;
        try {
            device = factory.apply(error -> failed(id, error, false));
            device.play(decoded.clone());
        } catch (RuntimeException error) { failed(id, error, false); }
    }
    public synchronized short[] send(Object destination) {
        changedTo(destination);
        if (!previewReady()) return null;
        short[] pcm = decoded.clone();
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
        if(processing!=null)processing.interrupt();
        processing=null;
        packet=null;
        decoded=null;
        owner = null;
        pending = null;
        spectrum = null;
        history.clear();
        ceiling=-24;
        if (recording != null) recording.cancel();
        recording = null;
        releaseDevice();
    }
}
