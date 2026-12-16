package com.niuqu.atomchatvoice;
import java.util.Arrays;
public class AudioTest {
    static short[] tone(int hz,int volume){
        short[] data=new short[512];
        for(int i=0;i<data.length;i++) data[i]=(short)(volume*Math.sin(2*Math.PI*hz*i/Recording.RATE));
        return data;
    }
    public static void main(String[] args){
        if(!AudioTest.class.desiredAssertionStatus()) throw new AssertionError("run with -ea");
        for(int hz:new int[]{440,1000}){
            Spectrum s=new Spectrum(tone(hz,16000),512);
            assert Math.abs(s.peakHz-hz)<16;
            assert Math.abs(s.rms/new Spectrum(tone(hz,8000),512).rms-2)<0.001;
            System.out.println(s.peakHz+" Hz, rms="+s.rms);
        }
        assert new Spectrum(new short[512],512).rms==0;
        Recording r=new Recording();
        try{r.send();throw new AssertionError();}catch(IllegalStateException expected){}
        short[] data=tone(440,8000);
        r.append(data,512); r.stop(); assert Arrays.equals(data,r.preview());
        r.cancel(); r.append(data,512); assert r.size()==0;
        r=new Recording();
        for(int i=0;i<2000;i++)r.append(data,512);
        assert r.state()==Recording.State.PREVIEW;
        assert r.send().length==60*16000;
        assert r.size()==0 && r.state()==Recording.State.SENT;
        System.out.println("PASS");
    }
}
