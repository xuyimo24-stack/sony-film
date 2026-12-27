# A7C II · 离线构建

[适用范围和验证结果](../../docs/compat-a7c2.md)

先运行仓库已有的 `python3 tools/cn/pack_films.py unpack` 和 `python3 offline/looks.py` 生成照片用 CUBE。运行 `python3 offline/a7c2/build.py`，从 `fitted/` 校验并打包到 `build/adapters/a7c2/`。此步只依赖 Python 标准库。源色彩文件发生变化时校验会失败，需要重新拟合。

## 重新拟合

在本机准备 [a7c2-tools v3.0.0](https://github.com/QAQLeonard/a7c2-tools/tree/315a9fe882c55f729773af861451d9644f511e1f) 的 MIT 版数值模块及色彩响应模型。所需文件和摘要见 [v3.0.0.sha256](v3.0.0.sha256)。使用 Python 3.11 以上，按上游要求安装 NumPy 1.26 至 2.x 和 SciPy 1.14 至 1.x。当前这组文件使用 NumPy 2.4.6 和 SciPy 1.18.0。

```sh
python3 offline/a7c2/refit.py /path/to/a7c2-tools-v3.0.0
```

脚本只加载清单内的离线文件，使用 2 轮拟合，每次求解最多 36 步。结果放入 `build/a7c2-refitted/`，候选和计算记录保存在 `build/a7c2-cache/`。更改输入可用 `--cache` 指定新的目录。默认不改动仓库内已验证的文件。

脚本逐字节核对嵌入的 CUBE、重建外观参数并用上游读取器复读。为节省空间，最终文件用源文件摘要代替可选的 CUBE 副本。当前这组用 3/255 的虚拟留出误差作复查门槛，不代表实拍色差上限。不同数值库和平台输出可能有细微差异。重新拟合后，核对结果再更新 `fitted/` 和说明中的数值。
