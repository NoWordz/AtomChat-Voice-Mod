package com.niuqu.atomchatvoice;

import java.util.Arrays;

public class WaveTest {
    public static void main(String[] args){
        LiveWave wave=new LiveWave();
        byte[] frame=new byte[LiveWave.CAPACITY];
        int last=frame.length-1;
        wave.push(120,0);
        float previous=2;
        for(int ms:new int[]{0,8,16,24,32}){
            float offset=wave.read(frame,ms*1_000_000L);
            assert offset<previous && frame[last]==120;
            assert wave.read(frame,ms*1_000_000L)==offset;
            previous=offset;
        }
        assert previous==0;
        wave.push(0,32_000_000);
        float mid=wave.read(frame,48_000_000);
        assert frame[last-1]==120 && mid==.5f;
        wave.push(100,48_000_000);
        assert wave.read(frame,48_000_000)-1==mid && frame[last-2]==120;
        wave.push(90,130_000_000);
        assert wave.read(frame,130_000_000)==1;
        PlaybackClock clock=new PlaybackClock();
        float a=clock.read(960,48000,0,false);
        float b=clock.read(960,48000,8_000_000,false);
        assert b>a && b<.03f;
        assert clock.read(960,48000,80_000_000,true)==b;
        clock.rebase(90_000_000);
        float c=clock.read(1440,48000,98_000_000,false);
        assert c>b && c-b<.01f;
        wave.clear();
        wave.read(frame,50_000_000);
        assert Arrays.equals(frame,new byte[frame.length]);
    }
}
