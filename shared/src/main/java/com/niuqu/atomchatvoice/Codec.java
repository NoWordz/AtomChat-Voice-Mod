package com.niuqu.atomchatvoice;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
final class Codec {
    static String encode(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    static byte[] decode(String s){return Base64.getUrlDecoder().decode(s);}
    static String text(String s){return encode(s.getBytes(StandardCharsets.UTF_8));}
    static String string(String s){return new String(decode(s),StandardCharsets.UTF_8);}
    // Logarithmic 8-bit companding at 16 kHz.
    static byte[] pack(short[] pcm){
        byte[] out=new byte[pcm.length];
        for(int i=0;i<pcm.length;i++)out[i]=(byte)Math.round(Math.copySign(127*Math.log1p(255*Math.abs((int)pcm[i])/32768.0)/Math.log(256),pcm[i]));
        return out;
    }
    static short[] unpack(byte[] b){
        short[] out=new short[b.length];
        for(int i=0;i<b.length;i++)out[i]=(short)Math.round(Math.copySign(32767*Math.expm1(Math.min(127,Math.abs((int)b[i]))*Math.log(256)/127)/255,b[i]));
        return out;
    }
    static final int BINS=160;
    static byte level(double rms,double ceiling){
        double db=20*Math.log10(Math.max(1e-5,rms));
        return (byte)Math.round(127*Math.max(0,Math.min(1,(db+60)/(60+ceiling))));
    }
    static byte[] summary(byte[] data){
        double[] power=new double[128];
        for(int i=0;i<128;i++) power[i]=Math.pow(Math.expm1(i*Math.log(256)/127)/255,2);
        double[] rms=new double[BINS];
        double peak=.01;
        for(int i=0;i<BINS;i++){
            int start=i*data.length/BINS,end=Math.max(start+1,(i+1)*data.length/BINS);
            double sum=0;
            for(int k=start;k<end;k++)sum+=power[Math.min(127,Math.abs((int)data[k]))];
            rms[i]=Math.sqrt(sum/(end-start));
            peak=Math.max(peak,rms[i]);
        }
        double ceiling=Math.max(-24,20*Math.log10(peak));
        byte[] result=new byte[BINS];
        for(int i=0;i<BINS;i++)result[i]=level(rms[i],ceiling);
        return result;
    }
}
