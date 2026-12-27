# Sony Film · 机内插件中文版

**A7C II 已有[中文菜单更新包 1.0.1](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.1/Sony-Film-A7C2-Pilot-Menu-1.0.1.zip)**，仅限已运行兼容版 Pilot 的机身。[核对更新条件](#a7c-ii-菜单更新) · [查看发布记录与校验值](https://github.com/xuyimo24-stack/sony-film/releases/tag/menus-v1.0.1)

四款机型都提供[菜单源码补丁](https://github.com/xuyimo24-stack/sony-film/releases/tag/menus-v1.0.0)。源码需要合入对应版本的原插件编译，不能直接安装。

| 机型与上游适用固件 | 改动位置 | 源码与验证 |
| --- | --- | --- |
| A6400 · 2.00 | Extra-Menu 第七页、内置胶片名称、七项微调和强度 | [A6400](a6400/) |
| ZV-E10 一代 · 2.02 / 2.03 | ZVE10-Plugin 左侧胶片库、九项微调、重置和收藏 | [ZV-E10](zve10/) |
| A7C II · 2.01 | Pilot 取景双栏菜单、插件选项、字号弹窗和中文字库 | [A7C II](a7c2/) |
| A6700 · 2.00 | PowerBox 主页、插件管理、外观列表与编辑提示 | [A6700](a6700/) |

各上游原有中文覆盖程度不同。改动限于上述界面，保留机身本来的对焦、快门、文件存储和色彩处理。A7C II 改的是 Pilot 的 Live Menu，与之前处理照片外观的 A7C II Tools 是不同的项目。

## A7C II 菜单更新

适用于 **ILCE-7CM2 固件 2.01**，且现有 Pilot Live Menu 能在 `modules.json` 中保存各模块的启用状态。原厂系统、旧版 Pilot 或只装有 A7C II Tools 的相机无法使用此包。无法确认现有版本时请先暂停更新。

1. 关机并等待读写结束，取出存储卡，完整备份卡上的 `pilot` 文件夹。
2. 解压下载包。核对卡上 `/pilot/modules.json` 中原菜单的文件名，用包内 `pilot/MNUI.so` 替换这一个文件，沿用原文件名。保留现有清单和其他模块，避免同时加载两份菜单。
3. 安全推出存储卡，插回机身，重新开机。取景时长按 MENU 打开菜单。旧设置会保留，若仍显示英文，在 PILOT → LANGUAGE 中切换语言。

如出现加载异常，关机后恢复备份的 `pilot` 文件夹。第三方模块有导致异常或设置丢失的风险。本包只含菜单模块、对应源码、许可和校验记录，不含固件或 Pilot 框架。[上游兼容说明](https://github.com/UzLung1435/Pilot-a7c2/blob/92149058d4912440ec187bb00dd6d76e81c49965/modules/menu_ui/a7c2/LIVE_MENU_A7C2.md#安装)

## 各机型编译进度

| 机型 | 已通过的检查 | 安装条件或限制 |
| --- | --- | --- |
| A6400 | 中文标签和微调控件函数通过 ARM 编译，模拟检查 8,064 组状态 | 第七页标题与胶片控件分属 [Extra-Menu 核心和胶片模块](a6400/README.md)。上游未提供独立菜单更新包 |
| ZV-E10 一代 | 滤镜抽屉源文件通过 ARMv7 编译，验证 42 项字宽 | [上游将菜单编入完整插件](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/CMakeLists.txt#L435-L501)，无法用卡上的滤镜包更新菜单 |
| A7C II | AArch64 菜单模块可重复构建，检查 15 个导出接口、24 帧模拟图和 270 个字形 | 仅供上述 Pilot 用户更新。未实测机身加载、按键或拍摄 |
| A6700 | 两种配置下的菜单文字函数通过 ARM64 编译，8 款外观的模拟输出与本机测试一致 | 核心与 Looks 需要上游签发。[公开构建的未签名文件不能安装](https://github.com/xyzhangxin/sony-a6700-powerful/blob/b95dfd2188d948f2b3a71ce367b3de98b28f9752/core/README.md) |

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

省略 `--output` 时只在临时目录验证，校验通过后不保留输出。各机型之间不能混用。所有变更均在固定版本源文件上应用并核对过输出摘要。四款均未在真机上验证安装、拍摄或长期稳定性。
