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
    private final String microphone;
    public AudioDevice(Consumer<Exception> failure) { this(failure, MicrophoneSelection.selected()); }
    public AudioDevice(Consumer<Exception> failure, String microphone) { this.failure = failure; this.microphone = microphone; }
    public static boolean available() {
        return AudioSystem.isLineSupported(new DataLine.Info(TargetDataLine.class, FORMAT));
    }
    private interface Task { void run() throws Exception; }
    private synchronized void launch(Task task) {
        if (started || closed) throw new IllegalStateException();
        started = true;
        worker = new Thread(() -> {
            try { task.run(); }
            catch (Exception error) { if (!closed) failure.accept(error); }
            finally { close(); }
        },"AtomChat Voice audio");
        worker.setDaemon(true);
        worker.start();
    }
    private boolean started;
    private Thread worker;
    private boolean paused, clip;
    private final PlaybackClock clock=new PlaybackClock();
    synchronized boolean playingClip(){return clip && !closed;}
    boolean finished(){return closed;}
    synchronized boolean paused(){return paused;}
    synchronized void toggle(){
        if(!playingClip())return;
        paused=!paused;
        clock.rebase(System.nanoTime());
        notifyAll();
        if(active!=null && active.isOpen()){
            if(paused)active.stop();else active.start();
        }
    }
    synchronized float fraction(int frames){
        return active instanceof SourceDataLine && frames>0 ? clock.read(active.getLongFramePosition(),frames,System.nanoTime(),paused):0;
    }
    private synchronized boolean activate(DataLine line) {
        if (closed) return false;
        active = line;
        if(!paused)line.start();
        return true;
    }
    public void capture(Recording draft, Consumer<Spectrum> update) {
        launch(() -> {
            TargetDataLine selectedLine = MicrophoneSelection.targetLine(microphone);
            if (selectedLine == null) throw new LineUnavailableException("Selected microphone is no longer available");
            try (var input = selectedLine) {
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
    public synchronized void play(short[] samples) {
        if (samples.length==0 || samples.length>Recording.LIMIT) throw new IllegalArgumentException();
        playSource(()->samples);
    }
    synchronized void playPacket(byte[] bytes,int length){
        playSource(()->VoiceAudio.decode(bytes,length));
    }
    synchronized void playSource(java.util.function.Supplier<short[]> source){
        clip=true;
        launch(() -> {
            short[] samples=source.get();
            if(closed)return;
            try (var output = AudioSystem.getSourceDataLine(FORMAT)) {
                if (closed) return;
                output.open(FORMAT);
                if (!activate(output)) return;
                byte[] bytes = new byte[2*samples.length];
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples);
                writeAll(output,bytes);
            }
        });
    }
    void writeAll(SourceDataLine output,byte[] bytes) throws InterruptedException,LineUnavailableException {
        int offset=0;
        while(true){
            synchronized(this){
                while(paused && !closed)wait();
                if(closed)return;
            }
            if(offset==bytes.length){
                output.drain();
                synchronized(this){if(!paused)return;}
            }else{
                int n=output.write(bytes,offset,bytes.length-offset);
                if(n==0){
                    synchronized(this){
                        if(closed)return;
                        if(!output.isOpen())throw new LineUnavailableException("Output stopped");
                        if(!paused)wait(10);
                    }
                }
                offset+=n;
            }
        }
    }
    public synchronized void close() {
        closed = true;
        if(worker!=null && worker!=Thread.currentThread())worker.interrupt();
        notifyAll();
        DataLine line = active;
        active = null;
        if (line == null) return;
        try (line) { line.stop(); line.flush(); }
        catch (RuntimeException error) {
            System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING, "Audio close failed", error);
        }
    }
}
