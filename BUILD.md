# 从源码构建 Sony Film

以下命令在仓库根目录执行。检查配方、预览界面和构建 APK 均无需连接相机。

## 四机型机内插件菜单

[各机身对应版本和源码合并方法](incamera/README.md)。在仓库根目录运行 `python3 incamera/package.py` 会生成四个独立的界面源码包。用 `python3 incamera/package.py --check build/menus` 逐文件比对。两条命令均不生成相机固件或可安装的插件二进制。

## 四机型照片滤镜版

使用 Python 3.9+、JDK 17 和 Node.js 20+。在仓库根目录运行。

```sh
python3 tools/cn/pack_films.py unpack
python3 offline/test_engine.py
python3 offline/package.py
python3 offline/verify.py
```

产物位于 `build/offline/`。打开 `Sony-Film.html` 可离线预览，里面的四个机型包与同目录 ZIP 内容一致。视频 ZIP 单独下载。检查已下载的发行附件时，把附件目录作为参数传给 `python3 offline/verify.py`，程序会本地重建后比对。

[色彩引擎测试](offline/test_engine.py) 对照 Java 逐像素比较 376 款、7 种强度。机型包按各自格式构建。[A6400](docs/compat-a6400.md)、[ZV-E10](docs/compat-zve10.md) 和 [A7C II](offline/a7c2/README.md) 使用已转换的色彩数据，文档列出重新拟合所需的独立上游工具及许可。[A6700](docs/compat-a6700.md) 直接从照片 CUBE 拟合。[视频 LUT](docs/video.md) 单独生成并逐点验证。以上检查均不连接相机。

## 还原配方与桌面测试

需要 Python 3.9 或更新版本、JDK 17 和 Bash。先确认 `java` 和 `javac` 来自同一套 JDK。

```sh
python3 tools/cn/pack_films.py unpack
python3 tools/cn/test_order.py
python3 tools/cn/test_models.py
python3 tools/cn/test_playback.py
python3 tools/cn/test_sony_index.py
python3 tools/cn/test_focus.py
bash preview/render.sh
```

`app/films.zip` 保存 376 份机内曲线和颜色矩阵，`app/assets/films.txt` 决定显示顺序。`unpack` 检查文件名、数量、格式和已有文件内容，只补齐 `app/assets/films/` 中缺少的文件。遇到不同内容时会停下，保留本地改动。`check` 仅核对，`pack` 将本地配方按固定顺序、时间和权限重新打包。构建和预览脚本都会自动执行 `unpack`。

`test_order.py` 校验选择顺序、收藏、自定义 LUT 和十七款新风格的强度。`test_models.py` 在电脑上模拟机型识别与专版匹配。`test_playback.py` 使用临时目录模拟存储卡，检查另存照片的删除、文件名、配方记录和确认状态。`test_sony_index.py` 模拟索尼媒体接口，检查单张删除与多种拒绝情形。`test_focus.py` 模拟镜头支持列表、对焦切换、机身拒绝与回读。界面预览见 [preview](preview/README.md)。这些检查无法替代机身试拍。

## 构建通用 APK

另需 Android SDK Platform 10、Android SDK Build Tools 36.0.0、Git、curl、OpenSSL 和 zip。构建工具使用 SDK 目录下的 `platforms/android-10/android.jar` 和 `build-tools/36.0.0/`。按实际安装位置设置 `ANDROID_SDK_ROOT`。

```sh
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
python3 tools/sony-sdk/build_stubs.py
bash app/build.sh
```

