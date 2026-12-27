# Sony Film · A7C II 外观文件

仅适用于 **A7C II（ILCE-7CM2）2.01**，基于标准外观 ST。文件采用社区工具 [A7C II Tools 的 .a7look 格式](https://github.com/QAQLeonard/a7c2-tools/blob/v3.0.3/docs/zh-CN/lut-formats.md)。索尼原厂菜单不能直接导入，复制到存储卡也不会生效。

**保留原厂系统拍照**，请直接用 [8 组创意外观配方](https://github.com/xuyimo24-stack/sony-film/blob/main/docs/a7c2.md)。如果已经使用兼容的第三方工具，下面的文件可供选择。修改机身有损坏风险，本项目只提供色彩文件，未在相机上安装或试拍。

| 文件 | 风格 | 虚拟色样平均误差（0–255） |
| --- | --- | ---: |
| 01NC.a7look | 富士 NC 经典负片 | 1.64 |
| 02CC.a7look | 富士 CC 经典正片 | 1.66 |
| 03NN.a7look | 富士 NN 怀旧负片 | 1.60 |
| 04HN.a7look | 哈苏 自然色彩 | 0.52 |
| 05LC.a7look | 徕卡 经典 | 1.28 |
| 06RP.a7look | 理光 GR 正片 | 1.49 |
| 07RN.a7look | 理光 GR 负片 | 1.25 |

**中文名称**已写入文件，保留表中的英文短码。7 个名称均通过[上游 UTF-8 校验](https://github.com/QAQLeonard/a7c2-tools/blob/v3.20/src/looks/looktool/lookfile.py#L25-L38)。不同销售地区机身的字库显示尚未实测。若中文显示不全，可在[工具的机内名称栏](https://github.com/QAQLeonard/a7c2-tools/blob/v3.0.0/README.zh-CN.md#L210)改用 NC、CC 等短码。

**理光 GR 高反差黑白**建议直接选机身的 BW。将「图片配置文件」设为关，在[创意外观](https://helpguide.sony.net/ilc/2360/v1/zh-cn/contents/0411B_creative_look.html)中选 BW，对比度 +4、高光 +1、阴影 −3、褪色 0、锐度 4、锐度范围 3、清晰 4，白平衡自动。黑白文件的模型误差为 11.07，部分灰色仍会偏色，因此没有收录。

## 文件验证

由 Sony Film 的 33 点 sRGB 照片 LUT 按 100% 强度拟合，输入基准是 ST。表中数字来自 191 个独立留出的虚拟色样，按 RGB 通道计算平均绝对误差。数值越低表示模型预测越接近目标。模型来自单组 ISO 800、5000 K 测量，无法据此判断其他光线下的实拍色差。

- 7 个文件均通过 [v3.0.0 文件读取器](https://github.com/QAQLeonard/a7c2-tools/blob/v3.0.0/src/looks/looktool/lookfile.py)回读和色彩参数重构校验。v3.0.3 使用相同的相关数值模块。
- 格式为 `a7c2-creative-look/1`，包含 `native_photo`。对照 [v3.20 读取器](https://github.com/QAQLeonard/a7c2-tools/blob/v3.20/src/looks/looktool/lookfile.py#L12-L67)和[相对参数规范](https://github.com/QAQLeonard/a7c2-tools/blob/v3.20/src/looks/looktool/photoformat.py#L247-L276)，该版仍能识别这类结构。未实测其桌面界面和机身应用效果。
- 使用 [QAQLeonard/a7c2-tools v3.0.0](https://github.com/QAQLeonard/a7c2-tools/tree/v3.0.0) 的 MIT 版离线色彩模块，许可附在 `LICENSE-A7C2.txt`。未打包上游程序、相机固件或第三方预设。各风格均为近似效果。
