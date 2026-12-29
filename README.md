# Sony Film

索尼相机的中文机内菜单与胶片模拟。

[机内插件下载](#机内插件中文版) · [A7 II 等机型的 APK](#胶片模拟-apk) · [原厂菜单配方与滤镜包](#照片滤镜与离线调色)

## 机内插件中文版

为四款相机的现有插件补齐中文，调整菜单布局和按键提示。对焦、快门、照片存储和色彩处理保持不变。

**A7C II 已装兼容版 Pilot Live Menu 的用户**，请按[卡上原菜单的文件名选包](incamera/README.md#a7c-ii-菜单更新)，只替换同名文件。其余三款暂时只有源码，已装原插件也无法直接用这些源码覆盖。四款均未在真机上测试。

| 机型 | 机身固件 | 原插件与改动 | 下载 |
| --- | --- | --- | --- |
| **A6400** | 2.00 | [Extra-Menu](incamera/a6400/) · 选片、7 项微调、退出时恢复界面 | [新版源码补丁](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.7/Sony-Film-A6400-menu-debug-source.zip) |
| **ZV-E10 一代** | 2.02 / 2.03 | [ZVE10-Plugin](incamera/zve10/) · 8 行滤镜列表、9 项微调与重置 | [仅源码](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.0/Sony-Film-Menu-ZV-E10.zip) |
| **A7C II** | 2.01 | [Pilot](incamera/a7c2/) · 双栏菜单、中文字体、选项弹窗 | **[按文件名下载](incamera/README.md#a7c-ii-菜单更新)** |
| **A6700** | 2.00 | [PowerBox](incamera/a6700/) · 插件状态、外观列表、编辑提示 | [仅源码](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.0/Sony-Film-Menu-A6700.zip) |

[A7C II 覆盖包 1.0.2](https://github.com/xuyimo24-stack/sony-film/releases/tag/menus-v1.0.2) · [四款源码补丁 1.0](https://github.com/xuyimo24-stack/sony-film/releases/tag/menus-v1.0.0) · [编译进度与限制](incamera/README.md#各机型编译进度)

| ZV-E10 · 胶片库与微调 | A7C II · 取景辅助设置 |
| --- | --- |
| ![ZV-E10 胶片库选中富士 NC，底栏显示九项参数](incamera/zve10/drawer.png) | ![A7C II 左栏选取景辅助，右栏调整示波器模式](incamera/a7c2/settings.png) |

两图由插件的菜单代码模拟绘制，灰底代替取景画面。另见 [A6400 微调示例](incamera/a6400/README.md#机内操作) 和 [A6700 菜单文字](incamera/a6700/menu-output.txt)。

## 胶片模拟 APK

**[下载 A7 II（ILCE-7M2）专版 cn.8](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.8/FilmSim-CN-1.11.0-cn.8-ILCE-7M2.apk)** · [发布说明与校验值](https://github.com/xuyimo24-stack/sony-film/releases/tag/v1.11.0-cn.8)

半按快门合焦后显示绿色对焦框。Fn 菜单可分别开启三分网格和水平仪。已通过桌面与 APK 检查，待真机验证。

这款独立应用运行在 PlayMemories Camera Apps 上，包含 A7 II（A7M2）等 25 款机型配置。**A6400、ZV-E10、A7C II 和 A6700 不适用。**

[机型专版与兼容性](docs/models.md) · [下载自动识别版 APK](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.6/FilmSim-CN-1.11.0-cn.6.apk) · [安装与按键](使用说明.md) · [1.11.0-cn.6 预发布版](https://github.com/xuyimo24-stack/sony-film/releases/tag/v1.11.0-cn.6)

其余机型继续使用 cn.6。自动识别版和机型专版各选其一即可。A7 II（固件 4.01）的 cn.6 自动识别版曾通过安装与版本回读。初代 A7S 请仅用 JPEG，[RAW+JPEG 有卡死报告](https://github.com/jegly/sonyalpha-film/issues/9)。

![胶片模拟 APK 的桌面预览，左侧为取景，右侧为 Fn 菜单](preview/live-fn.png)

### 从富士 NC 开始

打开「胶片模拟」，从「原色」向右转动拨轮。前 3 档是富士 **NC 经典负片、CC 经典正片、NN 怀旧负片**，第 4–6 档是哈苏，第 7–10 档是徕卡，第 11–20 档是理光 GR。共 376 款风格，均为模拟效果。

支持实时调色的机身可直接拍出带效果的 JPEG。屏幕显示「仅回放试色」时，拍摄保留原色，可在回放中调色并另存。

<details>
<summary>查看哈苏、徕卡和理光 GR 的效果对比</summary>

同一张照片，强度 100%。以下预览由应用的调色代码生成，实际色彩会随机身、白平衡和曝光变化。

![原色与哈苏、徕卡七款风格对比](preview/styles.png)

![理光 GR 正片、负片、电影色调及黑白等十款风格对比](preview/ricoh.png)

[理光 GR 试拍步骤](使用说明.md#理光-gr-快速试拍) · [预览方法与样片来源](preview/README.md)

</details>

### A7 II 常用操作

| 操作 | 按键或位置 |
| --- | --- |
| [切换对焦](使用说明.md#对焦模式) | **Fn → 对焦模式**，左右选择。默认沿用机身设置，可选项取决于镜头 |
| [取景辅助](使用说明.md#取景辅助) | **Fn → 网格／水平仪**，左右切换，默认关闭 |
| [回放试色](使用说明.md#回放与删除) | 回放时上下切换效果，按 Fn 调整，按中心键另存 |
| [查找照片](使用说明.md#文件与卸载) | 拍摄的 JPEG 在 `DCIM`，另存的照片在 `FILMSIMC/DEV` |
| [删除当前照片](使用说明.md#回放与删除) | **C4 → 右键选「删除」→ 中心键确认**。试色时第一次按 C4 只退出试色 |

删除无法撤销。RAW+JPEG、受保护或无法确认的照片，请退出应用后用机身回放处理。

## 照片滤镜与离线调色

使用**原厂菜单**时，照着配方手动设置即可，无需安装插件。已装**第三方工具**的用户可核对工具和固件后下载[照片滤镜包](https://github.com/xuyimo24-stack/sony-film/releases/tag/looks-v1.0.0)。包内只有色彩数据和说明，尚未实机试拍。

| 机型 | 原厂菜单配方 | 对应工具与格式说明 | 照片滤镜包 |
| --- | --- | --- | --- |
| A6400 | [创意风格](docs/a6400.md) | [Extra-Menu](docs/compat-a6400.md) | [BIN · 8 款](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-A6400.zip) |
| ZV-E10 一代 | [创意风格](docs/zv-e10.md) | [ZVE10-Plugin](docs/compat-zve10.md) | [ZPLOOK · 8 款](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-ZV-E10.zip) |
| A7C II | [创意外观](docs/a7c2.md) | [A7C II Tools](docs/compat-a7c2.md) | [A7LOOK · 7 款](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-A7C2.zip) |
| A6700 | [创意外观](docs/a6700.md) | [PowerBox](docs/compat-a6700.md) | [PBLOOK · 8 款](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-A6700.zip) |

A7C II 的照片包供 A7C II Tools 使用，菜单补丁对应 Pilot。高反差黑白请用机身 BW 配方。A6700 的黑白滤镜可能略带颜色。

- **视频**　A7C II 和 A6700 可下载 [8 款视频 LUT](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-Video.zip)，仅适用于 S-Gamut3.Cine / S-Log3 输入。[导入与录制](docs/video.md)
- **电脑调色**　下载[离线调色工具](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film.html)，用浏览器在本地处理 JPEG 或 PNG。导出的 JPEG 不保留拍摄信息。[sRGB 照片 LUT](docs/LUT.md) · [查看工具界面](docs/sony-film.png)

## 源码与许可

[构建与测试](BUILD.md) · [资源来源](app/assets/NOTICE.txt) · [反馈问题](https://github.com/xuyimo24-stack/sony-film/issues)

机内菜单补丁遵循[各原插件许可](incamera/README.md)。[A6400](incamera/a6400/LICENSE) 采用 PolyForm Noncommercial 1.0.0，仅限非商业使用。A7C II 菜单模块采用 MIT，字库采用 SIL OFL。ZV-E10 和 A6700 的菜单改动采用 GPLv3。

胶片模拟 APK 基于 [jegly / sonyalpha-film v1.11.0](https://github.com/jegly/sonyalpha-film/tree/v1.11.0) 开发，沿用 359 款配方，采用 [GPL-3.0](LICENSE)。感谢 OpenMemories、Sony-PMCA-RE、FilmCamera、Film-Luts、OpenMemoriesLUT、Andrea Volpato 的 spektrafilm 及 Develop 项目。

照片滤镜包的格式和转换工具来自 PCIEARIA、nolan2628、QAQLeonard 和 PowerBox，许可与校验记录见上表的工具说明。[示例照片与署名](preview/README.md)

本项目与相机及胶片厂商无隶属关系。品牌名称仅用于说明适用机身或模拟风格。仓库不含索尼固件。
