package com.niuqu.atomchatvoice;

import java.util.Arrays;

/** One object per confirmed capture. Old capture callbacks cannot append to a new draft. */
public final class Recording {
    public static final int RATE = 48000, LIMIT = RATE * 60;
    public enum State { RECORDING, PREVIEW, CANCELLED, SENT }
    private State state = State.RECORDING;
    private short[] samples = new short[LIMIT];
    private int size;
    private final int gain;
    public Recording() { this(100); }
    Recording(int gain) { this.gain = gain; }

    public synchronized State state() { return state; }
    public synchronized int size() { return size; }
    public synchronized void append(short[] block, int count) {
        if (state != State.RECORDING) return;
        java.util.Objects.checkFromIndexSize(0, count, block.length);
        int n = Math.min(count, LIMIT - size);
        System.arraycopy(block, 0, samples, size, n);
        size += n;
        if (size == LIMIT) stop();
    }
    public synchronized void stop() {
        if (state == State.RECORDING) {
            if (size == 0) cancel();
            else state = State.PREVIEW;
        }
    }
    // Estimate sub-bass energy first, so clean clips bypass filtering entirely.
    private static boolean suppressRumble(short[] samples) {
        int size = samples.length;
        double k = Math.tan(Math.PI * 80 / RATE);
        double norm = 1 / (1 + Math.sqrt(2)*k + k*k);
        double a1 = 2*(k*k-1)*norm, a2 = (1-Math.sqrt(2)*k+k*k)*norm;
        double x1=0, x2=0, y1=0, y2=0, low=0, total=0;
        for (int i=0; i<size; i++) {
            double x=samples[i];
            double y=k*k*norm*(x+2*x1+x2)-a1*y1-a2*y2;
            low+=y*y;
            total+=x*x;
            x2=x1; x1=x; y2=y1; y1=y;
        }
        if (low < total*.08 || low < size*64.0*64) return false;
        x1=x2=samples[0]; y1=y2=0;
        for (int i=0; i<size; i++) {
            double x=samples[i];
            double y=norm*(x-2*x1+x2)-a1*y1-a2*y2;
            samples[i]=(short)Math.round(Math.max(Short.MIN_VALUE,Math.min(Short.MAX_VALUE,y)));
            x2=x1; x1=x; y2=y1; y1=y;
        }
        // Don't amplify the remaining hum when sub-bass dominates the take.
        return low > total*.7;
    }
    // One gain for the entire take: preserve pauses and leave normal recordings alone.
    private static void liftQuietClip(short[] samples) {
        int size = samples.length;
        int peak = 0;
        boolean active = false;
        for (int start = 0; start < size; start += Spectrum.N) {
            int end = Math.min(start + Spectrum.N, size);
            long sum = 0, squares = 0;
            for (int i = start; i < end; i++) {
                int s = samples[i];
                peak = Math.max(peak, Math.abs(s));
                if (peak >= 8000) return;
                sum += s;
                squares += s * s;
            }
            int n = end - start;
            // Ignore DC and near-silence (AC RMS below about -48 dBFS).
            if (squares * n - sum * sum >= 128L * 128 * n * n) active = true;
        }
        if (!active) return;
        double gain = Math.min(4, 8000.0 / peak);
        for (int i = 0; i < size; i++) samples[i] = (short)Math.round(samples[i] * gain);
    }
    private synchronized short[] snapshot() {
        if (state != State.PREVIEW) throw new IllegalStateException(state.name());
        return Arrays.copyOf(samples, size);
    }
    public short[] preview() { return process(false); }
    short[] process(boolean denoise) {
        short[] pcm = snapshot();
        boolean rumble = suppressRumble(pcm);
        boolean speech = !denoise || VoiceAudio.clean(pcm);
        if (!rumble && speech) liftQuietClip(pcm);
        InputGain.applyLimited(pcm, pcm.length, gain);
        return pcm;
    }
    public synchronized short[] send() {
        short[] copy = preview();
        release(State.SENT);
        return copy;
    }
    public synchronized void cancel() {
        if (samples != null) release(State.CANCELLED);
    }
    private void release(State next) {
        Arrays.fill(samples, (short) 0);
        samples = null;
        size = 0;
        state = next;
    }
}
