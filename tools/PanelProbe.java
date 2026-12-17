import java.lang.instrument.Instrumentation;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.IntPredicate;

/** Test JVM only. Observe loaded classes without rewriting the game or mods. */
public final class PanelProbe {
    public static void premain(String args, Instrumentation runtime) {
        Thread probe = new Thread(() -> {
            try {
                while (!Files.exists(Path.of(args))) Thread.sleep(200);
                Thread.sleep(3000);
                var classes = Arrays.asList(runtime.getAllLoadedClasses());
                Class<?> game = classes.stream().filter(c -> Set.of("net.minecraft.client.Minecraft",
                        "net.minecraft.class_310").contains(c.getName())).findFirst().orElseThrow();
                Class<?> nav = classes.stream().filter(c -> c.getName().equals("com.atom.chat.api.ui.NavigationUi"))
                        .findFirst().orElseThrow();
                Method singleton = Arrays.stream(game.getMethods()).filter(m -> Modifier.isStatic(m.getModifiers())
                        && m.getReturnType() == game && m.getParameterCount() == 0).findFirst().orElseThrow();
                Executor client = (Executor) singleton.invoke(null);
                client.execute(() -> {
                    try { check(client, nav); }
                    catch (Throwable failure) { fail(failure); }
                });
            } catch (Throwable failure) { fail(failure); }
        }, "Voice panel test");
        probe.setDaemon(true);
        probe.start();
    }

    static void fail(Throwable failure) {
        failure.printStackTrace();
        System.out.println("PANEL_TEST_FAILED");
    }

