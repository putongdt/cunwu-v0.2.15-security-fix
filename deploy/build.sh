#!/bin/bash
# 一键打包：后端 jar + PC 前端 + 安卓 APK
set -e
ROOT=$(cd "$(dirname "$0")/.." && pwd)
export JAVA_HOME=${JAVA_HOME:-/home/user/tools/jdk17}
GRADLE=${GRADLE:-gradle}

echo "==> 1/3 后端"
cd "$ROOT/server" && $GRADLE bootJar
mkdir -p "$ROOT/deploy/app"
cp build/libs/*.jar "$ROOT/deploy/app/village-server.jar"

echo "==> 2/3 PC 前端"
cd "$ROOT/pc" && npm install --no-audit --no-fund && npm run build

echo "==> 3/3 安卓 APK"
cd "$ROOT/android" && $GRADLE assembleRelease
cp app/build/outputs/apk/release/app-release.apk "$ROOT/dist/村民议事.apk" 2>/dev/null || true

echo "完成。部署：cd $ROOT/deploy && docker compose up -d"
