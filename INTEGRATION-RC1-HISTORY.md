# YDouyin 1.0.0-rc1：整合验收与剩余阻塞

基线为用户上一版完整源码 0.15.0，官方抖音 41.4.0 / 410401。保留包名 `com.yagay.ydouyin`、libxposed API 102、ARM64 及原功能，不增加 AI 服务。本版为候选，不是全部功能真机有效的正式 1.0.0。

## 新增实际源码

- `PlaybackPolicy` / `PlaybackSession`：默认倍速（使用 APK 静态确认的 `PlayerManager.setSpeed(float)`），同一作品的 A-B 循环、片头跳过；统一使用已有 seek 单位校准、播放器实例与作品 ID、时长和窗口焦点验证。A/B 点通过播放工具设置，至少间隔 2 秒，B 点必须早于结尾；自动控制只在已识别且正在播放的普通视频上运行，切换作品取消循环。单一有界会话轮询、自动熔断。未证明宿主会持续派发所需事件、准确越过 B 点、实际速度和原生 seek 生效。
- `GesturePad`：播放工具→滑动进度/亮度/音量。独立触摸区，左右滑选择目标进度，左/右半区分别垂直滑调节窗口亮度/媒体音量；显式应用才 seek。避免吞掉抖音原生滑动，不是覆盖整个播放器的全局手势。亮度修改作用于当前 Activity，工具中可恢复本次打开时的值。
- `WatchHistory`：自愿开启的本地观看历史（最多 1000 条，按最近观看排序、搜索、打开、删除、清空，显示今天最后记录的作品数量）。仅当已识别视频正在播放且进度达到阈值记录，按同一作品至少 15 秒更新间隔；不是真实累计观看时间，seek 后的位置不代表完整看过。无需网络；数据只保存于抖音宿主本地，不进入设置备份。关闭记录后不会自动删除历史，用户可手动清空。过滤已观看需同时开启总过滤和历史记录；重复过滤仅在同一推荐页内，保留原有整页防空策略。
- 下载：新下载及重试可限定 Wi-Fi，支持两种命名前缀、重试使用设置中的目标目录；对模块已记录的任务按完整 URL 精确去重（不是按文件内容哈希；签名变化视作不同 URL；配对实况素材不拆开去重）。新命名仍支持 Motion Photo 配对；旧任务不自动修改网络限制。
- 设置：文本搜索/定位设置项，5 个本地配置槽位（保存已应用设置、应用、删除）；配置文件与现有备份共用校验器。长按菜单可单独显示本地观看历史。原远程偏好/备份继续使用同一组新选项。
- MP3：`Mp3Export` 使用 MediaExtractor / MediaCodec 解码选中已下载媒体的音轨为 PCM16，`Mp3Encoder` 和 `mp3_jni.c` 通过 LAME C API 真实编码。仅接受单声道/双声道、8–48kHz、未加密音频，最长 30 分钟，超时/失败删除 MediaStore 未完成输出并保留源文件。桌面 JNI 编码成功，真实单/双声道 MP3 可被 ffprobe 与 ffmpeg 识别解码。**Android 构建为可选**：需自行提供符合许可、arm64-v8a 和 16 KiB 页兼容的共享 libmp3lame.so；没有把 x86 库放进 Android 工程。默认构建无 MP3 native 库，点选功能显示不可用提示。Android 解码与装载未验证。

## 可选 Android MP3 构建

需 Android SDK 37 / 项目原有 JDK、Gradle、AGP，安装可支持 16 KiB 页的 NDK 与 CMake 3.22.1。按照 LAME 的许可获取并构建独立共享库，确保 `libmp3lame.so` 的 SONAME、ABI、16 KiB 对齐及依赖可用。将其置于绝对目录 `/path/to/lame/arm64-v8a/libmp3lame.so`，执行：

```
./gradlew :app:assembleDebug -PydLameDir=/path/to/lame
```

没有提供这项参数时，构建原有纯 Java + DexKit 模块（不含 MP3 native 后端）。发布前需检查 APK 的 `lib/arm64-v8a` 是否实际含 `libydmp3.so` 与 `libmp3lame.so`，校验 ELF 对齐和加载、验证导出的 MP3。所需 LAME 库不在本归档内。参考 LAME API：https://github.com/lameproject/lame/blob/master/API ，LGPL 许可需在分发其库时遵守并提供相应源码/通知。Jump3r 高层入口使用 Android 缺少的 javax.sound.sampled，未加入该依赖。

## 验收矩阵

| 功能范围 | 本版状态 | 后续必须验证或完成 |
|---|---|---|
| 旧版推荐流过滤、UI 清理、下载、手势、弹幕、书签等 | 保留旧源码 | 旧版所有候选仍需真机回归 |
| 默认倍速、A-B、片头跳过 | 候选运行逻辑完成 | seek 校准及运行时播放事件、设置成功证据 |
| 进度/亮度/音量 | 独立手势工具已实现 | 设备权限、窗口亮度和实际 seek；全屏覆盖手势未做 |
| 重复、历史过滤 | 同页重复和本地已观看已实现 | 多页去重、真实跨日累计观看时长未做 |
| 本地历史、下载策略、五套配置、设置搜索 | 源码实现 | Android UI/文件/LSPosed 远程偏好测试；自定义任意文件名模板、内容哈希去重、常用菜单自定义排序未做 |
| MP3 | 原生编码桥真实桌面测试、Android 解码源候选 | Android ARM64 库、NDK、打包加载、设备验证；默认包不提供编码 |
| 最终画质锁定与预加载 | 保留已有上下层候选筛选 | 实际 ABR 最终决策、预加载使用码率证据 |
| 原生清屏继承、推广弹窗 | 保留已有模块清屏及指定弹窗 | 原生 CleanModeCommand 页面和优先级语义、其他弹窗 |
| 任意语音 VID 解析 | 保留已有已加载媒体严格匹配 | 合法宿主公开接口及运行证据；不猜测私有接口 |
| 后台音频 | 保留现有后台暂停/同作品续播候选 | 强制后台音频播放未完成 |
| 实况图片 | 保留标准 Motion Photo 封装 | 厂商私有格式、相册兼容 |
| 消息/缓存 | 保留原生设置、缓存状态、容量提醒 | 独立消息管理、缓存硬上限及完整任务证据；不直接删宿主私有文件 |
| 动态 Hook 修复、热重载 | 保留已有保护、四个缓存入口同进程重装 | 扩展全部动态入口、全部任务/监听器交接、API 102 真实代码热替换 |

## 验证记录

- JVM：`sh tests/run-jvm-tests.sh`，原有 290 + 新增 34 = 324 项通过。
- JNI 桌面：`sh tests/run-mp3-desktop.sh`，C 编译开启 -Wall -Wextra -Werror；使用容器本地 x86_64 LAME 共享库，单/双声道文件均经 ffprobe 检查实际 MP3 编码和声道，并经 ffmpeg 解码。不是 Android 编译或真机测试。
- 64 个主 Java 文件通过 Java 17 AST 语法解析（不是 Android 类型检查）。
- 一次最终 `./gradlew --no-daemon :app:assembleDebug` 失败于 Gradle wrapper 下载，`java.net.UnknownHostException: services.gradle.org`；未进入 Android 编译。本环境无现成 SDK/NDK/可用 Gradle 发行包，Maven 域名亦无法解析。没有 APK、设备实测、GitHub 上传或 CI 成功声明。

上面的阻塞项未完成，不能以 1.0 正式版命名或宣称全部功能可用。
