package com.niuqu.atomchatvoice;
import com.atom.chat.api.LiveChannel;
import com.atom.chat.api.LiveChannel.Peer;
import com.atom.chat.reaction.ReactionWire;
import java.util.*;

public final class VoiceServer implements LiveChannel.Server {
    static final String CHANNEL="atomchatvoice:1";
    private final VoiceRelay relay=new VoiceRelay();
    private final Map<UUID,Peer> peers=new HashMap<>();
    private final Set<UUID> dense=new HashSet<>();
    private final Map<UUID,Long> last=new HashMap<>();
    private final Map<UUID,Map<String,Map<UUID,ReactionWire.Member>>> reactions=new HashMap<>();
    private record Stream(UUID clip,int index){}
    private final Map<UUID,Stream> playing=new HashMap<>();
    private long revision, nextSweep;
    public static void install(){LiveChannel.server(CHANNEL,new VoiceServer());}
    public void leave(UUID id){
        Peer old=peers.remove(id);
        if(old!=null) relay.leave(id,old.connection());
        dense.remove(id);last.remove(id);playing.remove(id);
        if(old!=null)for(Peer other:peers.values())other.send("offline "+id);
        if(peers.isEmpty()) reactions.clear();
    }
    public void tick(Peer p){
        Peer old=peers.get(p.id());
        if(old==null) return;
        if(old.connection()!=p.connection()){leave(p.id());return;}
        if(!Objects.equals(old.team(),p.team())) hello(p);
        long now=System.currentTimeMillis();
        for(int n=0;n<4;n++){
            Stream stream=playing.get(p.id());if(stream==null)break;
            byte[] block=relay.block(stream.clip,p.id(),p.connection(),now,stream.index);
            if(block==null || !p.allowed()){playing.remove(p.id());break;}
            p.send("audio "+stream.clip+" "+stream.index+" "+Codec.encode(block));
            if((stream.index+1)*VoiceRelay.BLOCK>=relay.size(stream.clip))playing.remove(p.id());
            else playing.put(p.id(),new Stream(stream.clip,stream.index+1));
        }
        if(now>=nextSweep){relay.expire(now);reactions.keySet().removeIf(k->!relay.exists(k));nextSweep=now+1000;}
    }
    private void hello(Peer p){
        if(peers.containsKey(p.id()) && peers.get(p.id()).connection()!=p.connection())leave(p.id());
        if(!peers.containsKey(p.id()))for(Peer other:peers.values()){
            other.send("online "+p.id());p.send("online "+other.id());
        }
        peers.put(p.id(),p);relay.join(p.id(),p.connection(),p.team());
        p.send("ready "+p.id()+" "+(p.team()==null?"":Codec.text(p.team())));
    }
    public void receive(Peer p,String data){
        UUID id=p.id(); Object conn=p.connection(); long now=System.currentTimeMillis();
        if(data.equals("hello")){hello(p);return;}
        Peer known=peers.get(id);
        if(known==null || known.connection()!=conn || !p.allowed())return;
        if(!Objects.equals(known.team(),p.team()))hello(p);
        if(data.equals("wave160")){dense.add(id);return;}
        if(data.equals("cancel")){relay.discard(id);return;}
        if(!peers.containsKey(id))return;
        String[] parts=data.split(" ",3);
        try {
            if(parts.length==3 && parts[0].equals("begin")){
                relay.discard(id);
                if(!relay.begin(id,conn,Codec.string(parts[1]),Integer.parseInt(parts[2]),now))p.send("failed");
            }else if(parts.length==3 && parts[0].equals("part")){
                relay.append(id,conn,Integer.parseInt(parts[1]),Codec.decode(parts[2]),now);
            }else if(data.equals("end")){
                UUID key=relay.finish(id,conn,now);
                if(key==null){p.send("failed");return;}
                String route=relay.route(key);
                if(route.startsWith("private:") && !peers.get(UUID.fromString(route.substring(8))).allowed()){p.send("failed");return;}
                byte[] levels=Codec.summary(relay.read(key,id,conn,now));
                byte[] legacy=new byte[24];
                for(int i=0;i<levels.length;i++){
                    int bin=i*legacy.length/levels.length;
                    legacy[bin]=(byte)Math.max(legacy[bin],levels[i]);
                }
                String full=Codec.encode(levels), compact=Codec.encode(legacy);
                for(Peer recipient:peers.values()){
                    if(!relay.allowed(key,recipient.id(),recipient.connection(),now))continue;
                    Peer partner=route.startsWith("private:")?(recipient.id().equals(id)?peers.get(UUID.fromString(route.substring(8))):p):null;
                    String summary=dense.contains(recipient.id())?full:compact;
                    recipient.send("clip "+key+" "+id+" "+Codec.text(p.name())+" "+(partner==null?(route.equals("public")?"public":"team"):partner.id()+":"+Codec.text(partner.name()))+" "+relay.size(key)+" "+summary+" "+Codec.text(p.displayName()));
                }
                p.send("ack");
            }else if(parts.length==3 && parts[0].equals("quote")){
                UUID key=UUID.fromString(parts[1]);String text=Codec.string(parts[2]);
                if(!relay.allowed(key,id,conn,now)||!relay.route(key).startsWith("team:")||text.isBlank()||text.length()>256||text.chars().anyMatch(Character::isISOControl)){p.send("error");return;}
                String payload="quote "+key+" "+id+" "+Codec.text(p.name())+" "+Codec.text(text);
                for(Peer other:peers.values())if(relay.allowed(key,other.id(),other.connection(),now))other.send(payload);
            }else if(parts.length>=2 && (parts[0].equals("play")||parts[0].equals("react"))){
                UUID key=UUID.fromString(parts[1]);
                if(!relay.allowed(key,id,conn,now)){p.send("error");return;}
                if(parts[0].equals("play")){
                    if(now-last.getOrDefault(id,0L)<1200)return;
                    last.put(id,now);
                    playing.put(id,new Stream(key,0));
                }else if(parts.length==3){
                    String emoji=Codec.string(parts[2]);
                    if(!com.atom.chat.reaction.ReactionEmoji.allowed(emoji))return;
                    var map=reactions.computeIfAbsent(key,k->new LinkedHashMap<>());
                    if(!map.containsKey(emoji) && map.size()>=8)return;
                    var members=map.computeIfAbsent(emoji,k->new LinkedHashMap<>());
                    if(members.remove(id)==null && members.size()<12)members.put(id,new ReactionWire.Member(id,p.name()));
                    if(members.isEmpty())map.remove(emoji);
                    var entries=map.entrySet().stream().map(e->new ReactionWire.Entry(e.getKey(),List.copyOf(e.getValue().values()))).toList();
                    String wire="reaction "+Codec.encode(ReactionWire.snapshot(new ReactionWire.Snapshot(key,++revision,entries)));
                    for(Peer other:peers.values())if(relay.allowed(key,other.id(),other.connection(),now))other.send(wire);
                }
            }
        }catch(IllegalArgumentException invalid){p.send("error");}
    }
}
