# AtomChat: Voice 当前状态

## 2026-12-18 · Voice 0.3.0 八端验收通过

配套 [AtomChat 1.2.3（7c372ea4）](https://github.com/NoWordz/AtomChat-Mod/commit/7c372ea4acfd5c3f9459ce8734feef43bdc4f12e) 已修复历史页折叠崩溃。旧同号包可能缺少语音接口，Voice 启动时检查实际接口。八端组合见 [兼容性表](../README.md#安装与兼容性)。本次记录对应实例部署，尚未发布 Release。

- 默认 V 打开独立设置，可在 Minecraft 按键绑定中修改。支持麦克风选择、实时本地耳返、音量条和 0–300% 输入增益（默认 100%）。音频使用 RNNoise 降噪并保留部分原声，Opus 使用 AUDIO 模式。
- HUD 复用面板的播放键、波形和时长。私聊横幅以蓝色「[语音]」开头，后接波形与时长，超宽时截断。麦克风图标的三个孔沿主体倾角排列。
- 12 月 17 日晚至 18 日凌晨：配套 AtomChat 八端构建成功；分批执行 `python tools/verify.py`，96/96 通过；`python tools/instances.py <targets>` 八端通过。隔离客户端在渲染线程验证键位、面板、HUD 收发及横幅截断，并复核离屏截图；不覆盖自动多人联机。
- 12 月 18 日 00:03 部署至八个实例，16 个安装包的 SHA-256 与部署记录一致。下文为历史记录，其中临时测试路径不保证保留。

## 2026-12-17 · 键位与音频复核

- 旧包只轮询 GLFW 86，未向 Minecraft 注册按键。新版配套 AC 用原版按键队列打开面板，Voice 提供“打开语音设置”翻译；26.3 使用 SDL 物理扫描码。更新时需同时替换两份 JAR。Fabric 用 contact.sources/issues，Forge 和 NeoForge 用 displayURL/issueTrackerURL。图标源文件为 icon.svg。
- 20:32:17 Windows 事件 1000/1001 与 java.exe.20436.dmp：线程退出经过 lwjgl.dll+0x2573b，0x10c5 处 RCX=0，读取零地址，0xc0000005。DLL 与本机 3.3.3 Windows x64 原包 SHA-256 一致。对照 [common_tools.c](https://github.com/LWJGL/lwjgl3/blob/3.3.3/modules/lwjgl/core/src/main/c/common_tools.c)，DllMain 在 DLL_THREAD_DETACH 时调用 getThreadEnv，读取尚未设置的 JavaVM 指针。最后日志为加载 fmlearlywindow，转储无 Opus、RNNoise。符合 JNI_OnLoad 前线程退出竞态，无法确定具体退出线程的来源；未修改玩家运行库。
- 48 kHz 单声道、默认增益，Windows 合成语音约 9.65 秒。20 ms Hann 窗分帧，按频带累加频谱功率，比较原始输入：预处理 3–8 kHz 变化 0.00 dB，单独 Opus −2.37 dB，单独 RNNoise 混合 −2.29 dB，两者串联 −4.81 dB，全频 −2.46 dB。含封包约 41.25 kbps。仅一段合成输入；非真人或 SVC 对录。参考 [SVC 1.21.1 MicrophoneProcessor](https://github.com/henkelmax/simple-voice-chat/blob/1.21.1/common-client/src/main/java/de/maxhenkel/voicechat/voice/client/MicrophoneProcessor.java)。本轮未变更录音处理默认值。

- 22:05–22:09 最终复核：八端分别执行 python tools/verify.py <目标> 和 python tools/instances.py <目标>，96/96 项、8/8 个隔离客户端通过。build/run-目标.log 及 build/clients/目标/game.log 记录原版 Options 中的条目、快速按下松开、V → Y → 未绑定 → V、面板和增益。两份测试 JAR 均与对应产物逐字节相同。早期并行测试曾在 1.21.11 的 AC 构建完成前读到旧接口，按构建顺序重测通过。探针直接调用快捷键分发和开屏，未覆盖实际进世界、控制菜单鼠标操作或重启持久化。

## 2026-12-17 · 0.3.0 本地候选包，未发布

配套安装两仓同一目标的 platforms/目标/build/libs/*-v0.3.0.jar（Voice）和 platforms/目标/build/atomlib-consumer/libs/*-v1.2.3.jar（AC）。服务器和收发双方都要更新。早期 NeoForge 1.21.1 包缺少 LiveChannel；日志压缩包能确认扫描到 Voice 及历史页异常，未找到转述的服务端报错原文。启动时检查实际接口。V 打开独立设置，输入测试只在本地运行。

审查覆盖共享音频、协议、权限、草稿、波形、三加载器入口及八端 AC 接线。修复历史页折叠后强取隐藏行、上传重试重复投递、过期响应干扰、同一气泡重复下载、设备标识重复阻塞轮换等问题。NeoForge 定向运行 HistoryRetentionComponentTest：2 项通过，零跳过，覆盖存储和清理分别折叠。

Windows 本机复测：先运行 python tools/verify.py，再运行 python tools/instances.py。两者可追加目标名。依赖本机离线 Gradle 缓存、build 下两份音频库、同级 AC 仓库成品、JDK 17/21/25 和 D:/Myworld/.minecraft 的实例资源。测试数据写在 build/check 与 build/clients。

| 目标 | 复用实例 | Java 测试 | 客户端注册、面板与增益 |
|---|---|---|---|
| 1.20.1-fabric | 1.20.1-BBS | 12/12 | 通过 |
| 1.20.1-forge | 1.20.1-main | 12/12 | 通过 |
| 1.21.1-fabric | 1.21.1-CCB | 12/12 | 通过 |
| 1.21.1-neoforge | NeoForge | 12/12 | 通过 |
| 1.21.11-fabric | 自然之需* | 12/12 | 通过 |
| 26.1.2-fabric | 26.1.2-AtomChat-Fabric | 12/12 | 通过 |
| 26.2-fabric | 26.2-Fabric 0.20.1 | 12/12 | 通过 |
| 26.3-fabric | 26.3-Fabric 0.19.5 | 12/12 | 通过 |

20:45–20:49 的实例记录见 build/clients/目标/game.log。测试在渲染线程模拟 V 的按下沿，调用游戏打开面板，检查 9 个控件初始化并调用增益回调，验证文件 100→110→100。Forge 补齐启动参数、26.2/26.3 探针改用 gui.setScreen 后分别重跑通过。早期 NeoForge 启动曾发生一次 LWJGL 原生崩溃，重试未复现。离线账号有认证错误。最终测试包与两仓产物逐字节一致。

build/monitor-all.log：96 次通过，包括公聊、私聊、队伍协议，编码与播放、虚拟 Java Sound 耳返（采样 16384→18022、电平 50%→55%、关闭释放）。未覆盖进世界物理按键、画面观感、玩家整包、真实麦克风与多人联机。仍需关注长录音停录时的同步处理耗时、自动停录后的预览轮询、音频错误提示区分度、频谱计算成本及发送时切换会话的行为。
