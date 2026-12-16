package com.niuqu.atomchatvoice;
import java.util.*;
import com.atom.chat.api.LiveChannel.Peer;
public class PacketTest {
    public static void main(String[] args){
        if(!PacketTest.class.desiredAssertionStatus())throw new AssertionError();
        for(String scope:List.of("public","private","team")){
            var server=new VoiceServer();
            UUID ticket=UUID.randomUUID();
            var x=new ArrayList<String>();var y=new ArrayList<String>();var z=new ArrayList<String>();
            var a=new Peer(UUID.randomUUID(),"Alice","red",new Object(),x::add);
            var b=new Peer(UUID.randomUUID(),"Bob","red",new Object(),y::add);
            var c=new Peer(UUID.randomUUID(),"Carol","blue",new Object(),z::add);
            for(Peer p:List.of(a,b,c))server.receive(p,"hello");
            server.receive(b,"wave160");
            x.clear();y.clear();z.clear();
            String route=switch(scope){case "private"->"private:"+b.id();case "team"->"team:red";default->"public";};
            short[] pcm=new short[Recording.LIMIT];
            for(int i=0;i<pcm.length;i++)pcm[i]=(short)(12000*Math.sin(2*Math.PI*i*440/Recording.RATE));
            byte[] original=Codec.pack(pcm);
            assert original.length < 480000;
            server.receive(a,"upload "+ticket+" begin "+Codec.text(route)+" "+original.length);
            server.receive(a,"upload "+UUID.randomUUID()+" cancel");
            int index=0;
            for(byte[] part:VoiceRelay.split(original))server.receive(a,"upload "+ticket+" part "+index+++" "+Codec.encode(part));
            server.receive(a,"upload "+ticket+" end");
            assert Codec.decode(x.get(0).split(" ")[6]).length==24;
            assert Codec.decode(y.get(0).split(" ")[6]).length==160;
            assert x.size()==2 && x.get(1).equals("ack "+ticket) && y.size()==1 && z.size()==(scope.equals("public")?1:0);
            String key=y.get(0).split(" ")[1];
            server.receive(b,"play "+key);
            assert y.size()==1;for(int t=0;t<50;t++)server.tick(b);
            var restored=new java.io.ByteArrayOutputStream();
            for(String line:y.subList(1,y.size()))restored.writeBytes(Codec.decode(line.split(" ")[3]));
            assert Arrays.equals(original,restored.toByteArray());
            assert Math.abs(new Spectrum(Codec.unpack(original),pcm.length).peakHz-440)<16;
            if(!scope.equals("public")){
                server.receive(c,"play "+key);assert z.get(z.size()-1).equals("error");
                server.receive(c,"react "+key+" "+Codec.text("👍"));assert z.get(z.size()-1).equals("error") && x.size()==2;
            }
            server.receive(b,"react "+key+" "+Codec.text("👍"));assert x.get(x.size()-1).startsWith("reaction ");
            if(scope.equals("team")){
                int old=z.size();server.receive(b,"quote "+key+" "+Codec.text("test"));assert x.get(x.size()-1).startsWith("quote ") && z.size()==old;
                server.receive(a,"play "+key);server.tick(a);assert x.get(x.size()-1).startsWith("audio ");
                int before=x.size();server.tick(new Peer(a.id(),"Alice","blue",a.connection(),x::add));assert x.size()==before+1 && x.get(x.size()-1).startsWith("ready ");
            }
            server.leave(b.id());var again=new Peer(b.id(),"Bob","red",new Object(),y::add);
            server.receive(again,"hello");server.receive(again,"play "+key);assert y.get(y.size()-1).equals("error");
            System.out.println(scope+" PASS "+restored.size());
        }
    }
}