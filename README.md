# 声屿 · SoundHub

**[在 GitCode 反馈](https://gitcode.com/brandonRong/SoundHub/issues)**　·　[在 GitHub 反馈](https://github.com/brandonRong/SoundHub/issues)　·　[使用与构建](SOUNDHUB.md)　·　[发行记录](https://github.com/brandonRong/SoundHub/releases)

声屿 1.3 是基于 [PairFree v0.31.0](https://github.com/Omega-Destroyer/PairFree/tree/v0.31.0) 的中文 Android 蓝牙控制台。首页放着六副耳机和两台音箱，点设备进入控制，点图片换图，长按卡片查看型号说明或原厂应用入口。Android 12 起可用，界面针对一加 13 的屏幕尺寸做了适配。

项目源码　[GitCode](https://gitcode.com/brandonRong/SoundHub) · [GitHub](https://github.com/brandonRong/SoundHub) · [上游变更](https://github.com/Omega-Destroyer/PairFree/compare/v0.31.0...main) · [许可](LICENSE)

<img src="docs/soundhub/home.png" width="318" alt="声屿公开构建的八张设备卡片，当前输出和电量来自模拟数据">

上图来自 Android 15 模拟测试，展示的是模拟配对、媒体输出和电量。公开构建使用内置绘图，不含各品牌的产品图。可从系统选图器设置每台设备的照片，再随时恢复默认。设备照片只存在本机。

## 日常使用

首页会标出手机的当前媒体输出。点「切换」调用系统选择器，点「媒体」控制手机音量、播放、暂停和切歌。也可长按任意设备卡片进入媒体控制。声屿在每次按键前都重新检查输出，无法确认或同时有多个输出时会停用按键。媒体控制可在专用控制通道等待或失败时单独使用。

## 八款设备的功能

| 设备 | 使用方式与边界 |
| --- | --- |
| Bose QuietComfort Earbuds II | 按设备回复管理模式、消噪和触控。完整读到三段音调后可选均衡、人声、低音和明亮。固件升级请用 Bose。 |
| Sony WH-1000XM3 | 手动切换专注降噪、交谈、环境声，减风噪和降噪优化器按耳机支持情况显示。 |
| Sony WF-1000XM3 | 单独识别真无线型号，按回复显示双耳和盒电量、手动场景、触控及音效。 |
| Marshall Acton III | 调音量、低音和高音。可保存三组音色，切换只改低音和高音，读回核对后显示。摆位补偿和升级仍需原厂应用。 |
| JBL Go 3 | 使用 Android 当前媒体播放器和媒体音量。仅在输出匹配时启用。未确认有可用的音箱专属调音协议。 |
| Apple AirPods 2 / 3 | 分开关联普通第二代和第三代。系统许可时尝试专用通道。媒体页可手动开盖估算电量，无法确认广播归属。Apple 专属服务仍需 Apple 设备。 |
| HUAWEI FreeClip 2 | 按回复显示电量、手势和快捷音效。只发送耳机实际列出的预设。固件升级可打开华为智慧音频。 |

声屿没有集成固件升级。Sony 的自动场景识别、厂商账号和个性化功能请保留原厂入口。控制项受设备固件、系统版本和连接状态影响。上表表示已接入的能力，尚未逐台用实物验收。官方应用可能占用控制通道。首次使用请先在系统蓝牙中配对，再允许声屿访问附近设备。

## 日志反馈

从首页进入「日志反馈」，描述问题，勾选或取消「附上最近的连接与操作记录」，选择平台后点「预览反馈」。**提交的 Issue 公开可见。** 请先删去姓名、联系方式、设备地址、别名、序列号和其他隐私信息。

- **GitCode（默认）**　点「复制并打开 GitCode」。在网页中登录，填写标题，粘贴正文，核对后提交。可附最近 80 条本机事件。打开网页的网址不带日志。
- **GitHub**　点「打开 GitHub」预填标题和正文。浏览器和 GitHub 会收到草稿，链接可能留在历史记录中。超长时只保留最新的完整事件，数量以预览为准。

每次只打开所选平台，两边独立接收反馈。无需重复提交。遇到网络问题可以先复制或导出日志。应用无联网权限，不自动上传。专业诊断报告与日常反馈分开处理，请勿公开原始系统报告。

## 构建与维护

安装 JDK 25、Android SDK Platform 37 和 Build Tools 37.0.0，在 `android` 目录运行下面的命令。Windows 使用 `gradlew.bat`。

```sh
./gradlew :protocol:test :core:test :app:testDebugUnitTest :app:assembleRelease
```

默认构建输出未签名 APK。签名和品牌产品图都不在仓库中。每次维护先从仓库根目录运行 `python tools/soundhub_upstream.py`，分别查看正式标签和主分支变动。脚本不会合并、推送或安装更新。

## 来源

声屿的变更集中在 Android 入口、设备识别、中文界面、设备图片、媒体控制、Acton III 支持和日志反馈。源码按 GNU GPL v3 发布，保留上游许可及贡献记录。原项目的[说明](README.PairFree.md)、桌面端和研究资料随项目保留。声屿没有发布独立桌面版。

感谢 [Omega-Destroyer 与 PairFree 贡献者](https://github.com/Omega-Destroyer/PairFree) 及 [anpct 的 Acton III 互操作资料](https://github.com/anpct/marshall-acton3-ble)。相关许可见[应用内声明](android/app/src/main/assets/soundhub-notices.txt)。本项目与各品牌无隶属关系。
