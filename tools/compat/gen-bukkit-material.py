#!/usr/bin/env python3
"""Bukkit Material 열거형(org.bukkit.Material)을 Furnace 의 블록·아이템 레지스트리(1.21.1)에서 만든다.

  python3 tools/compat/gen-bukkit-material.py furnace-compat-paper/src/main/java/org/bukkit/Material.java

파일을 주면 지금 상수 목록(열거형 첫 줄 ~ 옛 상수 구분선)만 갈아 끼운다. 구분선 아래의 LEGACY_ 상수와 메서드는 손으로 넣은 것이 있어
생성기의 본문과 다르므로 건드리지 않는다. 인자 없이 돌리면 처음 만들 때의 전체 본문을 찍는다(저장소 파일에 덮어쓰지 않는다).

Bukkit 의 Material 상수 이름은 레지스트리 키(minecraft:oak_planks)를 대문자로 바꾼 것(OAK_PLANKS)이라 같은 규칙으로 만든다.
레지스트리가 바뀌면(버전 올림) 다시 돌려 커밋한다. 호환 시험(MaterialRegistryTest)이 둘이 어긋나면 실패한다.
"""
import sys, os, gzip

root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "furnace-server", "src", "main", "resources")


def read(path):
    names = []
    with open(os.path.join(root, path), encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            key = line.split()[0]
            if key.startswith("minecraft:"):
                names.append(key[len("minecraft:"):])
    return names


props = {}
with open(os.path.join(root, "items/properties_1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        p = line.split()
        props[p[0][len("minecraft:"):]] = (int(p[1]), int(p[2]))

# 블록 성질(Paper CraftBlockType 이 읽는 바닐라 값). 기본 상태 id 는 blocks/1.21.8.txt 둘째 칸.
default_state = {}
with open(os.path.join(root, "blocks/1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            default_state[p[0][len("minecraft:"):]] = int(p[1])
state_bits = {}   # stateflags 넷째 칸: replaceable legacySolid blocksMotion hasBlockEntity hasAnalogOutput redstoneConductor ...
with gzip.open(os.path.join(root, "blocks/stateflags_1.21.8.txt.gz"), "rt", encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            state_bits[int(p[0])] = p[4]
bprops = {}   # blockprops: hasCollision explosionResistance requiresCorrectTool randomlyTicking friction speedFactor jumpFactor canOcclude ignitedByLava ...
with open(os.path.join(root, "blocks/blockprops_1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            bprops[p[0][len("minecraft:"):]] = p[1:]
hardness = {}
with open(os.path.join(root, "blocks/hardness_1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            hardness[p[0][len("minecraft:"):]] = p[1]
ignite = {}   # FireBlock.setFlammable(블록, igniteOdds, burnOdds)
with open(os.path.join(root, "blocks/fire_1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            ignite[p[0]] = int(p[1])
# Fallable 을 구현하는 바닐라 블록 부류(reports/blocks.json 의 type): FallingBlock 하위(모루·색 있는 떨어지는 블록·콘크리트 가루·용 알)·뾰족한 점적석·솔질 블록.
FALLABLE_TYPES = {"minecraft:anvil", "minecraft:colored_falling", "minecraft:concrete_powder", "minecraft:dragon_egg",
                  "minecraft:pointed_dripstone", "minecraft:brushable",
                  "minecraft:sand"}
block_type = {}
with open(os.path.join(root, "blocks/definitions_1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            block_type[p[0][len("minecraft:"):]] = p[1]
here = os.path.dirname(os.path.abspath(__file__))


def name_list(fname):
    with open(os.path.join(here, fname), encoding="utf-8") as f:
        return [l.strip() for l in f if l.strip() and not l.startswith("#")]


interactable = {n.lower() for n in name_list("bukkit-interactable-1.21.8.txt")}
desc_asitem = {n.lower() for n in name_list("bukkit-block-desc-asitem-1.21.8.txt")}
equip_slot = {l.split()[0]: l.split()[1] for l in name_list("bukkit-equipment-slot-1.21.8.txt")}
item_block, block_item = {}, {}   # 블록 아이템 → (종류, 블록), 블록 → asItem
with open(os.path.join(root, "items/itemblocks_1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if not p or p[0].startswith("#"):
            continue
        if p[0] == "I":
            item_block[p[1][len("minecraft:"):]] = (p[2], p[3][len("minecraft:"):])
        elif p[0] == "B":
            block_item[p[1][len("minecraft:"):]] = p[2][len("minecraft:"):]
remainders = {}
with open(os.path.join(root, "items/craft_remainders_1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            remainders[p[0][len("minecraft:"):]] = p[1][len("minecraft:"):]
import json
with gzip.open(os.path.join(root, "items/components_1.21.8.json.gz"), "rt", encoding="utf-8") as f:
    edible = {k[len("minecraft:"):] for k, v in json.load(f).items() if "minecraft:food" in v}


def item_desc(i):
    """바닐라 Item.getDescriptionId: 공기는 블록 키, 블록 아이템은 블록 키(이름 붙은 블록 아이템·가루눈 양동이는 아이템 키)."""
    if i == "air":
        return block_desc("air")
    k = item_block.get(i)
    if k and k[0] not in ("item_name", "solid_bucket"):
        return block_desc(k[1])
    return "item.minecraft." + i


def block_desc(b):
    """바닐라 Block.getDescriptionId: 벽 횃불·벽 깃발·벽 머리 등은 asItem() 아이템의 키."""
    if b in desc_asitem:
        return item_desc(block_item[b])
    return "block.minecraft." + b


transparent = set()
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "bukkit-transparent-1.21.8.txt"), encoding="utf-8") as f:
    for line in f:
        line = line.strip()
        if line and not line.startswith("#"):
            transparent.add(line.lower())


def fmt_float(v):
    v = float(v)
    return ("%rF" % v).replace("inf", "Float.POSITIVE_INFINITY")


def block_args(n):
    """플래그(SOLID 1·FLAMMABLE 2·BURNABLE 4·OCCLUDING 8·GRAVITY 16·TRANSPARENT 32·COLLISION 64), 단단함, 폭발 저항, 미끄러움."""
    if n not in default_state:
        return "%d, 0F, 0F, 0F" % item_flags(n)
    bits = state_bits[default_state[n]]
    bp = bprops[n]
    flags = 0
    if bits[2] == "1": flags |= 1          # blocksMotion
    if bp[8] == "1": flags |= 2            # ignitedByLava
    if ignite.get(n, 0) > 0: flags |= 4    # igniteOdds > 0
    if bits[5] == "1": flags |= 8          # isRedstoneConductor
    if block_type.get(n) in FALLABLE_TYPES: flags |= 16
    if n in transparent: flags |= 32
    if bp[0] == "1": flags |= 64           # hasCollision
    if n in interactable: flags |= 128
    return "%d, %s, %s, %s" % (flags | item_flags(n), fmt_float(hardness[n]), fmt_float(bp[1]), fmt_float(bp[4]))


def item_flags(n):
    """EDIBLE 256(음식 구성 요소), ITEM_KEY_BLOCK 512(아이템 번역 키가 block.minecraft.<이름>)."""
    if n not in iset:
        return 0
    f = 0
    if n in edible: f |= 256
    if item_desc(n) == "block.minecraft." + n: f |= 512
    return f


blocks = read("blocks/1.21.8.txt")
items = read("items/1.21.8.txt")
bset, iset = set(blocks), set(items)
allnames = sorted(bset | iset)

out = []
out.append("""// 이 파일은 tools/compat/gen-bukkit-material.py 가 만든다 — 손으로 고치지 않는다.
// Bukkit Material 과 같은 상수 이름(레지스트리 키를 대문자로). 블록·아이템 레지스트리의 합집합.
package org.bukkit;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public enum Material implements Keyed, Translatable, net.kyori.adventure.translation.Translatable {""")
lines = []
for n in allnames:
    st, dur = props.get(n, (64, 0))
    lines.append("    %s(%s, %s, %d, %d, %s)" % (n.upper(), "true" if n in bset else "false", "true" if n in iset else "false", st, dur, block_args(n)))
out.append(",\n".join(lines) + ";")
out.append("""
    /** Paper 의 옛(1.13 전) 상수 이름 앞붙이. Furnace 의 Material 에는 LEGACY_ 상수가 없다. */
    public static final String LEGACY_PREFIX = "LEGACY_";

    private static final Map<String, Material> BY_KEY = new HashMap<>();

    static {
        for (Material m : values()) BY_KEY.put(m.name().toLowerCase(Locale.ROOT), m);
    }

    private final boolean block;
    private final boolean item;
    private final int maxStack;
    private final int maxDurability;
    private final int flags;
    private final float hardness, blastResistance, slipperiness;

    private static final int SOLID = 1, FLAMMABLE = 2, BURNABLE = 4, OCCLUDING = 8, GRAVITY = 16, TRANSPARENT = 32, COLLISION = 64,
            INTERACTABLE = 128, EDIBLE = 256, ITEM_KEY_BLOCK = 512;

    Material(boolean block, boolean item, int maxStack, int maxDurability, int flags, float hardness, float blastResistance, float slipperiness) {
        this.block = block;
        this.item = item;
        this.maxStack = maxStack;
        this.maxDurability = maxDurability;
        this.flags = flags;
        this.hardness = hardness;
        this.blastResistance = blastResistance;
        this.slipperiness = slipperiness;
    }

    /** 한 칸에 쌓는 최대 개수(아이템이 아니면 64). */
    public int getMaxStackSize() { return maxStack; }

    /** 최대 내구도(내구도가 없으면 0). */
    public short getMaxDurability() { return (short) maxDurability; }

    /** 기본 상태의 블록 데이터(블록이 아니면 IllegalArgumentException). */
    public org.bukkit.block.data.BlockData createBlockData() { return org.domi.furnace.compat.paper.CompatBlockData.create(this); }

    /** 속성 문자열("[facing=north]")을 입힌 블록 데이터. */
    public org.bukkit.block.data.BlockData createBlockData(String data) { return org.domi.furnace.compat.paper.CompatBlockData.create(this, data); }

    /** 블록으로 놓을 수 있는 종류인가(블록 레지스트리에 있다). */
    public boolean isBlock() { return block; }

    /** 아이템으로 가질 수 있는 종류인가(아이템 레지스트리에 있다). */
    public boolean isItem() { return item; }

    public boolean isAir() { return this == AIR || this == CAVE_AIR || this == VOID_AIR; }

    // ---- 블록 성질(Paper 1.21.1: Material → BlockType → CraftBlockType 가 바닐라 블록의 기본 상태를 읽는다). 블록이 아니면 false.

    /** 움직임을 막는가(바닐라 기본 상태 blocksMotion). */
    public boolean isSolid() { return (flags & SOLID) != 0; }

    /** 용암에 불붙는가(기본 상태 ignitedByLava). */
    public boolean isFlammable() { return (flags & FLAMMABLE) != 0; }

    /** 불에 타 없어질 수 있는가(바닐라 FireBlock 의 불붙음 확률이 0 보다 큼). */
    public boolean isBurnable() { return (flags & BURNABLE) != 0; }

    /** 빛·시야를 막는 꽉 찬 블록인가(기본 상태 isRedstoneConductor). */
    public boolean isOccluding() { return (flags & OCCLUDING) != 0; }

    /** 중력을 받는가(바닐라 Fallable 블록: 모래·자갈·콘크리트 가루·모루·용 알·뾰족한 점적석·수상한 모래/자갈). */
    public boolean hasGravity() { return (flags & GRAVITY) != 0; }

    /** 빛을 막지 않는 블록인가 — Paper 도 바닐라 값이 아닌 손으로 관리되는 옛 목록이다(@Deprecated). */
    @Deprecated
    public boolean isTransparent() { return (flags & TRANSPARENT) != 0; }

    /** 충돌 상자가 있는가(Paper isCollidable API: 바닐라 Block.hasCollision). 블록이 아니면 IllegalArgumentException. */
    public boolean isCollidable() {
        if (!block) throw new IllegalArgumentException(this + " isn't a block type");
        return (flags & COLLISION) != 0;
    }

    /** 단단함(부수는 시간의 바탕, -1 = 부술 수 없음). 블록이 아니면 IllegalArgumentException. */
    public float getHardness() {
        if (!block) throw new IllegalArgumentException("The Material is not a block!");
        return hardness;
    }

    /** 폭발 저항. 블록이 아니면 IllegalArgumentException. */
    public float getBlastResistance() {
        if (!block) throw new IllegalArgumentException("The Material is not a block!");
        return blastResistance;
    }

    /** 미끄러움(바닐라 friction, 보통 0.6·얼음 0.98). 블록이 아니면 IllegalArgumentException. */
    public float getSlipperiness() {
        if (!block) throw new IllegalArgumentException("The Material is not a block!");
        return slipperiness;
    }

    /**
     * 옛(1.13 전) 상수인가 — Paper 는 이름이 LEGACY_ 로 시작하는 상수만 참. Furnace 는 LEGACY_ 상수를 두지 않아 늘 false
     * (Paper 의 지금 상수와 같은 답이다).
     */
    public boolean isLegacy() { return false; }

    /** 음반인가(Paper: 아이템이 jukebox_playable 을 가짐). 1.21.1 바닐라에서 그 구성 요소를 가진 아이템은 MUSIC_DISC_* 뿐이다. */
    public boolean isRecord() { return item && name().startsWith("MUSIC_DISC_"); }

    @Override
    public NamespacedKey getKey() { return NamespacedKey.minecraft(name().toLowerCase(Locale.ROOT)); }

    /** 이름("STONE", "minecraft:stone", "stone")으로 찾는다. 없으면 null. */
    public static Material matchMaterial(String name) {
        if (name == null) return null;
        String n = name.strip().toLowerCase(Locale.ROOT);
        if (n.startsWith("minecraft:")) n = n.substring("minecraft:".length());
        return BY_KEY.get(n.replace(' ', '_'));
    }

    /** 정확한 상수 이름으로만 찾는다(Bukkit 의 getMaterial). 없으면 null. */
    public static Material getMaterial(String name) {
        if (name == null) return null;
        try {
            return valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
""")


def cases(pairs, indent="            "):
    """값별로 묶은 switch 줄."""
    by = {}
    for k, v in pairs:
        by.setdefault(v, []).append(k)
    rows = []
    for v in sorted(by):
        names = sorted(by[v])
        rows.append(indent + "case " + ", ".join(names) + " -> " + v + ";")
    return "\n".join(rows)


item_over = [(n.upper(), '"%s"' % item_desc(n)) for n in sorted(iset)
             if item_desc(n) not in ("item.minecraft." + n, "block.minecraft." + n)]
block_over = [(n.upper(), '"%s"' % block_desc(n)) for n in sorted(bset) if block_desc(n) != "block.minecraft." + n]
remain = [(n.upper(), m.upper()) for n, m in sorted(remainders.items())]
slots = [(n, "org.bukkit.inventory.EquipmentSlot." + v) for n, v in sorted(equip_slot.items())]
out.append("""    /** Paper: 옛(LEGACY_) 상수만 번호가 있다 — 지금 상수는 IllegalArgumentException("Cannot get ID of Modern Material"). */
    @Deprecated
    public int getId() { throw new IllegalArgumentException("Cannot get ID of Modern Material"); }

    /** 손에 들고 쓰면 반응하는 블록인가(Paper CraftBlockType: 블록 클래스가 useWithoutItem·useItemOn 을 재정의). 블록이 아니면 거짓. */
    public boolean isInteractable() { return (flags & INTERACTABLE) != 0; }

    /** Paper: AIR·CAVE_AIR·VOID_AIR. */
    public boolean isEmpty() { return isAir(); }

    /** 음식 구성 요소가 있는 아이템인가. */
    public boolean isEdible() { return (flags & EDIBLE) != 0; }

    /** 화로 연료인가(바닐라 AbstractFurnaceBlockEntity.isFuel). 아이템이 아니면 거짓. */
    public boolean isFuel() { return item && org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().fuelBurnTime(getKey().toString()) > 0; }

    /** 퇴비통에 넣을 수 있는가(바닐라 ComposterBlock.COMPOSTABLES). */
    public boolean isCompostable() { return item && org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().compostChance(getKey().toString()) >= 0F; }

    /** 퇴비통 단계가 오를 확률(0~1). 아이템이 아니거나 퇴비가 안 되면 IllegalArgumentException(Paper 문구). */
    public float getCompostChance() {
        if (!item) throw new IllegalArgumentException("The Material is not an item!");
        float c = org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().compostChance(getKey().toString());
        if (c < 0F) throw new IllegalArgumentException("The item type " + getKey() + " is not compostable");
        return c;
    }

    /** 제작에 쓰면 남는 아이템(양동이·유리병, 없으면 null). 아이템이 아니면 IllegalArgumentException. */
    public Material getCraftingRemainingItem() {
        if (!item) throw new IllegalArgumentException("The Material is not an item!");
        return switch (this) {
""" + cases(remain) + """
            default -> null;
        };
    }

    /** 착용 칸(Paper 손 표 — 갑옷·머리·겉날개·방패·말 갑옷·양탄자, 그 밖은 HAND). 아이템이 아니면 IllegalArgumentException. */
    public org.bukkit.inventory.EquipmentSlot getEquipmentSlot() {
        if (!item) throw new IllegalArgumentException("The Material is not an item!");
        return switch (this) {
""" + cases(slots) + """
            default -> org.bukkit.inventory.EquipmentSlot.HAND;
        };
    }

    /** 번역 키(아이템이면 아이템 키, 아니면 블록 키). */
    @Override
    public String getTranslationKey() { return item ? itemKey() : blockKey(); }

    @Override
    public String translationKey() { return getTranslationKey(); }

    /** 아이템 번역 키(바닐라 Item.getDescriptionId, 아이템이 아니면 null). */
    public String getItemTranslationKey() { return item ? itemKey() : null; }

    /** 블록 번역 키(바닐라 Block.getDescriptionId, 블록이 아니면 null). */
    public String getBlockTranslationKey() { return block ? blockKey() : null; }

    private String itemKey() {""" + ("" if not item_over else """
        String o = switch (this) {
""" + cases(item_over) + """
            default -> null;
        };
        if (o != null) return o;""") + """
        return ((flags & ITEM_KEY_BLOCK) != 0 ? "block.minecraft." : "item.minecraft.") + name().toLowerCase(Locale.ROOT);
    }

    private String blockKey() {
        return switch (this) {
""" + cases(block_over) + """
            default -> "block.minecraft." + name().toLowerCase(Locale.ROOT);
        };
    }

    /** 기본 상태 블록 데이터를 만들고 consumer 에 넘긴 뒤 돌려준다(Paper CraftServer.createBlockData). consumer 는 null 이어도 된다. */
    public org.bukkit.block.data.BlockData createBlockData(java.util.function.Consumer<? super org.bukkit.block.data.BlockData> consumer) {
        org.bukkit.block.data.BlockData data = createBlockData();
        if (consumer != null) consumer.accept(data);
        return data;
    }
}""")
if len(sys.argv) > 1:
    with open(sys.argv[1], encoding="utf-8") as f:
        old = f.read()
    head = old.index("{\n", old.index("public enum Material")) + 2
    tail = old.index("    // ----- Legacy Separator")
    constants = ",\n".join(lines) + ",\n"
    with open(sys.argv[1], "w", encoding="utf-8", newline="\n") as f:
        f.write(old[:head] + constants + old[tail:])
else:
    sys.stdout.write("\n".join(out) + "\n")
