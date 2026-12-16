package com.niuqu.atomchatvoice;

import java.util.Arrays;

/** One object per confirmed capture. Old capture callbacks cannot append to a new draft. */
public final class Recording {
    public static final int RATE = 16000, LIMIT = RATE * 60;
    public enum State { RECORDING, PREVIEW, CANCELLED, SENT }
    private State state = State.RECORDING;
    private short[] samples = new short[LIMIT];
    private int size;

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
    public synchronized short[] preview() {
        if (state != State.PREVIEW) throw new IllegalStateException(state.name());
        return Arrays.copyOf(samples, size);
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
