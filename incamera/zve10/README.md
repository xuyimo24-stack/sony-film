# ZV-E10 一代 · 机内滤镜菜单

[menu.patch](menu.patch) 修改 [ZVE10-Plugin 的滤镜抽屉](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/src/ui/overlay_lut_drawer.c)。上游已有简体中文，这次重排拍摄画面的控件，补齐图标、缩写和按键提示。交付的是 **机内 UI 源码补丁**，不含插件安装包或固件。

![机内滤镜列表与微调栏的 LVGL 模拟画面](drawer.png)

- 左侧一次显示 8 款滤镜。加载 Sony Film 的 8 款滤镜后，「胶片库」保留全部款式，「富士」「理光」「哈苏/徕卡」也能分别筛选。
- 选中滤镜时，上下键切换，右键进入微调，中键确认。底栏直接显示参数名和数值，强度带百分号，柔化显示「原生」「柔边」或「黑柔」。
- 顶部的收藏、SD 卡入口改用文字。卡内文件名和数量分栏显示。未找到滤镜包时，界面提示重新扫描。

![强度调节和两种重置操作的 LVGL 模拟画面](adjust.png)

微调时左右键选参数，上下键调数值。点「重置本项」只还原当前参数，点「重置本款」还原当前滤镜的整组调整。

## 版本与源码

- 上游为 [nolan2628/ZVE10-Plugin](https://github.com/nolan2628/ZVE10-Plugin/tree/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0)，固定提交 `7214ac9c56267d2d6a95f0b501ff3da73f89c5e0`。上游列出的一代机身固件为 2.02 和 2.03，不支持 ZV-E10 II。
- 只改 `src/ui/overlay_lut_drawer.c`。修改前后的 SHA-256 见 [files.json](files.json)。未改动按键事件处理、色彩算法和照片存储。
- 2026-12-27，Sony Film 基于上游作者和贡献者的代码修改。补丁沿用 [GNU GPL v3](LICENSE)，另见 [上游第三方许可说明](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/THIRD_PARTY_LICENSES.md)。未分发上游字库或 LVGL 源文件。

## 在电脑上校验

在 Sony Film 仓库根目录运行，最后一个参数替换成本地上游源码目录。脚本只在临时目录应用补丁。

```sh
python3 incamera/zve10/check_ui.py /path/to/ZVE10-Plugin
```

已用 `git apply --unidiff-zero` 回放并核对 SHA-256。使用上游 18、20 像素字库检查了 42 条标签和数值的字形及宽度。

两张图来自本地 [LVGL 9.2.2](https://github.com/lvgl/lvgl/tree/7f07a129e8d77f4984fff8e623fd5be18ff42e74) 离屏渲染。测试程序调用补丁后的抽屉构建、刷新和刻度绘制函数，使用上游控件样式、字库及 Sony Film 滤镜包的真实条目。灰底代替取景画面，微调数值、收藏和存储卡状态为测试数据。已检查列表、分类、强度、柔化、空卡和有卡六种状态，以及 8 行列表和 9 个微调控件的位置。未编译完整相机插件，尚未实机验证触控、按键或拍摄。
