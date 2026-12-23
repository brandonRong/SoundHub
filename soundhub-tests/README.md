# Android 15 模拟回归

在 `android` 目录运行 `./gradlew :protocol:test :core:test :app:testDebugUnitTest :app:assembleRelease`，保留 Gradle 生成的调试类和资源。回到仓库根目录，设置 `JAVA_HOME` 和 `ANDROID_HOME`。测试程序需要 Python 3.9 或以上，Java 21 或以上，以及以下本机依赖。

- `--robolectric` 指向含 JUnit 4.13.2、Robolectric 4.14.1 和传递依赖、`android-all-15-robolectric-12650502.jar` 的目录。
- `--runtime` 指向含 AndroidX Core 的 `classes.jar`（另存为 `androidx-core.jar`）、Kotlin 标准库、协程 Android 与 JVM 库、kotlinx-io、序列化 core 和 JSON JVM 库的目录。版本与 Gradle 构建一致。应用、核心模块和协议模块本身直接使用本次构建结果。
- `--native` 指向 Robolectric 配套的 `nativeruntime-dist-compat` JAR。
- `--apk` 提供待检查的安装包。运行器仅取设备图、取景参数和声明，不安装 APK。`--work` 是新建的临时目录。Windows 上建议为 Android SDK 和测试目录使用英文路径。

```sh
python soundhub-tests/run.py --work /tmp/soundhub-check \
  --robolectric /path/to/robolectric --runtime /path/to/runtime \
  --native /path/to/nativeruntime-dist-compat.jar \
  --apk android/app/build/outputs/apk/release/app-release-unsigned.apk
```

带八张自用产品图的版本加 `--photos`，缺图会报错。不加该参数时要求 APK 不含任何设备照片。可用 `--android` 指向用于构建的 Android 目录。

运行器在本地使用测试清单和 Android 15 框架。检查八台设备的路由、别名与手动关联、模拟蓝牙读写、权限变化、媒体输出变更、图像解码与恢复、日志留存与导出、Issue 草稿和链接。原生绘制模式生成界面截图，包括一加 13 尺寸与小屏大字体样例。测试不会连接实际蓝牙设备、访问 GitHub 或发布反馈。
