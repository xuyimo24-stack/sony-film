# A6400 · Extra-Menu 机内胶片菜单

[机内源码补丁](menu.patch) 基于 [A6400 Extra-Menu 的 Tab 7 源码](https://github.com/PCIEARIA/A6400-Extra-Menu/tree/6835c63d9646cdb7591386d3add49339ab8f648a/v5-tab7)，针对 ILCE-6400 固件 2.00。它修改第七页、胶片选择和微调界面，不含固件或相机安装程序。

## 机内操作

在简体中文菜单选择「胶片模拟」。**上下选片，右键进入微调**。左右选参数，上下或拨轮改数值。按中心键确认，按 MENU 取消。半按快门仍按上游逻辑确认当前效果。

| 页面 | 白色标题 | 当前胶片 | 橙色提示行 |
|---|---|---|---|
| 选片 | 胶片模拟 | NC经典负片 | 上下选片　右键微调 |
| 调对比度 | 微调　1/7 | NC经典负片 | 对比度　+2 |
| 调强度 | 微调　7/7 | NC经典负片 | 强度　75% |

上表来自菜单函数的测试值。NC 示例使用卡内自定义名称。补丁不增加滤镜，保持现有卡内名称和顺序。原来的「载入 SD LUT 包」在中文版改名为「存储卡滤镜」。

- 第七页显示简体插件标题、选项和内置胶片简称。十款内置胶片在菜单状态和选片页共用一致的中文名，关闭效果时显示「原色」。
- 选片页补上按键提示，进入微调后保持胶片名可见。上方显示当前位置，下方同时显示参数和当前值。
- 对比度、阴影、饱和度、高光、冷暖、色调六格按原控件标称尺寸缩放到约 69 像素，间距约 5 像素，强度独立显示。保留繁体和英文分支。按键、对焦、拍摄和色彩处理逻辑不变。

## 验证与许可

变更文件为 `v5-tab7/mlv2/core_qemu.c`、`v5-tab7/mods/film_sim_tab7.c` 和新增的 `v5-tab7/mods/sony_film_ui.h`。固定版本和变更前后文件摘要见 [files.json](files.json)。

[check_ui.py](check_ui.py) 取出改过的 C 菜单函数，替换底层绘制接口为内存控件。核对 3 种语言、12 个胶片位置、8 种焦点、7 个调节值和 4 档强度，共 8,064 种组合。运行 `python3 incamera/a6400/check_ui.py /path/to/edited-menu` 可以复测。未编译完整机内插件，最终字号、显示裁切、机身批次兼容性与实机操作仍待验证。

Required Notice: Copyright 2026 A6400 Extra-Menu contributors.

本目录单独遵守 [PolyForm Noncommercial 1.0.0](LICENSE)。修改方为 Sony Film，修改日期为 2026-12-27。另见 [上游声明](NOTICE)、[MIT 组件归属](licenses/ivica00-MIT.txt) 和 [许可范围](https://github.com/PCIEARIA/A6400-Extra-Menu/blob/6835c63d9646cdb7591386d3add49339ab8f648a/THIRD_PARTY.md)。
