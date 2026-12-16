package com.niuqu.atomchatvoice;

import java.util.*;

/** Server thread only. Bound compressed bytes independently of PCM duration. Never retain a player object after disconnect. */
final class VoiceRelay {
    static final int BLOCK=4800;
    private static final int MAX_BYTES=32*1024*1024;
    private record Peer(Object connection, String team) {}
    private record Clip(UUID author, String route, Set<UUID> recipients, byte[] bytes, long until) {}
    private static final class Upload {
        final Clip clip;
        int used;
        Upload(Clip clip) { this.clip=clip; }
    }
    private final Map<UUID,Peer> peers=new HashMap<>();
    private final Map<UUID,Upload> pending=new HashMap<>();
    private final Map<UUID,Clip> clips=new LinkedHashMap<>();
    private int allocated;

    static List<byte[]> split(byte[] data) {
        if(data.length<1 || data.length>Codec.MAX_BYTES) throw new IllegalArgumentException();
        var parts=new ArrayList<byte[]>();
        for(int start=0;start<data.length;start+=BLOCK)
            parts.add(Arrays.copyOfRange(data,start,Math.min(start+BLOCK,data.length)));
        return parts;
    }
    private boolean connected(UUID id,Object connection) {
        Peer p=peers.get(id);
        return p!=null && p.connection==connection;
    }
    void join(UUID id,Object connection,String team) {
        Objects.requireNonNull(connection);
        Peer old=peers.get(id);
        if(old!=null && old.connection!=connection) leave(id,old.connection);
        else if(old!=null && !Objects.equals(team,old.team)) revoke(id,true);
        peers.put(id,new Peer(connection,team));
    }
    void leave(UUID id,Object connection) {
        if(!connected(id,connection)) return;
        peers.remove(id);
        revoke(id,false);
    }
    private void revoke(UUID id,boolean teamOnly) {
        for(var upload:pending.values()) removeRecipient(upload.clip,id,teamOnly);
        for(var clip:clips.values()) removeRecipient(clip,id,teamOnly);
        var own=pending.get(id);
        if(own!=null && !own.clip.recipients.contains(id)) discard(id);
        expire(Long.MIN_VALUE);
    }
    private static void removeRecipient(Clip clip,UUID id,boolean teamOnly) {
        if(!teamOnly || clip.route.startsWith("team:")) clip.recipients.remove(id);
    }
    void discard(UUID id) {
        Upload old=pending.remove(id);
        if(old!=null) allocated-=old.clip.bytes.length;
    }
    void expire(long now) {
        pending.values().removeIf(u->expired(u.clip,now));
        clips.values().removeIf(c->expired(c,now));
    }
    private boolean expired(Clip clip,long now) {
        if(now<clip.until && !clip.recipients.isEmpty()) return false;
        allocated-=clip.bytes.length;
        return true;
    }
    boolean begin(UUID id,Object connection,String route,int size,long now) {
        if(!connected(id,connection) || size<1 || size>Codec.MAX_BYTES || route==null) return false;
        expire(now);
        if(pending.containsKey(id) || allocated+size>MAX_BYTES || clips.size()>=512) return false;
        Set<UUID> audience=new HashSet<>();
        if(route.equals("public")) audience.addAll(peers.keySet());
        else if(route.startsWith("private:")) {
            UUID other;
            try { other=UUID.fromString(route.substring(8)); }
            catch(IllegalArgumentException invalid) { return false; }
            if(!peers.containsKey(other) || other.equals(id)) return false;
            audience.add(id); audience.add(other);
        } else if(route.startsWith("team:") && route.length()>5) {
            String team=route.substring(5);
            if(!team.equals(peers.get(id).team)) return false;
            peers.forEach((key,p)->{ if(team.equals(p.team)) audience.add(key); });
        } else return false;
        pending.put(id,new Upload(new Clip(id,route,audience,new byte[size],now+30000)));
        allocated+=size;
        return true;
    }
    boolean append(UUID id,Object connection,int index,byte[] bytes,long now) {
        if(!connected(id,connection)) return false;
        Upload upload=pending.get(id);
        if(upload==null) return false;
        int left=upload.clip.bytes.length-upload.used;
        if(now>=upload.clip.until || left<=0 || index!=upload.used/BLOCK || bytes==null || bytes.length!=Math.min(BLOCK,left)) {
            discard(id); return false;
        }
        System.arraycopy(bytes,0,upload.clip.bytes,upload.used,bytes.length);
        upload.used+=bytes.length;
        return true;
    }
    UUID finish(UUID id,Object connection,long now) {
        if(!connected(id,connection)) return null;
        Upload upload=pending.get(id);
        if(upload==null) return null;
        Clip c=upload.clip;
        if(upload.used!=c.bytes.length || now>=c.until || !c.recipients.contains(id)
                || (c.route.startsWith("private:") && c.recipients.size()!=2) || clips.size()>=512) {
            discard(id); return null;
        }
        pending.remove(id);
        UUID key=UUID.randomUUID();
        clips.put(key,new Clip(id,c.route,c.recipients,c.bytes,now+600000));
        return key;
    }
    void reject(UUID key){allocated-=clips.remove(key).bytes.length;}
    UUID author(UUID key){return clips.get(key).author;}
    byte[] block(UUID key,UUID id,Object connection,long now,int index){
        if(!allowed(key,id,connection,now))return null;
        byte[] bytes=clips.get(key).bytes;
        return Arrays.copyOfRange(bytes,index*BLOCK,Math.min(bytes.length,(index+1)*BLOCK));
    }
    boolean exists(UUID key){return clips.containsKey(key);}
    String route(UUID key){return clips.get(key).route;}
    int size(UUID key){return clips.get(key).bytes.length;}
    boolean allowed(UUID key,UUID id,Object conn,long now){
        Clip c=clips.get(key);
        return c!=null && now<c.until && connected(id,conn) && c.recipients.contains(id);
    }
    byte[] read(UUID key,UUID id,Object connection,long now) {
        Clip c=clips.get(key);
        return c!=null && now<c.until && connected(id,connection) && c.recipients.contains(id) ? c.bytes.clone():null;
    }
}
