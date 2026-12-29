# Sony Film · 机内插件中文版

**[A7C II 菜单覆盖包 1.0.2](#a7c-ii-菜单更新)** 仅供已运行兼容版 Pilot Live Menu 的用户使用。按卡上文件名选择一份即可。已在使用 1.0.1 中文菜单的用户无需重复更新。

四款机型都提供[菜单源码补丁](https://github.com/xuyimo24-stack/sony-film/releases/tag/menus-v1.0.0)。源码需要合入对应版本的原插件编译，不能直接安装。

| 机型与上游适用固件 | 改动位置 | 源码与验证 |
| --- | --- | --- |
| A6400 · 2.00 | Extra-Menu 第七页选片、微调和退出恢复 | [新版源码补丁](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.7/Sony-Film-A6400-menu-debug-source.zip) · [测试与限制](a6400/) |
| ZV-E10 一代 · 2.02 / 2.03 | ZVE10-Plugin 左侧胶片库、九项微调、重置和收藏 | [ZV-E10](zve10/) |
| A7C II · 2.01 | Pilot 取景双栏菜单、插件选项、字号弹窗和中文字库 | [A7C II](a7c2/) |
| A6700 · 2.00 | PowerBox 主页、插件管理、外观列表与编辑提示 | [A6700](a6700/) |

各上游原有中文覆盖程度不同。改动限于上述界面，保留机身本来的对焦、快门、文件存储和色彩处理。A7C II 改的是 Pilot 的 Live Menu，与之前处理照片外观的 A7C II Tools 是不同的项目。

## A7C II 菜单更新

适用于 **ILCE-7CM2 固件 2.01**，且已能使用 A7C II 的 Pilot Live Menu。现有 Pilot 须支持在 `modules.json` 中保存每个模块的启用状态。原厂系统、旧版 Pilot 或只有 A7C II Tools 的机身不适用。

### 按原文件名选一份

关机并等待读写结束后取出存储卡，先将整个 `pilot` 文件夹备份到电脑。在卡上查看 `/pilot/modules.json` 中的菜单文件名，确认同名文件已存在于 `/pilot/`。找不到匹配项或不确定版本时，请勿覆盖。

| 卡上的菜单文件 | 对应下载 |
| --- | --- |
| `MNUI.so` | [下载 MNUI.so 覆盖包](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.2/Sony-Film-A7C2-MNUI.so.zip) |
| `MNUI.live.a7c2.so` | [下载 MNUI.live.a7c2.so 覆盖包](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.2/Sony-Film-A7C2-MNUI.live.a7c2.so.zip) |
| `pilot_menu_ui.so` | [下载 pilot_menu_ui.so 覆盖包](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.2/Sony-Film-A7C2-pilot_menu_ui.so.zip) |

1. 解压到电脑，只将 ZIP 根目录里的 **一个 .so 文件**复制到卡上 `/pilot/`，确认替换同名文件。不要替换整个文件夹、改动清单或同时放入多份菜单。
2. 安全推出存储卡，装回相机开机。取景时长按 MENU 打开菜单。若原设置为英文，在 PILOT → LANGUAGE 选择中文。
3. 如遇异常，关机并等待读写结束，从备份恢复原菜单文件和需要的设置。

本次只调整打包方式，三个包内的菜单程序均与 1.0.1 相同。每份附源码与许可，不含 Pilot 框架。已在模拟卡目录中测试重复覆盖和回退，`modules.json`、`config.txt` 和其他模块未改变。未在真机验证加载、设置保留或拍摄，第三方模块可能引发异常。

[预发布说明](https://github.com/xuyimo24-stack/sony-film/releases/tag/menus-v1.0.2) · [SHA-256 校验值](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.2/SHA256SUMS.txt) · [上游文件名说明](https://github.com/UzLung1435/Pilot-a7c2/blob/92149058d4912440ec187bb00dd6d76e81c49965/modules/menu_ui/README.md#安装)

## 各机型编译进度

| 机型 | 已通过的检查 | 安装条件或限制 |
| --- | --- | --- |
| A6400 | 8,064 组控件模拟、卡内名称和退出恢复等新增回归通过 | [Extra-Menu 5.6.1](https://github.com/PCIEARIA/A6400-Extra-Menu/releases/tag/v5.6.1-guardfix) 按整包升级。第七页标题和滤镜控件分属核心与胶片模块，尚无独立覆盖包 |
| ZV-E10 一代 | 滤镜抽屉源文件通过 ARMv7 编译，验证 42 项字宽 | [1.1.3 的菜单编入完整插件](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/CMakeLists.txt#L435-L501)。上游[暂不支持从存储卡更新](https://github.com/nolan2628/ZVE10-Plugin/issues/105#issuecomment-7808155350)，导入滤镜不会改变菜单 |
| A7C II | AArch64 菜单模块可重复构建，检查 15 个导出接口、24 帧模拟图和 270 个字形 | 仅供上述 Pilot 用户更新。未实测机身加载、按键或拍摄 |
| A6700 | 两种配置下的菜单文字函数通过 ARM64 编译，8 款外观的模拟输出与本机测试一致 | 已装 PowerBox 也需要[原签名者发布同 ID 更新](https://github.com/xyzhangxin/sony-a6700-powerful/blob/b95dfd2188d948f2b3a71ce367b3de98b28f9752/skills/powerbox-plugin/references/workflow.md#L46)。[第三方插件不能改写核心菜单](https://github.com/xyzhangxin/sony-a6700-powerful/blob/b95dfd2188d948f2b3a71ce367b3de98b28f9752/skills/powerbox-plugin/references/services.md#L39) |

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
