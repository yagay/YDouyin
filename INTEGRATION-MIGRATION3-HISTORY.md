# YDouyin 1.0.0-migration3

基于 1.0.0-migration2；versionCode 23。保留包名、API 102、ARM64、已有设置及非 AI 功能。

## 实际源码修改
- MediaJob: 统一协作式取消、进度、成功/失败和提交屏障。AAC、MP3、标准/三星动态照片在安全检查点取消，发布 MediaStore 文件前锁定提交；未发布输出继续执行原有清理。文件查重支持按读取字节进度和取消；上传显示已写入请求的字节，不等于服务端提交；上传启动后不强制取消。进度通过媒体任务列表刷新读取，不是自动刷新。系统下载任务仍由 DownloadManager 管理。
- LocalDataStore V3: 增加 media_journal，保留 V1/V2 原有表；持久保存四类本地转换请求、源下载 ID、状态和时间。进程中断可从历史/恢复入口经用户确认重新提交；核实来源属于模块下载记录，且文件可读取。恢复从头开始，若上次已输出但未记账可能生成第二份文件，不覆盖原文件。保留最多 100 条终态、256 条未确认任务；超限需清理记录。WebDAV 凭据和网络任务不持久化、不自动重放。Android 数据库升级及任务恢复尚未真机确认。
- HookFeatureStatus: 在原有长按诊断开关下增加 21 组设置与 GuardedHook 注册、调用、异常及熔断计数；调用不是功能实际效果。尚不是全部 120 项设置的生效绑定。
- NativeObservations: 实际重新扫描上传 APK，确认清屏服务接口与实现以及 ListenAwemeAudioService 生命周期签名（见 tests/evidence/native-observations-contracts.txt）。只读统计原生清屏查询和听视频服务 create/start/bind/destroy，使用结构契约 Hook，不发送命令、不调用服务、不记录作品或用户数据；仅主进程，且现有 diagnostics 开关启用时计数。这不是原生清屏继承或后台音频接入。
- SplashGate、首页标签：稳定原生名称、类型及签名的结构契约重新定位；不是新增混淆 DEX 解析。仍使用统一物理注册中心。

## 验证
原有 632 项 JVM 检查 + 328 项新增检查 = 960 项通过；40 项原 SQL/设置检查 + 13 项媒体记录 SQL 检查 = 53 项通过。93 个 Java 文件 javac parse 通过，非 Android 类型检查。最终 Gradle 构建失败：UnknownHostException services.gradle.org，未生成 APK、未上传 GitHub、未真机验证。测试原始输出见 tests/evidence/。

## 仍未完成
最终引擎画质锁定及预加载一致性、原生清屏继承及菜单数据模型、原生后台音频、任意语音 VID 在线解析、更多厂商实况格式、独立消息管理、磁盘硬限制、所有混淆 Hook 真正重新定位、全部设置实际效果绑定、完整运行代次及代码热重载、Android MP3 库打包与真机验证。媒体网络任务持久队列与运行中取消未完成；本地任务持久记录支持手动重提而非断点续转。无法凭静态签名确认宿主原生调用链，禁止把只读观测、候选入口、语法检查视为完成。
