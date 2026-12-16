package com.niuqu.atomchatvoice;

import io.github.humbleui.skija.*;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;

public class WavePixelsTest {
    public static void main(String[] args) throws Exception {
        LiveWave wave=new LiveWave();
        byte[] bars=new byte[LiveWave.CAPACITY];
        byte[] playback=new byte[Codec.BINS];
        Arrays.fill(playback,(byte)127);
        for(int i=0;i<40;i++)wave.push(i==20?127:0,i*32_000_000L);
        try(Surface surface=Surface.makeRasterN32Premul(400,400)){
            Canvas c=surface.getCanvas();
            c.clear(0xff000000);
            for(int f=0;f<5;f++){
                float offset=wave.read(bars,39*32_000_000L+f*8_000_000L);
                VoiceWave.draw(c,0,f*40,400,40,-1,bars,offset,"00:01",true,false,-1);
                VoiceWave.draw(c,0,200+f*40,400,40,-1,playback,0,"6″",false,true,.494f+f*.003f);
            }
            try(Image image=surface.makeImageSnapshot(); Data data=image.encodeToData()){
                byte[] bytes=data.getBytes();
                java.nio.file.Files.write(java.nio.file.Path.of("build/voice-motion.png"),bytes);
                var pixels=ImageIO.read(new ByteArrayInputStream(bytes));
                double previous=400;
                int brightness=0;
                for(int f=0;f<5;f++){
                    double mass=0,weighted=0;
                    int sum=0;
                    for(int x=40;x<320;x++){
                        int v=pixels.getRGB(x,10+40*f)&255;
                        mass+=v; weighted+=x*v;
                        sum+=pixels.getRGB(x,210+40*f)&255;
                    }
                    double center=weighted/mass;
                    System.out.printf("x=%.2f fill=%d%n",center,sum);
                    assert mass>0 && center<previous && (f==0 || previous-center<1.3);
                    assert sum>brightness;
                    previous=center; brightness=sum;
                }
            }
        }
    }
}
