package com.niuqu.atomchatvoice;

import java.util.*;
import com.atom.chat.api.LiveChannel.Peer;

public class VoiceProtocolTest {
    public static void main(String[] args) throws Exception {
        assert AudioDevice.FORMAT.getSampleRate()==48000;
        for(int n:new int[]{1,479,480,648,649,960,961,48013}){
            short[] data=new short[n];
            for(int i=0;i<n;i++)data[i]=(short)(9000*Math.sin(i*.13));
            VoiceAudio.clean(data);
            byte[] encoded=Codec.pack(data);
            assert Codec.inspect(encoded)==n && Codec.unpack(encoded).length==n;
        }
        var server=new VoiceServer();
        UUID ticket=UUID.randomUUID();
        var replies=new ArrayList<String>();
        var peer=new Peer(UUID.randomUUID(),"Alice",null,new Object(),replies::add);
        server.receive(peer,"hello");
        byte[] good=Codec.pack(new short[960]);
        for(int index:new int[]{0,4,Codec.HEADER,Codec.HEADER+1,-1,-2}){
            byte[] bad=Arrays.copyOf(good,good.length+(index==-1?-1:index==-2?1:0));
            if(index>=0)bad[index]=(byte)255;
            replies.clear();
            server.receive(peer,"upload "+ticket+" begin "+Codec.text("public")+" "+bad.length);
            server.receive(peer,"upload "+ticket+" part 0 "+Codec.encode(bad));
            server.receive(peer,"upload "+ticket+" end");
            assert replies.equals(List.of("failed "+ticket)):replies;
        }
        for(int i=0;i<2;i++){
            replies.clear();
            ticket=UUID.randomUUID();
            server.receive(peer,"upload "+ticket+" begin "+Codec.text("public")+" "+good.length);
            server.receive(peer,"upload "+ticket+" part 0 "+Codec.encode(good));
            server.receive(peer,"upload "+ticket+" end");
            String key=replies.get(0).split(" ")[1];
            server.receive(peer,"play "+key);
            server.tick(peer);
            if(i==0){
                assert replies.get(2).startsWith("audio "+key+" 0 ");
            }else{
                assert replies.size()==2;
                Thread.sleep(1250);
                server.tick(peer);
                assert replies.get(2).startsWith("audio "+key+" 0 ");
            }
        }
        replies.clear();
        server.receive(peer,"upload "+ticket+" begin "+Codec.text("public")+" "+good.length);
        server.receive(peer,"upload "+ticket+" part 0 "+Codec.encode(good));
        server.receive(peer,"upload "+ticket+" end");
        assert replies.equals(List.of("ack " + ticket)) : replies;
        VoiceClient client=new VoiceClient();
        replies.clear();
        server.receive(peer, "play " + ticket + " tagged");
        assert replies.equals(List.of("unavailable " + ticket)) : replies;
        var pending = VoiceClient.class.getDeclaredField("requested");
        pending.setAccessible(true);
        var makeBubble = pending.getType().getDeclaredConstructors()[0];
        makeBubble.setAccessible(true);
        var bubble = makeBubble.newInstance(client, ticket, 960, good.length, new byte[24], peer.id(), "Alice", false);
        pending.set(client, bubble);
        client.receive("unavailable " + UUID.randomUUID());
        client.receive("error");
        assert pending.get(client) == bubble;
        client.receive(replies.get(0));
        assert pending.get(client) == null;
        var editor=VoiceClient.class.getDeclaredField("editor");
        editor.setAccessible(true);
        var ctor=editor.getType().getDeclaredConstructors()[0];
        ctor.setAccessible(true);
        Object current=ctor.newInstance(client,"public",null,"default");
        editor.set(client,current);
        for(var field:Map.of("parts",List.of(good),"index",2,"ticket",ticket).entrySet()){
            var f=current.getClass().getDeclaredField(field.getKey());
            f.setAccessible(true);
            f.set(current,field.getValue());
        }
        client.receive("ack "+UUID.randomUUID());
        client.receive("failed "+UUID.randomUUID());
        assert editor.get(client)==current;
        client.receive("ack "+ticket);
        assert editor.get(client)==null;
        var fake=new VoiceDraftTest.Fake();
        var draft=new VoiceDraft(e->fake);
        assert draft.confirm(draft.request("public",true),"public");
        fake.input.append(new short[Recording.RATE],Recording.RATE);
        draft.stop();
        draft.changedTo("private:alice");
        assert draft.idle() && draft.packet()==null && draft.send("private:alice")==null;
        System.out.println("PASS short clips, invalid uploads and cancellation");
    }
}
