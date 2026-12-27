# 取景界面预览与排版检查

在本目录运行 `./render.sh`，需要 JDK 17。也可将自选样片的绝对路径作为第一个参数。程序在电脑上调用应用中的 `FilmNames`、`FilmLook`、`FinderLayout` 和内置 `FinderSC.ttf`，不会连接相机。

- `live.png`、`fn.png`、`darkroom.png` 分别模拟拍摄、Fn 菜单和回放试色。每张 960 × 640，`live-fn.png` 是前两张的横向拼图。
- `white-balance.png` 展示白平衡和色温设置，`compact.png` 展示精简按键布局。
- 胶片使用富士「NC 经典负片」对应的 `153.bin`，强度为 75%。画面中的曝光、文件名和照片编号均为界面测试值。
- `styles.png` 使用同一张 Chelsea 原图，对比原色与新增的 7 种哈苏、徕卡风格。每格都按原图尺寸显示，由应用的 `FilmLook` 直接应用 `359.bin` 至 `365.bin`，强度 100%。

另行核对素材文件、系列顺序、富士前三项及七个新增效果的输出差异。排版检查覆盖 366 种胶片、8 个常用屏幕尺寸、2 种按键布局、拍摄、回放试色与 Fn 的 13 个选中位置。对每组数据检查字体缺字、文字超出画面、非预期截断、文字互相重叠、文字与强度条重叠。测试使用桌面 Java 字形度量，实际相机字体栅格化、屏幕颜色和实体按键仍需实测。

示例照片 [coffee.png](https://scikit-image.org/docs/stable/api/skimage.data.html#skimage.data.coffee) 来自 scikit-image，摄影 Rachel Michetti，拍摄于 Pikolo Espresso Bar，CC0。

示例照片 [chelsea.png](https://scikit-image.org/docs/stable/api/skimage.data.html#skimage.data.chelsea) 来自 scikit-image，摄影 Stefan van der Walt，CC0。
