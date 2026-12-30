# AirPods 安卓管家：能力边界研究

本项目研究普通安卓手机在没有 root、没有 Apple 设备协作时，究竟能读取和控制 AirPods 的哪些功能，为后续 APK 与折叠屏体验划定可验证的边界。当前阶段是证据调研与真机实验设计，不包含界面原型、APK 或可发布的控制功能。

截至 2026-12-30，本机只有安卓 SDK、模拟器和抓包基础工具，没有真实 AirPods + 安卓真机的本次实证。结论把 Android 官方 API、Apple 产品声明、开源实现、公开 issue 和本地可复现实验分开；模拟器、开源 README 与营销页面都不计为真机验证。

## 文档入口

- [安卓可读取与控制的能力矩阵](docs/research/android-airpods-capability-matrix.md)：逐能力判断“能、可能能但有条件、不能、未知”，按 AirPods 代际与型号列出边界、失败方式、证据等级和原始来源。
- [真机验证手册](docs/research/validation-playbook.md)：设备与工具、日志字段、只读顺序、受控写入、Apple 对照、成功/失败信号、脱敏和原始证据保存。
- [本次环境只读清点](docs/research/evidence/environment-2026-12-30.md)：本机 SDK、ADB、AVD、抓包工具和未完成事项。

## 当前工程判断

标准蓝牙路径适合作为首版基础：系统协作配对、A2DP/HFP 连接与音频路由、MediaSession 媒体键和本机播放控制。详细电量、入耳、降噪、通透、空间音频等主要落在 Apple 私有协议或 Apple 服务内；其中已有逆向源码的功能仍只具备条件性证据，不能直接变成普通 APK 的产品承诺。下一轮最值得做的是在一台 Android 17 真机和已知固件的 AirPods Pro 2 USB-C 上，把标准音频基线与无 root AACP 连通性放进同一组 HCI/Apple 对照实验。
