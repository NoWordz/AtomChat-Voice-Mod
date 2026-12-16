package com.niuqu.atomchatvoice;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
final class Codec {
    static String encode(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    static byte[] decode(String s){return Base64.getUrlDecoder().decode(s);}
    static String text(String s){return encode(s.getBytes(StandardCharsets.UTF_8));}
    static String string(String s){return new String(decode(s),StandardCharsets.UTF_8);}
    static final int BINS=160, FRAME=960, SKIP=312, MAX_PACKET=120;
    static final int HEADER=4+BINS, MAX_BYTES=HEADER+3001*(1+MAX_PACKET);
    static int frames(int samples){return (samples+SKIP+FRAME-1)/FRAME;}
    static boolean fits(int samples,int bytes){
        return samples>0 && samples<=Recording.LIMIT && bytes>=HEADER+2*frames(samples)
            && bytes<=HEADER+(MAX_PACKET+1)*frames(samples);
    }
    // v2: PCM length, waveform, then one length-prefixed mono Opus packet per 20 ms.
    // Parse on the relay without loading the client native libraries.
    static int inspect(byte[] data){
        if(data.length<HEADER)throw new IllegalArgumentException("Short voice header");
        var in=java.nio.ByteBuffer.wrap(data);
        int samples=in.getInt();
        if(!fits(samples,data.length))throw new IllegalArgumentException("Invalid duration");
        for(int i=0;i<BINS;i++)if(in.get()<0)throw new IllegalArgumentException("Invalid waveform");
        for(int i=0;i<frames(samples);i++){
            int n=in.hasRemaining()?in.get()&255:0;
            if(n<1 || n>MAX_PACKET || n>in.remaining())throw new IllegalArgumentException("Invalid packet size");
            int toc=in.get(in.position())&255, config=toc>>>3;
            if((toc&7)!=0 || (config<12 ? config%4!=1 : config<16 ? config%2!=1 : config%4!=3))
                throw new IllegalArgumentException("Expected one 20 ms mono frame");
            in.position(in.position()+n);
        }
        if(in.hasRemaining())throw new IllegalArgumentException("Trailing audio");
        return samples;
    }
    static byte[] pack(short[] pcm){return VoiceAudio.encode(pcm);}
    static short[] unpack(byte[] data){return VoiceAudio.decode(data,inspect(data));}
    static byte[] summary(byte[] data){return java.util.Arrays.copyOfRange(data,4,HEADER);}
    static byte level(double rms,double ceiling){
        double db=20*Math.log10(Math.max(1e-5,rms));
        return (byte)Math.round(127*Math.max(0,Math.min(1,(db+60)/(60+ceiling))));
    }
    static byte[] waveform(short[] data){
        double[] rms=new double[BINS];
        double peak=.01;
        for(int i=0;i<BINS;i++){
            int start=i*data.length/BINS,end=Math.max(start+1,(i+1)*data.length/BINS);
            double sum=0;
            for(int k=start;k<end;k++)sum+=data[k]*(double)data[k]/1073741824.0;
            rms[i]=Math.sqrt(sum/(end-start));
            peak=Math.max(peak,rms[i]);
        }
        double ceiling=Math.max(-24,20*Math.log10(peak));
        byte[] result=new byte[BINS];
        for(int i=0;i<BINS;i++)result[i]=level(rms[i],ceiling);
        return result;
    }
}
