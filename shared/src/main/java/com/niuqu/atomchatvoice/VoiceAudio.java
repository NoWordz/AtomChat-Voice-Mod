package com.niuqu.atomchatvoice;

import de.maxhenkel.opus4j.OpusDecoder;
import de.maxhenkel.opus4j.OpusEncoder;
import de.maxhenkel.rnnoise4j.Denoiser;
import java.nio.ByteBuffer;
import java.util.Arrays;
import static com.niuqu.atomchatvoice.Codec.*;

/** Native work is confined to the client audio workers. */
final class VoiceAudio {
    static boolean clean(short[] pcm) {
        int voiced=0;
        float confidence=0;
        try (var filter=new Denoiser()) {
            int n=filter.getFrameSize();
            if(n!=480)throw new IllegalStateException("Unexpected RNNoise frame size");
            short[] frame=new short[n];
            // RNNoise has one frame of overlap. Flush it and retain a little dry
            // signal so a low-confidence consonant is never completely gated.
            for(int start=0;start<pcm.length+n;start+=n){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                Arrays.fill(frame,(short)0);
                if(start<pcm.length)System.arraycopy(pcm,start,frame,0,Math.min(n,pcm.length-start));
                float speech=filter.denoiseInPlace(frame);
                if(start==0)continue;
                // Keep consonants between voiced frames; decay over several 10 ms blocks.
                confidence=Math.max(confidence*.85f,Math.min(1,speech));
                if(speech>=.95f)voiced++;
                float dry=.12f+.58f*confidence;
                for(int j=0;j<n && start-n+j<pcm.length;j++){
                    int i=start-n+j;
                    pcm[i]=(short)Math.round(frame[j]*(1-dry)+pcm[i]*dry);
                }
            }
        } catch(Exception | LinkageError e){throw new IllegalStateException("RNNoise failed",e);}
        return voiced>=3;
    }
    static byte[] encode(short[] pcm){
        if(pcm.length==0 || pcm.length>Recording.LIMIT)throw new IllegalArgumentException();
        var out=ByteBuffer.allocate(HEADER+frames(pcm.length)*(1+MAX_PACKET));
        out.putInt(pcm.length).put(waveform(pcm));
        try(var encoder=new OpusEncoder(Recording.RATE,1,OpusEncoder.Application.AUDIO)){
            encoder.setMaxPayloadSize(MAX_PACKET);
            for(int i=0;i<frames(pcm.length);i++){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                int offset=i*FRAME;
                short[] frame=offset>=pcm.length?new short[FRAME]:Arrays.copyOfRange(pcm,offset,offset+FRAME);
                byte[] packet=encoder.encode(frame);
                out.put((byte)packet.length).put(packet);
            }
        }catch(Exception | LinkageError e){throw new IllegalStateException("Opus encode failed",e);}
        return Arrays.copyOf(out.array(),out.position());
    }
    static short[] decode(byte[] bytes,int length){
        if(inspect(bytes)!=length)throw new IllegalArgumentException("Duration mismatch");
        var in=ByteBuffer.wrap(bytes).position(HEADER);
        short[] result=new short[length];
        try(var decoder=new OpusDecoder(Recording.RATE,1)){
            decoder.setFrameSize(FRAME);
            for(int offset=-SKIP;offset<length;offset+=FRAME){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                byte[] packet=new byte[in.get()&255];
                in.get(packet);
                short[] frame=decoder.decode(packet);
                if(frame.length!=FRAME)throw new IllegalArgumentException("Short Opus frame");
                int first=Math.max(0,offset);
                System.arraycopy(frame,first-offset,result,first,Math.min(length,offset+FRAME)-first);
            }
        }catch(Exception | LinkageError e){throw new IllegalStateException("Opus decode failed",e);}
        return result;
    }
}
