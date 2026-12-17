package com.niuqu.atomchatvoice;
import com.atom.chat.api.LiveChannel;
import com.atom.chat.api.ui.*;
import com.atom.chat.api.ui.UiContributions.Position;
import io.github.humbleui.skija.*;
import io.github.humbleui.types.Rect;
import java.util.*;
import java.util.function.Consumer;
import java.nio.file.Files;

public final class VoiceClient implements LiveChannel.Client {
    private static final String PREFIX="atomchatvoice.";
    private static final java.nio.file.Path PREF=java.nio.file.Path.of("config","atomchatvoice-no-warning");
    private Consumer<String> transmit;
    private UUID self;
    private boolean confirmed;
    private final Set<UUID> online=new HashSet<>();
    private Bubble playing;
    private boolean allowed(){return self!=null && LiveBody.allowed(self," ");}
    private long helloAt;
    private boolean previouslyAllowed;
    public void tick(){
        boolean enabled=allowed();long now=System.currentTimeMillis();
        if(transmit!=null && (enabled && !previouslyAllowed || now>=helloAt)){
            transmit.accept("hello");helloAt=now+15000;
        }
        previouslyAllowed=enabled;
        if(requested!=null && now>=receiveUntil){
            stopPlayback();
            System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING,"Voice download timed out");
        }
        if(playing!=null && !playing.allowedNow() || requested!=null && !requested.allowedNow())stopPlayback();
        if(editor!=null){if(!allowed())editor.close();else editor.pump();}
    }
    private String team;
    private Editor editor;
    private AudioDevice playback;
    private Bubble requested;
    private long receiveUntil;
    private byte[] audio;
    private int received;
    private Object connection;
    public static void install(){
        var client=new VoiceClient();
        NavigationUi.registerPanel(SETTINGS, 86, MicrophoneSettingsPage::new);
        LiveChannel.client(VoiceServer.CHANNEL,client);
        System.getLogger("atomchatvoice").log(System.Logger.Level.INFO, "Voice client ready: standalone microphone panel registered");
        UiContributions.whenGraphicsReady("atomchatvoice:icons",client::buttons);
    }
    private static final String SETTINGS="atomchatvoice:settings";
    private void buttons(){
        Path mic=Path.makeFromSVGString("M9 5a3 3 0 0 1 6 0v6a3 3 0 0 1-6 0z M5 10v1a7 7 0 0 0 14 0v-1 M12 18v4 M8 22h8");
        ComposerUi.buttons().add("atomchatvoice:mic",new ComposerUi.Button(mic,c->press(c,false),ComposerUi.ButtonShape.SQUARE).besideSend(()->editor!=null),Position.before(ComposerUi.SEND_BUTTON));
        ComposerUi.menu().add("atomchatvoice:team",new ComposerUi.MenuItem(PREFIX+"team",mic,c->press(c,true)),Position.last());
    }
    public void connected(Consumer<String> send){disconnected();connection=new Object();transmit=send;helloAt=System.currentTimeMillis()+15000;previouslyAllowed=true;send.accept("hello");}
    public void disconnected(){
        if(editor!=null)editor.close();
        online.clear();stopPlayback();self=null;team=null;connection=null;transmit=null;
    }
    private void stopPlayback(){if(playback!=null)playback.close();playing=null;playback=null;requested=null;audio=null;received=0;}
    private void press(ComposerUi.Context c,boolean group){
        if(editor!=null){if(editor.draft.previewReady()){stopPlayback();editor.draft.listen();}else editor.draft.stop();return;}
        String route=group?(team==null?null:"team:"+team):c.destination();
        if(!allowed() || route==null || route.startsWith("private:") && !online.contains(UUID.fromString(route.substring(8))) || group && !"public".equals(c.destination())){c.notice(PREFIX+"offline");return;}
        String selected = MicrophoneSelection.selected();
        if (!MicrophoneSelection.DEFAULT.equals(selected) && MicrophoneSelection.resolve(selected, MicrophoneSelection.devices()).isEmpty()) {
            c.notice(PREFIX+"device.unavailable");
            return;
        }
        if(!AudioDevice.available()){c.notice(PREFIX+"missing");return;}
        stopPlayback();
        Editor e=new Editor(route,c,selected);editor=e;c.start(e);
        var permission=e.draft.request(route,true);
        Consumer<Boolean> confirm=remember->{
            if(editor!=e || !e.draft.confirm(permission,route))return;
            confirmed=true;
            if(remember)try{Files.createDirectories(PREF.getParent());Files.writeString(PREF,"1");}
            catch(java.io.IOException error){System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING,"Cannot save preference",error);}
        };
        if(confirmed || Files.isRegularFile(PREF))confirm.accept(false);
        else c.warn(PREFIX+"title",PREFIX+"warning",PREFIX+"remember",PREFIX+"confirm",confirm);
    }
    private final class Editor implements ChatEditor {
        final VoiceDraft draft; final String route;
        final ComposerUi.Context context;
        UUID ticket;
        void upload(String command){transmit.accept("upload "+ticket+" "+command);}
        List<byte[]> parts;int index;long deadline;byte[] preview; final byte[] values=new byte[LiveWave.CAPACITY];
        Editor(String route, ComposerUi.Context context, String selected) {
            this.route = route;
            this.context = context;
            draft = new VoiceDraft(error -> new AudioDevice(error, selected));
        }
        public void draw(Host host,Canvas canvas,Area area){
            float offsetBars=preview==null?draft.waveform(values,System.nanoTime()):0;
            if(draft.previewReady() && preview==null)preview=Codec.summary(draft.packet());
            float offset=route.startsWith("team:")?area.height():0;
            if(offset>0)groupIcon(canvas,area.x(),area.y(),offset,host.accent());
            int samples=draft.samples(),seconds=samples/Recording.RATE;
            AudioDevice out=draft.output();
            boolean live=out!=null && out.playingClip();
            int placeholder=com.atom.chat.config.AtomChatConfig.get().textSecondaryColor;
            VoiceWave.draw(canvas,area.x()+offset,area.y(),area.width()-offset,area.height(),placeholder,preview==null?values:preview,offsetBars,
                seconds==60?"01:00":(seconds<10?"00:0":"00:")+seconds,preview==null,live && !out.paused(),live?out.fraction(samples):-1);
        }
        public void key(Host h,int key,int scan,int mods){if(key==256)close();}
        public void character(Host h,int cp,int mods){}
        public void pointer(Host h,Phase phase,float x,float y){if(phase==Phase.DOWN && draft.previewReady()){stopPlayback();draft.listen();}}
        public boolean finished(){return draft.idle();}
        public void close(){if(parts!=null && transmit!=null)upload("cancel");parts=null;
            if(draft.failure()!=null)context.notice(PREFIX+"missing");draft.close();if(editor==this)editor=null;}
        public void send(){
            if(editor!=this || !allowed() || parts!=null || !draft.previewReady())return;
            byte[] packed=draft.packet();
            parts=VoiceRelay.split(packed);index=0;deadline=System.currentTimeMillis()+35000;
            if (ticket == null) ticket = UUID.randomUUID();
            upload("begin "+Codec.text(route)+" "+packed.length);
        }
        void failed(){parts=null;context.notice(PREFIX+"failed");}
        void pump(){
            if(parts==null)return;
            if(System.currentTimeMillis()>deadline){failed();return;}
            for(int n=0;n<4 && parts!=null && index<parts.size();n++){
                String data=Codec.encode(parts.get(index));upload("part "+(index++)+" "+data);
            }
            if(parts!=null && index==parts.size()){index++;upload("end");}
        }
    }
    static void groupIcon(Canvas c,float x,float y,float h,int color){
        try(Paint p=new Paint().setColor(color).setAntiAlias(true)){
            for(float dx:new float[]{.26f,.62f}){
                c.drawCircle(x+dx*h,y+h*.35f,h*.13f,p);
                c.drawRect(Rect.makeXYWH(x+(dx-.16f)*h,y+.52f*h,.32f*h,.23f*h),p);
            }
        }
    }
    private final class Bubble implements LiveBody {
        final UUID id;final int length,bytes;final byte[] levels;final Object origin=connection;
        final String group;final UUID author;final String name;
        Bubble(UUID id,int length,int bytes,byte[] levels,UUID author,String name,boolean scoped){
            this.author=author;this.name=name;group=scoped?team:null;this.id=id;this.length=length;this.bytes=bytes;this.levels=levels;}
        public boolean scoped(){return group!=null;}
        public boolean customDraw(){return length>0;}
        boolean allowedNow(){return origin==connection && LiveBody.allowed(author,name) && (!scoped() || group.equals(team));}
        public boolean reply(String text){
            if(!allowedNow() || text.length()>256 || text.chars().anyMatch(Character::isISOControl))return false;
            transmit.accept("quote "+id+" "+Codec.text(text));return true;
        }
        public String bannerLabel(){return customDraw()?LiveBody.translate(PREFIX + "summary"):null;}
        public void drawBanner(Canvas canvas,float x,float y,float w,float h,int color){
            VoiceWave.banner(canvas,x,y,w,h,color,levels,duration(length));
        }
        public float width(float h){return h*(4+11*(float)Math.sqrt(length/(double)Recording.LIMIT));}
        public void draw(Canvas canvas,float x,float y,float w,float h,int color){
            if(scoped()){float icon=Math.min(w/3,h);groupIcon(canvas,x,y,icon,color);x+=icon;w-=icon;}
            boolean live=playing==this && playback!=null && playback.playingClip();
            VoiceWave.draw(canvas,x,y,w,h,color,levels,0,duration(length),false,
                live && !playback.paused(),live?playback.fraction(length):-1);
        }
        public void activate(){if(!allowedNow() || length==0 || editor!=null && !editor.draft.previewReady())return;
            if (requested == this) return;
            if(playing==this && playback!=null && playback.playingClip()){playback.toggle();return;}
            if(editor!=null)editor.draft.stopListening();
            stopPlayback();requested=this;receiveUntil=System.currentTimeMillis()+15000;audio=new byte[bytes];transmit.accept("play "+id+" tagged");}
        public void react(String emoji){if(allowedNow())transmit.accept("react "+id+" "+Codec.text(emoji));}
    }
    private static String duration(int samples) {
        return (samples + Recording.RATE - 1) / Recording.RATE + "\u2033";
    }

    static String summary(int samples) {
        return LiveBody.translate(PREFIX + "summary") + " " + duration(samples);
    }

    public void receive(String data){
        String[] a=data.split(" ",-1);
        try{
            if(a.length==2 && a[0].equals("online"))online.add(UUID.fromString(a[1]));
            else if(a.length==2 && a[0].equals("offline"))online.remove(UUID.fromString(a[1]));
            else if(editor!=null && editor.ticket!=null && data.equals("ack "+editor.ticket)){editor.parts=null;editor.close();}
            else if(editor!=null && editor.parts!=null && data.equals("failed "+editor.ticket))editor.failed();
            else if(a.length==5 && a[0].equals("quote") && team!=null){
                UUID key=UUID.fromString(a[1]),author=UUID.fromString(a[2]);String name=Codec.string(a[3]);
                if(LiveBody.allowed(author,name))new Bubble(key,0,0,null,author,name,true).publish(key,author,name,self.equals(author),null,null,"[Team] ↪ ♫ "+Codec.string(a[4]));
            }else if(a.length==3 && a[0].equals("ready")){
                transmit.accept("wave160");
                String previous=team;self=UUID.fromString(a[1]);team=a[2].isEmpty()?null:Codec.string(a[2]);
                if (!Objects.equals(previous, team) && (playing != null && !playing.allowedNow()
                        || requested != null && !requested.allowedNow())) stopPlayback();
                if(editor!=null && editor.route.startsWith("team:") && !editor.route.equals("team:"+team))editor.close();
            }else if(a.length==9 && a[0].equals("clip") && self!=null){
                UUID id=UUID.fromString(a[1]),author=UUID.fromString(a[2]);
                String name=Codec.string(a[3]);int bytes=Integer.parseInt(a[5]),count=Integer.parseInt(a[8]);byte[] levels=Codec.decode(a[6]);
                if(!LiveBody.allowed(author,name) || a[4].equals("team") && team==null || !Codec.fits(count,bytes) || (levels.length!=24 && levels.length!=Codec.BINS) || name.length()>64)return;
                for(byte level:levels)if(level<0)return;
                UUID partner=null;String partnerName=null;
                if(!a[4].equals("public") && !a[4].equals("team")){
                    String[] ref=a[4].split(":",2);if(ref.length!=2)return;
                    partner=UUID.fromString(ref[0]);partnerName=Codec.string(ref[1]);
                }
                boolean group = a[4].equals("team");
                String sender = (group ? "[Team] " : "") + Codec.string(a[7]);
                new Bubble(id,count,bytes,levels,author,name,group).publish(id,author,sender,self.equals(author),
                        partner,partnerName,summary(count));
            }else if(a.length==4 && a[0].equals("audio") && requested!=null && requested.id.toString().equals(a[1])){
                byte[] block=Codec.decode(a[3]);
                if(Integer.parseInt(a[2])!=received/VoiceRelay.BLOCK || block.length!=Math.min(VoiceRelay.BLOCK,audio.length-received)){stopPlayback();return;}
                System.arraycopy(block,0,audio,received,block.length);received+=block.length;
                if(received==audio.length){Bubble source=requested;byte[] packet=audio;stopPlayback();if(!source.allowedNow())return;playing=source;playback=new AudioDevice(e->System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING,"Playback failed",e));playback.playPacket(packet,source.length);}
            }else if(a.length==2 && a[0].equals("reaction"))com.atom.chat.reaction.ReactionClient.accept(Codec.decode(a[1]));
            else if (requested != null && data.equals("unavailable " + requested.id)) {
                stopPlayback();
                System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING, "Voice clip unavailable");
            }
            else if(data.equals("error")){System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING,"Voice request unavailable");}
        }catch(IllegalArgumentException invalid){System.getLogger("atomchatvoice").log(System.Logger.Level.WARNING,"Invalid voice reply",invalid);}
    }
}
