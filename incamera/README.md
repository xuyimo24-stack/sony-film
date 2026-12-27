# Sony Film · 机内插件中文版

四套改动分别基于上游机内插件，直接修改相机屏幕上的菜单。选择你的机型查看源码变更、测试记录和上游版本。**这是需要合入上游并编译的源码版，不能当固件、APK 或滤镜文件直接安装。**

| 机型与上游适用固件 | 改动位置 | 源码与验证 |
| --- | --- | --- |
| A6400 · 2.00 | Extra-Menu 第七页、内置胶片名称、七项微调和强度 | [A6400](a6400/) |
| ZV-E10 一代 · 2.02 / 2.03 | ZVE10-Plugin 左侧胶片库、九项微调、重置和收藏 | [ZV-E10](zve10/) |
| A7C II · 2.01 | Pilot 取景双栏菜单、插件选项、字号弹窗和中文字库 | [A7C II](a7c2/) |
| A6700 · 2.00 | PowerBox 主页、插件管理、外观列表与编辑提示 | [A6700](a6700/) |

各上游原有中文覆盖程度不同。改动限于上述界面，保留机身本来的对焦、快门、文件存储和色彩处理。A7C II 改的是 Pilot 的 Live Menu，与之前处理照片外观的 A7C II Tools 是不同的项目。

## 机内菜单预览

以下画面取自上游菜单绘制函数的离屏测试。ZV-E10 用灰底代替取景画面，A7C II 使用示例设置。A6400 和 A6700 的最终文字由机身绘制，可查看 [A6400 控件结果](a6400/README.md) 和 [A6700 菜单输出](a6700/menu-output.txt)。

| ZV-E10 · 滤镜抽屉 | A7C II · 插件设置 |
| --- | --- |
| ![ZV-E10 机内控件测试](zve10/drawer.png) | ![A7C II 机内菜单测试](a7c2/settings.png) |

## 获取对应的机内界面源码

每个目录内的 `files.json` 给出上游仓库、固定提交和文件修改前后的 SHA-256。`menu.patch` 包含这些文件的源码差异。每个机型的许可分别列在其目录中，A6400 部分遵守非商业许可。

准备相应版本的上游源码，用 Python 3.9+ 和 Git 运行下列对应的一行。最后一个路径必须是新目录。程序只读取本地源码，生成编辑后的完整菜单文件，保留上游相对路径，不覆盖原文件。

```sh
python3 incamera/apply_ui.py a6400 /path/to/A6400-Extra-Menu --output edited-a6400
python3 incamera/apply_ui.py zve10 /path/to/ZVE10-Plugin --output edited-zve10
python3 incamera/apply_ui.py a7c2 /path/to/Pilot-a7c2 --output edited-a7c2
python3 incamera/apply_ui.py a6700 /path/to/sony-a6700-powerful --output edited-a6700
```

省略 `--output` 时只在临时目录验证，校验通过后不保留输出。各机型之间不能混用。所有变更均在固定版本源文件上应用并核对过输出摘要。未编译整套机身插件，未连接这四款机身验证安装、拍摄或长期稳定性。