    static void check(Executor client, Class<?> nav) throws Exception {
        var poll = nav.getMethod("pollShortcut", IntPredicate.class, boolean.class);
        var ac = Class.forName("com.atom.chat.AtomChatClient", true, nav.getClassLoader());
        var openKey = ac.getField("OPEN_ATOMCHAT_KEY").get(null);
        Class<?> mapping = openKey.getClass();
        Object voice = null;
        for (var field : client.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            for (var keys : field.getType().getFields()) {
                if (keys.getType().getComponentType() != mapping) continue;
                for (Object item : (Object[]) keys.get(field.get(client))) {
                    if (item == null) continue;
                    for (var label : mapping.getMethods()) {
                        if (label.getParameterCount() == 0 && label.getReturnType() == String.class
                                && !Modifier.isStatic(label.getModifiers()) && "key.atomchatvoice.settings".equals(label.invoke(item))) {
                            if (voice != null && voice != item) throw new AssertionError("duplicate binding");
                            voice = item;
                        }
                    }
                }
            }
        }
        if (voice == null) throw new AssertionError("Voice missing from Minecraft options");
        var set = Arrays.stream(mapping.getMethods()).filter(m -> Modifier.isStatic(m.getModifiers())
                && m.getParameterCount() == 2 && m.getParameterTypes()[1] == boolean.class
                && m.getReturnType() == void.class).findFirst().orElseThrow();
        var key = set.getParameterTypes()[0];
        var click = Arrays.stream(mapping.getMethods()).filter(m -> Modifier.isStatic(m.getModifiers())
                && Arrays.equals(m.getParameterTypes(), new Class[]{key}) && m.getReturnType() == void.class).findFirst().orElseThrow();
        var getDefault = Arrays.stream(mapping.getMethods()).filter(m -> m.getReturnType() == key &&
                m.getParameterCount() == 0 && !Modifier.isStatic(m.getModifiers()) &&
                !Set.of("getKey", "getBoundKey").contains(m.getName())).findFirst().orElseThrow();
        var bind = Arrays.stream(mapping.getMethods()).filter(m -> !Modifier.isStatic(m.getModifiers())
                && Arrays.equals(m.getParameterTypes(), new Class[]{key}) && m.getReturnType() == void.class).findFirst().orElseThrow();
        var reset = Arrays.stream(mapping.getMethods()).filter(m -> Set.of("resetMapping", "method_1426", "m_90854_").contains(m.getName())
                && m.getParameterCount() == 0).findFirst().orElseThrow();
        var v = getDefault.invoke(voice);
        var y = getDefault.invoke(openKey);
        var unknown = Arrays.stream(key.getDeclaringClass().getFields()).filter(f -> f.getType() == key && Modifier.isStatic(f.getModifiers())).findFirst().orElseThrow().get(null);
        if (!v.toString().equals("key.keyboard.v") || !y.toString().equals("key.keyboard.y")
                || !unknown.toString().equals("key.keyboard.unknown")) throw new AssertionError(v + " " + y + " " + unknown);
        IntPredicate rawV = k -> k == 86;
        if (poll.invoke(null, rawV, true) != null) throw new AssertionError("raw V bypass");
        Object id = null;
        for (var target : new Object[]{v, y, unknown, v}) {
            bind.invoke(openKey, unknown);
            bind.invoke(voice, target);
            reset.invoke(null);
            for (var press : new Object[]{v, y}) {
                set.invoke(null, press, true);
                click.invoke(null, press);
                set.invoke(null, press, false);
                Object result = poll.invoke(null, rawV, true);
                if (press == target) {
                    if (!"atomchatvoice:settings".equals(result)) throw new AssertionError("binding " + target);
                    id = result;
                } else if (result != null) throw new AssertionError("unexpected shortcut " + result);
                if (poll.invoke(null, rawV, true) != null) throw new AssertionError("duplicate press");
            }
        }
        bind.invoke(openKey, y);
        reset.invoke(null);
        System.out.println("KEY_TEST_PASS " + v + " -> " + y + " -> unbound -> " + v);
        if (!"atomchatvoice:settings".equals(id)) throw new AssertionError(id);
        var create = nav.getMethod("createPanel", String.class);
        Object panel = create.invoke(null, id);
        var type = Class.forName("com.atom.chat.AddonPanelScreen", true, nav.getClassLoader());
        var constructor = type.getDeclaredConstructor(create.getReturnType());
        constructor.setAccessible(true);
        Object screen = constructor.newInstance(panel);
        Object owner = client;
        if (Arrays.stream(client.getClass().getMethods()).noneMatch(m ->
                m.getName().equals("setScreen") && m.getParameterCount() == 1)
                && type.getSuperclass().getName().equals("net.minecraft.client.gui.screens.Screen")
                && Arrays.stream(client.getClass().getFields()).anyMatch(f -> f.getName().equals("gui"))) {
            owner = client.getClass().getField("gui").get(client);
        }
        Method open = Arrays.stream(owner.getClass().getMethods()).filter(m ->
                Set.of("setScreen", "method_1507", "m_91152_").contains(m.getName()) && m.getParameterCount() == 1
                && m.getParameterTypes()[0] == type.getSuperclass()).findFirst().orElseThrow();
        open.invoke(owner, screen);
        var updates = type.getDeclaredField("updates");
        updates.setAccessible(true);
        if (((List<?>) updates.get(screen)).size() != 9) throw new AssertionError("screen not initialized");
        var controls = (List<?>) create.getReturnType().getMethod("controls").invoke(panel);
        var gain = Path.of("config/atomchatvoice-input-percent");
        for (int index : new int[]{4, 5, 4}) {
            var button = controls.get(index);
            ((Runnable) button.getClass().getMethod("click").invoke(button)).run();
            if (!Files.readString(gain).equals(index == 5 ? "110" : "100")) throw new AssertionError("gain");
        }
        checkHud(client, nav.getClassLoader());
        System.out.println("PANEL_TEST_PASS " + Thread.currentThread().getName());
    }

