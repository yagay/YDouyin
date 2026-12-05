# 非 AI 功能对照（0.7.0）

基线：YDouyin 0.6.0 完整源码与官方抖音 41.4.0（410401）APK 的 DEX 静态检查。以下“源码接入”不代表 Android 编译或真机验证。无 AI 生成、对话、推理、云端 AI 功能；原有过滤 AI 互动内容的规则不是 AI 服务。

| 项目 | 已有及本次补充 | 未完成／需验证 |
|---|---|---|
| [抖仙人](https://github.com/1zzzzzlll/douyim) | 过滤、清屏、媒体保存、0.6 码率候选筛选 | 播放引擎和预加载强制画质、暂停恢复控件、原视频音轨 MP3 转码 |
| [FreedomPlus](https://github.com/hsien926/FreedomPlus) | 定时退出、媒体、手势；0.7 同分辨率最高刷新率请求、已完成下载的手动 WebDAV PUT、下载任务管理 | WebDAV 配置历史/连接测试、空闲退出、开屏广告、弹窗；系统层强制刷新率未做 |
| [抖柚](https://github.com/twyora/DouyinEnhancer) | 部分清屏、倍速、评论媒体；0.7 播放进度读取候选 | 清屏继承、前台续播控制、语音 ID 解析 |
| [zen](https://modules.lsposed.org/module/io.github.k7767c.zen/) | 过滤规则、独立图标透明度、复制链接净化；0.7 原生长按及分享面板按标签隐藏、宿主进程诊断分享 | 全局弹窗、角标、混淆映射外置、自动自检和热换代、完整顶部底部透明度 |
| [Douyin NoCrop](https://github.com/dunxuan/io.github.dunxuan.douyinnocrop) | 分析渲染视图和真实视频宽高机制 | 未接入原比例；须确认渲染视图、场景和真实尺寸回调、视图回收恢复；热重载未接入 |
| [Doula](https://github.com/jhihhe/Doula-Douyin-LSPosed) | 播放时间、手势、部分透明度 | 彩虹弹幕、消息、隐私、顶底栏透明度；只公开说明而非模块源码 |
| [DouAi](https://github.com/yudigaga/DouAi) | 只参考非 AI 播放工具：已具作品书签、字幕搜索、自动连播，0.7 增加进度书签及原生章节信息 | 章节跳转及书签恢复播放（seek 单位未确认）；AI 明确排除 |
| [Dou+](https://github.com/ldykxmm/dou-plus) | 图集/实况/视频保存、0.7 下载任务管理 | 实况图片文件配对、批量重试、下载格式准确性 |
| [DouZeng](https://github.com/Liberations/Douzeng) | 原生缓存数量 Hook | 完整离线缓存面板及行为验证 |

## 0.7.0 实现说明

- 高刷新率：Android Window preferredDisplayModeId 请求同分辨率最高模式；关闭或 Activity 暂停时尽量恢复宿主原配置，系统电源、温度等限制仍然生效。
- 菜单：独立于媒体解析安装 Hook；仅在两种目标对话框按精确文本及单标签可点击行识别，识别不出就保留原样；离开时恢复。没有全局拦截触摸。默认所有清理项关闭。
- 下载：保存媒体进入系统 DownloadManager，宿主本地记录最近 300 个模块下载任务 ID。支持查询状态、打开成功文件、取消尚未完成的任务及移除模块记录。新任务名称加入随机后缀防重名。旧版本下载不会自动补记。
- 音乐：读取当前作品已经提供的 Music.playUrl。按现有 URL 文件扩展名选择文件类型；不是当前视频音轨转换，也不承诺为 MP3。
- WebDAV：下载成功后手动选择上传，使用用户输入的 HTTPS 目录和可选 Basic Auth，保留标准证书验证，不跟随重定向，发送 If-None-Match: * 请求服务器拒绝覆盖；不存凭据、不自动上传。服务器需支持 PUT 和条件请求，实际连接未测试。
- 进度：动态查找 BaseListFragmentPanel 唯一 IPlayerManager getter，核对当前作品、事件作品和 Activity。仅当运行时 getter 返回有效毫秒位置和总时长时允许保存。章节展示 APK 原始时间戳，未确认其单位前不执行 seek。
- 诊断：日志统一进入 LSPosed 日志与宿主内存 400 条滚动记录；长按入口开启后分享最近记录。报告不包含账号、媒体 URL、口令或异常原始消息。宿主进程退出后内存记录清空，长按入口失败时仍可通过 LSPosed 查看日志。
- 配置：新增开关自动进入原有设置备份、恢复与远程偏好同步；新增功能默认关闭或由用户主动操作。

## 验收范围

- APK 静态 DEX：确认 41.4.0 存在 `CommonShareDialog.show()`、`LongPressPanelFragmentImpl.onStart()`、`Music.playUrl`、`Aweme.chapterList`、`ChapterInfo.desc/timestamp`、`BaseListFragmentPanel.onVideoPlayerEvent`、唯一零参数 `IPlayerManager` getter、`PlayerManager.getCurrentPosition/getDuration`。这些仅证明签名存在，不证明运行时命中或生效。
- JVM：原画质与链接 10 项、新 WebDAV 地址 10 项检查通过；Java 17 语法解析通过（不是 Android 类型检查）。
- 未执行 assembleDebug：当前环境无 Android SDK/Gradle 缓存。未接入真机、未验证 WebDAV 服务器、未上传 GitHub。本版是源码候选，不是全部上游功能完成版。

## 0.8.0 增量验收（覆盖上文 0.7 状态）

APK 41.4.0 静态签名确认：`EnterHomeSplashAdTask.canShowBySync(PopViewContext)`、`AppForegroundSplashAdTask.canShowBySync(PopViewContext)`；`OfflineKevaUtils.INSTANCE/getLocalVideoCount/isOfflineAutoDownloadEnabled`；`MainTitleBarContainer` / `MainBottomTabContainer` 构造器；`BaseListFragmentPanel.getCurrentViewHolderP`、`VideoViewHolder.getAweme/getPlayViewContainer`、`PlayerManager.getVideoWidth/getVideoHeight/isPlaying`；`KeepSurfaceTextureView`。参考抖音不裁剪模块公开说明中的内接矩形方法，独立实现当前容器识别及恢复逻辑，并未直接复制上游源码。存在这些签名不代表功能真机有效。

| 项目 | 0.8.0 实现 | 仍未完成或需确认 |
|---|---|---|
| 抖仙人 | 未播放时恢复右侧控件；AAC 原音轨 M4A 分离 | 播放引擎/预加载固定画质，准确区分暂停与缓冲，MP3 编码 |
| FreedomPlus | 空闲退出、开屏广告条件候选、WebDAV 目录记忆与 OPTIONS 测试 | 其他推广弹窗、系统层刷新率、多个服务器历史、真机验证 |
| 抖柚 | 保留旧倍速、清屏弹幕、评论媒体 | 清屏跨作品继承、前台续播控制、语音 ID 解析 |
| zen | 独立顶部/底部栏透明度、独立扫描异常隔离、两项运行熔断 | 角标逐项过滤、全局推广弹窗、版本映射缓存、自检修复、热换代、完整熔断覆盖 |
| Douyin NoCrop | 当前唯一渲染视图原比例内接布局候选及恢复 | 真机验证多种 Surface/Texture/横屏/全集场景、缩放渲染引擎级适配 |
| Doula | 顶底栏透明度、完整比例候选 | 彩虹弹幕、消息与隐私功能（仅公开功能说明） |
| DouAi | 保留进度书签/章节查看，不调用未知单位的 seek | 原生章节时间戳单位及 seek(float) 语义验证；跳转未实现；AI 排除 |
| Dou+ | 实况图同名配对，失败下载重试 | 系统厂商实况图封装、实际媒体格式识别、失效 URL 自动刷新 |
| DouZeng | 增加原生离线缓存状态面板 | 原生缓存任务列表、下载操作、清理与容量管理 |

原比例候选受当前活动作品、唯一 renderer、FrameLayout 和居中布局限制；匹配不出则不改。未播放状态可能包含缓冲而非用户暂停。WebDAV 记忆仅一个目录，关闭记忆并确认上传时删除。批量重试使用新文件名，可能无法保留原实况配对名称；不自动删除失败记录。新功能均默认关闭或用户显式触发。

本版不宣称全部完成。44 项 JVM 断言和 34 个 Java 文件语法解析通过，不是 Android 类型检查或编译测试。Android SDK 不存在，未运行 assembleDebug，未上真机，未修改 GitHub 仓库。后续验收须先安装 APK 并采集 Hook 诊断。

## 0.9.0 增量实现与剩余范围（覆盖上文状态）

- 抖柚：语音评论 ID 解析已接入，按 `CommentAudioStruct` 字段类型唯一匹配，再调用真实 `getVid(): String`。仅复制当前选中且已经加载的语音 ID，不请求私有 API，不保证能由 ID 下载语音。媒体解析和语音入口相互隔离。
- DouZeng：离线缓存状态增加原生 `OfflineDownloadCenterActivity` 入口；先验证类及 Intent，使用抖音本身的任务页面处理缓存。该 Activity 在 APK 中确实存在，但尚未真机确认其启动参数/内部功能，未实现自建任务列表或容量管理。
- zen/Doula：`socialnotice.view.diyview.BadgeView` 构造及 `setBadgeCount(int)` 后隐藏指定通知角标，只控制可见 Alpha，不改变未读计数；关闭或 detach 恢复原 Alpha。未覆盖其它类型角标、消息设置或推广弹窗。
- FreedomPlus：最近 10 个 HTTPS WebDAV 目录，去重、选取、清除历史；迁移旧单目录配置。凭据不保留，不记当前目录时保留之前的历史，用户可以手动清除。修复暂停恢复右侧控件误影响顶底栏。
- 动态 Hook：新增同 APK 安装身份（版本、更新时间、路径、大小、修改时间）及 matcher schema 的本地映射缓存，覆盖 4 个缓存入口、双击及评论分发、播放结束暂停和自动下一条；签名失效/宿主更新时重新扫描。不是 APK 内容哈希，不能证明任意被篡改 APK 一致。双击、播放结束动作连续 3 次异常时停用并清除对应映射，下次进程启动重新扫描；推荐流连续异常停用。独立模块初始化互相隔离，已有偏好热更新保留。不是整个模块代码热替换，也不是所有 Hook 熔断。
- 播放结束动作修复：主线程、有窗口焦点、当前作品 ID 与事件一致时才执行；避免旧作品结束误暂停当前作品。

### 未完成（不计入已实现）

引擎/预加载固定画质，章节跳转及书签恢复（seek 单位未确认），原生清屏跨作品继承、前台续播策略、全局推广弹窗与所有角标、彩虹弹幕、语音 VID 对应的媒体地址解析、MP3 编码、厂商实况封装、消息及隐私、原生缓存中心真机验证及独立容量管理、所有动态映射与全部 Hook 熔断覆盖、代码级热重载。没有接入 AI 功能。

### 验证

原始官方 APK 41.4.0（410401）DEX 静态确认 `CommentAudioStruct.getVid`、`Comment.commentAudio` 类型、`OfflineDownloadCenterActivity` 和 `BadgeView.setBadgeCount(int)`。JVM 52 项断言（原有 44 + 新 WebDAV 历史 8）；38 个主源码 Java 文件语法解析通过。无 Android SDK，未运行 Android 类型检查/assembleDebug/真机验证，未上传 GitHub。

## 0.10.0 增量实现（覆盖此前状态）

沿用 0.9.0 完整工程，APK 41.4.0（410401）静态 DEX 复核。以下是源码实现，未进行 Android 构建及设备验证。

| 范围 | 本轮实现 | 仍未完成／限制 |
|---|---|---|
| 播放工具 | `PlayerManager.seek(float)` 原生调用观察、两次无歧义位置校准，进度书签手动恢复、章节跳转候选 | 需设备产生校准样本；实际会话对象可能不是该类；不做跨作品自动跳转，不保证原生事件命中 |
| 画质 | 新增 `SimVideoUrlModel.bitRate` 的三个非静态 List 读取方法候选，按 `hitBitrate` 的接口类型和宽高码率方法验证候选 | 非 ABR 锁定，不保证预加载、引擎最终画质；独立开关默认关闭 |
| 清屏 | 长按→播放工具→模块清屏，独立于原生清屏，首页同一 Activity 跨作品继承、离开页面恢复原控件 | 仅已识别右侧和顶底栏，非原生清屏状态同步；Activity 重建时清除 |
| 后台播放 | 最后一个宿主 Activity 停止时按已识别的原生暂停入口请求暂停，验证当前作品 | 不主动自动续播，不强制音频焦点；系统和宿主行为仍需实测 |
| 弹幕 | normal / skity RenderItemAdapter 唯一 CharSequence 构造参数，纯 String 文本候选增加单色 ForegroundColorSpan，不碰已有富文本 | 真实渲染器可能忽略颜色，非逐字彩虹渐变，需真机 |
| 映射与熔断 | 清屏弹幕、原生时间、上层画质三个入口新增版本映射复用和失败清除；增加独立运行熔断 | 引擎画质映射仍每次扫描，全部 Hook 覆盖与代码热替换未完成 |

### 校准与跳转约束

开启设置“进度跳转”，选普通 10 秒以上视频，拖动两次原生进度条。观察请求前后真实播放位置，排除小移动、边缘位置、不同作品、不同播放器实例、时间过久及单位歧义。两次不同目标的归一化位置至少差 12%，仅在同一进程内记住校准。使用书签跳转时先关闭对话框，检查 Activity 焦点、播放器类、作品 ID、总时长，执行一次原生 seek；随后验证位置，异常时清除校准。章节原生 `ChapterOuterSeekBar` 使用 `com.ss.ugc.aweme.ChapterInfo.timestamp` 除以视频时长的比例，模块还要求 Aweme.duration 与当前播放器总时长吻合，才展示并使用毫秒时间。未校准时只允许查看或复制。校准和章节均为候选，不将静态签名当作真机证据。

### 剩余

- 最终 ABR／引擎画质与预加载一致性、真实原生清屏继承、完整前台续播策略。
- 指定推广弹窗与剩余角标；不全局屏蔽安全、账户或隐私提示。
- 真实彩虹弹幕渲染验证；语音 VID 到合法已授权媒体地址解析；MP3 编码；厂商实况格式。
- 消息管理与隐私选项、原生离线缓存容量管理；未直接修改宿主私有缓存。
- 完整动态映射、全部 Hook 熔断、模块代码级热替换仍未完成；已有远程设置热更新。
- 无 AI 功能。未修改 GitHub。未执行 Android 类型检查、构建、设备测试。

验证：52 项既有 + 36 项 seek 单位 JVM 断言通过，42 个主源码 Java 文件语法解析通过（不等于 Android 类型检查）。

## 0.11.0 增量实现与剩余边界（覆盖以前的状态）

基线 0.10.0；复核官方 APK 41.4.0/410401。继续排除 AI 功能，保留已有代码和设置。新功能默认为关闭或手动触发。

- 前台续播：`PlayerManager.resumePlay()`、`isPrepared()`、`isPlaying()`、实际进度及总时长已在 DEX 静态确认。只在模块成功暂停后产生短时单次恢复票据，核对 Activity、Panel、Player 对象、作品 ID、时长和进度；不主动恢复手动暂停、不同作品、来电、锁定、画中画、已有其他音频的情况。由于原生暂停可能异步以及系统焦点尚未恢复，可能安全地跳过续播。候选实现，需真机验证。
- 逐字彩虹弹幕：使用 Android ICU 字符边界分段，对原有纯文字入口按色板应用不同 ForegroundColorSpan；不破坏组合字符/Emoji，已有富文本保持不变。normal/skity 渲染器是否读取 span 仍待验证。
- 角标：已有 socialnotice BadgeView；增加独立 DuxBadgeView（`setCount(int)`、`setMode(int)` 和构造器）开关，隐藏 alpha、不变更计数；关闭/脱离恢复，异常隔离。Dux 是通用组件，因此可能影响多个页面，默认关闭。
- 消息与隐私：长按菜单新增原生隐私、通知、免打扰、折叠通知及缓存中心快捷入口；已确认类名存在，启动参数/原生流程需要设备验证，不伪造权限、已读状态或账户设置。不包含自定义批量消息处理。
- 缓存：通过原生 `setCacheCount(int)`、`setIsAutoCleanCache(boolean)` 手动配置条数和清理策略，用户确认后执行。原有条数覆盖与强制原生开关解耦：如果此前依赖非零条数自动强制开启，请另外打开“同时覆盖原生缓存开关”。默认不强制覆盖宿主开关。未实现按字节的容量硬限制，不扫描/删除宿主私有文件。
- 画质：引擎三个码率读取入口增加整组版本映射缓存，签名校验、不完整映射失效重扫、运行熔断清除映射。作品信息新增播放器实际报告的宽高，不拿候选码率冒充实际画质。尚不能证明 ABR/预加载锁定。
- 动态照片：下载管理→已完成同名 `liveN.jpg` / `liveN.mp4` → 更多 → 合成动态照片。参照 Android Motion Photo 1.0（https://developer.android.com/media/platform/motion-photo-format）独立实现 JPEG APP1 XMP 元数据和原 MP4 追加封装。校验唯一配对、实际 JPEG、有效视频轨、长度及文件头，已有 XMP/MPF 或不支持格式时拒绝；使用 MediaStore 新文件并保留原件。限制 JPEG 24 MiB、MP4 128 MiB，不转码，未支持厂商专用 HEIC/私有封装，相册识别需真机验证。JVM 测试与真实 JPEG/H.264 MP4 文件封装检查通过。

仍未完成：最终 ABR/预加载固定画质、原生清屏状态继承、指定推广弹窗、语音 VID 到媒体地址、MP3 编码、厂商私有实况格式、独立消息管理和字节级原生缓存容量、全部 Hook 熔断及完整映射、模块代码热替换。MP3 需要额外原生编码器或 Android 兼容库，不能将 AAC 改名为 MP3；本版未引入未经构建验证的新依赖。以上功能不能算已完成。

验证：原 88 项 + 新 27 项 JVM 检查，共 115 项通过；47 个主源码 Java 文件语法解析通过；真实 JPEG/H.264 MP4 封装检查（JPEG 可解析、嵌入视频字节完全一致）通过。未运行 Android 类型检查/assembleDebug、未安装到真机、未上传 GitHub。

## 0.12.0 增量验收（覆盖此前状态）

基线：0.11.0 完整工程及官方抖音 41.4.0 (410401) APK。无 AI 功能；新增可选用户功能默认关闭。

| 范围 | 0.12.0 实现 | 尚未验证／限制 |
|---|---|---|
| 推广弹窗 | 四类独立开关：红包、回流红包、分享优惠券、地点优惠券。DexKit 查找具名 registry 的 getTask，按实际调用的构造器、BaseStateTask 子类、canShowBySync(PopViewContext):boolean 唯一定位，不执行 registry 工厂，缓存方法签名 | 41.4.0 DEX 静态确认注册器与目标类（X.1DSu、X.1DSx、X.0kV2、X.1XXi）；尚未在设备上验证 DexKit 调用结果、任务调度及异步路径。不是全局对话框拦截，不影响支付、登录、风控、安全或隐私提示 |
| 语音评论 | 查找 AudioCommentComponentV2 中唯一同时读取 CommentAudioStruct 和 VideoModel 的实例回调，唯一字段类型校验；仅保留最近 120 秒的一个弱引用及 VID。原生 VideoRef 视频 ID 必须与选中评论 VID 完全相等，明确 audio 类型、未加密、HTTPS、可识别音频后缀；由用户点击保存原生已加载的语音媒体 | APK 存在模型和字段，但实际 VID、类型、URL 格式及回调时机需设备验证。没有请求私有 API、破解加密、记录地址、复制令牌或自动下载；如果缺少任一证据安全跳过。不是任意 VID 在线解析器 |
| 离线缓存 | DexKit 通过 `has_cache_bytes` 精确字符串找唯一 long getter，在已有离线面板显示原生记录的字节和 MiB | DEX 证据：OfflineKevaUtils.LJII() 读 `has_cache_bytes`；不是逐文件实际占用，也不是强制容量限额；不扫描或删除私有缓存 |
| 动态映射 | 匹配器身份加入模块 0.12.0、宿主 base/split APK 文件身份和手动重扫 token；设置页增加“重新扫描动态 Hook（下次启动）”，不清除功能设置或下载记录；新增三个独立映射入口 | 仅 base APK 进行既有 DexKit 扫描；split 身份用于失效检测，不保证 split 中的候选可被发现；不是全部混淆类通用自修复 |
| 拦截器异常保护 | 所有源码中的 29 个 `.intercept` 注册位置统一接入 GuardedHook，每个运行时注册实例独立三次连续异常熔断；保护前后处理，确保下游调用最多一次；保留真实下游异常；回退原始返回值或尚未调用时执行原始链。诊断记录每个保护器的错误计数和熔断状态，新增语音/推广熔断清理自身映射 | 已经内部捕获异常的旧功能仍依赖其原熔断和诊断；Activity 生命周期、异步 Runnable、UI 回调以及 VM 致命错误不是 interceptor，未全部纳入。无法撤销模块已执行的所有副作用，不承诺进程崩溃绝不会发生；未进行真机 API 验证 |

API 102 热更新参考：https://libxposed.github.io/api/io/github/libxposed/api/package-summary.html 。保持 `autoHotReload` 未开启，避免旧代 Activity 回调、Handler、监听器、视图与扫描线程残留；已保留远程偏好热更新。真正代码换代需要生命周期解绑、线程退出、旧 Hook 交接以及真机回归，不将手动重新扫描称为代码热重载。

MP3：尝试获取官方 LAME 3.100 源码归档（官方 SHA-256 `ddfe36cab873794038ae2c1210557ad34857a4b6bdc515785d1da9e175b1da1e`），下载失败，未引入未验证的依赖。保留已有真实 AAC/M4A 导出；MP3 编码未实现。

剩余未完成：最终引擎 ABR 与预加载画质一致性、原生清屏继承、推广弹窗其余类型与上述四项真机验证、语音 VID 的在线解析及上述本地解析真机验证、MP3 编码、厂商私有实况格式、独立消息管理、按字节原生缓存硬限制、未捕获的异步/生命周期异常覆盖、完整动态映射和代码级热替换。无 AI。没有将任何候选开关或语法检查当成已有效的功能。

验证：115 项既有 JVM 断言、42 项 GuardedHook（公共 API 形状的测试替身，不是 LSPosed 真机）、15 项语音媒体 URL 检查，共 172 项通过；52 个主源码 Java 文件语法解析通过。当前无 Android SDK/NDK/Gradle 缓存，未进行 Android 类型检查、assembleDebug、设备验证或 GitHub 上传。

## 0.13.0 增量验收

基于 0.12.0 完整工程修改；不移除既有功能，不增加 AI。

- `RuntimeGuard`、`RuntimeCallbacks` 统一保护模块自有 Handler、偏好监听、生命周期回调。覆盖 FeedAppearance、OriginalAspectHook、BackgroundPause、RefreshRateHook、WatchTimer、NoticeBadgeHook、PlaybackSession。连续三次可恢复异常会关闭对应回调所有者，清空其消息队列，解绑已登记的生命周期/偏好监听，并执行尽力恢复。FeedAppearance 和 NoticeBadgeHook 保留视图监听引用并解绑，MenuCleanup 增加独立布局回调熔断及恢复。诊断增加运行回调异常次数与状态。不能捕获 VM 致命错误，也未覆盖所有自定义异步 IO、扫描器或宿主回调；拦截器仍由 0.12 的 GuardedHook 保护。
- ExtendedHooks 的离线缓存、双击、完成播放入口在安装失败及外层拦截器熔断时清除对应映射，下次启动重扫。此前内层熔断仍保留。并非在运行中自动重装全部 Hook。
- 新增缓存容量提醒（0–102400 MiB）：原生缓存状态面板→缓存策略→缓存容量提醒。以宿主报告的 has_cache_bytes 为准，仅面板内显示是否达到阈值；非自动通知、硬上限或清理功能。阈值存于宿主本地偏好，不进入远程配置备份。
- 官方 41.4.0 APK DEX 检查发现 ICleanModeService/CleanModeService、CleanModeCommand、CleanModeComponent 和 FeedScrollCleanModeMobComponent；原生命令涉及页面标识、优先级与场景，未确认调用语义前不强制重放原生清屏命令。模块已有清屏继承保留。
- 查询 libxposed API 102 热更新说明：https://libxposed.github.io/api/io/github/libxposed/api/package-summary.html 。虽然本次为主要生命周期资源增加解绑能力，扫描线程、所有 Hook handle、媒体 IO 执行器等尚未全部交接；保持 autoHotReload 未开启，不声称真正代码热更新完成。
- MP3 软件编码器尝试访问 Maven Central AAR 失败（DNS 不可解析），未添加未经验证的依赖，保留真实 M4A 导出。

验收：原有 172 项 + RuntimeGuard 20 项 + CacheBudget 13 项，共 205 项 JVM 检查通过；55 个主源码 Java 文件语法解析通过。RuntimeCallbacks Android API 类型与设备生命周期行为尚未验证；无 Android SDK/NDK，未执行 assembleDebug、真机测试或上传 GitHub。

尚未完成：最终 ABR/预加载画质一致性、原生清屏继承、剩余推广弹窗、语音 VID 在线解析、MP3 编码、厂商私有实况封装、独立消息管理、缓存字节硬上限、全部异步覆盖及映射自修复、代码热更新。旧候选 Hook 的设备验证仍未完成。

## 0.14.0 增量验收（覆盖以前的状态）

基线 0.13.0，沿用 41.4.0/410401 静态签名，保留已有功能，不加入 AI。

- `RepairSlot` 持有每个离线缓存 Hook 的卸载句柄和安装代号。`cache_count`、`true_cache_count`、`cache_btn_status`、`user_enable` 四个入口在 GuardedHook 外层熔断后，清除映射，串行扫描工作线程延迟至少一秒执行卸载、强制忽略旧缓存重新进行 DexKit 唯一匹配及签名校验、安装新拦截器。每入口每进程仅一次自动修复；不复用已经关闭的 DexKitBridge，不并行执行初始扫描和修复。旧代的迟到信号、重复请求被忽略；首次安装失败不冒险重装，旧句柄卸载失败则不安装替代，第二次熔断继续原生链回退。该机制不能保证修复由偏好类型等非映射原因造成的故障。框架实际 unhook 行为待设备验证；不是全部 Hook 或代码级热更新。
- `MappingCache` 读写前检查当前缓存身份，避免同进程已换代对象继续使用不同身份的映射；SharedPreferences 并非跨进程事务数据库，不保证跨进程原子隔离。
- `QualitySelection.selectComplete` 统一上层 VideoUrlModel 和引擎 SimVideoUrlModel 的完整候选验证；未知尺寸、码率等保留原列表，而不是上层忽略未知条目、引擎保留的不同策略。原来近似画质排序及独立引擎实验开关保留。`QualityAudit` 独立计数并显示最近一次实际筛选的候选尺寸和码率，不记录媒体 ID、URL 或作品内容，也不把候选结果当作实际播放分辨率。最终 ABR 和预加载锁定尚未完成。
- 查询 MP3 编码依赖：Maven Central 有 Java LAME 移植及 Android LAME 候选（https://central.sonatype.com/artifact/de.sciss/jump3r/1.0.5、https://central.sonatype.com/artifact/com.fpliu.ndk.pkg.prefab.android.21/lame/3.100）；当前没有经过 Android 构建、API、许可证集成及 ABI 验证，故未引入依赖或声称 MP3 软件编码完成。
- 剩余：最终引擎画质锁定及预加载一致性，原生清屏继承，其他推广弹窗，语音 VID 在线解析，MP3 软件编码，厂商专用实况封装，独立消息管理，缓存硬上限，其他 Hook 的同进程修复及完整代码热重载。API 102 autoHotReload 仍未开启。
- 验证：205 项既有 + 32 项 RepairSlot + 15 项画质一致性/诊断 = 252 项 JVM 检查通过；57 个 Java 主源码文件语法解析通过（非 Android 类型检查）。未进行 assembleDebug、设备验证、GitHub 上传。

## 0.15.0 本地功能扩展

基线 0.14.0。继续保留已有 Hook，不增加新宿主混淆入口、不加入 AI。本轮本地功能扩展不代表上游剩余功能已完成。

- 下载管理支持文件名（不区分大小写）、状态、扩展名类别组合筛选，按最近/最早/名称/已下载大小排序。筛选内显示记录数量及 DownloadManager 报告的已下载字节总和，非真实磁盘占用；未知字节不计入，扩展名分类不是内容探测。返回详情、刷新和重试保留筛选；退出后重新打开管理默认全部。批量重试仅针对当前筛选的失败任务，保留原先最多 50 项和确认流程。
- 作品书签按标题/ID 搜索；新增全部进度书签页面（最多 500 条），可查看时间、打开原作品或删除书签，支持清理无法打开的旧作品记录；不自动执行 seek。已有作品标题可辅助显示，否则显示 ID。增加复制当前作品 ID。所有数据保持宿主本地。
- 计时可选同进程累计首页 resumed 时间，离开首页或退后台暂停累计，重新进入继续；进程重启、修改计时设置或达到退出阈值成功将任务移到后台后重置。另可选观看/空闲阈值前一分钟 Toast 提醒。默认关闭新增开关，保留原连续计时模式；并非跨天用量统计，不保证所有页面或多窗口场景。
- 验证：既有 252 项 + 新增 38 项 JVM 检查，共 290 项通过；59 个 Java 文件通过语法解析。没有 Android SDK/NDK，未执行 Android 类型检查、构建、真机验证或 GitHub 上传。上文 0.14.0 剩余的引擎/预加载锁定、原生清屏、弹窗、语音在线解析、MP3、厂商格式、消息管理、缓存硬上限、全量自动修复及代码级热重载仍未完成。

## 1.0.0-rc1 整合验收（覆盖 0.15.0 状态）

本轮新增播放策略、本地历史与过滤、手势工具、下载策略、配置槽位和可选真实 MP3 编码链路。所有旧候选保留。详见 `INTEGRATION-STATUS.md`（包含完整验收矩阵、可选 MP3 构建要求、明确未完成的事项和本轮测试记录）。不加入 AI，不将候选或桌面测试当作 Android 验证。

## 1.0.0-rc2（最新）

在 rc1 上新增双指视频区域手势、自定义工具菜单、命名前缀、SHA-256 文件查重、两类推广任务及六个推广修复槽、三星 SEF 实况封装候选、原生私信页面和缓存准入候选。既有功能保留，无 AI。详见最新 `INTEGRATION-STATUS.md`；仍未完成全部引擎、清屏、语音、后台音频、独立消息、硬容量和热替换项目。368 项 JVM 检查、70 文件 AST 解析、桌面 MP3 复测通过；Android 构建下载受阻。

## 1.0.0-unified

以最新 `INTEGRATION-STATUS.md` 为准：统一注册中心和资源所有权已接入，旧 RepairSlot 仅保留在历史测试。候选画质、原生清屏继承、后台音频、在线 VID、厂商实况、独立消息、磁盘硬限制、全部故障自修复和热重载仍不得标为真机完成。

## 1.0.0-engine 补充

同一方法物理 Hook 合并、主 APK / 代码 Split APK 统一搜索、更多动态重新定位及播放器会话统一已迁移源码。之前标为未完成的原生接口功能仍按 `INTEGRATION-STATUS.md` 记录，不因架构迁移而标为已完成。

### 1.0.0-consolidated

此次为现有功能架构迁移，不声明新增上游功能完整适配。详见 INTEGRATION-STATUS.md；之前原生调用链未完成项仍然有效。

### 1.0.0-migrated

本地观看历史、下载任务、作品及进度书签迁入同一 SQLite v2 数据库；远程设置注册表、媒体有界队列、生命周期跟踪、结构契约修复诊断和批量观看历史查询完成源码迁移。剩余原生调用链与热重载仍未完成，参见 INTEGRATION-STATUS.md。

### 1.0.0-migration2
本轮迁移见 INTEGRATION-STATUS.md；跨页过滤仅限游标连续的主要推荐流候选，媒体任务支持排队取消而非运行中强制取消，宿主弹窗资源接入统一停用机制而非代码热替换。
