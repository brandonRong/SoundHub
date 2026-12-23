# 声屿 · SoundHub

这是为一加 13 和四台个人音频设备制作的 Android 应用。上游来自 [PairFree v0.24.2](https://github.com/Omega-Destroyer/PairFree/tree/v0.24.2)，基线为 `33bfd4af429d5ffd5a36859b1b7146a0bfe07fb4`。本地分支为 `soundhub`。本次修改日期为 2026-12-23。

## 当前版本

1.0 已构建并签名，包名 `cn.shengyu.soundhub`，versionCode 1，最低 Android 12，目标 API 37。升级时复用工程同级「签名」中的单独密钥。工程及其源码包均不包含密钥。签名口令用当前 Windows 用户的 DPAPI 保护。

- APK · `SoundHub-1.0.apk`，9,405,889 字节，SHA-256 为 `0d1f69a16dbd55355253970addc11bc6e9812a8f55d1c88efe8a7e03fafbba76`。
- 签名证书 SHA-256 为 `477e118a49b77b3e02a976f24246303857c49ef00e5adf0e24c049fcf63f8d83`。
- 已检查 V3 签名、16 KB 页面兼容对齐、启动页、包名和权限。APK 没有联网权限。
- Gradle 的协议、核心和应用测试分别通过 1,178、21、27 项，均无跳过。Android 15 模拟的首页、四个配对设备入口、Acton III 控制和音箱布局共通过 15 项测试。另检查了音箱数值、格式和边界。模拟分辨率包含 1440 × 3168，覆盖深色、小屏大字体、摄像头挖孔和手势导航留白。
- 尚未在一加 13、本人的三副耳机及音箱上实测。三款耳机在上游设备表中均标记为未做真机测试。控制项实际可用性依赖固件和蓝牙通道。音箱协议只针对已知格式，读到不兼容数据时拒绝写入。

## 连接

1. 在系统蓝牙中完成配对并连接音频。回到声屿，允许「附近设备」，点对应卡片。控制连接独立于系统音频，切换控制页不会强行抢占音频输出。
2. 如果耳机正在由官方应用控制，先退出该应用。改名的耳机可以从「已改名」选择已配对的音频设备。长按卡片解除手动关联。设备名和关联仅在本机使用。
3. 控制页按照耳机实际回复显示项目。Bose QC Earbuds II 使用 PairFree 的 Bose 模式、音调、按键及佩戴相关控制。WH-1000XM3 和 WF-1000XM3 使用独立的 Sony 型号记录，支持设备上报的环境声、降噪、均衡器及触控设置。
4. Marshall Acton III 使用蓝牙低功耗控制通道。若蓝牙音频地址与控制端不同，在声屿中选择附近同名控制端。音量、低音和高音有读回校验，离开页面关闭连接。参考项目测试固件为 8.2.2。
5. 点「原厂」查看各型号的功能说明和原厂应用入口。固件升级、自动场景、Bose ActiveSense 和 Marshall 摆位补偿保留原厂入口。状态通知与系统后台设置按需开启，初始连接无需常驻服务。

## 构建与许可

在 Android 目录使用 JDK 25、Android SDK Platform 37、Build Tools 37.0.0 和 Gradle Wrapper。Windows 运行 `gradlew.bat :protocol:test :core:test :app:testDebugUnitTest :app:assembleRelease`。默认生成未签名 release 包，使用自己的 Android 签名发布。更新需递增 versionCode。

修改了 Android 启动页、蓝牙设备识别和切换、原厂应用入口、中文资源、主题、图标与诊断入口。新增独立 Acton III 控制页。保留上游源码和许可。整体按 GPL-3.0 分发，见 LICENSE。Acton III 互操作资料来自 [anpct/marshall-acton3-ble](https://github.com/anpct/marshall-acton3-ble)。署名与 MIT 许可随应用保存在 android/app/src/main/assets/soundhub-notices.txt。声屿与上述品牌无隶属关系。
