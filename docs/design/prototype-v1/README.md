# prototype-v1 截图记录

这里保存 2026-12-30 在现有普通非折叠 `ncm37` AVD（Android 17/API 37）上，由品牌重设计后的最终调试 APK `lilt-prototype-debug.apk` 经 `adb exec-out screencap` 得到的 Compose 真实渲染。AVD 原始规格为 1080×2400、420dpi；截图脚本仅在捕获期间临时覆盖窗口尺寸、旋转、密度与字体倍率，结束后已恢复。该 AVD 的系统语言为英文，因此顶部主字标为 `Lilt`，以细线分隔的辅助字标为「栖声」；默认中文资源顺序相反。

- `compact.png`：945×2100，360×800dp，手动窄直板预览。
- `expanded.png`：2100×1680，800×640dp，手动展开内屏预览；非物理折叠屏截图。
- `tabletop-preview.png`：2100×1680，手动桌面/半折叠预览；使用 24dp 合成空带，图中与顶部条均明确写“非真实转轴”。

最终图标、双语锁装、APK 与系统启动器截图见 [brand-v2.md](../brand-v2.md) 和 [brand-v2](../brand-v2/)。复现命令见 [首版原型文档](../prototype-v1.md#验证与截图) 与 `scripts/capture_prototype_screenshots.sh`。真实 `FoldingFeature` 姿态判定目前只有编译与单元测试证据，没有折叠真机截图。
