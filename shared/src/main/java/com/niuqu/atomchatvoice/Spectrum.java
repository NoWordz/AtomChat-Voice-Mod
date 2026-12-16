package com.niuqu.atomchatvoice;

/** Hann-windowed radix-2 FFT of the last 32 ms of mono PCM. */
public final class Spectrum {
    public static final int N = 1536;
    private static final int FFT = 2048;
    private final double[] bands = new double[24];
    public final double rms, peakHz;
    public double band(int index) { return bands[index]; }

    public Spectrum(short[] pcm, int count) {
        java.util.Objects.checkFromIndexSize(0, count, pcm.length);
        double[] re = new double[FFT], im = new double[FFT];
        double squares = 0;
        for (int i = Math.max(0,N-count); i < N; i++) {
            double v = pcm[count-N+i] / 32768.0;
            squares += v*v;
            re[Integer.reverse(i) >>> 21] = v * (0.5 - 0.5*Math.cos(2*Math.PI*i/(N-1)));
        }
        rms = Math.sqrt(squares / Math.max(1,Math.min(count,N)));
        for (int span = 2; span <= FFT; span *= 2) {
            for (int j = 0; j < span/2; j++) {
                double angle = -2*Math.PI*j/span, c = Math.cos(angle), s = Math.sin(angle);
                for (int a = j; a < FFT; a += span) {
                    int b = a + span/2;
                    double x = c*re[b] - s*im[b], y = c*im[b] + s*re[b];
                    re[b] = re[a]-x; im[b] = im[a]-y;
                    re[a] += x; im[a] += y;
                }
            }
        }
        double max = 0;
        int peak = 0;
        for (int i = 1; i <= FFT/2; i++) {
            double magnitude = Math.hypot(re[i],im[i])*4/N;
            if (magnitude > max) { max = magnitude; peak = i; }
            int band = Math.min(23,(int)(24*Math.log1p(i/16.0)/Math.log(65)));
            bands[band] = Math.max(bands[band],magnitude);
        }
        peakHz = peak * (double)Recording.RATE/FFT;
    }
}
