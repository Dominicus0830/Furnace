#!/usr/bin/env bash
# libdeflate + JNI 껍데기(와 힙 큰 페이지용 madvise)를 여섯 대상(리눅스·macOS·Windows × x86_64·aarch64)으로 빌드해 서버 리소스에 넣는다.
# 한 기계에서 zig 로 모두 만든다. 같은 zig 판이면 결과 바이트가 같다(README.md). 필요: JDK 21(jni.h), zig 0.17.1 (pip install ziglang==0.17.1)
#   ZIG="python3 -m ziglang" tools/native-compress/build.sh [나갈 폴더]
set -euo pipefail
cd "$(dirname "$0")"
ZIG=${ZIG:-zig}
OUT=${1:-../../furnace-server/src/main/resources/META-INF/native}
JDK=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
[ "$($ZIG version)" = 0.17.1 ] || { echo "zig 0.17.1 이 필요하다 (지금: $($ZIG version))" >&2; exit 1; }
mkdir -p "$OUT"
L=libdeflate-1.25
SRC="jni/furnace_deflate.c jni/furnace_memory.c $L/lib/utils.c $L/lib/adler32.c $L/lib/deflate_compress.c $L/lib/deflate_decompress.c
 $L/lib/zlib_compress.c $L/lib/zlib_decompress.c"
build() {   # zig 대상, CPU 기능 확인 소스, 파일 이름
    local tmp; tmp=$(mktemp -d)
    # jni.h 만 쓰려고 따로 복사한다 — JDK 의 플랫폼 폴더(jni_md.h)는 빌드하는 기계 것이다
    cp "$JDK/include/jni.h" "$tmp/"
    # macOS 는 나갈 경로를 파일 안에 적으므로 이름만 적게 한다
    local name=(); case "$1" in *macos*) name=("-Wl,-install_name,@rpath/$3") ;; esac
    # shellcheck disable=SC2086
    $ZIG cc -target "$1" -mcpu=baseline -O2 -DNDEBUG -fno-sanitize=undefined -fvisibility=hidden -ffile-prefix-map="$PWD"=. \
        -Wall -shared -s -I"$tmp" -Ijni -I"$L" $SRC "$L/lib/$2/cpu_features.c" ${name[@]+"${name[@]}"} -o "$tmp/$3"
    install -m 644 "$tmp/$3" "$OUT/$3"
    rm -rf "$tmp"
}
pids=()
build x86_64-linux-gnu.2.17   x86 libfurnace_deflate_linux_x86_64.so & pids+=($!)
build aarch64-linux-gnu.2.17  arm libfurnace_deflate_linux_aarch_64.so & pids+=($!)
build x86_64-macos.11.0       x86 libfurnace_deflate_osx_x86_64.dylib & pids+=($!)
build aarch64-macos.11.0      arm libfurnace_deflate_osx_aarch_64.dylib & pids+=($!)
build x86_64-windows-gnu      x86 furnace_deflate_windows_x86_64.dll & pids+=($!)
build aarch64-windows-gnu     arm furnace_deflate_windows_aarch_64.dll & pids+=($!)
for p in "${pids[@]}"; do wait "$p"; done   # 하나라도 실패하면 여기서 멈춘다
cd "$OUT"
sha256sum -- *furnace_deflate_* | tee furnace_deflate.sha256
