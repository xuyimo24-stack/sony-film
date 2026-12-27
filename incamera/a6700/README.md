# A6700 · PowerBox 机内中文菜单

适用 [PowerBox](https://github.com/xyzhangxin/sony-a6700-powerful/tree/b95dfd2188d948f2b3a71ce367b3de98b28f9752) 的 ILCE-6700 固件 2.00 分支，PBC 1.1.2、Looks 3.3.3。[menu.patch](menu.patch) 调整机内菜单的中文、信息顺序和按键提示。上游已有部分中文，本次保留原有按键和操作逻辑。这里只提供源码改动，不能直接复制到存储卡运行。

## 机内能看到什么

| 位置 | 修改后的示例 |
| --- | --- |
| PowerBox 主页 | 插件管理、无线连接、版本信息、高级设置 |
| 插件管理 | 共 10 项　上下选择插件 |
| 插件列表 | 运行中　自定义外观 |
| 创意外观列表 | 01　富士 NC 经典负片 |
| 菜单当前值 | 富士 NC 经典负片 |
| 自定义外观编辑项 | 外观 01 NC　上下选 |

在「插件管理」中先看运行状态，再看功能名称。九款内置插件使用中文短标题，其他插件保留原名称。外观编号取自实际存放位置。主菜单省去编号，名称里已有独立的 NC、CC 或 NN 时只显示一次。内置外观仍遵守原有的中文名开关。若上游启用了另行加载的菜单标题，加载的标题仍优先。

示例中的「01」表示把 NC 放在第一个位置。自定义外观的操作参考[索尼 A6700 创意外观指南](https://helpguide.sony.net/ilc/2320/v1/zh-cn/contents/0411B_creative_look.html)。

## 修改范围

上游固定在 [b95dfd2188d948f2b3a71ce367b3de98b28f9752](https://github.com/xyzhangxin/sony-a6700-powerful/commit/b95dfd2188d948f2b3a71ce367b3de98b28f9752)。[files.json](files.json) 列出下列文件修改前后的 SHA-256。

- `core/src/pb_menu_bridge.h` 负责主页、副标题、状态列和确认提示。
- `plugins/looks/pb_look_asset_caption.h` 负责名称和简称的排列与去重。
- `plugins/looks/pb_looks_caption_hub.h` 分别生成列表编号和当前值。
- `plugins/looks/lut_editor.inc` 调整编辑项的编号与拨轮提示。

## 验证

已在固定版本的四个原始文件上执行 `git apply --check --unidiff-zero` 和 `git apply --unidiff-zero`，并校验修改后的文件。使用 [test_ui.py](test_ui.py) 提取实际 C 文本函数，分别在启用和关闭原生连接选择器两种配置下编译运行。测试使用本项目的 [8 个照片外观](../../docs/compat-a6700.md)，覆盖了主菜单与选择列表、插件状态、未知插件回退、中文名开关、空位、最长名称及第 10 个位置。

在 Sony Film 仓库根目录可用以下命令复测。第一个参数指向已应用补丁的上游源码目录，第二个参数指向 8 份 `.pblook` 所在目录。需要 Python 3 和 C11 编译器。

```sh
python3 incamera/a6700/test_ui.py /path/to/patched-powerbox build/adapters/a6700
```

[查看文本函数输出](menu-output.txt)。运行状态、文本缓冲区和机身接口由测试数据模拟。字体、行高和最终绘制由索尼机身负责，尚未整机编译或实机验证，无法确认长名称在屏幕上的截断位置。

## 许可

Sony A6700 Powerful，Copyright (C) 2026 Sony A6700 Powerful 贡献者。Sony Film 在其基础上修改菜单文本和排版，沿用 GPL-3.0-only。[上游署名](https://github.com/xyzhangxin/sony-a6700-powerful/blob/b95dfd2188d948f2b3a71ce367b3de98b28f9752/NOTICE) · [完整许可](../../LICENSE)
