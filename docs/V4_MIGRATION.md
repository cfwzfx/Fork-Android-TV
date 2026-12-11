# V4 自定义功能迁移记录

更新于 2026-12-11。本文是 `me-release-danmu-v4` 的自定义改动索引，供后续维护和上游迁移查阅。当前基于上游 **5.9.3**（`cdc311120`），`targetSdk` 和 `compileSdk` 均为 37。上一轮迁移基于 5.8.9（`5bf18d6ae`），来源是 `me-release-danmu-v3` 的 5.6.3，迁移范围截至 `2492fff74`。

## 接手时先看这里

| 查什么 | 到哪里看 |
| --- | --- |
| 为什么移除 MPV、为什么使用 5.8.7 播放器制品，以及牺牲了哪些高级功能 | [播放器兼容与构建](V4_PLAYBACK_BUILD.md) |
| 手机和电视如何重新打包、最新构建证据、设备测试和待复测项 | [播放器兼容与构建](V4_PLAYBACK_BUILD.md) |
| 为什么内置 Python、QuickJS，为什么把迅雷移回独立模块，打开模块管理会做什么 | [运行时模块](V4_RUNTIME_MODULES.md) |
| V3 的离线缓存、历史记录、缓存同步和弹幕功能来自哪些提交 | [迁移范围](#迁移范围) |
| 新旧版本同时运行时弹幕云搜为何串剧集 | [弹幕云搜真机对照](#弹幕云搜真机对照) |
| 相机、共享存储和缓存同步的权限行为 | [权限说明](PERMISSION_CHANGES.md) |

`57d0e1195` 将 V3 自定义功能迁移到 5.9.3。`3cff72550` 随后将 QuickJS 和迅雷放入主包。当前一轮从这两个自定义提交出发，内置 Python，将迅雷移回可选模块，并将播放器收敛为可打包的 ExoPlayer 兼容版。当前 5.9.3 的手机与电视 Debug 都已通过构建。

## 后续维护

- 每次改动自定义功能时，在同一个 `自定义功能 - …` 提交里同步更新对应专题。正文写明改动前的行为、改动目的、关键取舍、涉及的入口、实际验证和未验证项。跨主题改动时在本文加入口，权限行为变化时更新 [权限说明](PERMISSION_CHANGES.md)。
- 升级上游前记录旧基线和 V4 分支位置。获取最新 `origin/release` 后，将 V4 的自定义提交按原顺序放到新基线之后。完成后用 `git log --oneline origin/release..HEAD` 检查，更新本文顶部的版本与基线。
- 更新运行时或播放器 AAR 时，记录依赖版本和来源，重新验证两个变体、两个 ABI 以及有影响的系统环境。历史结果保留对应版本，不用于判断新版的验证状态。

## 迁移范围

初次迁移以 V3 截至 `2492fff74` 的 15 个自定义功能提交为准。V3 的专题记录可通过 `git show me-release-danmu-v3:docs/OFFLINE_CACHE.md` 和 `git show me-release-danmu-v3:docs/CURRENT_STATUS.md` 查阅。

```sh
git log 2492fff74 --reverse --oneline --grep='^自定义功能 - '
```

| 功能 | V4 接入情况 | V3 来源 |
| --- | --- | --- |
| 缓存下载、播放和历史 | 支持按集缓存、暂停、恢复、重试、校验、修复和清理。在线播放时优先匹配同节目、线路和剧集的完整缓存，未命中时继续请求站源。离线进度回写原历史记录。 | `777cb71df`、`e71b3ce87`、`5abfaf957`、`aa2276d28`、`cbfc711d1` |
| 局域网缓存同步 | 手机端保留选择任务、选择设备、查看进度和结果。接收包含去重、校验和失败回滚。 | `f29181812`、`cbfc711d1`、`b32eaf180` |
| 手机和电视缓存界面 | 手机横竖屏通过选集缓存，竖屏播放设置可打开缓存管理。电视保留首页和播放页入口。缓存界面支持明暗主题、圆角、批量选择和删除。手机播放控制层显示时间、电量。 | `b32eaf180`、`4eecbd4b4`、`1d255448c`、`986bc75c3`、`214b32d2c` |
| 弹幕与字幕 | 保留按剧弹幕偏移、滚动行数和解析列表的「弹幕云搜」。云搜兼容响应顶层和 `data.danmaku`。旧全局弹幕偏移回退已撤回，无按剧设置时默认 0。V4 保留 ASS、双字幕和应用私有字体配置路径。当前兼容版的验收范围见播放器专题。 | `ad2ef5fed`、`777cb71df`、`fa10f63cf`、`214b32d2c` |
| 站源、历史、权限和构建 | 保留爬虫初始化检查、历史集数最多四行、关闭自动更新和 Debug 包名后缀。权限调整另见专题说明。 | `ad2ef5fed`、`944029d31`、`b32eaf180`、`2492fff74` |

[缓存代码](../app/src/main/java/com/fongmi/android/tv/offline/) · [弹幕解析代码](../app/src/main/java/com/fongmi/android/tv/player/parse/ParseJob.java) · [权限说明](PERMISSION_CHANGES.md)

## 弹幕云搜真机对照

2026-12-10 在 OPD2409（Android 17）对比已安装的 5.6.3 正式版和 5.9.3 Debug 版。使用「热播┃多线」的《棋魂》第 5 集。两个版本单独运行时均正确预填剧名和集数，并返回 111 个搜索结果。新版还提示该集成功加载 7,487 条弹幕。新版日志显示站源从自身缓存成功加载了 `danMugo_v8.so`。

让旧版先打开《人世间》第 1 集并留在后台，再在新版打开《棋魂》第 5 集，可以复现新版云搜弹窗预填《人世间》第 1 集。两版的 App 内置服务分别使用端口 9978 和 9979。站源还使用固定端口 6677 和 10001。旧版先运行时持有这两个端口，停止旧版进程后两个监听均消失，此时新版进程仍在运行。新版单独冷启动时能建立自己的监听并恢复正确的云搜上下文。

同一台设备可以保留两个安装包。测试站源云搜时，从系统应用信息强行停止另一版，再重新启动要测试的版本。站源要支持两版并行运行，需要按 App 实例隔离本地服务的端口和剧集状态。

## 迁移时调整的行为

- 局域网同步保留了 V3 的发送端选集、设备和进度弹窗。V4 迁移时额外增加接收端确认，接收方需打开缓存管理页，并在 30 秒内确认。接收任务并发上限为 4，传输请求禁用重定向。这些是迁移时增加的保护，当前保留。 [同步实现](../app/src/main/java/com/fongmi/android/tv/offline/OfflineCacheSync.java)
- 缓存播放优先采用 V4 请求明确指定的起播位置，例如切换清晰度时的位置。手机选集弹窗重建时会恢复缓存入口与剧集数据。 [播放控制器](../app/src/main/java/com/fongmi/android/tv/playback/vod/VodPlaybackController.java) · [选集弹窗](../app/src/mobile/java/com/fongmi/android/tv/ui/dialog/EpisodeListDialog.java)
- 主项目的 Debug 包名为 `com.fongmi.android.tv.debug`，Release 为 `com.fongmi.android.tv`。Debug 桌面名称增加 `- Debug`。本地兼容验证包使用 `com.fongmi.android.tv.migrationcheck`，和原应用可以共存。 [Gradle 配置](../app/build.gradle) · [Debug 名称资源](../app/src/debug/res/values-zh-rCN/strings.xml)

## 5.8.9 迁移时的构建与验证

本机用 5.8.7 的 CI 产物做过隔离构建，工作目录是 `.gradle/v4-deps/compat-smoke`。这套库通过 ARM32、ARM64 原生链接检查。兼容包关闭了插帧及部分实时输出切换，预加载跳转使用普通跳转。画面预设报错已在兼容包的着色器资源中修补。音频直通和杜比视界在播放中切换时会提示当前兼容包缺少接口。这些兼容处理都在本地验证目录。 [5.8.7 播放器 CI 制品来源](https://github.com/developer-wlj/media-fm/actions/runs/41651867808)

以下设备结果来自 5.8.7 兼容验证包。日志在本机的 `.gradle/v4-deps`，不随仓库分发。

| 验证项 | 结果 | 本机日志 |
| --- | --- | --- |
| 手机和电视 Debug 兼容构建 | 通过，Gradle 单测 10 项通过 | `compat-smoke-build-final.log` |
| OPD2409 真机缓存、播放和历史 | 24 项中 23 项通过。平板竖屏缓存弹窗受 Material 的 640dp 最大宽度限制，复测仍未铺满。同步验证使用单机协议测试。 | `physical-baseline-test.log`、`physical-cache-test.log`、`physical-portrait-retest.log` |
| ExoPlayer 增强效果 | 模拟器上的 SDR 画面预设和立体声音效通过。OPD2409 上开启增强和连续拖动进度的 3 项测试通过。 | `effect-audit-sequential.log`、`effect-seek-physical.log` |
| 解析列表里的弹幕云搜 | 3 项真机用例通过，覆盖本地测试源的点击、返回和选中弹幕。真实站源在 5.6.3 与 5.9.3 共存时的验证见「弹幕云搜真机对照」。 | `cloud-danmaku-physical-red.log`、`cloud-danmaku-build.log` |
| 正式 5.8.9 | 缺配套 AAR，正式 APK 尚未产出。 | `physical-formal-build.log` |

当时通用播放器的弹幕条数提示仍缺加载完成回调。站源弹幕云搜可通过自身提示报告条数，具体实测见上文。
