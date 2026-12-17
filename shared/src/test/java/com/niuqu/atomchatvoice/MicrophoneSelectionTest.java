package com.niuqu.atomchatvoice;

import java.util.List;

public final class MicrophoneSelectionTest {
    public static void main(String[] args) {
        var devices = List.of(
                new MicrophoneSelection.Device("USB Audio", "Acme", "Headset", "1.0"),
                new MicrophoneSelection.Device("Webcam Mic", "Acme", "Camera", "2.0"));
        String selected = MicrophoneSelection.encode(MicrophoneSelection.key(devices.get(1)));
        assert MicrophoneSelection.resolve(selected, devices).orElseThrow().name().equals("Webcam Mic");
        String usb = MicrophoneSelection.encode(MicrophoneSelection.key(devices.get(0)));
        var twins = List.of(devices.get(0), devices.get(0), devices.get(1));
        assert MicrophoneSelection.next(MicrophoneSelection.DEFAULT, twins).equals(selected);
        assert MicrophoneSelection.next(selected, twins).equals(MicrophoneSelection.DEFAULT);
        assert MicrophoneSelection.resolve(usb, List.of(devices.get(0), devices.get(0))).isEmpty();
        assert MicrophoneSelection.resolve(usb, devices).isEmpty() : "a remaining twin requires explicit selection";
        assert MicrophoneSelection.resolve(selected, devices.subList(0, 1)).isEmpty() : "missing chosen device must not fall back";
        assert MicrophoneSelection.resolve(MicrophoneSelection.DEFAULT, devices).isEmpty();
        assert MicrophoneSelection.decode(selected).isPresent();
        assert MicrophoneSelection.decode("invalid preference").isEmpty();
        System.out.println("MicrophoneSelection PASS");
    }
}
