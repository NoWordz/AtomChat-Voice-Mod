**简体中文** · [English](README_EN.md)

<p align="center">
  <img src="shared/src/main/resources/assets/atomchatvoice/icon.png" width="128" alt="AtomChat: Voice">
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

1. 在游戏中按 **V**，或打开 **AtomChat 设置 → 语音消息**，选择系统默认麦克风或指定设备。指定设备不可用时，请重新选择，Voice 不会自动切换到另一支麦克风。
2. 在公聊或私聊中，点击发送按钮左边的麦克风。只想发给队友时，在公聊输入框的菜单里选 **队伍语音**。
3. 首次使用时阅读提示并确认。录音时可查看波形和计时，再点麦克风停止。每条最长 60 秒，到时自动停录。
4. 点播放试听，点 **发送** 才会发出。按 **Esc** 取消。

## 安装与兼容性

在服务器和收发双方的客户端安装与 Minecraft 及加载器匹配的 AtomChat 和 Voice，并满足 AtomChat 自身的依赖。无需安装 Simple Voice Chat。当前开发版需要带有附属快捷键接口的 AtomChat，早期同版本测试包可能缺少该接口。

语音通过游戏连接转发给在线接收者。服务器不把音频写入磁盘，后来加入的玩家无法从公聊历史补听。

## 开发与构建

使用 JDK 25 和 Gradle 9.8.2，在仓库根目录执行以下命令。将路径换成对应的 AtomChat JAR，其他构建目标见 [构建脚本](build.gradle)。

~~~sh
gradle jar -Ptarget=1.21.1-fabric -PatomchatApi=/path/to/atomchat.jar
~~~

## 第三方组件与致谢

| 项目 | 用途 |
| --- | --- |
| [Simple Voice Chat](https://github.com/henkelmax/simple-voice-chat) | 麦克风采集和音频处理的设计参考，感谢 henkelmax 和项目贡献者。 |
| [Opus](https://opus-codec.org/) · [Opus4J](https://github.com/henkelmax/opus4j) | 随包提供的语音编解码器和 Java 接口。 |
| [RNNoise](https://github.com/xiph/rnnoise) · [RNNoise4J](https://github.com/henkelmax/rnnoise4j) | 随包提供的麦克风降噪组件和 Java 接口。 |
| [Skija](https://github.com/HumbleUI/Skija) | 由 AtomChat 提供，用于绘制波形和控件。 |

## 许可证

Voice 源码采用 [MIT 许可证](LICENSE)。第三方组件沿用各自的许可证。
