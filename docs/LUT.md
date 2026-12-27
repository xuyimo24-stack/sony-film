# Film Sim CN · 10 款桌面调色 LUT

适合用 ZV-E10、A6400、A7 III 等机身拍摄，再在电脑上调色。解压后可在支持 3D LUT 的软件里载入 `.cube` 文件。这组文件仅供后期使用，无需连接相机，也不提供机内安装功能。

## 用法

1. 先校正白平衡和曝光，把图像转换至 **sRGB**。照片可直接使用 sRGB JPEG。RAW 先完成显影，S-Log、HLG 或其他视频素材先做正确的色彩空间转换。检查应用 LUT 的那一步确实处于 sRGB，避免重复转换。
2. 在调色软件中新增一个调色节点或颜色查找图层，选择下面的一款 `.cube`。每次只套用一款，先看 100% 效果，觉得太浓可降低混合比例。
3. 导出前检查肤色、高光和暗部。09 在满强度时为纯黑白，降低混合比例会重新带入原图颜色。

| 文件编号 | 风格 |
|---|---|
| 01 · 02 · 03 | 富士 NC 经典负片、CC 经典正片、NN 怀旧负片 |
| 04 · 05 · 06 | 哈苏自然色彩、中画幅人像、自然风光 |
| 07 · 08 · 09 · 10 | 徕卡经典、生动、高反差黑白、M 系列人文 |

## 采样和验证

每款取自中文版前十档之一。导出程序直接运行 `FilmLook.java`，使用 100% 强度，将每轴 33 个等距点映射至最接近的 8 位输入值，共 35,937 个节点。文件采用 RGB 通道顺序，红色变化最快，输入和输出范围均为 0–1。只包含色调与颜色变化，未添加光晕、颗粒和漏光。

导出后逐个回读节点，对照原程序检查 8 位 RGB 结果，再用每款 16,384 个随机颜色测量三线性插值误差。节点之间的插值、不同软件的混合方式及原片色彩都会影响最终效果。桌面调色不能保证与相机直出完全一致。

## 来源与许可

- [中文版源码及生成工具](https://github.com/xuyimo24-stack/sony-film-sim-cn)基于 [jegly 的 sonyalpha-film v1.11.0](https://github.com/jegly/sonyalpha-film/tree/v1.11.0)，项目采用 GPL-3.0。在源码根目录用 Python 3 和 JDK 17 运行 `python3 tools/cn/export_luts.py` 即可重新导出。
- 01 和 03 使用上游设计的曲线与矩阵。02 采用上游从 [FilmCamera](https://github.com/jegly/FilmCamera) 所用 [Film-Luts](https://github.com/YahiaAngelo/Film-Luts) 拟合的参数。04 至 10 使用中文版自调参数。读取和插值代码源自 [OpenMemoriesLUT](https://github.com/Pichuworks/OpenMemoriesLUT)。压缩包内的 `licenses/` 保留 GPL 和 MIT 许可文本。
- 品牌名称仅用于描述模拟风格，商标归各自所有。制作方与各品牌无隶属或授权关系。
