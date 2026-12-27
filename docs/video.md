# Sony Film · A7C II 和 A6700 视频 LUT

这 8 个 `.cube` 专供 **S-Gamut3.Cine / S-Log3 动态影像**。可以录制带风格的视频，也可以只在屏幕上预览。拍照片请用 [A7C II](a7c2.md) 或 [A6700](a6700.md) 的机内配方。文件已通过程序校验，尚未在这两台机身上测试导入和实拍。

| 文件 | 风格 | 文件 | 风格 |
| --- | --- | --- | --- |
| `01NC.cube` | 富士 NC 经典负片 | `05LEICA.cube` | 徕卡经典 |
| `02CC.cube` | 富士 CC 经典正片 | `06GRPOS.cube` | 理光 GR 正片 |
| `03NN.cube` | 富士 NN 怀旧负片 | `07GRNEG.cube` | 理光 GR 负片 |
| `04HASS.cube` | 哈苏自然色彩 | `08GRBW.cube` | 理光 GR 高反差黑白 |

## 导入

1. 解压视频包，把所需的 `.cube` 文件放进存储卡根目录下的 `/Private/Sony/PRO/LUT/`。没有就逐层新建。只复制文件，保留卡上原有的目录和素材。请勿混入 [sRGB 照片 LUT](LUT.md)。
2. 把卡插回相机，切到动态影像。进入 **MENU → 曝光/颜色 → 颜色/色调 → 管理用户LUT → 导入/编辑**，在 User1 至 User16 中选一个空位，选存储卡和文件，按确定。
3. 在该用户位置把「输入」设为 **S-Gamut3.Cine / S-Log3**，AE 水平偏移先用 0 EV。建议先导入 `01NC.cube` 试拍一小段。[A7C II 导入说明](https://helpguide.sony.net/ilc/2360/v1/zh-cn/contents/211h_manage_lut.html) · [A6700 导入说明](https://helpguide.sony.net/ilc/2320/v1/zh-cn/contents/211h_manage_lut.html)

## 直接录制带风格的视频

1. 在 **MENU → 拍摄 → 影像质量/记录 → Log拍摄设置** 中把「Log拍摄」设为「关」。开启「灵活ISO」时无法选择图片配置文件。
2. 进入 **MENU → 曝光/颜色 → 颜色/色调 → 图片配置文件**，选 PPLUT1 至 PPLUT4 中的一个，按右键。选「基础风格」，按中心键，指定刚导入的用户 LUT。录制后颜色已经写入视频，剪辑时不要再套一遍。[A7C II 图片配置文件](https://helpguide.sony.net/ilc/2360/v1/zh-cn/contents/0412D_picture_profile.html) · [A6700 图片配置文件](https://helpguide.sony.net/ilc/2320/v1/zh-cn/contents/0412D_picture_profile.html)

## 保留 Log，只监看效果

1. 在「Log拍摄设置」里选「开(灵活ISO)」，色域选 **S-Gamut3.Cine / S-Log3**。「内置LUT文件」仅将 LUT 嵌入元数据，画面保留 Log。[索尼监看说明](https://helpguide.sony.net/di/pp/v1/en/contents/TP1000756721.html) · [A7C II Log 设置](https://helpguide.sony.net/ilc/2360/v1/zh-cn/contents/211h_log_shoot_setting.html) · [A6700 Log 设置](https://helpguide.sony.net/ilc/2320/v1/zh-cn/contents/211h_log_shoot_setting.html)
2. **曝光/颜色 → 颜色/色调 → 选择LUT** 选对应的 User 编号，再到 **设置 → 显示选项 → 显示LUT** 选「开」。[A7C II 显示设置](https://helpguide.sony.net/ilc/2360/v1/zh-cn/contents/211h_display_lut.html) · [A6700 显示设置](https://helpguide.sony.net/ilc/2320/v1/zh-cn/contents/211h_display_lut.html)

## 生成与校验

在仓库根目录运行 `python3 offline/video.py`，只用 Python 标准库。程序读取 `app/films.zip`，将 8 个文件输出到 `build/video/Private/Sony/PRO/LUT/`。

按[索尼技术说明附录](https://download.pro.sony/FNGP/protein/1237494271390/1237494271406.pdf#page=7)将全范围 S-Log3 码值还原为场景线性值，再从 S-Gamut3.Cine 转到 BT.709 原色。线性峰值超过 0.45 时，三个通道同比例柔和压缩高光。用 [sRGB](https://www.w3.org/TR/css-color-4/#color-conversion-code) 编码后应用本项目的 100% 风格曲线和矩阵，转为 [BT.709](https://www.itu.int/dms_pubrec/itu-r/rec/bt/R-REC-BT.709-6-201506-I%21%21PDF-E.pdf) 编码输出。高光处理和风格为项目自调，非厂商官方效果。[风格来源与许可](LUT.md#来源与许可)

运算保留浮点精度，输出 33 × 33 × 33 个节点，红色变化最快。程序核对 S-Log3 黑、灰、白参考值、原色色度和高光过渡，再逐点回读 8 个文件，检查节点数、RGB 范围、映射顺序、灰阶单调性和黑白通道一致性。
