# A7C II · Pilot 机内菜单中文版

对应 **ILCE-7CM2 2.01** 的 [Pilot-a7c2 Live Menu](https://github.com/UzLung1435/Pilot-a7c2/blob/92149058d4912440ec187bb00dd6d76e81c49965/modules/menu_ui/a7c2/LIVE_MENU_A7C2.md)。在已具备上游 Live Menu 的环境中，取景时长按 MENU 打开，轻按 MENU 关闭，半按快门返回取景。左栏选插件，右栏改设置。

![取景辅助设置页的离屏预览](settings.png)

![字号选择弹窗的离屏预览](popup.png)

两张图均为上游 C 菜单绘制函数在模拟画布上的离屏输出，插件列表和选项为示例，英文字体用点阵近似。尚未在 A7C II 上安装或试拍。

## 界面改动

上游的 Live Menu 负责取景画面上的双栏插件列表、设置页和选择弹窗，原本提供部分中英界面，默认英语。此补丁保留上游按键逻辑，**半按快门仍交给机身处理，对焦模式与对焦操作不变**。

- 首次打开默认简体中文。已有语言偏好继续保留，可在「界面 → 界面语言」切换。
- 汉化插件显示名、取景辅助选项、开关状态与按键提示。注册名、选项值和已有设置保持原样。
- 调整双栏宽度、中文垂直对齐和选中行对比度。选项弹窗用底色指示光标，右边标注「使用中」，方便区分浏览项和已生效项。
- 换用 270 个字形的点阵字库，覆盖当前中文界面及可打印 ASCII。第三方插件尚未翻译的字段沿用原文，字库外字符显示问号。

## 源码与验证

[menu.patch](menu.patch) 基于 [UzLung1435/Pilot-a7c2 · 92149058d4912440ec187bb00dd6d76e81c49965](https://github.com/UzLung1435/Pilot-a7c2/tree/92149058d4912440ec187bb00dd6d76e81c49965)。它修改 `modules/menu_ui/pilot_menu_ui_a7c2_live.c`，新增同目录的 `film_menu_zh.h`、`film_menu_OFL.txt`。只改实时取景的插件菜单。相机原厂系统不能直接安装此源码补丁，包内无固件、设备通信或安装程序。

在固定版本源码的独立副本上，以 `git apply --unidiff-zero` 核对补丁，三个输出文件的 SHA-256 均与 [files.json](files.json) 一致。已运行 [test_ui.py](test_ui.py)，用本机 C 编译器单独编译菜单排版、文字和绘图函数。对 640×480、800×600 两种画布和三档字号，分别检查显示设置、插件选项、字号弹窗和滚动列表，24 个画面通过。测试不涵盖真实按键、触控、系统字体、全机编译或机身稳定性。

基于 Himpq 的 [MenuUI 模块 MIT 许可](LICENSE-MenuUI.txt)修改。点阵字库由 [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc) 以 16 像素、字重 450 生成，采用 [SIL OFL 1.1](OFL.txt)。未分发原机字库。
