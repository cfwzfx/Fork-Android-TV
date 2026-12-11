# V4 运行时模块

本页记录 5.9.3 定制版的模块交付方式。分支与其他自定义功能见 [V4 迁移索引](V4_MIGRATION.md)。

## 模块如何交付

| 模块 | 交付方式 | 选择原因 |
| --- | --- | --- |
| QuickJS | 主 APK 内置 | JavaScript 站源和辅助脚本可在安装主 App 后直接使用。 |
| Python 3.10 | 主 APK 内置 | Python 站源和脚本格式化可直接使用，降低换机和部署成本。 |
| 迅雷 | 按需安装独立 APK | 迅雷 SDK 在 Android 17 的 16 KB 页环境曾因 ELF 段对齐无法加载。保持按需安装，同时减少主包体积。 |
| Node.js、BD-J、OCR、Silero | 按需安装独立 APK | 沿用上游模块机制。具体用途取决于主 App 是否提供对应功能入口。 |

迅雷曾和 QuickJS 一起内置于 `3cff72550`。调整后，`XLLoader` 通过运行时加载器调用外部迅雷模块。主包排除 `libxl_stat.so` 和 `libxl_thunder_sdk.so`，迅雷、磁力和电驴链接的模块支持随独立 APK 提供。单独安装模块仍受 SDK 原生库和设备页大小限制。 [迅雷加载入口](../thunder/src/main/java/com/xunlei/downloadlib/XLLoader.java) · [主包原生库规则](../buildSrc/src/main/groovy/com/fongmi/gradle/AbiApkPackaging.groovy)

## 模块管理的行为

- 首次打开列表会读取本机安装状态，并联网读取外部模块的发布目录以检查版本。手动刷新也会检查该目录。
- 在模块详情选择「下载」或「更新」才开始下载模块 APK。安装流程会在系统要求时等待用户确认。已进入待确认状态的模块可通过列表继续安装。
- 外部模块是独立安装的 APK，有自己的包名和版本，可单独更新或卸载。主 App 校验包名、ABI、兼容标识和签名。模块签名需与主 App 一致。
- Python 和 QuickJS 显示为「内置」，使用主 App 中的版本并保留自检入口。已安装过旧独立模块的设备也使用内置实现。应用会清理内置模块及已移除 MPV 的遗留安装确认状态。

[模块状态与下载入口](../app/src/main/java/com/fongmi/android/tv/model/ModuleViewModel.java) · [安装与校验](../app/src/main/java/com/fongmi/android/tv/utils/RuntimeInstaller.java) · [模块加载](../catvod/src/main/java/com/github/catvod/utils/RuntimeModule.java)

## 内置实现和维护

- QuickJS 使用 `:quickjs` 的 Java 桥接和 `assets/js/`，JNI 来自该模块的 `libs/runtime-release.aar`。运行时从主 App 类加载器加载入口，并从主包读取 `js/lib/` 和 `js/vendor/`。
- Python 使用 `:chaquo` 和 Chaquopy 17.2.0。Gradle 从 Python 1.1.4 的上游 ARM32、ARM64 模块 APK 读取运行时，先核对两个 APK 的 SHA-256，再打包原生库、标准库和本仓库的 Python 辅助脚本。两个 ABI 的资产存放在 `assets/python-runtime/`。每个主包携带两套资产，运行时只读取与当前 ABI 对应的只读资产包。
- `prepareBundledPython` 首次解析制品需要访问 GitHub Release，Gradle 缓存完整后可离线构建。另行构建外部运行时制品时使用 `chaquo/runtime` 的相关任务。升级 Python 制品时，要核对两个 ABI、更新固定版本及校验值，并验证原生扩展和实际站源。
- Android 17 的 16 KB ARM64 模拟器已通过隔离包的 Python 连续两次冷启动测试，覆盖标准库、`ujson`、`Crypto`、`cryptography` 和脚本格式化。QuickJS 隔离包已在 ARM64 的 4 KB 和 16 KB 环境通过原生执行与脚本读取。主 APK 的包内检查见 [播放与构建说明](V4_PLAYBACK_BUILD.md)。

[Gradle 制品源](../settings.gradle) · [Python 打包任务](../buildSrc/src/main/groovy/com/fongmi/gradle/PrepareBundledPythonTask.groovy) · [Python 资产加载](../chaquo/src/main/java/com/fongmi/chaquo/Platform.java)
