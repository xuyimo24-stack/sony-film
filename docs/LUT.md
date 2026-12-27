# Sony Film · 桌面调色 LUT

适合用 ZV-E10、A6400、A7 III 等机身拍摄，再在电脑上调色。两个压缩包各有 10 款风格，可以单独下载。只需在支持 3D LUT 的软件里载入 `.cube` 文件，无需连接相机。

如需 A6400、ZV-E10 一代、A7C II、A6700 的照片滤镜，请选[对应的机型包](../README.md#照片滤镜与离线调色)。A7C II 和 A6700 的[视频 LUT](video.md)另行下载。不要混用视频和照片 LUT。

## 选择调色包

**富士、哈苏与徕卡风格** · [下载 10 款 LUT](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.6/FilmSim-CN-10-LUTs.zip)

| 文件编号 | 风格 |
|---|---|
| 01 · 02 · 03 | 富士 NC 经典负片、CC 经典正片、NN 怀旧负片 |
| 04 · 05 · 06 | 哈苏自然色彩、中画幅人像、自然风光 |
| 07 · 08 · 09 · 10 | 徕卡经典、生动、高反差黑白、M 系列人文 |

**理光 GR 风格** · [下载 10 款 LUT](https://github.com/xuyimo24-stack/sony-film/releases/download/v1.11.0-cn.6/FilmSim-CN-Ricoh-10-LUTs.zip)

| 文件编号 | 风格 | 文件编号 | 风格 |
|---|---|---|---|
| 01 | 正片 | 06 | 漂白旁路 |
| 02 | 负片 | 07 | 复古 |
| 03 | 高反差黑白 | 08 | 交叉冲洗 |
| 04 | 电影黄 | 09 | 柔调黑白 |
| 05 | 电影绿 | 10 | 硬调黑白 |

## 用法

1. 先校正白平衡和曝光，把图像转换至 **sRGB**。照片可直接使用 sRGB JPEG。RAW 先完成显影，S-Log、HLG 或其他视频素材先做正确的色彩空间转换。检查应用 LUT 的那一步确实处于 sRGB，避免重复转换。
2. 在调色软件中新增一个调色节点或颜色查找图层，选择一款 `.cube`。每次只套用一款，先看 100% 效果，觉得太浓可降低混合比例。
3. 导出前检查肤色、高光和暗部。徕卡 09 和理光 03、09、10 在满强度时为纯黑白，降低混合比例会重新带入原图颜色。

## 采样和验证

导出程序直接运行中文版的 `FilmLook.java`，使用 100% 强度，将每轴 33 个等距点映射至最接近的 8 位输入值，共 35,937 个节点。文件采用 RGB 通道顺序，红色变化最快，输入和输出范围均为 0–1。只包含色调与颜色变化，未添加光晕、颗粒和漏光。

导出后逐个回读节点，对照原程序检查 8 位 RGB 结果，再用每款 16,384 个随机颜色测量三线性插值误差。程序还会检查黑白风格输出的三个通道是否相等。节点之间的插值、不同软件的混合方式及照片本身的色彩都会影响最终效果。桌面调色不能保证与相机直出完全一致。

## 重新导出

在 cn.6 源码的根目录用 Python 3 和 JDK 17 先执行 `python3 tools/cn/pack_films.py unpack`，然后执行以下任一命令，输出位于 `build/luts/`。

| 导出内容 | 命令 |
|---|---|
| 富士、哈苏与徕卡风格 | `python3 tools/cn/export_luts.py` |
| 理光 GR 风格 | `python3 tools/cn/export_luts.py --pack ricoh` |
| 同时生成两个压缩包 | `python3 tools/cn/export_luts.py --pack all` |

## 来源与许可

- 中文版基于 [jegly 的 sonyalpha-film v1.11.0](https://github.com/jegly/sonyalpha-film/tree/v1.11.0)，项目采用 GPL-3.0。读取和插值代码源自 [OpenMemoriesLUT](https://github.com/Pichuworks/OpenMemoriesLUT)。压缩包内的 `licenses/` 保留相关 GPL 和 MIT 许可文本。
- 富士 01 和 03 使用上游设计的曲线与矩阵。富士 02 采用上游从 [FilmCamera](https://github.com/jegly/FilmCamera) 所用 [Film-Luts](https://github.com/YahiaAngelo/Film-Luts) 拟合的参数。哈苏、徕卡与理光风格使用中文版自调参数。
- 品牌名称仅用于描述模拟风格，商标归各自所有。制作方与各品牌无隶属或授权关系。
