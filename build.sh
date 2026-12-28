#!/bin/sh
# CurseForgeに読み込めるzipを dist/ に作る
set -e
cd "$(dirname "$0")"
rm -rf dist && mkdir -p dist/work/overrides
cp manifest.json dist/work/
cp -r kubejs config dist/work/overrides/
(cd dist/work && zip -qr ../denki-mahou.zip .)
rm -rf dist/work
