package com.niuqu.atomchatvoice;

import java.util.Arrays;

/** Each captured bar keeps its height. Only the viewport moves. */
final class LiveWave {
    private static final long BLOCK_NS=1_000_000_000L*Spectrum.N/Recording.RATE;
    static final int CAPACITY=Codec.BINS+8;
    private final byte[] bars=new byte[CAPACITY];
    private long epoch;
    private int count;

    void push(int level,long now){
        if(count==0 || now-epoch>count*BLOCK_NS)epoch=now-count*BLOCK_NS;
        count++;
        int last=bars.length-1;
        System.arraycopy(bars,1,bars,0,last);
        bars[last]=(byte)Math.max(level,bars[last-1]*.58);
    }
    float read(byte[] out,long now){
        System.arraycopy(bars,0,out,0,bars.length);
        if(count==0)return 0;
        // One block of headroom absorbs jitter in Java Sound callbacks.
        double elapsed=(now-epoch)/(double)BLOCK_NS;
        return (float)Math.max(0,Math.min(6,count-elapsed));
    }
    void clear(){
        Arrays.fill(bars,(byte)0);
        count=0;
    }
}
