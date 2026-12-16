# 随连助手 Windows 1.3.0
面向 Windows 10/11 x64，运行安装版无需单独安装 Python 或 Android 开发工具。操作见 guide.txt。
## 打包
在干净的 Windows Python 3.13 环境安装 requirements.txt 中的依赖和 Inno Setup 6。先运行 build.ps1，再运行 .\pack.ps1 -AdbDir "本机 Android platform-tools 目录"。打包前核对依赖来源、版本及分发许可。仅将 output 里的安装文件发给使用者。不要复制本机设置或密钥。
## 工作原理
每个用户的配置保存在 %LOCALAPPDATA%\SuilianDesk。登录时通过 HKCU Run 启动。监听本机 5037 的 host:track-devices 事件和局域网 _adb-tls-connect._tcp。只重连用户已添加的序列号，优先使用发现的新地址，未发现时尝试保存的局域网地址。连接后核验序列号、型号，向有 DUMP 权限保护的 Android 接收器发送不含配置的 CHECK，返回 130 代表手机随连已确认。登录用户已配对和系统服务已配对是两种情况，ADB 服务更换后可能需要重新配对。
每约 120 秒复核，连接失败时逐步退避，托盘退出即停止。WiFi 隔离、防火墙、系统调试关闭、网络切换和 OEM 省电均可能延迟或阻止连接。Android 应用只展示上次成功时间。Windows 的移除与卸载不会撤销 Android 端配对。
## 验收
用测试机添加两台设备，确认不同端口及同网多机状态。仅断开本机传输，确认助手可自行重新连接，核对手机端时间。另测未配对、手机离网、睡眠恢复、安装升级、注销后自启、托盘退出。不要用真实配对码和个人设置做样例。
