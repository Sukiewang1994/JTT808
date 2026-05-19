#!/usr/bin/env bash
# JT/T 808 协议演示控制台 - 一键启动脚本
set -e

cd "$(dirname "$0")"

echo "==========================================="
echo "  JT/T 808 协议演示控制台 启动中…"
echo "==========================================="
echo

# ---------- 检查 Java ----------
if ! command -v java >/dev/null 2>&1; then
  echo "❌ 未检测到 Java，请先安装 JDK 8 或以上版本"
  exit 1
fi

JAVA_VERSION=$(java -version 2>&1 | head -1)
echo "✓ Java 已安装：$JAVA_VERSION"

# ---------- 定位 Gradle ----------
GRADLE_HOME_DIR="$HOME/.gradle-jtt808"
GRADLE_BIN=""

# 1) 优先使用项目专属的本地 gradle（避免国外下载源）
if [[ -x "$GRADLE_HOME_DIR/gradle-7.6.4/bin/gradle" ]]; then
  GRADLE_BIN="$GRADLE_HOME_DIR/gradle-7.6.4/bin/gradle"
fi

# 2) 系统已安装 gradle
if [[ -z "$GRADLE_BIN" ]] && command -v gradle >/dev/null 2>&1; then
  GRADLE_BIN="$(command -v gradle)"
fi

# 3) 都没有，则从国内镜像下载
if [[ -z "$GRADLE_BIN" ]]; then
  echo
  echo "→ 未检测到 Gradle，正在从腾讯云镜像下载 gradle-7.6.4（约 130 MB）…"
  mkdir -p "$GRADLE_HOME_DIR"
  if [[ ! -f "$GRADLE_HOME_DIR/gradle-7.6.4-bin.zip" ]]; then
    curl -L --connect-timeout 30 --retry 3 \
      -o "$GRADLE_HOME_DIR/gradle-7.6.4-bin.zip" \
      "https://mirrors.cloud.tencent.com/gradle/gradle-7.6.4-bin.zip" \
      || curl -L --connect-timeout 30 --retry 3 \
      -o "$GRADLE_HOME_DIR/gradle-7.6.4-bin.zip" \
      "https://mirrors.huaweicloud.com/gradle/gradle-7.6.4-bin.zip" \
      || {
        echo "❌ Gradle 下载失败，请手动下载后解压到 $GRADLE_HOME_DIR/gradle-7.6.4"
        exit 1
      }
  fi
  echo "→ 解压中…"
  unzip -q -o "$GRADLE_HOME_DIR/gradle-7.6.4-bin.zip" -d "$GRADLE_HOME_DIR/"
  GRADLE_BIN="$GRADLE_HOME_DIR/gradle-7.6.4/bin/gradle"
fi

echo "✓ Gradle 已就绪：$GRADLE_BIN"
echo
echo "→ 启动 Spring Boot…（首次会下载依赖，请耐心等待）"
echo "→ 启动后请浏览器访问：http://localhost:8080"
echo "→ 按 Ctrl+C 停止服务"
echo

exec "$GRADLE_BIN" bootRun --no-daemon
