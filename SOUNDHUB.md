# 声屿维护与使用

声屿 1.3，2026-12-23。包名 `cn.shengyu.soundhub`，versionCode 4，最低 Android 12，目标 API 37。项目主页与公开反馈在 [GitCode](https://gitcode.com/brandonRong/SoundHub) 和 [GitHub](https://github.com/brandonRong/SoundHub)。声屿 Android 的控制逻辑基于 [PairFree v0.31.0](https://github.com/Omega-Destroyer/PairFree/releases/tag/v0.31.0)，对应上游提交 `bb37bc14580a3b31ffe09b28f43fdc60ed21782a`。1.0 的基线是 v0.24.2。

## 连接和控制

1. 先在系统蓝牙中配对并连接音频，再回到声屿授予「附近设备」权限。「已配对」和「音频已连接」表示系统状态。「当前输出」说明系统为媒体选择的唯一蓝牙地址与这台设备匹配。只有打开控制页并读到设备回复后，才能确认专用控制通道可用。
2. 对于只显示 AirPods 或自定义名称的设备，点对应型号的「配对」和「关联设备」。按连接状态、地址末尾和耳机上的型号确认。第二代是 A2031 或 A2032，第三代是 A2564 或 A2565，参见 [Apple 型号说明](https://support.apple.com/zh-cn/109525)。关联仅保存在本机，长按卡片可解除。
3. 原厂应用和声屿可能争用耳机控制连接，建议一次只开一个。长按卡片或点「•••」可查看功能说明、打开可用的原厂应用或品牌资料。设备换图支持系统选图器。恢复默认只删除声屿的本地副本。
4. Bose QC Earbuds II、Sony WH-1000XM3 和 WF-1000XM3 使用独立型号记录。Marshall Acton III 若音频地址与控制端不同，可在控制页查找同名控制端。仅当数据格式通过校验时才允许写入，读回后更新数值。参考资料的固件为 8.2.2。
5. [JBL Go 3](https://support.jbl.com/on/demandware.static/-/Sites-masterCatalog_Harman/default/dw0eb166bc/pdfs/JBL_Go3_SpecSheet_English.pdf) 接入手机媒体音量、播放和切歌。系统未匹配到目标输出时不会发送媒体操作。手机蓝牙音量与音箱物理音量是否同步由系统决定。
6. [AirPods](https://support.apple.com/zh-cn/108786) 作为普通蓝牙耳机可以连接 Android。PairFree 的 Apple 控制通道还受系统限制，一加机型从 Android 16 起才尝试打开。系统不满足条件时进入媒体页，通道连接失败时也可从卡片菜单进入媒体控制。
7. [华为 FreeClip 2](https://consumer.huawei.com/cn/headphones/freeclip2/) 使用普通版的设备表，按实际回复显示电量、手势和音效。典藏版和 2 S 是不同型号。升级固件等功能请用华为智慧音频。
8. 八台设备均待实物验证。上游设备表见 [Bose](docs/devices/bose.md)、[Sony](docs/devices/sony.md)、[Apple](docs/devices/apple.md) 和 [Huawei](docs/devices/huawei.md)。不能把配置表或模拟测试当成真机结果。

## 1.2 常用操作

**切换播放设备。** 首页「切换」和设备页「切换输出」从 Android 14 起尝试打开[系统输出选择器](https://developer.android.com/reference/android/media/MediaRouter2#showSystemOutputSwitcher())，不支持时转到蓝牙设置。若设备已配对但不是当前输出，可从卡片菜单进入媒体页后切换。Android 13 起按系统为音乐选择的输出核对，Android 12 须同时满足系统选择蓝牙路由和仅有一个蓝牙输出。地址被隐藏、输出不唯一或权限不足时，停用媒体键和媒体音量。它们作用于手机播放器，无法控制其他手机播放的内容。

**看电量。** 从专用控制页返回首页，在当前输出下显示最近一次实际读取的电量，附首次读到或变化的时间。仅在本次应用进程中按型号和设备地址保存，30 分钟后隐藏。首次打开专用控制通道约 8 秒仍无电量时会给出提示，可打开本机连接日志。电量估算不会进入首页。

**AirPods 2 和 3。** 选为当前输出后，打开充电盒，靠近手机，在「媒体与电量」或卡片菜单的媒体页点「估算一次」。仅前台接收 8 秒同型号广播，退出媒体页、切走输出或手动停止都会结束。两次一致才显示，双耳从低到高、不标左右，盒电量单列，约每 10% 一档。距离和型号都不能证明归属，附近有其他同型号设备请勿依赖结果。收到多个来源时放弃估算。部分固件不报告有效电量。只解析公开广播的型号和粗略电量字段，不保存广播或来源。格式参考 [AirPodsBattery](https://github.com/Einsli1/AirPodsBattery/blob/main/README.md) 和本仓库的 [Apple 型号表](data/apple/devices.json)。

**用耳机回复核对调节。** 新增的快捷项仅在设备返回所需能力后出现。发出请求后保留正在等待的提示，匹配目标设置后才更新选中标记。8.5 秒未匹配会提示尚未确认，迟到的实际回复仍会更新。其他 PairFree 基础控件沿用上游行为，有些会先显示预期值再读回。

- Bose QC Earbuds II 需报告产品号 0x4064 和三条有效音调范围。按低、中、高音顺序，均衡为 0/0/0，人声为 −2/+2/+1，低音为 +3/0/0，明亮为 0/0/+2。超范围选项隐藏。可以按耳机回复编辑自建模式。[Bose 感知模式](https://support.bose.com/article/qcearbii-headphonein-using-modes---ka08c000001bnxvaay?language=en_CA)中的 ActiveSense 未做等效验证。
- Sony WH / WF-1000XM3 按耳机返回的降噪和环境声数据布局生成手动场景。交谈为环境声 15 档、开人声聚焦，环境声为 12 档、关人声聚焦。减风噪仅在可调时出现。按设备能力保留降噪优化器。[Sony 按行为自动调节](https://helpguide.sony.net/mdr/wh1000xm3/v1/en/contents/TP0001703107.html)仍需 Sound Connect。
- FreeClip 2 只提供设备报告可选的默认、低音增强、高音增强、人声。已连接只说明通道打开，不能代替功能读回。
- Acton III 可在「保存音色」中为每台音箱记录桌面、客厅、夜听三组低音和高音，再次选择可覆盖或移除。「切换音色」另有均衡 5/5、人声 4/6、低音 7/5。切换前复查旋钮，若有变化先刷新。音色操作不写音量。[原厂应用](https://www.marshall.com/us/en/product/acton-iii?color=black&pid=1006008)仍用于摆位补偿和软件升级。

## 1.3 双平台反馈与隐私

「日志反馈」默认在应用私有空间记录最近 80 条事件，字段限于时间、固定型号和预定义的连接或操作结果。电量读回只记一次成功事件，快捷操作区分已请求、匹配目标和超时。不会记录地址、别名、具体电量、音色值或照片。可以暂停、继续和清空。复制把文本放到系统剪贴板，导出将文本写到你选择的目标。「预览反馈」在本地固定当次标题、正文和可选日志。预览时新产生的记录不会混入这次反馈。只想在本机保留内容时，点「只复制正文」或返回编辑。

1. 默认选中 [GitCode](https://gitcode.com/brandonRong/SoundHub/issues)。在「复制并打开 GitCode」后，剪贴板将被预览中的正文覆盖。登录所选平台，填写标题，把正文粘贴到新建 Issue 的描述栏，再核对并提交。链接自身不携带问题描述和日志。复制正文时可保留全部 80 条记录。若浏览器未打开，可从「查看 GitCode 反馈」进入项目新建 Issue。
2. 选择 [GitHub](https://github.com/brandonRong/SoundHub/issues) 后，「打开 GitHub」把预填链接交给浏览器和 GitHub，链接可能保留在浏览记录中。链接长度有上限，过长时仅移除最旧的整条记录并显示附带数量。若登录后草稿为空，返回声屿重新预览或使用「只复制正文」。
3. 只有手动提交后，Issue 才会公开。两个项目独立接收反馈，选择一个即可，不会自动转发。两条路径均不需要在声屿里填写平台的账号或令牌，应用无联网权限。Android 13 起将反馈剪贴板标记为敏感内容，系统仍可能保留剪贴板。请先检查正文，避免填写姓名、地址、联系方式或设备标识。
4. 专业设备诊断报告可另行复制到 GitCode 或使用 GitHub 预填。报告可能包含设备返回值，不会自动加入日常反馈。请勿公开原始系统错误报告或抓包文件。若网络中断，留在本机复制或导出即可。

## 跟进 PairFree

每次维护或准备新版时，在仓库根目录运行以下命令。需要 Python 3.9 及以上和 Git。

```sh
python tools/soundhub_upstream.py
```

脚本读取 Android 当前基线、官方正式版本标签以及主分支。缺少提交对象时只获取比较所需的对象，不改分支、标签、工作区或 FETCH_HEAD。按 Android 设备、共用文件和其他路径列出差异，给出提交摘录与比较链接。检查失败会返回非零状态。可以在已有标签的仓库内用 `--from-tag v0.24.2 --local-to v0.31.0` 离线复盘。

1.2 在 Bose QC Earbuds II、FreeClip 2 以及已上报降噪布局的两款 XM3 上，将交互指令和对应读回排在尚未发出的查询之前。它们沿用原来的串行发送器和应答间隔。切换设备或关闭均衡器时取消旧设备等待发送的均衡器调整。跟进上游时需一并核对 Conversation、TalkDriver、Equalizer、场景和连接页回归。

正式版本先核对 Changelog、型号表、共用连接代码、权限、协议和 UI，再决定适用改动。开发分支的变化单列。1.1 合入的上游修复包括 [Bose 模式变化通知](https://github.com/Omega-Destroyer/PairFree/commit/7bdba8b1) 和 [华为固件识别](https://github.com/Omega-Destroyer/PairFree/commit/1cae8b7d)。保留声屿包名、自己的版本号和签名，更新 `FeedbackReport.BASE` 后跑全套回归。只读检查不涉及自动合并、推送、安装或定时任务。

手机端首页底部「版本与更新」由浏览器打开 GitCode 或 GitHub 的声屿项目、PairFree 正式版或基线之后的差异。两个平台分别接收反馈。发行版和附件从 GitHub 同步到 [GitCode 发行版](https://gitcode.com/brandonRong/SoundHub/releases)，维护者可查看[授权与补传说明](.github/GITCODE_RELEASE.md)。上游 APK 与声屿的包名、功能和签名不同，不能当作声屿覆盖包。

## 复现与验收

使用 JDK 25、Android SDK 37 和 Build Tools 37.0.0，进入 `android` 目录运行以下命令。

```sh
./gradlew :protocol:test :core:test :app:testDebugUnitTest :app:assembleRelease
```

Windows 使用 `gradlew.bat`。未提供 `soundhub.*` 签名属性时构建未签名 APK，使用自己的签名并妥善保存。原有用户升级需要相同包名、升高的 versionCode 和相同证书。请勿提交密钥、签名口令、本地设置、用户日志或未获得分发许可的品牌图。

公开版本默认使用矢量图。自用构建可在构建副本的 `android/app/src/main/assets/devices/` 中放置有权使用的静态图片，文件名依次为 `bose.photo`、`sonywh.photo`、`sonywf.photo`、`acton.photo`、`go3.photo`、`pods2.photo`、`pods3.photo`、`clip2.photo`。图片内容为 PNG 或 JPEG，扩展名统一为 `.photo`。可选同名 `.frame` 用四个大端无符号 16 位整数存放千分比形式的左、上、右、下边界。没有图或解码失败时回到绘图。也可安装后直接选图。

[soundhub-tests](soundhub-tests) 保存额外的 Android 15 模拟测试。分别运行基础界面测试和带 `--connected` 的四设备切换测试，覆盖手动关联、音频路由失效、开盖估算、照片、反馈、日志导出、音色保存与调节、指令内容、延迟应答和 Acton III 状态机。实物验收还应包含一加 13 的系统版本、原厂应用占用、锁屏重连、逐项操作和设备读回。

许可、贡献及变更范围见 [README](README.md) 和 [应用内声明](android/app/src/main/assets/soundhub-notices.txt)。上游 CI 和依赖更新配置在 `docs/pairfree-ci/` 中作为示例保留。
