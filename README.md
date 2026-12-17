**简体中文** · [English](README_EN.md)

<p align="center">
  <a href="docs/icon.svg"><img src="shared/src/main/resources/assets/atomchatvoice/icon.png" width="128" height="128" alt="AtomChat: Voice"></a>
</p>

<h1 align="center">AtomChat: Voice</h1>
<p align="center"><em>在 AtomChat 中收发语音消息</em></p>

<p align="center">
  <a href="https://github.com/NoWordz/AtomChat-Mod">AtomChat</a> ·
  <a href="https://github.com/NoWordz/AtomChat-Mod/wiki/附属开发">附属开发指南</a> ·
  <a href="https://github.com/NoWordz/AtomChat-Voice-Mod/issues">问题反馈</a>
</p>

## 这是什么

AtomChat: Voice 是 [AtomChat](https://github.com/NoWordz/AtomChat-Mod) 的语音消息附属。录好一段话，试听后再发送。对方可以在聊天气泡里点播放，随时暂停或继续。

## 使用方法

1. 进入世界后默认按 **V** 打开独立语音设置，无需 Mod Menu。在 Minecraft 的「选项 → 控制 → 按键绑定」中找到「打开语音设置」，即可改键或取消绑定。选择系统默认麦克风或指定设备；指定设备不可用时请重新选择。建议戴上耳机再开启输入测试，听本地耳返并观察音量条。输入增益默认 100%，可在 0–300% 之间调整。退出页面或切换设备会停止耳返。
2. 在公聊或私聊中，点击发送按钮左边的麦克风。只想发给队友时，在公聊输入框的菜单里选 **队伍语音**。
3. 首次使用时阅读提示并确认。录音时可查看波形和计时，再点麦克风停止。每条最长 60 秒，到时自动停录。
4. 点播放试听，点 **发送** 才会发出。按 **Esc** 取消。

HUD 与聊天面板显示相同的播放键、波形和时长。私聊横幅显示蓝色 **[语音]**、波形和时长，空间不足时从末尾截断。

## 安装与兼容性

服务器和收发语音的客户端都要安装 **AtomChat 1.2.3** 与 **Voice 0.3.0**，客户端还需要 **AtomLib**。按下表选择配套版本，无需安装 Simple Voice Chat。

早期同号的 AtomChat 1.2.3 可能缺少 LiveChannel、独立面板或 HUD 语音渲染支持。遇到兼容性提示或 HUD 不显示语音时，请换用配套构建。

| Minecraft | 加载器 | 游戏 Java | 额外前置 | 构建目标（`-Ptarget`） |
| --- | --- | --- | --- | --- |
| 26.3 | Fabric Loader 0.19.3+ | 25 | Fabric API 0.160.5+ | `26.3-fabric` |
| 26.2 | Fabric Loader 0.18.4+ | 25 | Fabric API 0.152.1+ | `26.2-fabric` |
| 26.1.2 | Fabric Loader 0.18.4+ | 25 | Fabric API 0.145.4+ | `26.1.2-fabric` |
| 1.21.11 | Fabric Loader 0.17.3+ | 21 | Fabric API 0.139.4+ | `1.21.11-fabric` |
| 1.21.1 | Fabric Loader 0.16.9+ | 21 | Fabric API | `1.21.1-fabric` |
| 1.21.1 | NeoForge 21.1+ | 21 | — | `1.21.1-neoforge` |
| 1.20.1 | Fabric Loader 0.16.10+ | 17 | Fabric API 0.92.6+ | `1.20.1-fabric` |
| 1.20.1 | Forge 47+ | 17 | — | `1.20.1-forge` |

语音通过游戏连接转发给在线接收者。服务器不把音频写入磁盘，后来加入的玩家无法从公聊历史补听。

## 开发与构建

使用 Gradle（实测 9.6.0）和能读取配套 AtomChat JAR、支持目标 Java 版本的 JDK。构建全部八端可统一用 JDK 25，[构建脚本](build.gradle) 会按目标设置字节码版本。

在仓库根目录执行下列命令。将 `<target>` 替换为表格最后一列的值，将 `<jar>` 替换为相同游戏版本和加载器的 AtomChat JAR 路径。

~~~sh
gradle jar "-Ptarget=<target>" "-PatomchatApi=<jar>"
~~~

产物：`platforms/<target>/build/libs/AtomChat-Voice-<Loader>-<Minecraft>-v0.3.0.jar`

## 第三方组件与致谢

| 项目 | 用途 |
| --- | --- |
| [Simple Voice Chat](https://github.com/henkelmax/simple-voice-chat) | 麦克风采集和音频处理的设计参考，感谢 henkelmax 和项目贡献者。 |
| [Opus](https://opus-codec.org/) · [Opus4J](https://github.com/henkelmax/opus4j) | 随包提供的语音编解码器和 Java 接口。 |
| [RNNoise](https://github.com/xiph/rnnoise) · [RNNoise4J](https://github.com/henkelmax/rnnoise4j) | 随包提供的麦克风降噪组件和 Java 接口。 |
| [Skija](https://github.com/HumbleUI/Skija) | 由 AtomChat 提供，用于绘制波形和控件。 |

## 许可证

Voice 源码采用 [MIT 许可证](LICENSE)。第三方组件沿用各自的许可证。
