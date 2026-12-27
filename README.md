# Film Sim CN · 索尼机内胶片模拟

在相机上选胶片、调强度、对比原色。支持实时调色的机身可以直接拍出带效果的 JPEG，也可以在回放时给照片试色，另存副本。

**1.11.0-cn.3 多机型测试版**　[查看并下载对应机型](docs/models.md) · [自动识别版 APK](https://github.com/xuyimo24-stack/sony-film-sim-cn/releases/download/v1.11.0-cn.3/FilmSim-CN-1.11.0-cn.3.apk) · [安装与按键](使用说明.md) · [电脑调色包](https://github.com/xuyimo24-stack/sony-film-sim-cn/releases/download/v1.11.0-cn.3/FilmSim-CN-10-LUTs.zip)

![NC 经典负片在取景与 Fn 菜单中的桌面预览](preview/live-fn.png)

## 我的相机能用吗？

| 机身 | 适用范围 |
| --- | --- |
| A7 II | 上一版 cn.2 在 4.01 固件上已安装并回读版本号，cn.3 尚未真机试拍 |
| A7、A7S、A7R II、A7S II、A6500 | 英文原版有用户测试记录，部分功能受限。初代 A7S 仅允许 JPEG |
| A7R、A5000、A5100、A6000、A6300 和部分 RX、HX、WX | 实验适配，需要机身测试。缺少实时调色能力时，只能在回放里试色 |
| ZV-E10、A7 III 及更新代际、A7C、A6100、A6400、A6600、A6700 等 | 不能安装本应用。可在电脑上用 [10 款 sRGB LUT](docs/LUT.md) 处理照片 |

这是基于 PlayMemories Camera Apps 的第三方应用。25 个机型配置共用同一个调色引擎。机型专版只接受指定型号，自动识别版根据机身选择配置。**只安装一个包。** 机型识别和签名通过不代表所有相机都能运行。请先看 [逐机型测试记录与限制](docs/models.md)，尤其是 [A7S 的 RAW+JPEG 卡死报告](https://github.com/jegly/sonyalpha-film/issues/9)。

## 366 款风格

从「原色」向右转动圆轮，前三档为 **富士 NC 经典负片、CC 经典正片、NN 怀旧负片**。接下来是哈苏风格的自然色彩、中画幅人像、自然风光，以及徕卡风格的经典、生动、高反差黑白、M 系列人文。

![原色与七种自调风格的桌面对比图](preview/styles.png)

上图用同一张照片以 100% 强度生成。七种新风格采用自调的色调曲线和颜色矩阵，未使用厂商官方配置。机内处理、白平衡与曝光都会影响实拍结果。[示例图片来源与排版检查](preview/README.md)

## 中文版改了什么

- 简体中文取景与菜单，按机身切换按键提示。可在拍摄时收藏胶片、调整强度、设置白平衡。
- 启动时核对机型，分别检查曲线与颜色矩阵能力。A7S 增加 JPEG 检查，显影时保留不透明像素，针对 A6500 用户报告的黑色副本问题做了修正。
- 中文版独立安装，保留英文原版。支持自定义 `.cube` 文件。照片副本与拍摄记录保存在存储卡的 `FILMSIMC` 目录。

## 源码与致谢

基于 [jegly / sonyalpha-film v1.11.0](https://github.com/jegly/sonyalpha-film/tree/v1.11.0) 开发的独立中文改版，保留上游 359 款配方。感谢 OpenMemories、Sony-PMCA-RE、FilmCamera、Film-Luts、OpenMemoriesLUT、Andrea Volpato 的 spektrafilm 及 Develop 项目。

[从源码构建与测试](BUILD.md) · [GPL-3.0](LICENSE) · [资源来源及许可](app/assets/NOTICE.txt) · [报告机型表现](https://github.com/xuyimo24-stack/sony-film-sim-cn/issues)

本项目与相机及胶片厂商无隶属关系。品牌名称仅用于说明适用机身或模拟风格。仓库不包含索尼固件。
