# YDouyin 1.0.0-engine — 通用 Hook / 动态 Hook 底层整合候选版

基线：1.0.0-unified。保留 com.yagay.ydouyin、LSPosed Modern API 102、ARM64、原有配置键和非 AI 功能。没有增加 AI 服务。

## 已迁移的生产源码

- HookRegistry → PhysicalHooks → HookDispatch：所有原生注册进入同一物理分发层，同一 Executable 只拥有一个框架 Hook；每个逻辑订阅有独立熔断、恢复及卸载句柄。
- MainActivity.dispatchTouchEvent：计时、分区长按观察优先于双指手势拦截；BaseListFragmentPanel.onVideoPlayerEvent：原生返回后先捕获播放会话，再执行完成动作；长按和分享面板先插入工具、再清理控件。
- 原生异常仍向上传播；订阅失败回退，不重复调用已经执行的原生方法。最后一项订阅移除才卸载物理 Hook；卸载状态不确定时拒绝新订阅。
- HostMethods：统一主 Activity 触摸、播放器状态事件、唯一结构匹配。按类型、参数、返回值、结构特征验证；拒绝歧义。
- HostDexSearch：主 APK + 含 DEX 的 Split APK 统一扫描；资源 split 跳过，扫描失败保守回退；所有桥接资源关闭。MappingCache 提升匹配器版本，首次匹配及重新定位可复用同一验证器。
- 动态修复扩展到推荐流补充入口、双击手势及其评论分发依赖、播放结束及暂停/下一条依赖、语音模型回调、引擎码率 reader 组成员。引擎 reader 组修复仅接受原成员，避免错映射。旧缓存/推广/原生时间/清屏弹幕/上层画质修复保留。稳定公开接口仍以反射签名重新校验为主，不假装全部 DexKit 动态。
- 播放会话：统一 Activity、panel、播放器实例、当前作品 ID、实际绑定 ViewHolder 校验，取消五分钟硬过期；主动操作仍要求前台焦点。更严格的身份校验可能导致未匹配时跳过操作，必须真机验证。
- 资源保护：停用时清除会话和语音弱引用；生命周期回调和扫描任务检查活动状态；诊断记录物理方法数、逻辑订阅数、共享方法数、调用次数、回退次数及熔断。

## 官方 APK 静态证据

上传的构建 410401：classes17.dex MainActivity.dispatchTouchEvent(MotionEvent): boolean；classes34.dex BaseListFragmentPanel.onVideoPlayerEvent(VideoPlayerStatus): void、getCurrentAweme、getCurrentViewHolderP、feedViewPagerContext、getActivityP；classes38.dex VideoPlayerStatus.getAwemeId(): String / getStatus(): int、IFeedViewHolder.getAweme(): Aweme。

## 不应标记为完成的工作

- 最终引擎画质锁定和预加载请求一致性尚未证明；仅共享候选策略和加强 reader 恢复。
- 原生清屏状态继承、原生听视频后台音频、任意语音 VID 在线解析、其他厂商实况封装、独立消息管理、磁盘容量硬限制仍未实现完整原生链路。
- 所有逻辑注册都经统一分发，但并非所有入口均具备 DEX 动态重新定位；部分异步功能仍有自己的状态及保护。
- 进程停用/资源释放仍不等同于 API 102 完整代码热替换；未启用热替换。
- JVM 检查包含测试替身与历史对照，不等同 Android 编译、设备运行或功能验收。

## 验证结果

- 455 项 JVM 检查通过（含 38 项新增物理分发检查及历史对照）；77 个生产 Java 文件通过语法解析，不是 Android 类型检查。
- 最终 `:app:assembleDebug` 构建尝试在 Gradle 9.4.1 下载阶段失败：`java.net.UnknownHostException: services.gradle.org`；未生成 APK、未做真机验证、未上传 GitHub。
