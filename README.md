# Sony Film

在索尼相机上打开「胶片模拟」，选择胶片风格、调整强度。支持实时调色的机身可以直接拍出带效果的 JPEG，也可以在回放时试色并另存照片。

**[1.11.0-cn.6 预发布版](https://github.com/xuyimo24-stack/sony-film/releases/tag/v1.11.0-cn.6)**　[自动识别版 APK](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.6/FilmSim-CN-1.11.0-cn.6.apk) · [逐机型下载](docs/models.md) · [安装与按键](使用说明.md) · [电脑调色包](docs/LUT.md)

![NC 经典负片在取景与 Fn 菜单中的桌面预览](preview/live-fn.png)

## 我的相机能用吗？

| 机身 | 适用范围 |
| --- | --- |
| A7 II | cn.6 自动识别版在固件 4.01 上已安装并回读版本号，未实测对焦、拍摄与删除 |
| A7、A7S、A7R II、A7S II、A6500 | 英文原版有用户测试记录，部分功能受限。初代 A7S 仅允许 JPEG |
| A7R、A5000、A5100、A6000、A6300 和部分 RX、HX、WX | 实验适配，需要机身测试。缺少实时调色能力时，只能在回放里试色 |
| ZV-E10、A7 III 及更新代际、A7C、A6100、A6400、A6600、A6700 等 | 不能安装本应用。可在电脑上用 [两组 sRGB LUT](docs/LUT.md) 处理照片 |

这是基于 PlayMemories Camera Apps 的第三方应用。25 个机型配置共用同一个调色引擎。机型专版只接受指定型号，自动识别版根据机身选择配置。**只安装一个包。** 机型识别和签名通过不代表所有相机都能运行。请先看 [逐机型测试记录与限制](docs/models.md)，尤其是 [A7S 的 RAW+JPEG 卡死报告](https://github.com/jegly/sonyalpha-film/issues/9)。

## 对焦模式

拍照时按 **Fn → 对焦模式**（「强度」下一行），按左右键选择。默认沿用当前设置，切换后显示从机身读回的模式。

[A7 II 的对焦模式](https://helpguide.sony.net/ilc/1450/v1/en/contents/TP0000386486.html)有 AF-S、AF-C、DMF 和 MF。AF-A 仅在支持的其他机身上显示。可用选项还取决于镜头。[查看按键示意](使用说明.md#对焦模式)

## 回放与删除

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

## 源码与致谢

基于 [jegly / sonyalpha-film v1.11.0](https://github.com/jegly/sonyalpha-film/tree/v1.11.0) 开发的独立中文改版，保留上游 359 款配方。感谢 OpenMemories、Sony-PMCA-RE、FilmCamera、Film-Luts、OpenMemoriesLUT、Andrea Volpato 的 spektrafilm 及 Develop 项目。

[从源码构建与测试](BUILD.md) · [GPL-3.0](LICENSE) · [资源来源及许可](app/assets/NOTICE.txt) · [报告机型表现](https://github.com/xuyimo24-stack/sony-film/issues)

本项目与相机及胶片厂商无隶属关系。品牌名称仅用于说明适用机身或模拟风格。仓库不包含索尼固件。
