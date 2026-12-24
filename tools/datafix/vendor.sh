#!/usr/bin/env bash
# PaperMC/DataConverter(GPL-3.0)를 furnace-datafix/src/vendor 로 다시 가져온다. 판을 올릴 때:
#   tools/datafix/vendor.sh <DataConverter 클론> [커밋]
# 커밋을 안 주면 tools/datafix/UPSTREAM 의 것을 쓴다. 순서: 원본 복사 → 안 쓰는 파일 제거 → 이름 바꾸기 → dataconverter.patch.
# patch 가 새 원본에 안 붙으면 여기서 멈춘다(rej 파일을 보고 손으로 맞춘 뒤 --repatch 로 patch 를 다시 만든다).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
dest="$root/furnace-datafix/src/vendor/java"
patchfile="$here/dataconverter.patch"
repatch=false
[[ "${1:-}" == "--repatch" ]] && { repatch=true; shift; }
src="${1:?DataConverter 클론 경로가 필요하다}"
commit="${2:-$(cat "$here/UPSTREAM")}"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/a"
git -C "$src" archive "$commit" src/main/java/ca | tar -x -C "$work"
mv "$work/src/main/java/ca" "$work/a/ca"
p="$work/a/ca/spottedleaf/dataconverter"
# 안 쓰는 것: fabric mixin, NBT 다리(우리 것: src/main/java), 명령 글 고치기(Paper 만의 것 — 바닐라는 명령 글을 고치지 않는다)
rm -rf "$p/mixin" "$p/types/nbt" "$p/util/CommandArgumentUpgrader.java" "$p/minecraft/converters/custom/V3818_Commands.java"
# 바닐라·Mojang 라이브러리 이름을 우리 대역·서버 클래스로
find "$p" -name '*.java' -print0 | xargs -0 sed -i -E \
  -e 's/^import com\.mojang\.logging\.LogUtils;/import org.domi.furnace.datafix.shim.LogUtils;/' \
  -e 's/^import net\.minecraft\.util\.(Mth|GsonHelper);/import org.domi.furnace.datafix.shim.\1;/' \
  -e 's/^import net\.minecraft\.util\.datafix\.PackedBitStorage;/import org.domi.furnace.datafix.shim.PackedBitStorage;/' \
  -e 's/^import net\.minecraft\.resources\.ResourceLocation;/import org.domi.furnace.datafix.shim.ResourceLocation;/' \
  -e 's/^import net\.minecraft\.nbt\.TagParser;/import org.domi.furnace.datafix.shim.TagParser;/' \
  -e 's/^import net\.minecraft\.nbt\.CompoundTag;/import org.domi.furnace.server.net.io.nbt.NbtCompound;/' \
  -e 's/\bCompoundTag\b/NbtCompound/g' \
  -e 's/^import com\.mojang\.datafixers\.DataFixUtils;/import org.domi.furnace.datafix.shim.DataFixUtils;/' \
  -e 's/^import com\.mojang\.datafixers\.util\.Pair;/import org.domi.furnace.datafix.shim.Pair;/' \
  -e 's/^import com\.mojang\.brigadier\.(StringReader|exceptions\.CommandSyntaxException);/import org.domi.furnace.server.command.brigadier.\1;/' \
  -e 's/brigadier\.exceptions\.CommandSyntaxException;/brigadier.CommandSyntaxException;/'
cp -r "$work/a" "$work/orig"
if $repatch; then
  # 지금 vendor 트리를 손으로 맞춘 결과로 보고 patch 를 다시 만든다
  cp -r "$dest" "$work/b"
  (cd "$work" && mv a a.tmp && mv orig a && { diff -urN a b > "$patchfile" || [[ $? == 1 ]]; })
  sed -i -E 's/^(---|\+\+\+) ([^\t]+)\t.*/\1 \2/' "$patchfile"
  echo "patch: $patchfile"
  exit 0
fi
[[ -f "$patchfile" ]] && patch -d "$work/a" -p1 --no-backup-if-mismatch < "$patchfile"
rm -rf "$dest"
mkdir -p "$dest"
cp -r "$work/a/." "$dest/"
echo "$commit" > "$here/UPSTREAM"
echo "ok: $(find "$dest" -name '*.java' | wc -l) files from $commit"
