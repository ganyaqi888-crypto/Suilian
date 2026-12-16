# 随连 · Suilian

**回家让路由器接手，出门让手机接上。坐到电脑前，已配对的手机也能自动连回来。**

[第一次使用，跟着安装教程走](docs/quickstart.md) · [1.3.0 全部下载](https://github.com/ganyaqi888-crypto/Suilian/releases/tag/v1.3.0) · [反馈问题](https://github.com/ganyaqi888-crypto/Suilian/issues)

| 你想做什么 | 下载 1.3.0 | 适用设备 |
| --- | --- | --- |
| 出门开 VPN，回家停 VPN，按家庭网络管理无线调试 | [安卓安装包 APK](https://github.com/ganyaqi888-crypto/Suilian/releases/download/v1.3.0/Suilian-1.3.0-arm64.apk) | Android 12 及以上，ARM64 |
| 电脑自动发现和重连已添加的手机 | [Windows 安装包 EXE](https://github.com/ganyaqi888-crypto/Suilian/releases/download/v1.3.0/SuilianDesk-1.3.0-x64-Setup.exe) | Windows 10 / 11，x64 |
| 发给朋友，离线照着操作 | [中文纯文字教程 TXT](https://github.com/ganyaqi888-crypto/Suilian/releases/download/v1.3.0/Suilian-1.3.0-Guide.txt) | 手机和电脑都能看 |

只想切换网络，装安卓端就够了。只想让电脑重连已开启无线调试的手机，装 Windows 助手即可。想让手机回家后自己开启调试，再由电脑自动连接，请两端都装。

## 为什么做随连

家里路由器已经能访问常用网站，手机却还开着 VPN，两边的代理有时会冲突。随连认出家里的 WiFi 后，会按设置停掉手机 VPN。出门切到流量或其他网络，再自动启动。**需要你自己有可用线路**，软件不附送代理或订阅。

另一件烦心事是手机明明已配对，电脑却连不上。安卓无线调试的端口会变。1.3.0 的 Windows 助手可随用户登录启动，在托盘等待设备，发现新端口后尝试重连。手机端显示上次验证成功时间，电脑端显示连接状态。连接后，支持 ADB 的 Codex 等工具就能在你的授权下协助操作手机。

## 第一次用，记住两件事

- **配对和连接分两步。** 第一次先填配对码弹窗的地址，再填无线调试主页面的地址。两个端口通常不同。每台手机分别添加。
- **无线调试是可选功能。** 只在可信的加密家庭网络使用，配对电脑可操作手机。自动开启调试需要系统授权、家庭 WiFi 名称和受信任接入点同时匹配。代理规则只看 WiFi 名称，同名热点也可能触发停用 VPN。

## 线路和体检

可扫码、选相册图片或主动粘贴订阅，支持静态代理、按地区筛选、延迟优先、固定节点、故障换线和应用直连。首页可做出门预检。想固定出口时，关掉跨线路自动切换，再固定具体节点。节点不可用时需手动处理。服务商仍可能调整出口 IP。

[详细使用说明](使用说明.md) · [导入、分流和换机](docs/1.2.0.md) · [项目介绍](项目介绍.md)

## 已验证与限制

已在小米 15 和一加 12 上测试两台手机同时断开电脑端 ADB 后重连，并验证小米调试端口变化后的发现。家庭网络保持连接时的测试结果不代表所有网络下的恢复速度。手机省电策略、调试开关、系统权限和局域网隔离都会影响重连。Windows 安装包暂未做发布者签名。

## 开发与许可

[安卓构建与测试](docs/构建与测试.md) · [Windows 助手构建说明](Windows/README.md) · [维护交接](AGENTS.md)

随连使用 [GPL-3.0](LICENSE)。安卓代理内核为 [Mihomo v1.19.35](https://github.com/MetaCubeX/mihomo/tree/af0c8cd6fe314e01cad8bb6bfbe3df717262a1a0)，二维码识别使用 [ZXing 3.5.3](LICENSE-ZXing.txt)。发布页提供含内核源码的源码包。自行构建的 APK 可能与发布版签名不同。
