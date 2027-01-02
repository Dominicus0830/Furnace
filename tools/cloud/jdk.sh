#!/usr/bin/env bash
# 다른 판의 JDK 를 받아 그 위치를 알려 준다(기본 25 — 마크 26.x 의 데이터 생성기·추출기에 필요하다). 이미 받았으면 바로 끝난다.
# 사용: ./gradlew -PskipOracle=true :vanilla-extract:run -Pmc=26.3 -PjavaHome=$(tools/cloud/jdk.sh 25)
# Temurin 배포판(api.adoptium.net)을 받아 sha256 을 맞춰 본다. 저장소의 기본 Java 21 은 바꾸지 않는다.
set -euo pipefail
V="${1:-25}"
ROOT="${FURNACE_JDK_CACHE:-$HOME/.cache/furnace-jdk}"
DIR="$ROOT/$V"
if [ ! -x "$DIR/bin/javac" ]; then
  case "$(uname -m)" in x86_64) A=x64 ;; aarch64|arm64) A=aarch64 ;; *) echo "모르는 CPU: $(uname -m)" >&2; exit 1 ;; esac
  mkdir -p "$ROOT"
  T=$(mktemp -d "$ROOT/tmp.XXXXXX")
  trap 'rm -rf "$T"' EXIT
  read -r URL SUM < <(curl -fsS "https://api.adoptium.net/v3/assets/latest/$V/hotspot?architecture=$A&image_type=jdk&os=linux&vendor=eclipse" \
    | python3 -I -c 'import json,sys; p=json.load(sys.stdin)[0]["binary"]["package"]; print(p["link"], p["checksum"])')
  curl -fsSL "$URL" -o "$T/jdk.tar.gz"
  echo "$SUM  $T/jdk.tar.gz" | sha256sum -c --quiet - >&2
  mkdir "$T/jdk"
  tar -xzf "$T/jdk.tar.gz" -C "$T/jdk" --strip-components=1
  rm -rf "$DIR"
  mv "$T/jdk" "$DIR"
fi
echo "$DIR"
