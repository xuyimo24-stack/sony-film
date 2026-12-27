#!/bin/bash
set -eu
cd "$(dirname "$0")"
python3 ../tools/cn/pack_films.py unpack
src=../app/src/com/filmsim/cn
mkdir -p build
javac -encoding UTF-8 -d build "$src/FinderLayout.java" "$src/FilmNames.java" "$src/FilmLook.java" Preview.java
java -Xmx256m -Djava.awt.headless=true -classpath build com.filmsim.cn.Preview "$@"