    static Object history(Object owner, int depth) throws Exception {
        // ForgeGui inherits the chat component from vanilla Gui.
        for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
            Object found = historyFields(owner, c, depth);
            if (found != null) return found;
        }
        return null;
    }

    static Object historyFields(Object owner, Class<?> c, int depth) throws Exception {
        for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            String type = f.getType().getName();
            if (type.equals("com.atom.chat.render.ChatHudHistory")) {
                f.setAccessible(true);
                return f.get(owner);
            }
            if (depth > 0 && type.startsWith("net.minecraft.") &&
                    (type.contains(".gui.") || type.endsWith("class_329") || type.endsWith("class_338"))) {
                f.setAccessible(true);
                Object child = f.get(owner);
                if (child != null) {
                    Object result = history(child, depth - 1);
                    if (result != null) return result;
                }
            }
        }
        return null;
    }

    static void checkHud(Object client, ClassLoader loader) throws Exception {
        Object hud = Objects.requireNonNull(history(client, 3), "HUD not found");
        Field map = hud.getClass().getDeclaredField("presentations");
        map.setAccessible(true);
        Map<?,?> rows = (Map<?,?>) map.get(hud);
        Class<?> voice = loader.loadClass("com.niuqu.atomchatvoice.VoiceClient");
        Method summary = voice.getDeclaredMethod("summary", int.class);
        summary.setAccessible(true);
        var bubble = loader.loadClass(voice.getName()+"$Bubble").getDeclaredConstructors()[0];
        bubble.setAccessible(true);
        Class<?> live = loader.loadClass("com.atom.chat.api.ui.LiveBody");
        var publish = live.getMethod("publish", UUID.class, UUID.class, String.class, boolean.class,
                UUID.class, String.class, String.class);
        var store = loader.loadClass("com.atom.chat.chat.ChatStore").getMethod("get").invoke(null);
        var snapshot = store.getClass().getMethod("rawSnapshot");
        int before = ((List<?>)snapshot.invoke(store)).size();
        UUID peer = UUID.randomUUID();
        var ref = loader.loadClass("com.atom.chat.chat.PlayerRef");
        Object partner = ref.getMethod("of",UUID.class,String.class).invoke(null,peer,"Alex");
        var messages = loader.loadClass("com.atom.chat.chat.PrivateChatStore").getMethod("rawMessages",ref);
        for (int i=0; i<3; i++) {
            byte[] levels = new byte[i==0 ? 24 : 160];
            for(int k=0;k<levels.length;k++) levels[k]=(byte)(k%80<48?127-k%37:0);
            String label = (String)summary.invoke(null,48001);
            if (!label.equals("[Voice] 2\u2033") && !label.equals("[\u8bed\u97f3] 2\u2033")) throw new AssertionError(label);
            UUID id=UUID.randomUUID(), author=i==2 ? UUID.randomUUID() : peer;
            String name=i==2 ? "Test" : "Alex";
            Object body=bubble.newInstance(voice.getConstructor().newInstance(),id,48001,1200,levels,author,name,false);
            int size=rows.size();
            publish.invoke(body,id,author,name,i==2,i==0?null:peer,i==0?null:"Alex",label);
            if (rows.size()!=size+1 || ((List<?>)snapshot.invoke(store)).size()!=before+1) throw new AssertionError("HUD or public count "+rows.size());
            List<?> priv=(List<?>)messages.invoke(null,partner);
            if (priv.size()!=i) throw new AssertionError("private count");
            Object found=null;
            for (Object row : rows.values()) if (row!=null && row.getClass().getMethod("liveBody").invoke(row)==body) found=row;
            String sender=(String)Objects.requireNonNull(found).getClass().getMethod("getSenderName").invoke(found);
            if (!sender.equals(new String[]{"Alex","\u2190 Alex","Test \u2192 Alex"}[i])) throw new AssertionError(sender);
            if (i!=1) continue;
            Object row=priv.get(0);
            Object rich=row.getClass().getMethod("getContentRich").invoke(row);
            Object font=loader.loadClass("com.atom.chat.font.FontManager").getMethod("font",float.class).invoke(null,16f);
            Method clip=loader.loadClass("com.atom.chat.notification.NotificationBanner").getDeclaredMethod("truncateRich",loader.loadClass("io.github.humbleui.skija.Font"),rich.getClass(),float.class);
            clip.setAccessible(true);
            Method string=rich.getClass().getMethod("getString");
            String narrow=(String)string.invoke(clip.invoke(null,font,rich,36f));
            var loud=render(loader,found,row,rich,font);
            Files.write(Path.of("voice-hud.png"),loud);
            Arrays.fill(levels,(byte)0);
            var quiet=render(loader,found,row,rich,font);
            var a=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(loud));
            var b=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(quiet));
            boolean hudChanged=false, bannerChanged=false, blue=false;
            for(int y=0;y<360;y++) for(int x=0;x<720;x++) {
                int rgb=a.getRGB(x,y);
                if(y>=200 && rgb==0xff3195ef) blue=true;
                if(y>=290 && x>=260 && rgb!=0xff202020) throw new AssertionError("overflow");
                if(rgb==b.getRGB(x,y)) continue;
                if(y<200) hudChanged=true;
                else if(y<290) bannerChanged=true;
            }
            if(!hudChanged || !bannerChanged || !blue) throw new AssertionError("pixels "+hudChanged+" "+bannerChanged+" "+blue);
            System.out.println("VOICE_PIXELS_PASS");
            if (!label.equals(string.invoke(clip.invoke(null,font,rich,1000f))) || !narrow.endsWith("\u2026") || !label.startsWith(narrow.substring(0,narrow.length()-1))) throw new AssertionError(narrow);
        }
        System.out.println("HUD_TEST_PASS public incoming outgoing truncation");
    }

    static byte[] render(ClassLoader l,Object hud,Object row,Object rich,Object font) throws Exception {
        String sk="io.github.humbleui.skija.";
        var surface=l.loadClass(sk+"Surface");
        var canvas=l.loadClass(sk+"Canvas");
        var renderer=l.loadClass("com.atom.chat.render.ChatHudRenderer");
        var viewport=l.loadClass(renderer.getName()+"$Viewport");
        var config=l.loadClass("com.atom.chat.config.AtomChatConfig");
        var view=viewport.getConstructor(float.class,float.class,float.class,float.class,float.class,float.class)
            .newInstance(10f,90f,340f,88f,2f,1f);
        var paint=renderer.getDeclaredMethod("paint",canvas,List.class,viewport,UUID.class,String.class,String.class,
            config,int.class,int.class,float.class,boolean.class,long.class);
        paint.setAccessible(true);
        var banner=l.loadClass("com.atom.chat.notification.NotificationBanner").getDeclaredMethod("drawBodyRow",
            canvas,l.loadClass(sk+"Font"),row.getClass(),rich.getClass(),float.class,float.class,float.class,int.class);
        banner.setAccessible(true);
        try(var s=(AutoCloseable)surface.getMethod("makeRasterN32Premul",int.class,int.class).invoke(null,720,360)) {
            Object c=surface.getMethod("getCanvas").invoke(s);
            canvas.getMethod("clear",int.class).invoke(c,0xff202020);
            canvas.getMethod("scale",float.class,float.class).invoke(c,2f,2f);
            paint.invoke(renderer.getConstructor().newInstance(),c,List.of(hud),view,UUID.randomUUID(),"Test","?",
                config.getMethod("get").invoke(null),5,255,1f,false,System.nanoTime());
            banner.invoke(null,c,font,row,rich,10f,125f,340f,-1);
            banner.invoke(null,c,font,row,rich,10f,160f,120f,-1);
            try(var image=(AutoCloseable)surface.getMethod("makeImageSnapshot").invoke(s);
                var data=(AutoCloseable)l.loadClass(sk+"Image").getMethod("encodeToData").invoke(image)) {
                return (byte[])l.loadClass(sk+"Data").getMethod("getBytes").invoke(data);
            }
        }
    }
}
