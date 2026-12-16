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
    static byte[] summary(byte[] bytes){
        byte[] result=new byte[24];
        for(int i=0;i<24;i++){
            int offset=Math.min(bytes.length-1,(int)((long)i*bytes.length/24));
            short[] pcm=unpack(java.util.Arrays.copyOfRange(bytes,offset,Math.min(bytes.length,offset+512)));
            Spectrum s=new Spectrum(pcm,pcm.length);
            for(int k=0;k<24;k++)result[k]=(byte)Math.max(result[k],Math.min(127,Math.round(127*Math.sqrt(s.band(k)))));
        }
        return result;
    }
}
