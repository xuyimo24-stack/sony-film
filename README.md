# Sony Film

## 机内插件中文版

[机内菜单源码和验证](incamera/README.md) · [四机型下载页](https://github.com/xuyimo24-stack/sony-film/releases/tag/menus-v1.0.0) · [A7 II 等 25 款机型的 APK](docs/models.md)

本版直接修改四个现有插件的机内界面。选择对应的上游项目和固件版本。**下载的是源码补丁，需要合入对应插件后编译，不能直接复制到存储卡安装。** 已验证四套源码改动，尚未在这四台机身实测。

| 机型 | 原插件与适用固件 | 机内改动 | 源码下载 |
|---|---|---|---|
| A6400 | [Extra-Menu · 2.00](incamera/a6400/) | 第七页、胶片名称、七项微调与强度显示 | [A6400](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.0/Sony-Film-Menu-A6400.zip) |
| ZV-E10 一代 | [ZVE10-Plugin · 2.02 / 2.03](incamera/zve10/) | 八行滤镜列表、九项中文微调、收藏与重置 | [ZV-E10](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.0/Sony-Film-Menu-ZV-E10.zip) |
| A7C II | [Pilot · 2.01](incamera/a7c2/) | 双栏菜单、中文点阵字库、焦点与选项弹窗 | [A7C II](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.0/Sony-Film-Menu-A7C2.zip) |
| A6700 | [PowerBox · 2.00](incamera/a6700/) | 插件状态、外观名称和编辑提示 | [A6700](https://github.com/xuyimo24-stack/sony-film/releases/download/menus-v1.0.0/Sony-Film-Menu-A6700.zip) |

| ZV-E10 滤镜列表 | A7C II 设置页 |
|---|---|
| ![ZV-E10 滤镜列表](incamera/zve10/drawer.png) | ![A7C II 设置页](incamera/a7c2/settings.png) |

两图来自机内绘制函数的离屏测试。A6400、A6700 由机身负责最终绘字，可分别查看 [A6400 微调控件](incamera/a6400/) 和 [A6700 菜单输出](incamera/a6700/menu-output.txt)。

## 机内应用 · A7 II 等 25 款

在索尼相机上打开「胶片模拟」，选择胶片风格、调整强度。支持实时调色的机身可以直接拍出带效果的 JPEG，也可以在回放时试色并另存照片。

**[1.11.0-cn.6 预发布版](https://github.com/xuyimo24-stack/sony-film/releases/tag/v1.11.0-cn.6)**　[自动识别版 APK](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.6/FilmSim-CN-1.11.0-cn.6.apk) · [逐机型下载](docs/models.md) · [安装与按键](使用说明.md) · [电脑调色包](docs/LUT.md)

![NC 经典负片在取景与 Fn 菜单中的桌面预览](preview/live-fn.png)

### 哪些机身可安装 APK？

| 机身 | 适用范围 |
| --- | --- |
| A7 II | cn.6 自动识别版在固件 4.01 上已安装并回读版本号，未实测对焦、拍摄与删除 |
| A7、A7S、A7R II、A7S II、A6500 | 英文原版有用户测试记录，部分功能受限。初代 A7S 仅允许 JPEG |
| A7R、A5000、A5100、A6000、A6300 和部分 RX、HX、WX | 实验适配，需要机身测试。缺少实时调色能力时，只能在回放里试色 |
| A6400、ZV-E10、A7C II、A6700 | 见上方机内插件中文版。此 APK 不适用 |
| A7 III、A7C、A6100、A6600 等 | 可在电脑用 [离线中文版](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film.html) 或 [sRGB LUT](docs/LUT.md) 处理照片 |

这是基于 PlayMemories Camera Apps 的第三方应用。25 个机型配置共用同一个调色引擎。机型专版只接受指定型号，自动识别版根据机身选择配置。**只安装一个包。** 机型识别和签名通过不代表所有相机都能运行。请先看 [逐机型测试记录与限制](docs/models.md)，尤其是 [A7S 的 RAW+JPEG 卡死报告](https://github.com/jegly/sonyalpha-film/issues/9)。

### 对焦模式

拍照时按 **Fn → 对焦模式**（「强度」下一行），按左右键选择。默认沿用当前设置，切换后显示从机身读回的模式。

[A7 II 的对焦模式](https://helpguide.sony.net/ilc/1450/v1/en/contents/TP0000386486.html)有 AF-S、AF-C、DMF 和 MF。AF-A 仅在支持的其他机身上显示。可用选项还取决于镜头。[查看按键示意](使用说明.md#对焦模式)

### 回放与删除

**C4 → 右键选「删除」→ 中心键确认**，只删屏幕上这张。试色时第一次按 C4 只退出试色。弹窗默认选中「取消」，删除后无法撤销。RAW+JPEG、受保护或无法确认的照片，请用机身回放处理。

拍摄的 JPEG 在存储卡的 `DCIM`，另存效果的照片在 `FILMSIMC/DEV`。[查看回放按键与文件位置](使用说明.md#回放与删除)

![理光 GR 正片效果与默认选中「取消」的删除确认窗口](preview/delete-confirm.png)

## 理光 GR

按 Fn → 系列 → 理光 GR，进入第 4 个系列。原有 366 款配方保持不变，前十档顺序不变。取景时从「原色」往右转，第 11 至 20 档为新增的 10 款风格。

| 拨轮顺序 | 名称 | 调色方向 |
|---|---|---|
| 11、12 | 正片、负片 | 正片压深暗部并拉开红绿差异。负片提亮暗部，降低饱和度 |
| 13 | 高反差黑白 | 压暗阴影，拉开亮部与中间调 |
| 14、15 | 电影黄、电影绿 | 暖黄调与偏冷的青绿色调 |
| 16、17、18 | 漂白旁路、复古、交叉冲洗 | 分别降低饱和度、抬高黑位、改变色相 |
| 19、20 | 柔调黑白、硬调黑白 | 分别保留柔和的灰阶与清晰的明暗分界 |

![理光 GR 十款风格对比，强度 100%](preview/ricoh.png)

命名参考 [GR III 与 GR IIIx 影像控制](https://www.ricoh-imaging.co.jp/english/products/gr-3/spec/) 和 [GR IV 电影色调](https://www.ricoh-imaging.co.jp/english/products/gr-4/feature/03.html)。效果由本项目自行调制，未使用原厂配置。三款黑白在 100% 时输出纯黑白，降低强度会混入原色。预览由应用在电脑上的调色代码生成，未经过机身试拍。

## 全部 376 款风格

从「原色」向右转动圆轮，前三档为 **富士 NC 经典负片、CC 经典正片、NN 怀旧负片**。接下来是哈苏风格的自然色彩、中画幅人像、自然风光，以及徕卡风格的经典、生动、高反差黑白、M 系列人文。

![原色与七种自调风格的桌面对比图](preview/styles.png)

上图用同一张照片以 100% 强度生成。这七种风格采用自调的色调曲线和颜色矩阵，未使用厂商官方配置。机内处理、白平衡与曝光都会影响实拍结果。[示例图片来源与排版检查](preview/README.md)

## 中文版改了什么

- 简体中文取景与菜单，按机身切换按键提示。可在拍摄时收藏胶片、调整强度、设置白平衡。
- 启动时核对机型，分别检查曲线与颜色矩阵能力。A7S 增加 JPEG 检查，显影时保留不透明像素，修正 A6500 用户报告的另存照片发黑问题。
- 中文版独立安装，保留英文原版。支持自定义 `.cube` 文件。拍摄记录保存在存储卡的 `FILMSIMC` 目录。

## 照片滤镜与离线调色

**[下载离线调色工具](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film.html)** · [照片滤镜包](https://github.com/xuyimo24-stack/sony-film/releases/tag/looks-v1.0.0) · [A7 II 等 25 款机型的 APK](docs/models.md)

下载 `Sony-Film.html`，在电脑浏览器打开。选择机型，拖入照片，按住画面看原图。照片只在本地处理。富士 NC、CC、NN 放在最前面，后面是哈苏、徕卡和理光 GR。

| 机型 | 已有的社区工具和对应固件 | 照片滤镜下载 | 原厂菜单 |
|---|---|---|---|
| A6400 | [Extra-Menu · 2.00](docs/compat-a6400.md) | [8 个 BIN](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-A6400.zip) | [创意风格](docs/a6400.md) |
| ZV-E10 一代 | [ZVE10-Plugin · 2.02 / 2.03](docs/compat-zve10.md) | [1 个包，8 款 ZPLOOK 滤镜](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-ZV-E10.zip) | [创意风格](docs/zv-e10.md) |
| A7C II | [A7C II Tools · 2.01](docs/compat-a7c2.md) | [7 个 A7LOOK，黑白用 BW 配方](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-A7C2.zip) | [创意外观](docs/a7c2.md) |
| A6700 | [PowerBox · 2.00](docs/compat-a6700.md) | [8 个 PBLOOK](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-A6700.zip) | [创意外观](docs/a6700.md) |

**原厂机身**点「机内配方」，照着相机菜单手调，保留相机原有的对焦选择。上表的照片包供已有对应社区工具的用户使用。里面只有色彩数据和说明，不含固件或安装器。第三方机身改动有风险。四款照片包均已做文件校验，未在相机上试拍，拟合色彩可能与预览有差异。A6700 黑白可能略带颜色。

**电脑调色**可在「全部胶片」搜索 376 款风格、调整强度、另存 JPEG 或导出 sRGB CUBE。强度滑杆不改变机型包。RAW、HEIF 需先转为 JPEG 或 PNG。导出 JPEG 不保留拍摄信息。

**A7C II 和 A6700 视频**另有 [8 款视频 LUT](https://github.com/xuyimo24-stack/sony-film/releases/download/looks-v1.0.0/Sony-Film-Video.zip)，使用 S-Gamut3.Cine / S-Log3 输入，仅用于视频。[导入与录制](docs/video.md)

![Sony Film 中文版在 WebKit 中的实际界面，使用 CC0 咖啡样片](docs/sony-film.png)

## 源码与致谢

机内插件改动各自遵守[对应上游许可](incamera/README.md)。其中 [A6400 机内菜单](incamera/a6400/LICENSE) 遵守 PolyForm Noncommercial 1.0.0。A7C II 的菜单模块为 MIT，随附字库为 SIL OFL。ZV-E10 和 A6700 的菜单改动遵守 GPLv3。

照片滤镜包分别使用 [PCIEARIA](docs/compat-a6400.md)、[nolan2628](docs/compat-zve10.md)、[QAQLeonard](docs/compat-a7c2.md) 和 [PowerBox](docs/compat-a6700.md) 的色彩转换工具或文件格式。各自许可、转换来源和验证记录见对应页面。中文界面沿用 Sony Film 的色彩引擎和名称。示例照片由 Rachel Michetti 拍摄，取自 [scikit-image](https://scikit-image.org/docs/stable/api/skimage.data.html#skimage.data.coffee)，CC0。

基于 [jegly / sonyalpha-film v1.11.0](https://github.com/jegly/sonyalpha-film/tree/v1.11.0) 开发的独立中文改版，保留上游 359 款配方。感谢 OpenMemories、Sony-PMCA-RE、FilmCamera、Film-Luts、OpenMemoriesLUT、Andrea Volpato 的 spektrafilm 及 Develop 项目。

[从源码构建与测试](BUILD.md) · [GPL-3.0](LICENSE) · [资源来源及许可](app/assets/NOTICE.txt) · [报告机型表现](https://github.com/xuyimo24-stack/sony-film/issues)

本项目与相机及胶片厂商无隶属关系。品牌名称仅用于说明适用机身或模拟风格。仓库不包含索尼固件。
