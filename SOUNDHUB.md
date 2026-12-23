# 声屿维护与使用

声屿 1.1，2026-12-23。包名 `cn.shengyu.soundhub`，versionCode 2，最低 Android 12，目标 API 37。项目主页与公开反馈在 [brandonRong/SoundHub](https://github.com/brandonRong/SoundHub)。声屿 Android 的控制逻辑基于 [PairFree v0.31.0](https://github.com/Omega-Destroyer/PairFree/releases/tag/v0.31.0)，对应上游提交 `bb37bc14580a3b31ffe09b28f43fdc60ed21782a`。1.0 的基线是 v0.24.2。

## 连接和控制

1. 先在系统蓝牙中配对并连接音频，再回到声屿授予「附近设备」权限。设备卡片上的「已配对」「音频已连接」表示系统状态。只有打开控制页并读到设备回复后，才能确认专用控制通道可用。
2. 对于只显示 AirPods 或自定义名称的设备，点对应型号的「配对」和「关联设备」。按连接状态、地址末尾和耳机上的型号确认。第二代是 A2031 或 A2032，第三代是 A2564 或 A2565，参见 [Apple 型号说明](https://support.apple.com/zh-cn/109525)。关联仅保存在本机，长按卡片可解除。
3. 原厂应用和声屿可能争用耳机控制连接，建议一次只开一个。长按卡片或点「•••」可查看功能说明、打开可用的原厂应用或品牌资料。设备换图支持系统选图器。恢复默认只删除声屿的本地副本。
4. Bose QC Earbuds II、Sony WH-1000XM3 和 WF-1000XM3 使用独立型号记录。Marshall Acton III 若音频地址与控制端不同，可在控制页查找同名控制端。仅当数据格式通过校验时才允许写入，读回后更新数值。参考资料的固件为 8.2.2。
5. [JBL Go 3](https://support.jbl.com/on/demandware.static/-/Sites-masterCatalog_Harman/default/dw0eb166bc/pdfs/JBL_Go3_SpecSheet_English.pdf) 接入手机媒体音量、播放和切歌。系统未匹配到目标输出时不会发送媒体操作。手机蓝牙音量与音箱物理音量是否同步由系统决定。
6. [AirPods](https://support.apple.com/zh-cn/108786) 作为普通蓝牙耳机可以连接 Android。PairFree 的 Apple 控制通道还受系统限制，一加机型从 Android 16 起才尝试打开。系统不满足条件时进入媒体页，通道连接失败时也可从卡片菜单进入媒体控制。
7. [华为 FreeClip 2](https://consumer.huawei.com/cn/headphones/freeclip2/) 使用普通版的设备表，按实际回复显示电量、手势和音效。典藏版和 2 S 是不同型号。升级固件等功能请用华为智慧音频。
8. 六副耳机都需要实物验证。上游设备表见 [Bose](docs/devices/bose.md)、[Sony](docs/devices/sony.md)、[Apple](docs/devices/apple.md) 和 [Huawei](docs/devices/huawei.md)。不能把配置表或模拟测试当成真机结果。

## 隐私与反馈

「日志反馈」默认在应用私有空间记录最近 80 条事件，字段限于时间、固定型号和预定义的连接或操作结果。可以暂停、继续和清空。复制把文本放到系统剪贴板，导出将文本写到你选择的目标。「预览反馈」在本地生成标题、正文和可选日志。链接长度有上限，过长时仅移除最旧的整条记录并显示附带数量。

「打开 GitHub」把预填链接交给浏览器和 GitHub，链接可能保留在浏览记录中。检查内容并在浏览器中提交后，Issue 公开可见。应用本身无联网权限，不携带 GitHub 令牌。现有的专业设备诊断功能单独保留，它可能包含设备返回值，不会自动加入日常反馈。请勿公开原始系统错误报告、抓包文件或身份信息。

## 跟进 PairFree

每次维护或准备新版时，在仓库根目录运行以下命令。需要 Python 3.9 及以上和 Git。

```sh
python tools/soundhub_upstream.py
```

脚本读取 Android 当前基线、官方正式版本标签以及主分支。缺少提交对象时只获取比较所需的对象，不改分支、标签、工作区或 FETCH_HEAD。按 Android 设备、共用文件和其他路径列出差异，给出提交摘录与比较链接。检查失败会返回非零状态。可以在已有标签的仓库内用 `--from-tag v0.24.2 --local-to v0.31.0` 离线复盘。

正式版本先核对 Changelog、型号表、共用连接代码、权限、协议和 UI，再决定适用改动。开发分支的变化单列。1.1 合入的上游修复包括 [Bose 模式变化通知](https://github.com/Omega-Destroyer/PairFree/commit/7bdba8b1) 和 [华为固件识别](https://github.com/Omega-Destroyer/PairFree/commit/1cae8b7d)。保留声屿包名、自己的版本号和签名，更新 `FeedbackReport.BASE` 后跑全套回归。只读检查不涉及自动合并、推送、安装或定时任务。

手机端首页底部「版本与更新」由浏览器打开声屿仓库、PairFree 正式版或基线之后的差异。上游 APK 与声屿的包名、功能和签名不同，不能当作声屿覆盖包。

## 复现与验收

使用 JDK 25、Android SDK 37 和 Build Tools 37.0.0，进入 `android` 目录运行以下命令。

```sh
./gradlew :protocol:test :core:test :app:testDebugUnitTest :app:assembleRelease
```

Windows 使用 `gradlew.bat`。未提供 `soundhub.*` 签名属性时构建未签名 APK，使用自己的签名并妥善保存。原有用户升级需要相同包名、升高的 versionCode 和相同证书。请勿提交密钥、签名口令、本地设置、用户日志或未获得分发许可的品牌图。

公开版本默认使用矢量图。自用构建可在构建副本的 `android/app/src/main/assets/devices/` 中放置有权使用的静态图片，文件名依次为 `bose.photo`、`sonywh.photo`、`sonywf.photo`、`acton.photo`、`go3.photo`、`pods2.photo`、`pods3.photo`、`clip2.photo`。图片内容为 PNG 或 JPEG，扩展名统一为 `.photo`。可选同名 `.frame` 用四个大端无符号 16 位整数存放千分比形式的左、上、右、下边界。没有图或解码失败时回到绘图。也可安装后直接选图。

[soundhub-tests](soundhub-tests) 保存额外的 Android 15 模拟测试。界面、手动关联、音频路由失效、照片读写、反馈预览、日志导出及 Acton III 状态机均需覆盖。实物验收还应包含一加 13 的系统版本、原厂应用占用、锁屏重连、逐项操作和设备读回。

许可、贡献及变更范围见 [README](README.md) 和 [应用内声明](android/app/src/main/assets/soundhub-notices.txt)。上游 CI 和依赖更新配置在 `docs/pairfree-ci/` 中作为示例保留。
