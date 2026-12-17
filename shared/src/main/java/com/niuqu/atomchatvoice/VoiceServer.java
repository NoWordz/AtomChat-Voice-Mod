package com.niuqu.atomchatvoice;
import com.atom.chat.api.LiveChannel;
import com.atom.chat.api.LiveChannel.Peer;
import com.atom.chat.reaction.ReactionWire;
import java.util.*;

public final class VoiceServer implements LiveChannel.Server {
    static final String CHANNEL="atomchatvoice:2";
    private final VoiceRelay relay=new VoiceRelay();
    private final Map<UUID,Peer> peers=new HashMap<>();
    private final Set<UUID> dense=new HashSet<>();
    private final Map<UUID,Long> last=new HashMap<>();
    private final Map<UUID,Map<String,Map<UUID,ReactionWire.Member>>> reactions=new HashMap<>();
    private final Map<UUID,UUID> uploads=new HashMap<>();
    // A client keeps one draft per connection. Re-ack the last completed draft on retry.
    private final Map<UUID, UUID> completed = new HashMap<>();
    private record Stream(UUID clip,int index){}
    private final Map<UUID,Stream> playing=new HashMap<>();
    private long revision, nextSweep;
    public static void install() {
        LiveChannel.server(CHANNEL, new VoiceServer());
        System.getLogger("atomchatvoice").log(System.Logger.Level.INFO, "Voice relay registered");
    }
    public void leave(UUID id){
        completed.remove(id);
        Peer old=peers.remove(id);
        if(old!=null) relay.leave(id,old.connection());
        uploads.remove(id);dense.remove(id);last.remove(id);playing.remove(id);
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
            if(stream.index==0){
                if(now-last.getOrDefault(p.id(),0L)<1200)break;
                last.put(p.id(),now);
            }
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

        if(!peers.containsKey(id))return;
        String[] parts=data.split(" ",3);
        try {
            UUID ticket=null;
            if(parts.length==3 && parts[0].equals("upload")){
                ticket=UUID.fromString(parts[1]);
                data=parts[2];
                parts=data.split(" ",3);
                if(!parts[0].equals("begin") && !ticket.equals(uploads.get(id)))return;
                if(data.equals("cancel")){uploads.remove(id);relay.discard(id);return;}
            }
            if(ticket!=null && parts.length==3 && parts[0].equals("begin")){
                uploads.remove(id);
                relay.discard(id);
                if (ticket.equals(completed.get(id))) { p.send("ack " + ticket); return; }
                if(!relay.begin(id,conn,Codec.string(parts[1]),Integer.parseInt(parts[2]),now))p.send("failed "+ticket);
                else uploads.put(id,ticket);
            }else if(ticket!=null && parts.length==3 && parts[0].equals("part")){
                if(!relay.append(id,conn,Integer.parseInt(parts[1]),Codec.decode(parts[2]),now)){
                    uploads.remove(id);
                    p.send("failed "+ticket);
                }
            }else if(ticket!=null && data.equals("end")){
                uploads.remove(id);
                UUID key=relay.finish(id,conn,now);
                if(key==null){p.send("failed "+ticket);return;}
                String route=relay.route(key);
                if(route.startsWith("private:") && !peers.get(UUID.fromString(route.substring(8))).allowed()){relay.reject(key);p.send("failed "+ticket);return;}
                byte[] bytes=relay.read(key,id,conn,now);
                int samples;
                try { samples=Codec.inspect(bytes); }
                catch(IllegalArgumentException invalid){relay.reject(key);p.send("failed "+ticket);return;}
                byte[] levels=Codec.summary(bytes);
                byte[] legacy=new byte[24];
                for(int i=0;i<levels.length;i++){
                    int bin=i*legacy.length/levels.length;
                    legacy[bin]=(byte)Math.max(legacy[bin],levels[i]);
                }
                completed.put(id, ticket);
                String full=Codec.encode(levels), compact=Codec.encode(legacy);
                for(Peer recipient:peers.values()){
                    if(!relay.allowed(key,recipient.id(),recipient.connection(),now))continue;
                    Peer partner=route.startsWith("private:")?(recipient.id().equals(id)?peers.get(UUID.fromString(route.substring(8))):p):null;
                    String summary=dense.contains(recipient.id())?full:compact;
                    recipient.send("clip "+key+" "+id+" "+Codec.text(p.name())+" "+(partner==null?(route.equals("public")?"public":"team"):partner.id()+":"+Codec.text(partner.name()))+" "+relay.size(key)+" "+summary+" "+Codec.text(p.displayName())+" "+samples);
                }
                p.send("ack "+ticket);
            }else if(ticket!=null){return;}else if(parts.length==3 && parts[0].equals("quote")){
                UUID key=UUID.fromString(parts[1]);String text=Codec.string(parts[2]);
                if(!relay.allowed(key,id,conn,now)||!relay.route(key).startsWith("team:")||text.isBlank()||text.length()>256||text.chars().anyMatch(Character::isISOControl)){p.send("error");return;}
                String payload="quote "+key+" "+id+" "+Codec.text(p.name())+" "+Codec.text(text);
                for(Peer other:peers.values())if(relay.allowed(key,other.id(),other.connection(),now))other.send(payload);
            }else if(parts.length>=2 && (parts[0].equals("play")||parts[0].equals("react"))){
                UUID key=UUID.fromString(parts[1]);
                if (!relay.allowed(key,id,conn,now)) {
                    boolean tagged = parts[0].equals("play") && parts.length == 3 && parts[2].equals("tagged");
                    p.send(tagged ? "unavailable " + key : "error");
                    return;
                }
                if(parts[0].equals("play")){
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
