package com.niuqu.atomchatvoice;

import javax.sound.sampled.*;
import javax.sound.sampled.spi.MixerProvider;
import java.lang.reflect.Proxy;
import java.util.concurrent.*;

/** Test-only Java Sound provider; run in a separate JVM with its own service descriptor. */
public final class MonitorTest extends MixerProvider {
    private static final Mixer.Info INFO = new Mixer.Info("VoiceTest", "Test", "Duplex", "1") {};
    private static final BlockingQueue<Integer> output = new LinkedBlockingQueue<>();
    private static final CountDownLatch inputClosed = new CountDownLatch(1), outputClosed = new CountDownLatch(1);
    public Mixer.Info[] getMixerInfo() { return new Mixer.Info[]{INFO}; }
    public Mixer getMixer(Mixer.Info info) {
        if (info != null && info != INFO) throw new IllegalArgumentException();
        return (Mixer) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{Mixer.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getMixerInfo" -> INFO;
                case "isLineSupported" -> true;
                case "getLine" -> line(((Line.Info) args[0]).getLineClass());
                default -> throw new AssertionError(method);
            });
    }
    private static Object line(Class<?> type) {
        return Proxy.newProxyInstance(MonitorTest.class.getClassLoader(), new Class[]{type}, (p, method, args) -> {
            switch (method.getName()) {
                case "start": case "open": return null;
                case "read":
                    Thread.sleep(10);
                    ((byte[]) args[0])[1] = 64;
                    ((byte[]) args[0])[0] = 0;
                    return 2;
                case "write":
                    byte[] b = (byte[]) args[0];
                    output.add((b[1] << 8) | (b[0] & 255));
                    return 2;
                case "close":
                    (type == TargetDataLine.class ? inputClosed : outputClosed).countDown();
                    return null;
                default: throw new AssertionError(method);
            }
        });
    }
    public static void main(String[] args) throws Exception {
        String provider = MonitorTest.class.getName() + "#VoiceTest";
        System.setProperty(TargetDataLine.class.getName(), provider);
        System.setProperty(SourceDataLine.class.getName(), provider);
        if (!AudioSystem.getMixer(null).getMixerInfo().equals(INFO)) throw new AssertionError("Missing test mixer");
        MicrophoneSelection.select(MicrophoneSelection.DEFAULT);
        try (var panel = new MicrophoneSettingsPage()) {
            var controls = panel.controls();
            controls.get(4).click().run();
            controls.get(7).click().run();
            assert Integer.valueOf(16384).equals(output.poll(3, TimeUnit.SECONDS));
            assert controls.get(6).label().get().endsWith("50%");
            controls.get(5).click().run();
            output.clear();
            Integer sample = output.poll(3, TimeUnit.SECONDS);
            if (Integer.valueOf(16384).equals(sample)) sample = output.poll(3, TimeUnit.SECONDS);
            assert Integer.valueOf(18022).equals(sample) : sample;
            assert controls.get(6).label().get().endsWith("55%");
            controls.get(4).click().run();
        }
        assert inputClosed.await(1, TimeUnit.SECONDS) && outputClosed.await(1, TimeUnit.SECONDS);
    }
}
