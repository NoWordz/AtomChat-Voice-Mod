package com.niuqu.atomchatvoice;

import javax.sound.sampled.SourceDataLine;
import java.lang.reflect.Proxy;
import java.util.concurrent.*;
import java.util.Arrays;

public class PlaybackTest {
    public static void main(String[] args) throws Exception {
        var decoding=new CountDownLatch(1);
        var cancelled=new CountDownLatch(1);
        var device=new AudioDevice(e->{throw new AssertionError(e);});
        device.playSource(()->{
            decoding.countDown();
            try{Thread.sleep(5000);}catch(InterruptedException e){cancelled.countDown();}
            return new short[1];
        });
        assert decoding.await(2,TimeUnit.SECONDS);
        device.close();
        assert cancelled.await(2,TimeUnit.SECONDS);
        assert Compatibility.available();
        VoiceServer.install();
        AudioDevice d=new AudioDevice(e->{throw new AssertionError(e);});
        var clip=AudioDevice.class.getDeclaredField("clip");
        clip.setAccessible(true);
        clip.setBoolean(d,true);
        var paused=new CountDownLatch(1);
        var sink=new java.io.ByteArrayOutputStream();
        byte[] source={1,2,3,4,5,6,7,8};
        var line=(SourceDataLine)Proxy.newProxyInstance(PlaybackTest.class.getClassLoader(),
            new Class<?>[]{SourceDataLine.class},(proxy,method,params)->{
                if(method.getName().equals("drain"))return null;
                if(!method.getName().equals("write"))throw new AssertionError(method);
                assert !d.paused();
                sink.write((byte[])params[0],(int)params[1],2);
                if(sink.size()==2){d.toggle();paused.countDown();}
                return 2;
            });
        var task=new FutureTask<Void>(()->{d.writeAll(line,source);return null;});
        var thread=new Thread(task);thread.setDaemon(true);thread.start();
        assert paused.await(2,TimeUnit.SECONDS);
        assert d.paused() && !task.isDone() && sink.size()==2;
        d.toggle();task.get(2,TimeUnit.SECONDS);
        assert Arrays.equals(sink.toByteArray(),source);
        d.close();
        short[] pcm=new short[16000];
        for(int i=0;i<pcm.length;i++)pcm[i]=(short)(Math.sin(i*.17)*(i<2400?120:i<4000?0:9000));
        byte[] levels=Codec.summary(Codec.pack(pcm));
        assert levels[4]>0 && levels[30]==0 && levels[4]<levels[56];
        System.out.println("PASS partial writes, pause/resume, server registration, quiet speech");
    }
}
