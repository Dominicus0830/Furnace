#!/usr/bin/env python3
"""Paper API 의 ItemType·BlockType 상수 선언을 호환 계층 인터페이스의 '// <상수>' … '// </상수>' 사이에 만든다.
사용: tools/compat/gen-bukkit-type-constants.py <paper-api.jar> [저장소 뿌리]
이름·형은 API jar 의 javap 출력에서만 읽는다."""
import pathlib, re, subprocess, sys

API = sys.argv[1]
ROOT = pathlib.Path(sys.argv[2] if len(sys.argv) > 2 else ".") / "furnace-compat-paper/src/main/java"

for cls, getter in (("org.bukkit.inventory.ItemType", "item"), ("org.bukkit.block.BlockType", "block")):
    out = subprocess.run(["javap", "-cp", API, cls], check=True, capture_output=True, text=True).stdout
    lines = []
    for type_, name in re.findall(r"public static final (\S+) ([A-Z0-9_]+);", out):
        lines.append(f"    {type_.replace('$', '.')} {name} = org.domi.furnace.compat.paper.CraftTypes.{getter}(\"{name}\");")
    path = ROOT / (cls.replace(".", "/") + ".java")
    src = path.read_text()
    block = "    // <상수> tools/compat/gen-bukkit-type-constants.py\n" + "\n".join(lines) + "\n    // </상수>\n"
    if "// <상수>" in src:
        src = re.sub(r"    // <상수>.*?    // </상수>\n", lambda _: block, src, flags=re.S)
    else:
        src = re.sub(r"(public interface \w+ [^{]*\{\n)", lambda m: m.group(1) + "\n" + block, src, count=1)
    path.write_text(src)
    print(cls, len(lines))
