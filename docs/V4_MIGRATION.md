# V4 自定义功能迁移记录

更新于 2026-12-09。本文记录 `me-release-danmu-v4` 的自定义功能、当前构建方式和已知问题。当前基于上游 **5.9.3**（`cdc311120`），`targetSdk` 和 `compileSdk` 均为 37。上一轮迁移基于 5.8.9（`5bf18d6ae`），来源是 `me-release-danmu-v3` 的 5.6.3，迁移范围截至 `2492fff74`。

## 5.9.3 运行模块

手机版和电视版各自构建主 APK，每种设备按 ARM64（`arm64-v8a`）或 ARM32（`armeabi-v7a`）选包。安装主 APK 即可使用内置的 QuickJS 和迅雷，无需单独安装这两个模块。

| 模块 | 交付方式 | 主要用途 |
| --- | --- | --- |
| QuickJS | 随主 APK 内置 | JavaScript 站源、脚本执行 |
| Thunder（迅雷） | 随主 APK 内置 | 磁力、迅雷、电驴链接解析与任务 |
| Python、Node.js、MPV、BD-J、OCR、Silero | 按需安装独立 APK，签名需与主 App 一致 | 保留上游模块机制 |

- 主 App 依赖 `:quickjs` 和 `:thunder`。QuickJS 的 Java 桥接与 `assets/js/` 脚本来自 `:quickjs`，JNI 库来自 `quickjs/libs/runtime-release.aar`。迅雷的两个原生库随 `:thunder` 打包，加载顺序是 `libxl_stat.so`、`libxl_thunder_sdk.so`。 [主包依赖](../app/build.gradle) · [原生库打包](../buildSrc/src/main/groovy/com/fongmi/gradle/AbiApkPackaging.groovy)
- `RuntimeModule` 从主 App 的类加载器加载内置入口，并从主包读取 QuickJS 的 `js/lib/` 和 `js/vendor/` 脚本。模块列表标注「内置」，详情显示主 App 版本并保留测试。内置模块随主 App 更新。 [运行时入口](../catvod/src/main/java/com/github/catvod/utils/RuntimeModule.java) · [模块状态](../app/src/main/java/com/fongmi/android/tv/model/ModuleViewModel.java)
- 升级前装过 QuickJS 或迅雷模块的设备会使用主包内置版本。升级前遗留的这两个模块的安装确认记录会在恢复时清理。 [模块安装流程](../app/src/main/java/com/fongmi/android/tv/utils/RuntimeInstaller.java)

## 5.9.3 构建与验收

正式手机版和电视版都需要 **与 5.9.3 匹配** 的定制 Media3／MPV AAR，放在 `app/libs/`。构建会检查 `lib-mpvplayer-release.aar` 和 `lib-decoder-ffmpeg-release.aar` 的原生库。主包仍使用播放器 AAR 提供的编译接口，MPV 的运行库仍由独立模块提供。

```powershell
.\gradlew.bat :app:assembleMobileDebug :app:assembleLeanbackDebug
```

| 验证项 | 2026-12-09 结果 |
| --- | --- |
| 主项目手机／电视 Debug | 清单与资源合并通过，两个变体都合入 QuickJS 脚本。完整构建受缺少配套播放器 AAR 阻塞，未产出本次主包。 |
| 独立验证用 APK | ARM32 和 ARM64 均确认包含 `libquickjs-wrapper.so`、`libxl_stat.so`、`libxl_thunder_sdk.so` 和 QuickJS 辅助脚本，包内原生库 ZIP 对齐检查通过。 |
| ARM64／4 KB 模拟器 | 未安装独立运行模块时，QuickJS 原生执行、辅助脚本读取与迅雷链接解析自检通过。 |
| ARM64／Android 17／16 KB 模拟器 | QuickJS 自检通过。现有 `libxl_thunder_sdk.so` 因 ELF 段对齐无法加载，开启现有的 `pageSizeCompat` 后复测结果相同。修复需要兼容 16 KB 的迅雷 SDK 原生库。 |

配套 AAR 到位后，用正式主包复核手机和电视的两个 ABI。先检查 APK 中的三个内置原生库和 QuickJS 脚本，再在未安装独立 QuickJS／迅雷模块的设备上打开「模块」页面，分别运行两项测试。迅雷在 4 KB 和 16 KB 环境分别验收，APK 的 ZIP 对齐结果和原生库实际加载结果分开记录。

## 后续维护

- 每次改动自定义功能时，在同一个 `自定义功能 - …` 提交里同步更新本文。记录用户可见行为、受影响的模块或权限、构建依赖，以及实际验证结果和未验证项。权限行为变化也同步更新 [权限说明](PERMISSION_CHANGES.md)。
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
| 弹幕与字幕 | 保留按剧弹幕偏移、滚动行数和解析列表的「弹幕云搜」。云搜兼容响应顶层和 `data.danmaku`。旧全局弹幕偏移回退已撤回，无按剧设置时默认 0。V4 使用自身的 ASS、双字幕和字体接口，保留字体配置写入应用私有目录的回退。 | `ad2ef5fed`、`777cb71df`、`fa10f63cf`、`214b32d2c` |
| 站源、历史、权限和构建 | 保留爬虫初始化检查、历史集数最多四行、关闭自动更新和 Debug 包名后缀。权限调整另见专题说明。 | `ad2ef5fed`、`944029d31`、`b32eaf180`、`2492fff74` |

[缓存代码](../app/src/main/java/com/fongmi/android/tv/offline/) · [弹幕解析代码](../app/src/main/java/com/fongmi/android/tv/player/parse/ParseJob.java) · [权限说明](PERMISSION_CHANGES.md)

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
| 解析列表里的弹幕云搜 | 3 项真机用例通过，覆盖本地测试源的点击、返回和选中弹幕。用户所用站源的点击问题仍待复现，当前 Debug 已加入阶段日志及搜索、缺少播放信息的提示。 | `cloud-danmaku-physical-red.log`、`cloud-danmaku-build.log` |
| 正式 5.8.9 | 缺配套 AAR，正式 APK 尚未产出。 | `physical-formal-build.log` |

还需补回弹幕加载完成后的条数 Toast。V3 只在数量大于 0 时提示，当前定制播放器控制器尚无可用的公开加载完成回调。正式依赖到位后还需验收 ASS、Exo 双字幕和 MPV 副字幕，V3 对应的三组设备测试尚未迁入。
