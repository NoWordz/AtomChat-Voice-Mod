package com.niuqu.atomchatvoice;
import java.util.*;
public class VoiceRelayTest {
    public static void main(String[] args) {
        if (!VoiceRelayTest.class.desiredAssertionStatus()) throw new AssertionError();
        var relay = new VoiceRelay();
        UUID a=UUID.randomUUID(), b=UUID.randomUUID(), c=UUID.randomUUID();
        Object alice=new Object(), bob=new Object(), eve=new Object();
        relay.join(a,alice,"red"); relay.join(b,bob,"red"); relay.join(c,eve,"blue");
        byte[] data=new byte[Codec.MAX_BYTES]; new Random(4).nextBytes(data);
        for (String route:List.of("public","private:"+b,"team:red")) {
            var chunks=VoiceRelay.split(data);
            assert relay.begin(a,alice,route,data.length,0);
            for(int i=0;i<chunks.size();i++) assert relay.append(a,alice,i,chunks.get(i),100);
            var clip=relay.finish(a,alice,110);
            assert clip!=null && relay.read(clip,b,bob,120)!=null;
            assert Arrays.equals(data,relay.read(clip,a,alice,120));
            assert (relay.read(clip,c,eve,120)!=null)==route.equals("public");
            if(route.startsWith("team")) {
                relay.join(b,bob,"blue"); assert relay.read(clip,b,bob,150)==null;
                relay.join(b,bob,"red"); assert relay.read(clip,b,bob,160)==null;
            }
            relay.leave(b,bob); bob=new Object(); relay.join(b,bob,"red");
            assert relay.read(clip,b,bob,170)==null;
            relay.expire(1000000); assert relay.read(clip,a,alice,1000000)==null;
        }
        assert !relay.begin(a,alice,"private:unknown",20,0);
        assert !relay.begin(a,alice,"team:blue",20,0);
        assert !relay.begin(a,alice,"public",Codec.MAX_BYTES+1,0);
        assert relay.begin(a,alice,"public",20,0);
        assert !relay.append(a,alice,1,new byte[20],10);
        assert relay.finish(a,alice,20)==null;
        assert relay.begin(a,alice,"private:"+b,20,0);
        relay.leave(b,bob); relay.join(b,new Object(),"red");
        assert relay.append(a,alice,0,new byte[20],10);
        assert relay.finish(a,alice,20)==null;
        System.out.println("VoiceRelay PASS");
    }
}
