# Sony Film · A6700 照片外观

适用于 **ILCE-6700 固件 2.00**，且已有支持 `.pblook` v2 的 [PowerBox](https://github.com/xyzhangxin/sony-a6700-powerful)。本包只含照片色彩数据。使用索尼原厂菜单拍照请看 [A6700 手调配方](a6700.md)，拍视频请看 [视频 LUT](video.md)。

## 选一款试用

解压后，在 PowerBox 的 [LUT 市场](https://pb.susukele.com/online/?tab=looks) 选择「导入 LUT」，先选 `01NC.pblook`，核对显示名称和简称。每次导入一个文件，保留已有外观。索尼原厂「管理用户LUT」菜单不能读取这些文件。

| 文件 | 风格 | 平均 ΔE00 | 第 95 百分位 |
| --- | --- | ---: | ---: |
| `01NC.pblook` | 富士 NC 经典负片 | 0.76 | 1.59 |
| `02CC.pblook` | 富士 CC 经典正片 | 0.98 | 2.28 |
| `03NN.pblook` | 富士 NN 怀旧负片 | 0.60 | 1.37 |
| `04HN.pblook` | 哈苏 自然色彩 | 0.20 | 0.45 |
| `05LC.pblook` | 徕卡 经典 | 0.23 | 0.54 |
| `06RP.pblook` | 理光 GR 正片 | 0.22 | 0.53 |
| `07RN.pblook` | 理光 GR 负片 | 0.60 | 1.44 |
| `08BW.pblook` | 理光 GR 高反差黑白 | 0.82 | 1.58 |

表中数值是 **软件估算的色差**，越小越接近原始照片 LUT。每款使用 4,096 个独立颜色，比较 PowerBox 对打包后色彩参数的模拟结果和原始 sRGB LUT。黑白拟合仍可能带一点颜色，样本中同一像素的 RGB 通道最大差约为 5/255。尚未在相机上验证导入、切换或拍摄效果。

## 从源码生成

需要 Python 3、JDK 17 和 Node.js 20 或更新版本。在仓库根目录运行以下命令。

```sh
python3 tools/cn/pack_films.py unpack
python3 offline/looks.py
node offline/a6700/build.cjs
```

输入为 `build/looks/` 下的 8 个 33 点 sRGB 照片 LUT。输出在 `build/adapters/a6700/`。程序逐一回读 PBLF v2 文件，核对机型、固件、名称、图标、色彩数据标识和 CRC，并用修改过一个字节的样本检查损坏文件能否被拒绝。

本次构建还使用 [PowerBox 上游网页转换器](https://github.com/xyzhangxin/sony-a6700-powerful/blob/b95dfd2188d948f2b3a71ce367b3de98b28f9752/web/online/app.js#L3371-L3741) 的原始颜色处理函数独立转换，同一输入、名称、简称及说明下，8 份输出逐字节一致。

## 来源

[照片风格与许可](LUT.md#来源与许可) · [PowerBox 署名](https://github.com/xyzhangxin/sony-a6700-powerful/blob/b95dfd2188d948f2b3a71ce367b3de98b28f9752/NOTICE) · [GPL-3.0](../LICENSE)

Sony A6700 Powerful，Copyright (C) 2026 Sony A6700 Powerful 贡献者。项目按 GPL-3.0-only 复用色彩拟合、图标、外观打包及读取代码，改为本地 Node.js 模块。转换过程无需联网或连接相机。
