# Sony Film · ZV-E10 一代照片滤镜

适用于已使用 [ZVE10-Plugin](https://github.com/nolan2628/ZVE10-Plugin) 的 **ZV-E10 一代**。上游列出已验证的固件为 **2.02 和 2.03**，不支持 ZV-E10 II。这个包只含 8 款照片滤镜数据。原厂菜单无法读取 `.zplook`，使用原厂相机可直接照着 [ZV-E10 手调配方](zv-e10.md) 设置。

## 先试富士 NC

1. 解压下载包，把 `SonyFilm.zplook` 放进存储卡根目录下的 `ZVP` 文件夹，最终路径为 `/ZVP/SonyFilm.zplook`。已有其他滤镜文件可以保留。
2. 在拍摄画面从左边缘向右滑，点滤镜抽屉顶部的类型键，进入 **SD** 列表选择 `SonyFilm`。[上游滤镜导入说明](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/docs/user-guide.md#内置双版本与-sd-热导入)
3. 选第一款 **富士 NC 经典负片**，先用默认强度 100% 在日光下拍一张 JPEG，回放看肤色和暗部。切换到其他风格时无需更换文件。

## 模拟色差

| 简称 | 风格 | 平均 ΔE00 | 第 95 百分位 |
| --- | --- | ---: | ---: |
| NC | 富士 NC 经典负片 | 0.67 | 1.72 |
| CC | 富士 CC 经典正片 | 0.73 | 1.95 |
| NN | 富士 NN 怀旧负片 | 0.67 | 1.62 |
| HN | 哈苏 自然色彩 | 0.29 | 0.68 |
| LC | 徕卡 经典 | 0.38 | 0.86 |
| RP | 理光 GR 正片 | 0.35 | 0.81 |
| RN | 理光 GR 负片 | 0.44 | 1.10 |
| BW | 理光 GR 高反差黑白 | 1.57 | 4.45 |

每款取 32,768 个 sRGB 网格中心点，比较上游模型模拟的照片颜色与原始 33 点 LUT 的插值结果。数值越小，模拟颜色越接近目标。黑白的亮度偏差相对大，个别颜色仍可能带轻微色调。上游标定条件为标准风格、6500 K，室内暖光下表现可能不同。**尚未在真机上验证导入、切换和拍摄效果。**

## 校验和重新生成

只想校验[预生成的滤镜包](../offline/zve10/SonyFilm.zplook)，在仓库根目录运行 `python3 offline/zve10/verify.py` 即可，无需安装依赖。也可以在命令末尾追加本地文件路径。脚本会核对 8 个滤镜的名称、顺序、参数范围和两层 CRC，并测试能否识别单条损坏的滤镜。

在仓库根目录使用 JDK 17 和 Python 3.12。本次使用 PyTorch 2.10.0、NumPy 2.5.5、Pillow 13.0.0。最后一步仅下载上游的两个调色工具和一份颜色标定表，核对 SHA-256 后在临时目录中运行。

```sh
python3 tools/cn/pack_films.py unpack
python3 offline/looks.py
python3 offline/zve10/build.py --fetch
python3 offline/zve10/verify.py build/adapters/zve10/ZVP/SonyFilm.zplook
```

已有对应版本的上游文件时，将 `--fetch` 换成 `--tools /path/to/ZVE10-Plugin` 即可离线构建。输出位于 `build/adapters/zve10/`。构建时检查曲线单调性、数值范围和模拟色差，再用上游读取函数逐项核对格式、名称、顺序和 CRC。

## 来源与许可

使用 [nolan2628 的调色工具](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/tools/train_zve10_look.py)、[标定表](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/docs/zve10_calibrated_response.json) 和 [ZPLOOK01 打包工具](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/tools/pack_zplook.py)（[GPL-3.0](https://github.com/nolan2628/ZVE10-Plugin/blob/7214ac9c56267d2d6a95f0b501ff3da73f89c5e0/LICENSE)）。色彩来自 [Sony Film 的照片风格](LUT.md#来源与许可)。下载包未包含上游插件或其内置滤镜。
