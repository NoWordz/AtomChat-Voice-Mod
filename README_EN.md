[简体中文](README.md) · **English**

<p align="center">
  <a href="docs/icon.svg"><img src="shared/src/main/resources/assets/atomchatvoice/icon.png" width="128" height="128" alt="AtomChat: Voice"></a>
</p>

<h1 align="center">AtomChat: Voice</h1>
<p align="center"><em>Send and receive voice messages in AtomChat</em></p>

<p align="center">
  <a href="https://github.com/NoWordz/AtomChat-Mod">AtomChat</a> ·
  <a href="https://github.com/NoWordz/AtomChat-Mod/wiki/Java-API">Add-on guide</a> ·
  <a href="https://github.com/NoWordz/AtomChat-Voice-Mod/issues">Report an issue</a>
</p>

## What it is

AtomChat: Voice adds recorded messages to [AtomChat](https://github.com/NoWordz/AtomChat-Mod). Listen to a clip before sending it. Recipients can play, pause and resume it right in the chat bubble.

## How to use it

1. Press **V** in a world to open Voice settings without Mod Menu. Rebind or clear **Open voice settings** in Minecraft under Options → Controls → Key Binds. Choose the system default or a specific microphone. If that device becomes unavailable, select another one. Wear headphones before starting the local microphone test. Listen to your input and watch the meter as you adjust gain (0–300%, default 100%). Closing the screen or switching devices stops monitoring.
2. In public or private chat, click the microphone next to Send. To reach only your teammates, choose **Team voice message** from the public chat composer menu.
3. Confirm the first-use prompt. Watch the waveform and timer, then click the microphone again to stop. Recording stops automatically at 60 seconds.
4. Press Play to preview. Only **Send** delivers the clip. Press **Esc** to discard it.

The HUD shows the same play button, waveform and duration as the chat panel. Private message banners show a blue **[Voice]** label, waveform and duration, truncated to fit.

## Installation and compatibility

Install **AtomChat 1.2.3** and **Voice 0.3.0** on the server and each participating client. Clients also need **AtomLib**. Use the matching builds in the table. Simple Voice Chat is optional.

Earlier AtomChat builds labeled 1.2.3 may lack LiveChannel, standalone panels or voice rendering in the HUD. Replace those JARs with the paired build.

| Minecraft | Loader | Game Java | Additional dependency | Build target (`-Ptarget`) |
| --- | --- | --- | --- | --- |
| 26.3 | Fabric Loader 0.19.3+ | 25 | Fabric API 0.160.5+ | `26.3-fabric` |
| 26.2 | Fabric Loader 0.18.4+ | 25 | Fabric API 0.152.1+ | `26.2-fabric` |
| 26.1.2 | Fabric Loader 0.18.4+ | 25 | Fabric API 0.145.4+ | `26.1.2-fabric` |
| 1.21.11 | Fabric Loader 0.17.3+ | 21 | Fabric API 0.139.4+ | `1.21.11-fabric` |
| 1.21.1 | Fabric Loader 0.16.9+ | 21 | Fabric API | `1.21.1-fabric` |
| 1.21.1 | NeoForge 21.1+ | 21 | — | `1.21.1-neoforge` |
| 1.20.1 | Fabric Loader 0.16.10+ | 17 | Fabric API 0.92.6+ | `1.20.1-fabric` |
| 1.20.1 | Forge 47+ | 17 | — | `1.20.1-forge` |

The server relays audio over the game connection to online recipients without writing it to disk. Players who join later cannot replay clips from public chat history.

## Development and builds

Use Gradle (tested with 9.6.0) and a JDK that can read the matching AtomChat JAR and compile for the Java release above. JDK 25 can build all eight targets. The [build script](build.gradle) sets the bytecode version per target.

From the repository root, replace `<target>` with the last column above and `<jar>` with the AtomChat JAR path for that Minecraft version and loader.

~~~sh
gradle jar "-Ptarget=<target>" "-PatomchatApi=<jar>"
~~~

Output: `platforms/<target>/build/libs/AtomChat-Voice-<Loader>-<Minecraft>-v0.3.0.jar`

## Third-party components and acknowledgements

| Project | Role |
| --- | --- |
| [Simple Voice Chat](https://github.com/henkelmax/simple-voice-chat) | Thanks to henkelmax and contributors for the reference implementation of microphone capture and audio processing. |
| [Opus](https://opus-codec.org/) · [Opus4J](https://github.com/henkelmax/opus4j) | Bundled voice codec and Java bindings. |
| [RNNoise](https://github.com/xiph/rnnoise) · [RNNoise4J](https://github.com/henkelmax/rnnoise4j) | Bundled microphone noise suppression and Java bindings. |
| [Skija](https://github.com/HumbleUI/Skija) | Provided by AtomChat for drawing waveforms and controls. |

## License

Voice source code is available under the [MIT License](LICENSE). Third-party components retain their own licenses.
