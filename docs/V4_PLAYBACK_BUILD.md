# V4 播放器兼容与构建

本页以 `me-release-danmu-v4` 的 5.9.3 定制工作区为准。应用基于上游 `cdc311120`，`compileSdk` 和 `targetSdk` 均为 37。旧版验证结果和 V3 自定义功能来源见 [V4 迁移索引](V4_MIGRATION.md)。

## 为什么做播放器兼容

主 App 统一使用内置 ExoPlayer，安装后即可播放。旧设备曾选 MPV 时，升级后回到 ExoPlayer。同步移除了 MPV 引擎、切换与模块管理入口、Lua 执行资产和主包原生库。已保存且受 Exo 支持的播放快捷指令继续从原设置读取。旧版共用字体目录仍可读取，Exo 的字体配置写入应用私有目录，旧 `mpv.conf` 中自定义的额外字体路径已停止读取。

上游 5.9.3 依赖定制 Media3。公开源码仓库缺少其配套 AAR。移除 MPV 后，直接套用手头的 5.8.7 AAR 仍产生每个变体 91 条编译诊断，其中涉及字幕接口、PCM 捕获、插帧、预加载等新版接口。为了交付可安装的 5.9.3 应用，本分支将相关调用适配到有已知来源和可复现构建记录的 5.8.7 定制 AAR。 [上游关于 AAR 的说明](https://github.com/FongMi/TV/issues/817)

| 范围 | 兼容方案 |
| --- | --- |
| 基础播放与缓存 | 保留 ExoPlayer 播放、轨道选择、缓存播放和预加载流程。预加载采用兼容库支持的播放队列。直播时移使用回迁的应用层时间轴。 |
| 字幕与渲染 | 保留字幕选择、导入和 ASS 渲染路径。字体集合按兼容库支持的首字面处理。对旧 AAR 的画面预设着色器补齐变换矩阵。 |
| 高级播放功能 | 移除依赖新版接口的音轨转字幕、字幕翻译、位图字幕 OCR、插帧和部分高级声音选项。外部 OCR 模块的交付入口仍按上游模块机制保留。音频直通和杜比视界根据输出设置在播放器会话创建时配置。 |
| 主包原生库 | 校验 FFmpeg AAR 的链接依赖。原先由 MPV AAR 带入的 `libc++_shared.so` 现在从固定哈希的 Python 模块制品按 ABI 获取。 |

[引擎入口](../app/src/main/java/com/fongmi/android/tv/player/engine/PlayerEngineFactory.java) · [播放会话](../app/src/main/java/com/fongmi/android/tv/player/exo/ExoPlayerSession.java) · [时移实现](../app/src/main/java/com/fongmi/android/tv/player/TimeshiftPlayback.java) · [APK 打包规则](../buildSrc/src/main/groovy/com/fongmi/gradle/AbiApkPackaging.groovy)

## 如何重新构建

1. 准备 5.8.7 定制 Media3 的 CI 制品。此次使用 `developer-wlj/media-fm` 的 `ci/aar-fongmi-587`，制品提交为 `ad3c52e3247e2353629b06ae22a25869dbc7c832`。用归档中的 `SHA256SUMS.txt` 核对原始 AAR。播放器 AAR 位于 Git 忽略的本地目录，新工作区需另行准备。本机原始归档的解压目录是 `.gradle/v4-deps/media-fm-ci`。 [制品来源](https://github.com/developer-wlj/media-fm/actions/runs/41651867808)
2. 把制品中的 `lib-*.aar` 放入 `app/libs/`，跳过 `lib-mpvplayer-*.aar`。原有 Hook、TVBus 继续从 `app/libs/` 读取。主包也支持用 `-PtvPlayerAarDir=D:/path/player-aars` 指向存放播放器 AAR 的单独目录。
3. 用下方脚本修补目标目录的 `lib-effect-release.aar`。脚本验证原始和修补后的 SHA-256，已修补的文件可重复执行。主包的 FFmpeg 校验会使用与编译相同目录下的 `lib-decoder-ffmpeg-release.aar`。 [着色器修补脚本](../scripts/patch_compat_media3_effect.py) · [FFmpeg 校验任务](../buildSrc/src/main/groovy/com/fongmi/gradle/VerifyExoNativeTask.groovy)

```powershell
python scripts/patch_compat_media3_effect.py app/libs/lib-effect-release.aar
.\gradlew.bat :app:assembleMobileDebug :app:assembleLeanbackDebug :app:testMobileDebugUnitTest
```

首次构建会解析 [Python 运行时制品](V4_RUNTIME_MODULES.md)，依赖已缓存时可以加 `--offline`。手机和电视 APK 分别在 `app/build/outputs/apk/mobile/debug/` 和 `app/build/outputs/apk/leanback/debug/`，各有 ARM64 与 ARM32 两个输出。两个 Debug 变体共用 `com.fongmi.android.tv.debug`，装机验收时依次安装。正式签名发布使用 Release 任务和项目原有签名配置。

## 验证边界

| 验证项 | 结果 |
| --- | --- |
| 2026-12-11 的 Debug 构建与单测 | 手机、电视共四个 APK 构建成功。手机版 10 项单测通过。四个 APK 均包含各自 ABI 的 FFmpeg、共享 C++、Python 与 QuickJS 原生库和相应 Python 资产，均未包含 MPV 或迅雷原生库。 |
| 2026-12-10 的兼容版运行测试 | 手机和电视 ARM64 的 Debug APK 在 Android 17／16 KB 模拟器分别通过启动及 MP4 播放测试。ARM32 的证据限于构建与包内检查。 |
| 2026-12-10 的缓存回归 | 缓存优先、不发起媒体网络请求的用例通过。另一条离线 MP4 拖到片尾的用例停在缓冲。5.8.9 兼容包对照通过。当前工作区后续改了关闭画面增强时的处理，仍待重新跑该设备用例。 |
| 发布与覆盖范围 | 尚未以当前工作区做正式签名 Release 验收。字幕、直播时移以及不同芯片上的解码行为还需实测。 |

升级上游或替换播放器库时，优先核对编译 API、资源和 ARM32／ARM64 原生依赖，再验收 MP4、ASS／双字幕、离线跳转和预加载。评估恢复高级功能时，可从上游 `cdc311120` 查阅被移除的实现。
