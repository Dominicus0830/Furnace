#!/usr/bin/env python3
"""gen-bukkit-material.py 가 읽는 Paper 1.21.1 목록 세 개를 Paper jar 바이트코드(javap)에서 뽑는다.

  python3 tools/compat/extract-bukkit-material-lists.py <paper-server-mojmap.jar> <paper-api.jar>

- bukkit-interactable-1.21.10.txt: Paper CraftBlockType.isInteractable — 블록 클래스(또는 BlockBehaviour 아래 상위 클래스)가
  useWithoutItem·useItemOn 과 같은 매개변수의 메서드를 선언하면 참(Paper hasMethod 는 이름을 보지 않는다).
- bukkit-block-desc-asitem-1.21.10.txt: 바닐라 getDescriptionId 를 asItem().getDescriptionId() 로 바꾼 블록(벽 횃불·벽 깃발·벽 머리 등).
- bukkit-equipment-slot-1.21.10.txt: Paper Material.getEquipmentSlot 의 손 표(그 밖은 HAND).
블록 클래스는 BlockTypes 의 등록(이름 → X.CODEC)으로 정한다. 정의 파일은 furnace-server 의 blocks/definitions_1.21.10.txt.
"""
import subprocess, re, sys, os, tempfile, zipfile

server_jar, api_jar = sys.argv[1], sys.argv[2]
here = os.path.dirname(os.path.abspath(__file__))
defs = os.path.join(here, "..", "..", "furnace-server", "src", "main", "resources", "blocks", "definitions_1.21.10.txt")
work = tempfile.mkdtemp()
with zipfile.ZipFile(server_jar) as z:
    for n in z.namelist():
        if n.startswith("net/minecraft/world/level/block/") and n.endswith(".class"):
            z.extract(n, work)
with zipfile.ZipFile(api_jar) as z:
    z.extract("org/bukkit/Material.class", work)


def javap(*args):
    return subprocess.run(["javap", *args], capture_output=True, text=True, cwd=work).stdout


types, name = {}, None
for line in javap("-c", "-p", "net/minecraft/world/level/block/BlockTypes.class").splitlines():
    m = re.search(r"// String (\S+)$", line)
    if m:
        name = m.group(1)
        continue
    m = re.search(r"getstatic .*// Field (\S+)\.CODEC:", line)
    if m and name:
        types["minecraft:" + name] = m.group(1).replace("/", ".")
        name = None

A = ("net.minecraft.world.level.block.state.BlockState, net.minecraft.world.level.Level, net.minecraft.core.BlockPos, "
     "net.minecraft.world.entity.player.Player, net.minecraft.world.phys.BlockHitResult")
B = "net.minecraft.world.item.ItemStack, " + A.replace("Player, ", "Player, net.minecraft.world.InteractionHand, ")
cache = {}


def info(cls):
    if cls not in cache:
        out = javap("-p", cls.replace(".", "/") + ".class")
        m = re.search(r"class \S+ extends (\S+?)(?:<.*?>)?(?: implements|\s*\{)", out)
        sup = m.group(1) if m else None
        params = [m.group(1) for m in re.finditer(r"\(([^)]*)\)[^;]*;", out)]
        desc = re.search(r"String getDescriptionId\(\);", out) is not None
        cache[cls] = (sup, A in params or B in params, desc)
    return cache[cls]


def chain(cls):
    while cls and cls != "net.minecraft.world.level.block.state.BlockBehaviour":
        yield cls
        cls = info(cls)[0]


inter, asitem = [], []
for line in open(defs, encoding="utf-8"):
    if line.startswith("#") or not line.strip():
        continue
    blk, typ = line.split()[:2]
    cls = types[typ]
    n = blk.split(":")[1].upper()
    if any(info(c)[1] for c in chain(cls)):
        inter.append(n)
    if any(info(c)[2] for c in chain(cls) if c != "net.minecraft.world.level.block.Block"):
        asitem.append(n)

out = javap("-c", "-p", "org/bukkit/Material.class")
cl = out[out.index("static {};"):].splitlines()
ordinal = {}
for i, l in enumerate(cl):
    m = re.search(r"// String (\w+)$", l)
    if m and i >= 2 and "Material" in cl[i - 2] and "new" in cl[i - 2]:
        mm = re.search(r"(?:iconst_|bipush\s+|sipush\s+)(\d+)", cl[i + 1])
        if mm:
            ordinal[int(mm.group(1))] = m.group(1)
s = out.index("public org.bukkit.inventory.EquipmentSlot getEquipmentSlot()")
body = out[s:out.find("\n\n", s)]
sw = body[body.index("lookupswitch"):body.index("}", body.index("lookupswitch"))]
slots = {}
for k, lab in re.findall(r"(\d+): (\d+)", sw):
    slots[ordinal[int(k)]] = re.search(r"\n\s+%s: getstatic .*EquipmentSlot\.(\w+)" % lab, body).group(1)


def write(fname, head, rows):
    with open(os.path.join(here, fname), "w", encoding="utf-8") as f:
        f.write(head + "\n".join(rows) + "\n")


write("bukkit-interactable-1.21.10.txt",
      "# Paper CraftBlockType.isInteractable 이 참인 블록(extract-bukkit-material-lists.py 가 Paper 1.21.1 jar 에서 뽑음). gen-bukkit-material.py 가 읽는다.\n",
      sorted(inter))
write("bukkit-block-desc-asitem-1.21.10.txt",
      "# 번역 키가 asItem() 아이템의 키인 블록(바닐라 getDescriptionId 재정의 — extract-bukkit-material-lists.py). gen-bukkit-material.py 가 읽는다.\n",
      sorted(asitem))
write("bukkit-equipment-slot-1.21.10.txt",
      "# Paper Material.getEquipmentSlot 의 손 표(extract-bukkit-material-lists.py). 이름 칸. 없는 상수는 HAND.\n",
      ["%s %s" % (k, slots[k]) for k in sorted(slots)])
print(len(inter), len(asitem), len(slots))
