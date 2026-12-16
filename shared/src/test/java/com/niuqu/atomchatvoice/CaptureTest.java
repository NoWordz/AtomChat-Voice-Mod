package com.niuqu.atomchatvoice;

public class CaptureTest {
    static double component(short[] pcm,int hz){
        double re=0,im=0;
        for(int i=0;i<pcm.length;i++){
            double angle=2*Math.PI*hz*i/Recording.RATE;
            re+=pcm[i]*Math.cos(angle);
            im+=pcm[i]*Math.sin(angle);
        }
        return 2*Math.hypot(re,im)/pcm.length;
    }
    public static void main(String[] args){
        short[] pcm=new short[Recording.RATE];
        for(int i=0;i<pcm.length;i++){
            double x=2*Math.PI*i/pcm.length;
            pcm[i]=(short)(5000*Math.sin(40*x)+5000*Math.sin(1000*x));
        }
        Recording take=new Recording();
        take.append(pcm,pcm.length);
        take.stop();
        short[] received=Codec.unpack(Codec.pack(take.send()));
        double low=component(received,40),voice=component(received,1000);
        System.out.printf("40 Hz %.1f, 1 kHz %.1f, ratio %.2f dB%n",low,voice,20*Math.log10(voice/low));
        assert voice/low>3.5 && voice>=4900;
        for(int i=0;i<pcm.length;i++)pcm[i]=(short)(1200*Math.sin(80*Math.PI*i/pcm.length));
        Recording rumble=new Recording();
        rumble.append(pcm,pcm.length);
        rumble.stop();
        double residual=component(Codec.unpack(Codec.pack(rumble.send())),40);
        System.out.println("Pure rumble 1200 -> "+residual);
        assert residual<320;
    }
}
