# YDouyin 1.0.0-migrated — 继续整合迁移候选版

基线：1.0.0-consolidated。versionCode 21，包名 com.yagay.ydouyin、API 102、ARM64、原有设置键及非 AI 功能保留。此版未完成 Android 编译或真机验收。

## 本次真实迁移

- DataEngine：LocalDataStore 统一管理 `ydouyin_history.db` v2；保留现有 watch 表和索引，增加 download_record / bookmark / progress 三张表。每类数据各有独立事务及持久迁移标记。保留旧副本直到成功提交，随后清理旧 JSON（失败时保留并记日志；标记防止再次导入）。下载记录最多 300 项、作品书签 100 项、进度书签 500 项、观看历史 1000 项。书签增删、进度更新及下载记录改用单条 SQL，不再通过旧弹窗的 JSON 快照整体覆盖。仅操作模块自己记录的下载 ID，不删除下载文件，不修改宿主数据库。升级前建议外部备份：v2 数据库不能保证旧版可读；旧 JSON 提交后会清除。删除历史仍清除模块记录，不删除官方历史。尚未 Android 迁移测试。
- SettingsEngine：SettingsRegistry 统一 84 个开关、23 个 Spinner 的 key、默认值、选项及范围；SettingsFields 保留 12 个文本/数字字段（共 119 项远程 UI 设置）。所有这些开关与下拉的运行读取、配置备份、导入、方案与 UI 同一套定义；数值读取使用字段校验。设置 UI 初始化核对全部 key，发现差异不静默继续。独立本地设置（菜单排序、WebDAV 历史、缓存预算等）、实际 Hook 生效状态仍非全部归入同一注册表。
- MediaEngine：4 个执行通道使用每通道 16 项等待上限、线程数分别 2/1/1/1；队列拒绝时提示用户，哈希及 WebDAV 测试恢复按钮状态。停止后不启动排队任务、停止继续提交重试项，已开始媒体任务允许正常结束，主线程回调统一受停用状态保护。新增入队/完成/拒绝/丢弃/未捕获异常及各通道队列状态诊断。计数 completed/finished 是任务返回次数，不是所有媒体成功次数。尚未完整持久任务队列、逐任务进度与取消。
- RuntimeEngine：HostEvents 集中跟踪 started/resumed Activity；BackgroundPause 删除独立 started 集合，播放器会话捕获允许唯一 resumed Activity 在弹窗夺焦时保持身份校验；多 resumed 时需窗口焦点。主动播放操作仍沿用原有校验。RuntimeCallbacks 释放失败纳入 HostResources 停用结果。停止仍为终止式，未开启代码热替换。已开始的下载重试在停用边界仍可能有一个系统下载任务提交成功但未能写入本地记录；原系统下载不取消。
- HookEngine：共享触摸三项、PlaybackSession 原生事件迁移到显式可重解析结构契约；主要推荐流入口修复时重新运行唯一签名匹配。已有 DexKit 动态修复保留。诊断区分 signature / structural-contract / resolver；稳定签名重装不宣传为 DexKit 重新扫描。新 matcher 版本验证旧缓存，保持一个原生方法一个物理 Hook 的分发。其余固定签名入口未全部转为动态定位。
- FeedEngine：一批推荐流过滤一次读取有界观看 ID 集合，替代对每条作品反复访问 SQLite；保持同页重复过滤，未扩大到未经确认的跨页数据流。

## 验证

- 原有 496 项 JVM 回归检查通过（含历史对照及 API 形状替身）；不是 Android 集成测试。
- 40 项桌面 SQLite SQL 及设置绑定静态检查通过，包含 v1/v2 建表、保留旧记录、排序、更新、删除、上限、事务回滚和 UI key 覆盖。没有验证 Android SQLiteOpenHelper 实际执行或所有 JSON 迁移分支。
- 86 个生产 Java 文件语法解析通过（不含 Android 类型检查）。
- 最终 `./gradlew :app:assembleDebug --offline --no-daemon` 在下载 Gradle 9.4.1 时失败：UnknownHostException: services.gradle.org。未生成 APK、未上传 GitHub、未进行真机验证。

## 仍有未完成事项（不将统一架构等同功能完成）

最终画质和预加载锁定、原生清屏继承、官方后台音频服务、任意语音 VID 在线解析、独立消息数据管理、硬磁盘限额、完整厂商实况格式、Android MP3 依赖与编码实测、全部 Hook 真实动态重新定位与事件驱动、完整手势/菜单状态机、跨页去重与多数据源、逐任务进度和取消、Hook 状态映射、完整运行代次及代码热重载、Android 真机验证。
