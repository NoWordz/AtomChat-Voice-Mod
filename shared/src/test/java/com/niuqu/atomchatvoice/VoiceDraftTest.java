package com.niuqu.atomchatvoice;

import java.util.Arrays;
import java.util.function.Consumer;

public class VoiceDraftTest {
    static class Fake implements VoiceDraft.Device {
        Recording input;
        short[] played;
        boolean closed;
        Consumer<Exception> error;
        public void capture(Recording recording, Consumer<Spectrum> meter) { input = recording; }
        public void play(short[] pcm) { played = pcm; }
        public void close() { closed = true; }
    }
    static void await(VoiceDraft draft){
        long end=System.nanoTime()+30_000_000_000L;
        while(!draft.previewReady() && draft.failure()==null && System.nanoTime()<end)
            java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
        assert draft.previewReady():draft.failure();
    }
    public static void main(String[] args) {
        if (!VoiceDraftTest.class.desiredAssertionStatus()) throw new AssertionError();
        var devices = new java.util.ArrayList<Fake>();
        var draft = new VoiceDraft(error -> {
            var device = new Fake();
            device.error = error;
            devices.add(device);
            return device;
        });
        var first = draft.request("private:alice", true);
        assert devices.isEmpty();
        draft.changedTo("public");
        var next = draft.request("public", true);
        assert !draft.confirm(first, "public");
        assert devices.isEmpty();
        assert draft.confirm(next, "public");
        assert !draft.confirm(next, "public");
        var mic = devices.get(0);
        var pcm = AudioTest.tone(440, 10000);
        mic.input.append(pcm, pcm.length);
        assert draft.send("public") == null;
        draft.stop();
        assert mic.closed;
        await(draft);
        assert Arrays.equals(mic.input.preview(),pcm);
        short[] remote=Codec.unpack(draft.packet());
        assert remote.length==pcm.length;
        draft.listen();
        assert Arrays.equals(devices.get(1).played, remote);
        assert Arrays.equals(draft.send("public"), remote);
        assert devices.get(1).closed && draft.send("public") == null;
        assert draft.request("team:red", false) == null;
        assert devices.size() == 2;
        assert draft.confirm(draft.request("team:red", true), "team:red");
        mic.error.accept(new Exception("late"));
        assert draft.failure() == null;
        var team = devices.get(2);
        for (int i=0;i<1900;i++) team.input.append(pcm, pcm.length);
        await(draft);
        assert draft.previewReady() && team.input.size() == Recording.LIMIT;
        assert draft.send("public") == null;
        assert team.closed && team.input.size() == 0;
        assert draft.confirm(draft.request("public", true), "public");
        devices.get(3).error.accept(new Exception("unplugged"));
        assert draft.failure().getMessage().equals("unplugged");
        assert draft.send("public") == null;
        assert draft.confirm(draft.request("public", true), "public");
        draft.close();
        assert devices.get(4).closed && draft.send("public") == null;
        System.out.println("VoiceDraft PASS");
    }
}
