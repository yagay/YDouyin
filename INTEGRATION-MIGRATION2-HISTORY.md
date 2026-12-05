# YDouyin 1.0.0-migration2

基线 1.0.0-migrated，versionCode 22。保留 API 102、ARM64、包名、原有非 AI 功能与配置。

## 本次实际源码迁移
- GestureEngine: GestureControl 将独立工具区和双指原生播放画面的方向锁定、目标进度、亮度、音量计算及取消状态统一。原生触摸分发仍由已存在的物理 Hook 处理。保留双指捕获和单指原生刷视频。未新增未经确认的手势 Hook。
- FeedEngine: `filterAcrossPages` 独立默认关闭；仅主要推荐流入口，基于同一 fetch model 实例、不同 requestId、正值 requestItemCursor 与上页 cursor 精确相等、120 秒窗口等限制，记录最多 8 个数据源、每源 512 个 ID。规则更新清空。重复请求不会重复入账，整页保护仍生效。官方 APK classes35.dex 确认三个 getter 存在（见 evidence）；游标业务语义尚未真机验证，因此是候选，不声称全部数据流覆盖。
- MediaEngine: MediaJob 独立任务状态机，MediaTasks 记录当前进程最多约 100 条任务（不淘汰未完成任务），显示排队、运行、已返回、异常、取消、拒绝；支持取消尚未开始的任务，原子状态防止取消与启动竞态。长按菜单的下载管理开关同时显示媒体任务入口。已返回不等于媒体成功；系统下载继续使用 DownloadManager。未实现字节进度、运行中协作式取消、持久队列。
- RuntimeEngine: ManagedDialog 统一追踪模块自己创建的宿主 AlertDialog（8 个工具文件和停用确认），停用时尝试全部关闭，不处理原生弹窗。SettingsActivity 的独立模块进程弹窗不纳入宿主资源。仍然是终止式停用，未开启热替换。
- SettingsEngine: 新增第 120 项远程设置 filterAcrossPages，默认关闭；纳入已有统一注册表及 UI 绑定校验。

## 验证
原有 496 项 JVM 检查和新增 136 项（含 100 次任务启动/取消竞争）均通过；40 项桌面 SQL/设置检查通过；90 个生产 Java 文件由 javac parse 语法检查通过。上述不等于 Android 类型检查。最终 Gradle 构建结果见 tests/evidence/android-build-migration2.txt，未生成 APK，未上传 GitHub，未进行真机验证。

## 未完成且不能宣称完成
全部混淆 Hook 动态重定位、原生清屏继承/菜单数据模型、原生后台音频、引擎最终画质及预加载、任意语音 VID 在线解析、独立原生消息数据管理、磁盘硬限额、完整厂商实况格式、Android MP3 实测、全部手势冲突覆盖、跨所有数据源过滤、运行中媒体任务协作式取消/字节进度/持久化、实际 Hook 生效状态绑定、完整运行代次和代码热重载。上述依赖确切宿主调用关系、运行时证据或构建验证，不加入无作用开关。
