# YDouyin 1.0.0-consolidated — 六阶段整合候选版

基线：1.0.0-engine。保持包名、API 102、arm64、已有非 AI 功能和设置键；versionCode 20。此版本是源码候选，不是已验收的完整重构。

## 本轮真实迁移

1. Hook 与扫描：原有唯一物理 Hook 分发保持。HostDexSearch 在首次查询才打开桥接，重叠作用域共享同一 APK 路径组的 bridge，最后一个租约关闭；查询串行。首次扫描与自动修复统一到 HookRegistry worker。更新 matcher 版本使旧映射重新验证。没有将所有普通反射 Hook 改成 DexKit，仍无相同查询结果去重。
2. 播放：AwemeAdapter 缓存经过签名验证的作品 ID 方法，供播放、过滤、分享、工具使用；默认倍速显式设置时不再额外强制模块倍速继承（保留原生返回）；校准且同一有效会话的 A-B 循环优先于模块完成暂停/下一条，区间内优先于跳过片头。背景暂停复用现有身份校验。PlaybackPulse 统一三个原有轮询的调度，独立 cadence 和保护，停用时清除。不是原生事件驱动完整播放器，未实现引擎级最终画质或预加载锁定。
3. 生命周期：HostEvents 依 Application/SharedPreferences 对象身份各一个物理监听，多个逻辑订阅及独立保护，最后一个订阅退出注销；停止后 queued 媒体任务不开始，已开始任务允许结束。仍为终止式停用，没有完整代次/热替换。
4. UI 与过滤：保留现有手势、菜单、清屏 Hook；控件恢复与原比例加入共享调度；同一推荐批次使用同一份过滤配置（去重、已观看也纳入 FeedRules）。尚未建立独立手势/菜单/清屏状态机、跨页去重。
5. 媒体与数据：四处 MediaSaver 和两处 PlaybackTools 创建入口收敛至 HostAdapters（成功初始化后缓存）；六个任务执行器归并为 codec(2 workers)、transfer、retry、hash 四个独立通道。仅限制线程数，不是完整任务中心。观看历史采用模块自有 SQLite 表及索引，事务迁移旧 JSON、提交后移除旧副本；单条更新、1000 条上限、删除及迁移标记独立。降级到旧版本可能无法读取新的观看历史。书签/下载记录尚未迁移。SQLite 桌面 SQL 测试不能证明 Android 迁移成功。
6. 设置：12 个文本与数字字段统一默认值、输入、校验、保存、备份、恢复和配置方案（SettingsFields）；原有开关/Spinner 注册保留。尚未形成覆盖所有配置和 Hook 状态的注册表。新增 DEX 和事件总线诊断。

## 验证

- 496 项 JVM 检查通过，其中本轮新增 41 项播放策略与作品适配器检查；包含历史对照和框架 API 测试替身。
- 5 项桌面 SQLite SQL 断言通过；不等同 Android 迁移测试。
- 84 个生产 Java 文件语法解析通过；非 Android 类型检查。
- 最终 Android `./gradlew :app:assembleDebug --offline --no-daemon` 在下载 Gradle 9.4.1 时失败，UnknownHostException: services.gradle.org。未生成 APK、未做真机验证、未上传 GitHub。

## 尚未完成

完整 HookResolver 目标描述/真正动态重新定位、全部原生播放事件、画质与预加载一致性、原生清屏继承、原生听视频、语音在线解析、独立消息及缓存硬限制、完整厂商实况格式、Android MP3 依赖、完整模块代次和代码热替换、所有本地记录数据库化、统一全部设置与菜单模型、所有资源卸载验证。不能以源码迁移或测试替身代替功能验收。
