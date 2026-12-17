# AtomChat: Voice 实施计划

当前进展见 [项目状态](STATUS.md)。以下为 2026-12-16 的原始设计记录。建议沿用 **AtomChat: Voice**，简介写「在 AtomChat 中发送和收听语音消息」，突出录完再发、点击回听，避免与附近实时通话混淆。

## 依赖与宿主边界

唯一直接业务模组依赖为 atomchat。加载器、游戏及 AC 自身所需的 AtomLib 等仍须满足；不要求玩家另装 Simple Voice Chat、音频模组或编解码器。服务端与收发双方均安装 Voice，握手成功才开放语音。仅装 AC 的客户端保留文字功能，不能播放；服务端未装 Voice 时禁用录音。混装须实测各加载器能否正常登录。

核对 D:/AtomChat-Main 的 f796457e，依据 shared/src/main/java/com/atom/chat/api 与 examples/ui-extension：

| AC 1.2.3 已有能力 | 需要验证或补充的通用能力 |
| --- | --- |
| ui/ComposerUi.buttons() 按 Position.before(ComposerUi.SEND_BUTTON) 注册方形按钮，示例 SessionExample.java 已使用 | Context 只在操作期间有效，不能跨线程保存。需要针对当前会话拦截发送、允许空文本时发送录音、得知只读与会话切换 |
| ui/ChatEditor.FACTORIES 可接管 draw、key、character、pointer、ime、close，首个工厂获胜 | 验证只在录音期间临时接管，退出恢复原编辑器及草稿；与其他编辑器冲突时不能抢占或误发草稿 |
| card/CardRenderRegistry.CustomCardRenderer 提供 measure、draw、点击区域，CompactCardRenderer 负责 HUD | 实测自定义卡能否复用预设气泡外壳、绑定本地播放动作和真实消息 ID；卡片绘制本身不保证支持引用及反应 |
| ui/MessageActionUi 仅追加文字动作；ContextMenuUi.Subject 只有 scope、player | 不能全局隐藏复制等动作。需按消息类型在合并所有贡献后限制菜单，并保留宿主引用和反应权限 |

**最低版本：AtomChat 1.2.3**。在未发布的本体补通用编辑模式、临时消息与逐消息菜单策略，重建本地包。启动时先检测接口能力，旧同版本构建缺接口时提示更换本体，禁止注册半套功能。

## 上游源码依据

