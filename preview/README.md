# Sony Film · 取景界面预览与排版检查

在本目录运行 `./render.sh`，需要 JDK 17。也可将自选样片的绝对路径作为第一个参数。程序在电脑上调用应用中的 `FilmNames`、`FilmLook`、`FinderLayout` 和内置 `FinderSC.ttf`，不会连接相机。

- `live.png`、`fn.png`、`darkroom.png` 分别模拟拍摄、Fn 菜单和回放试色。每张 960 × 640，`live-fn.png` 是前两张的横向拼图。
- `focus.png` 展示拍摄时 Fn 菜单第 4 项「对焦模式」，可按左右键切换。
- `white-balance.png` 展示白平衡和色温设置，`compact.png` 展示精简按键布局。
- 以上取景预览使用富士「NC 经典负片」对应的 `153.bin`，强度为 75%。画面中的曝光、文件名和照片编号均为界面测试值。
- `styles.png` 使用同一张 Chelsea 原图，对比原色与新增的 7 种哈苏、徕卡风格。每格都按原图尺寸显示，由应用的 `FilmLook` 直接应用 `359.bin` 至 `365.bin`，强度 100%。
- `ricoh.png` 对比 10 款理光 GR 风格。每两行一组，左上角为同一张 Chelsea 原图，其余五格按菜单顺序排列。两组均使用原图尺寸，依次应用 `366.bin` 至 `375.bin`，强度 100%。
- `ricoh-fn.png` 展示 Fn 菜单中的「理光 GR · 正片」，使用 `366.bin` 和默认咖啡样片或自选样片，强度 100%。
- `playback-copy.png` 和 `delete-confirm.png` 展示使用理光 GR 正片效果的照片及默认选中「取消」的删除确认界面，使用的是测试文件名。

程序核对素材文件、前四个系列的顺序、富士前三项、理光 GR 的十个名称与文件编号，并检查两张对比图中各风格的输出差异。排版检查覆盖 376 种胶片、8 个常用屏幕尺寸、2 种按键布局、拍摄、回放试色、照片浏览、删除确认、删除进度和 Fn 菜单的 14 个选项。对每组数据检查字体缺字、文字超出画面、非预期截断、文字互相重叠、文字与强度条重叠。测试使用桌面 Java 字形度量，实际相机字体栅格化、屏幕颜色和实体按键仍需实测。

示例照片 [coffee.png](https://scikit-image.org/docs/stable/api/skimage.data.html#skimage.data.coffee) 来自 scikit-image，摄影 Rachel Michetti，拍摄于 Pikolo Espresso Bar，CC0。

示例照片 [chelsea.png](https://scikit-image.org/docs/stable/api/skimage.data.html#skimage.data.chelsea) 来自 scikit-image，摄影 Stefan van der Walt，CC0。
