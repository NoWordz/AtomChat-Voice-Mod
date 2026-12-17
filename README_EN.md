[简体中文](README.md) · **English**

<p align="center">
  <img src="shared/src/main/resources/assets/atomchatvoice/icon.png" width="128" alt="AtomChat: Voice">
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

1. Press **V** in game or open **AtomChat settings → Voice messages**. Choose the system default or a specific microphone. If that device becomes unavailable, select another one. Voice won’t switch microphones on its own.
2. In public or private chat, click the microphone next to Send. To reach only your teammates, choose **Team voice message** from the public chat composer menu.
3. Confirm the first-use prompt. Watch the waveform and timer, then click the microphone again to stop. Recording stops automatically at 60 seconds.
4. Press Play to preview. Only **Send** delivers the clip. Press **Esc** to discard it.

## Installation and compatibility

Install matching Minecraft and loader builds of AtomChat and Voice on the server and on each participating client. Follow AtomChat’s dependency requirements. Simple Voice Chat is not required. The development build needs AtomChat’s add-on shortcut API, which earlier test builds with the same version number may lack.

The server relays audio over the game connection to online recipients without writing it to disk. Players who join later cannot replay clips from public chat history.

## Development

From the repository root, run the following command with JDK 25 and Gradle 9.8.2. Supply the matching AtomChat JAR. See the [build script](build.gradle) for other targets.

~~~sh
gradle jar -Ptarget=1.21.1-fabric -PatomchatApi=/path/to/atomchat.jar
~~~

## Third-party components and acknowledgements

| Project | Role |
| --- | --- |
| [Simple Voice Chat](https://github.com/henkelmax/simple-voice-chat) | Thanks to henkelmax and contributors for the reference implementation of microphone capture and audio processing. |
| [Opus](https://opus-codec.org/) · [Opus4J](https://github.com/henkelmax/opus4j) | Bundled voice codec and Java bindings. |
| [RNNoise](https://github.com/xiph/rnnoise) · [RNNoise4J](https://github.com/henkelmax/rnnoise4j) | Bundled microphone noise suppression and Java bindings. |
| [Skija](https://github.com/HumbleUI/Skija) | Provided by AtomChat for drawing waveforms and controls. |

## License

Voice source code is available under the [MIT License](LICENSE). Third-party components retain their own licenses.
