# Sony Film · A6400 照片滤镜

适用于 **ILCE-6400 固件 2.00**，需已有能识别 SD 卡 FLUT v1 的 [A6400 Extra-Menu](https://github.com/PCIEARIA/A6400-Extra-Menu/tree/6835c63d9646cdb7591386d3add49339ab8f648a)。本包只含色彩文件，不含插件或固件。未安装该插件时，可用 [A6400 手调配方](a6400.md)。

## 在已有插件中选滤镜

解压后打开 `A6400/LUT`，先选择 `01NC.bin` 试用。此处的 .bin 是 1,888 字节的色彩数据，不能用作相机更新文件。按上游说明将所需文件放到存储卡的 `/A6400/LUT/`，保留原有文件，重名时先备份。进入插件的「载入 SD LUT 包」，选择 SD 卡滤镜。不同插件版本、出厂批次或语言下，菜单和可用功能有差异。

| 文件 | 屏幕名称 | 风格 |
| --- | --- | --- |
| 01NC.bin | NC经典负片 | 富士 NC |
| 02CC.bin | CC经典正片 | 富士 CC |
| 03NN.bin | NN怀旧负片 | 富士 NN |
| 04HN.bin | 哈苏自然色 | 哈苏自然色彩 |
| 05LC.bin | 徕卡经典 | 徕卡经典 |
| 06RP.bin | 理光正片 | 理光 GR 正片 |
| 07RN.bin | 理光负片 | 理光 GR 负片 |
| 08BW.bin | 高反差黑白 | 理光 GR 高反差黑白 |

名称按上游的 15 字节 UTF-8 上限缩写。文件经过格式、中文回读和校验值检查。颜色由 33 点 sRGB LUT 拟合，实际直出和中文显示尚未在机身验证。

## 从源码生成

依次运行 `python3 tools/cn/pack_films.py unpack`、`python3 offline/looks.py`。另行取得 PCIEARIA 的 [cube2a6400.py](https://github.com/PCIEARIA/A6400-Extra-Menu/blob/6835c63d9646cdb7591386d3add49339ab8f648a/v5-tab7/tools/cube2a6400.py)，遵守上游 [PolyForm Noncommercial 1.0.0](https://github.com/PCIEARIA/A6400-Extra-Menu/blob/6835c63d9646cdb7591386d3add49339ab8f648a/LICENSE)。本项目没有分发该程序。用 `python3 offline/a6400/export.py /path/to/cube2a6400.py` 按固定版本生成，省略路径时只校验已有输出。
