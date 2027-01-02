# Nexo Print Control 社区版

原名 AD5X Control Center。应用和签名不变，可直接覆盖安装。APK 文件沿用原名称，以便更新提醒继续正常工作。

## [⬇ 下载安卓版 APK](https://github.com/kokozero/ad5x-control-center/releases/download/v0.7.0-ce.1/AD5X-Control-Center-Community-v0.7.0-ce.1.apk)

**v0.7.0-ce.1** · **推荐版本** · Android 8.0+ · [查看所有版本](https://github.com/kokozero/ad5x-control-center/releases)

🧪 **公开测试版：[0.8.0 beta 1](https://github.com/kokozero/ad5x-control-center/releases/tag/v0.8.0-beta.1)**，新增自动扣减耗材、实验性 AI 摄像头监看、“仅通过 VPN”模式和应用内更新。可能存在问题，日常使用请选择 0.7.0。

[English](README.md) · [Español](README.es.md) · 简体中文

**Español · English · 简体中文 · Français · Deutsch · Português · Italiano · 日本語 · Polski · Nederlands · 한국어**

首次使用时默认采用 Android 系统语言，不支持时使用英语。手动选择的语言优先，并保存在本机。

将闲置的 Android 手机或平板变成闪铸 AD5X 的本地监控面板。独立开源项目，与闪铸无隶属关系。采用 GPL-3.0-only 许可证。

0.7 版可管理最多 12 台打印机。仅 AD5X 可发送控制命令，其他型号（包括 Creator 5 Pro）仅供监控。

## 社区贡献者

一位社区成员建议在本地记录打印次数、耗材类型和颜色。我们正在评估统计图表以及 CSV 和 JSON 导出功能。仅凭配置的颜色无法确定实际耗材用量。

[查看社区建议及署名方式](CREDITS.md#community-contributors)。

## 安装和连接

1. 在 [GitHub 发布页](https://github.com/kokozero/ad5x-control-center/releases) 找到所需版本，展开 **Assets**，选择以 .apk 结尾的文件。请核对同一版本的 SHA-256 校验值。预发布版本仍在测试中。
2. 在 Android 8.0 或更高版本的设备上安装。已有同一签名的社区版时可直接更新，无需卸载。
3. 在 AD5X 上开启仅局域网模式，将手机或平板与打印机连接到同一可信的局域网。无需修改固件。
4. 点击顶部的语言选择器，选择「简体中文」。点击「设置」，输入打印机的局域网 IP 地址、序列号（与显示内容完全一致，包括 SN 前缀）和配对码，点击「保存并连接」。
5. 核对温度和打印状态。如需接收打印提醒，请允许通知。也可在未连接打印机时选择「演示」查看模拟数据。

## 安全和隐私

停止监控不会停止打印或关闭加热器。预热和操作时请留在打印机旁，并在打印机屏幕上确认结果。请勿将打印机端口暴露到互联网。

历史记录和工具箱数据保存在本机，不会在设备间同步。耗材库存需手动更新。费用计算以欧元为单位。
本地监控无需访问 GitHub。更新检查为可选功能。点击底部的「帮助我们改进」可报告问题或提出建议。GitHub 上的问题报告是公开的，请勿提供配对码、序列号、IP 地址或私人截图。