Simple Voice Chat 的 [26.4 分支快照](https://github.com/henkelmax/simple-voice-chat/tree/1eeef78b2ce319bcc35f29f9762254152f3a4e91)，[gradle.properties][version] 标明 2.7.0-pre2+26.4。[根目录小写 license][license] 为 Copyright (c) Max Henkel - All Rights Reserved。只借鉴职责划分，独立实现，不复制源码、图标或二进制。第三方编解码库须另核其自身许可及随包声明。

- [JavaxMicrophone][mic] 的 open、start、read、stop、close 使用 Java Sound TargetDataLine，处理单声道有符号 16 位 PCM、设备打开失败与缓冲释放。其 isDisconnected 无法报告拔出，不能单靠枚举认定可录。
- [MicrophoneProcessor][processor] 的 preprocess、process、shouldTransmitAudio 将增益、降噪和是否传输分开。语音消息只需真实音量和频带分析，发送由用户决定，不让语音激活自动上传。
- [MicThread][thread] 的 processMicrophone、sendAudioPacket、closeResources 分开读取、编码、资源回收；[MicPacket][packet] 的 toBytes 序列化音频和序号等字段。上游是实时语音，使用独立 UDP 端口；本项目建议使用游戏连接传完整短消息，无须额外开端口。

[version]: https://github.com/henkelmax/simple-voice-chat/blob/1eeef78b2ce319bcc35f29f9762254152f3a4e91/gradle.properties
[license]: https://github.com/henkelmax/simple-voice-chat/blob/1eeef78b2ce319bcc35f29f9762254152f3a4e91/license
[mic]: https://github.com/henkelmax/simple-voice-chat/blob/1eeef78b2ce319bcc35f29f9762254152f3a4e91/common-client/src/main/java/de/maxhenkel/voicechat/voice/client/microphone/JavaxMicrophone.java
[processor]: https://github.com/henkelmax/simple-voice-chat/blob/1eeef78b2ce319bcc35f29f9762254152f3a4e91/common-client/src/main/java/de/maxhenkel/voicechat/voice/client/MicrophoneProcessor.java
[thread]: https://github.com/henkelmax/simple-voice-chat/blob/1eeef78b2ce319bcc35f29f9762254152f3a4e91/common-client/src/main/java/de/maxhenkel/voicechat/voice/client/MicThread.java
[packet]: https://github.com/henkelmax/simple-voice-chat/blob/1eeef78b2ce319bcc35f29f9762254152f3a4e91/common/src/main/java/de/maxhenkel/voicechat/voice/common/MicPacket.java

## 实施顺序与验收

1. **先验证宿主，再铺平台。** 在 D:/AtomChat-Voice-Main 单仓 main 上采用 shared 与 platforms/<目标>，平台差异按子项目管理，避免每端复制业务代码。modId 建议 atomchatvoice，根包 com.niuqu.atomchatvoice。根构建和平台元数据按目标引用对应 AC 本地包，编译期引用宿主已有 Skija，不重复打包。先在 1.21.1 Fabric 走通按钮、发送、气泡、引用和反应，逐项验证上表，不以示例频道替代真实公聊。
2. **设备与告知。** shared 客户端 audio、config、ui 模块：图形环境就绪后注册原创麦克风 SVG，遵循 AC 的 tight bounds、尺寸、主题、悬停、按压、涟漪。点击先查可用系统输入设备，不开流；无设备提示并保留草稿。首次可用时沿用 AC 警告弹窗，红色警告图标和确认主操作，正文「您将要使用语音功能，发出的语音可被他人听见」，提供「不再提示」与「确定」。关闭或 Esc 不录音，只有勾选且确定才持久化。未勾选时本次客户端会话只提示一次。验证拒绝授权、占用、拔出、重新接入及配置写入失败，失败时释放设备、说明原因、允许重试。
3. **录制与频谱。** 确认后后台线程打开默认输入，读取 PCM，按支持格式转换为单声道；按窗口计算 RMS 音量和 Hann 加窗 FFT 的对数频带能量，向界面发布不可变快照。仅替换文字区，保留工具栏、引用和草稿选区，暂停文字与 IME 输入。再点麦克风停录预览，发送键明确提交，Esc 取消，到时限停录不自动发。切换会话、断线、关闭页面、撤权时关闭设备、丢弃未发音频、恢复原编辑器，忽略旧任务回调。用静音、不同振幅和 440/1000 Hz 输入验证柱高及峰位，再用真实麦克风验证；录制和取消期间无音频出站。
4. **编码与传输。** shared/protocol、server 与平台网络适配器：先验证可随包分发的纯 Java Opus 实现、音质、CPU 和三代 JDK 兼容性。建议 20 ms 帧、24 kbit/s、最长 60 秒，平均约 180 KB，另定硬字节上限。用加载器自定义载荷协商协议版本与限额，开始、分块、完成、确认或中止；块大小按各端实际包限制实测。服务端按连接确定发送者，核对会话权限、禁言、收件范围、帧数、字节数、块序、并发和超时；完整验证后生成唯一消息 ID，重试去重。禁止将音频塞入聊天文本或 JSONL。先分发消息摘要，点播再按消息权限取音频；断线回收残片，日志不记原音。验证超限、缺块、重复、错误版本、越权点播和多人并发不影响文字聊天。
5. **收听与菜单。** shared 客户端 ui、playback：保留当前预设的外壳、头像、装饰名、时间与反应，只把正文换成录音实际频带摘要和时长；按时长单调增宽，受最小可点宽度和可用宽度限制，测量、绘制、命中共用布局。左键播放或暂停，按进度高亮，不自动播放；播放失败或过期明确提示。右键只允许引用和反应，引用显示发送者及语音时长，关联原消息 ID，不转发音频。双客户端核对发送者只回显一次、对方能听清、引用跳转及反应同步，普通文字菜单不变。对照 AC 的 docs/UI_CONTRACT.md 检查不同预设、窄屏、缩放、短长录音、HUD 及其他附属共存截图，核对 zh_cn/en_us 键、参数及无句末句号。
6. **平台交付。** 对齐 AC 八目标：Java 17 的 1.20.1 Fabric/Forge；Java 21 的 1.21.1 Fabric/NeoForge、1.21.11 Fabric；Java 25 的 26.1.2、26.2、26.3 Fabric。示例构建少了 1.20.1 Fabric，不能直接照搬。各端分别检查成品 AtomChat-Voice-<加载器>-<MC版本>-v<版本>.jar、依赖拒绝旧版、专服不加载客户端设备和绘图库、双端登录收发、断线释放及退出无线程残留。用隔离测试世界记录构建、单测、实机结果及未测平台；跨模块完成后安排独立审查，仅本地使用，不发版。

## 已确认的收发与保留规则

- 单 main，shared 共享逻辑，platforms 下按目标分目录。仅依赖 AtomChat 本体，服务端和语音收发双方均装 Voice。
- 公聊、私聊和队伍首版同时支持。以服务端连接和会话确定发送者；私聊限定双方，队伍限定同队在线成员。发送与点播均校验权限和原收件连接，切换目标、离队、断线不得误发或退回公聊。用三客户端验证非收件人看不到摘要、无法点播、引用或反应。
- 仅在线收听，服务端只用限额内存；音频与语音气泡不落盘、不进历史、不补发，重连不恢复。测试 AC 保存与分发四种组合、清理、重启和后来入服。引用只携带描述和关联标识，不携带音频。
- 再点麦克风停录，允许试听；点发送才提交，Esc 取消。60 秒自动停录进入预览，不自动发送。


## 2026-12-16 · 本地 0.1.0

八端构建，单 main。游戏两端安装带 LiveChannel 的新版 AtomChat 1.2.3 与 Voice。公聊、私聊、工具菜单队伍语音；点击麦克风确认后开始，重复点击停止，可试听，点击发送提交，Esc 取消。60 秒停录。16 kHz 单声道对数压扩，服务端仅内存保留最多 10 分钟，离线不补发。PacketTest 用三名模拟玩家逐字节校验 60 秒三种路由、离队及重连权限。真实声卡、多人客户端和界面待验。

## 2026-12-16 · 语音交互更新

客户端需要带 besideSend 的 AC 1.2.3，服务端需要 LiveChannel。麦克风紧邻发送键，录音中显示计时和细线波形。确定或不再提醒均开始录音，后者记住偏好。点击气泡或试听区控制播放与暂停。已播放段沿用气泡文字色，剩余段使用该色原透明度的 40%。服务端按连接协商 24 或 160 段摘要。

Fabric 1.21.1 已部署至 CCB。JDK 21 直接加载安装目录两包，使用 -ea 运行 PacketTest、AudioTest、PlaybackTest、VoiceRelayTest 和 VoiceDraftTest 全部通过。合成音频、部分写入暂停续播、无 Skija 服务注册和三种会话模拟通过。已核对 Skija 离屏图的计时、秒数、深浅配色和播放图标。本轮未验证其余平台成品、真实声卡和游戏内多人操作。