首次执行 `build_stubs.py` 会联网取得固定版本的 [OpenMemories-Framework 接口声明](https://github.com/ma1co/OpenMemories-Framework/tree/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin) 和 [Jasmin 2.4](https://sourceforge.net/projects/jasmin/files/jasmin/jasmin-2.4/)。脚本校验提交和压缩包摘要，将 322 个接口类编译为 `tools/sony-sdk/sony-stubs.jar`。如已有相同依赖，可用 `SONY_STUBS` 指向 JAR 的绝对路径并跳过这一步。JAR 只供编译器使用，相机运行时提供接口实现。

通用版使用 `app/assets/target-body.txt` 中的 `AUTO`，当前源码输出 `app/FilmSim-CN-1.11.0-cn.7.apk`。文件名随 `AndroidManifest.xml` 的 `versionName` 更新。构建脚本执行对齐、v1 签名和 API 10 签名验证。首次构建会在仓库外生成本地签名材料。覆盖安装要求两版签名证书相同。后续自行升级应保留并沿用自己的签名，勿上传私钥或口令。发布包与自行构建的 APK 摘要可能不同。

机型专版与通用版沿用同一包名和代码。专版的 `target-body.txt` 写入单个机身型号，启动时要求匹配。通用版按内置机型表自动选择。

通用版完成后，可运行以下命令，生成原前十款及理光 GR 十款桌面 LUT，再把 25 个机型专版、通用版、LUT 及 SHA-256 清单整理到 `build/release-cn7/`。专版工具会逐包检查签名证书、API 10 验签、对齐和除目标型号外的载荷一致性。

```sh
python3 tools/cn/export_luts.py --pack all
python3 tools/cn/build_models.py
```

可用 `python3 tools/sony-sdk/compare_api.py 基准.apk 候选.apk` 比较两个 APK 的 DEX 版本及 Sony 接口引用。接口有变化时脚本会输出差异并以非零状态退出。与上游 1.11.0 相比，中文版新增了机型识别、JPEG 格式读取、两项实时调色能力查询、对焦模式选择和回放管理。请结合 [BodyProfile.java](app/src/com/filmsim/cn/BodyProfile.java) 和 [FilmSimActivity.java](app/src/com/filmsim/cn/FilmSimActivity.java) 检查接口差异。

## 更新或重建配方

常规编译直接使用仓库中的 `app/films.zip`。修改 [styles.py](tools/cn/styles.py) 中的十七款风格或排序时，按以下顺序操作。

```sh
python3 tools/cn/pack_films.py unpack
python3 tools/cn/styles.py
python3 tools/cn/test_order.py
python3 tools/cn/pack_films.py pack
python3 tools/cn/pack_films.py check
```

如需从上游原始数据重新生成前 359 款，请在独立工作目录操作。准备 [FilmCamera](https://github.com/jegly/FilmCamera) 的 `app/src/main/res/raw` 目录。在 [spektrafilm](https://github.com/andreavolpato/spektrafilm) 的 Python 环境中按 [烘焙脚本](tools/spektrafilm/bake.py) 说明生成 LUT。按 [Develop 脚本](tools/develop/bake.py) 的说明编译 [Develop](https://github.com/jegly/Develop) 引擎并生成另一组 LUT。设置 `FILMCAMERA_RAW`、`SPEKTRA_LUTS`、`DEVELOP_LUTS` 分别指向上述三个目录，再运行以下命令。外部源版本和数值计算环境可能影响重算结果。

```sh
mkdir -p build/tools
javac -encoding UTF-8 -d build/tools -sourcepath tools/src tools/src/com/filmsim/tools/ConvertFilms.java
java -Duser.language=en -Duser.country=US -cp build/tools com.filmsim.tools.ConvertFilms \
  tools/films.csv "$FILMCAMERA_RAW" app/assets "$SPEKTRA_LUTS" "$DEVELOP_LUTS"
python3 tools/cn/styles.py
python3 tools/cn/test_order.py
python3 tools/cn/pack_films.py pack
```

修改中文文字后，用安装了 `fonttools` 的 Python 运行 `python3 tools/cn/font.py` 检查字形。若有缺字，将 [Noto Sans SC 可变字体](https://github.com/google/fonts/tree/main/ofl/notosanssc) 的本地路径作为第一个参数传入，重新生成 `app/assets/FinderSC.ttf`。编译 APK 时直接使用已生成的字体。

## 来源与许可

- 本项目基于 [jegly 的 Film Sim v1.11.0](https://github.com/jegly/sonyalpha-film/tree/v1.11.0) 修改，应用代码沿用 [GPL-3.0](LICENSE)。完整署名和修改记录随 APK 一起提供，见 [NOTICE.txt](app/assets/NOTICE.txt)。
- Andrea Volpato 的 spektrafilm 配方及相关衍生数据保留 [CC BY-SA 4.0](app/assets/SPEKTRAFILM_LICENSE.txt)。其他 Develop 与 SpektraLab 配方沿用上游 GPL-3.0。
- [Film-Luts](https://github.com/YahiaAngelo/Film-Luts) 与 [OpenMemoriesLUT](https://github.com/Pichuworks/OpenMemoriesLUT) 的 MIT 声明分别见 [Film-Luts 许可](app/assets/LICENSE-Film-Luts.txt) 和 [OpenMemoriesLUT 许可](tools/LICENSE-OpenMemoriesLUT.txt)。字体许可见 [OFL.txt](app/assets/OFL.txt)。
- 感谢 ma1co 的 [Sony-PMCA-RE](https://github.com/ma1co/Sony-PMCA-RE) 和 [OpenMemories-Framework](https://github.com/ma1co/OpenMemories-Framework)。接口声明的 MIT 许可随本地生成的 JAR 提供。Jasmin 许可保存在首次构建生成的 `tools/sony-sdk/tools/license-jasmin.txt`。
