# 声屿 · SoundHub

声屿是基于 [PairFree v0.31.0](https://github.com/Omega-Destroyer/PairFree/tree/v0.31.0) 的中文 Android 蓝牙控制台。首页放着六副耳机和两台音箱，点设备进入控制，点图片换图，长按卡片查看型号说明或原厂应用入口。Android 12 起可用，界面针对一加 13 的屏幕尺寸做了适配。

[使用与构建](SOUNDHUB.md) · [反馈问题](https://github.com/brandonRong/SoundHub/issues/new) · [上游变更](https://github.com/Omega-Destroyer/PairFree/compare/v0.31.0...main) · [许可](LICENSE)

<img src="docs/soundhub/home.png" width="318" alt="声屿公开构建的八张设备卡片，已配对状态来自模拟数据">

上图来自 Android 15 模拟测试。公开构建使用内置绘图，不含各品牌的产品图。可从系统选图器设置每台设备的照片，再随时恢复默认。设备照片只存在本机。

## 能用来做什么

| 设备 | 使用方式与边界 |
| --- | --- |
| Bose QuietComfort Earbuds II | 按设备回复显示消噪模式、音调和触控等选项。固件和专属校准请用 Bose。 |
| Sony WH-1000XM3 | 使用头戴式型号记录，支持设备上报的降噪、环境声和音效设置。 |
| Sony WF-1000XM3 | 使用独立的真无线型号记录，按回复显示电量、环境声、触控等。 |
| Marshall Acton III | 独立蓝牙低功耗控制页，读回音量、低音、高音。遇到不兼容的数据格式拒绝写入。 |
| JBL Go 3 | 使用 Android 当前媒体播放器和媒体音量。仅在输出匹配时启用。未确认有可用的音箱专属调音协议。 |
| Apple AirPods 2 / 3 | 分开关联普通第二代和第三代。支持 Apple 控制通道时尝试读取电量等信息，否则提供手机媒体控制。 |
| HUAWEI FreeClip 2 | 通过华为协议按回复显示电量、音效预设、手势等。固件升级可打开华为智慧音频。 |

控制项受设备固件、系统版本和连接状态影响。上表表示已接入的能力，尚未逐台用实物验收。官方应用可能占用控制通道。首次使用请先在系统蓝牙中配对，再允许声屿访问附近设备。

## 日志反馈

点首页「日志反馈」，描述问题，选择是否附上最近记录，预览后再打开 GitHub。**提交的 Issue 对所有人公开。** 打开预填链接时，浏览器和 GitHub 会收到草稿。不要写入姓名、地址、账号、序列号或其他隐私信息。也可以只在本机复制、导出、暂停或清空日志。

应用不申请联网权限，没有自动上传或后台更新功能。公开收集反馈的唯一位置是 [SoundHub Issues](https://github.com/brandonRong/SoundHub/issues)。

## 构建与维护

安装 JDK 25、Android SDK Platform 37 和 Build Tools 37.0.0，在 `android` 目录运行下面的命令。Windows 使用 `gradlew.bat`。

```sh
./gradlew :protocol:test :core:test :app:testDebugUnitTest :app:assembleRelease
```

默认构建输出未签名 APK。签名和品牌产品图都不在仓库中。每次维护先从仓库根目录运行 `python tools/soundhub_upstream.py`，分别查看正式标签和主分支变动。脚本不会合并、推送或安装更新。

## 来源

声屿的变更集中在 Android 入口、设备识别、中文界面、设备图片、媒体控制、Acton III 支持和日志反馈。源码按 GNU GPL v3 发布，保留上游许可及贡献记录。原项目的[说明](README.PairFree.md)、桌面端和研究资料随项目保留。声屿没有发布独立桌面版。

感谢 [Omega-Destroyer 与 PairFree 贡献者](https://github.com/Omega-Destroyer/PairFree) 及 [anpct 的 Acton III 互操作资料](https://github.com/anpct/marshall-acton3-ble)。相关许可见[应用内声明](android/app/src/main/assets/soundhub-notices.txt)。本项目与各品牌无隶属关系。
