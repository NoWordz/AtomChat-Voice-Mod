package com.niuqu.atomchatvoice;
import java.util.Arrays;
public class AudioTest {
    static short[] tone(int hz,int volume){
        short[] data=new short[Spectrum.N];
        for(int i=0;i<data.length;i++) data[i]=(short)(volume*Math.sin(2*Math.PI*hz*i/Recording.RATE));
        return data;
    }
    public static void main(String[] args){
        if(!AudioTest.class.desiredAssertionStatus()) throw new AssertionError("run with -ea");
        for(int hz:new int[]{440,1000}){
            Spectrum s=new Spectrum(tone(hz,16000),Spectrum.N);
            assert Math.abs(s.peakHz-hz)<16;
            assert Math.abs(s.rms/new Spectrum(tone(hz,8000),Spectrum.N).rms-2)<0.001;
            System.out.println(s.peakHz+" Hz, rms="+s.rms);
        }
        assert new Spectrum(new short[Spectrum.N],Spectrum.N).rms==0;
        for(int peak:new int[]{0,16,1200,8000,32767}){
            short[] input=tone(1000,peak);
            Recording clip=new Recording();
            clip.append(input,input.length);
            clip.stop();
            short[] preview=clip.preview();
            clip.stop();
            assert Arrays.equals(preview,clip.send());
            if(peak==1200){
                short[] received=Codec.unpack(Codec.pack(preview));
                double gain=new Spectrum(received,Spectrum.N).rms/new Spectrum(input,Spectrum.N).rms;
                System.out.println("Quiet tone gain after transport: "+gain);
                assert gain>2 && gain<4.1;
            }else assert Arrays.equals(input,preview);
        }
        short[] quiet=tone(1000,1200);
        for(int gain:new int[]{0,100,110}){
            Recording take=new Recording(gain);
            take.append(quiet,quiet.length);
            take.stop();
            assert take.preview()[12]==4800*gain/100;
        }
        Recording hot=new Recording(300);
        short[] loud=tone(1000,24000);
        hot.append(loud,loud.length);
        hot.stop();
        short[] limited=hot.preview();
        short[] cleaned=hot.process(true);
        for(short sample:cleaned) assert Math.abs((int)sample)<=32766;
        assert limited[12] < 32767 && limited[12] >= 24000 && Math.abs(2*limited[4]-limited[12])<5 : limited[12];
        Recording r=new Recording();
        try{r.send();throw new AssertionError();}catch(IllegalStateException expected){}
        short[] data=tone(440,8000);
        r.append(data,Spectrum.N); r.stop(); assert Arrays.equals(data,r.preview());
        r.cancel(); r.append(data,Spectrum.N); assert r.size()==0;
        r=new Recording();
        for(int i=0;i<2000;i++)r.append(data,Spectrum.N);
        assert r.state()==Recording.State.PREVIEW;
        assert r.send().length==60*48000;
        assert r.size()==0 && r.state()==Recording.State.SENT;
        System.out.println("PASS");
    }
}
