#!/usr/bin/env python3
"""Paper 1.21.3 API 의 io.papermc.paper.registry.keys 상수 모음(EnchantmentKeys·ItemTypeKeys 등)을 호환 계층용 소스로 만든다.
사용: tools/compat/gen-paper-registry-keys.py <paper-api.jar> <출력 폴더(.../src/main/java)>
이름·키는 API jar 의 javap 출력(상수 이름과 ldc 키 문자열)에서만 읽는다. 호환 계층에 값 형식이 없는 레지스트리(구조물·피해 형식·악기 …)는 만들지 않는다."""
import re, subprocess, sys, pathlib

API, OUT = sys.argv[1], pathlib.Path(sys.argv[2])
# (클래스, 패키지 하위, 값 형식(소스), RegistryKey 상수, 태그 키 클래스인가)
CLASSES = [
    ("EnchantmentKeys", "", "org.bukkit.enchantments.Enchantment", "ENCHANTMENT", False),
    ("ItemTypeKeys", "", "org.bukkit.inventory.ItemType", "ITEM", False),
    ("BlockTypeKeys", "", "org.bukkit.block.BlockType", "BLOCK", False),
    ("GameEventKeys", "", "org.bukkit.GameEvent", "GAME_EVENT", False),
    ("BannerPatternKeys", "", "org.bukkit.block.banner.PatternType", "BANNER_PATTERN", False),
    ("BiomeKeys", "", "org.bukkit.block.Biome", "BIOME", False),
    ("CatVariantKeys", "", "org.bukkit.entity.Cat.Type", "CAT_VARIANT", False),
    ("MobEffectKeys", "", "org.bukkit.potion.PotionEffectType", "MOB_EFFECT", False),
    ("TrimMaterialKeys", "", "org.bukkit.inventory.meta.trim.TrimMaterial", "TRIM_MATERIAL", False),
    ("TrimPatternKeys", "", "org.bukkit.inventory.meta.trim.TrimPattern", "TRIM_PATTERN", False),
    ("VillagerProfessionKeys", "", "org.bukkit.entity.Villager.Profession", "VILLAGER_PROFESSION", False),
    ("VillagerTypeKeys", "", "org.bukkit.entity.Villager.Type", "VILLAGER_TYPE", False),
    ("WolfVariantKeys", "", "org.bukkit.entity.Wolf.Variant", "WOLF_VARIANT", False),
    ("StructureKeys", "", "org.bukkit.generator.structure.Structure", "STRUCTURE", False),
    ("StructureTypeKeys", "", "org.bukkit.generator.structure.StructureType", "STRUCTURE_TYPE", False),
    ("AttributeKeys", "", "org.bukkit.attribute.Attribute", "ATTRIBUTE", False),
    ("FluidKeys", "", "org.bukkit.Fluid", "FLUID", False),
    ("SoundEventKeys", "", "org.bukkit.Sound", "SOUND_EVENT", False),
    ("PaintingVariantKeys", "", "org.bukkit.Art", "PAINTING_VARIANT", False),
    ("BannerPatternTagKeys", "tags.", "org.bukkit.block.banner.PatternType", "BANNER_PATTERN", True),
    ("BiomeTagKeys", "tags.", "org.bukkit.block.Biome", "BIOME", True),
    ("BlockTypeTagKeys", "tags.", "org.bukkit.block.BlockType", "BLOCK", True),
    ("CatVariantTagKeys", "tags.", "org.bukkit.entity.Cat.Type", "CAT_VARIANT", True),
    ("DamageTypeTagKeys", "tags.", "org.bukkit.damage.DamageType", "DAMAGE_TYPE", True),
    ("FluidTagKeys", "tags.", "org.bukkit.Fluid", "FLUID", True),
    ("GameEventTagKeys", "tags.", "org.bukkit.GameEvent", "GAME_EVENT", True),
    ("InstrumentTagKeys", "tags.", "org.bukkit.MusicInstrument", "INSTRUMENT", True),
    ("PaintingVariantTagKeys", "tags.", "org.bukkit.Art", "PAINTING_VARIANT", True),
    ("StructureTagKeys", "tags.", "org.bukkit.generator.structure.Structure", "STRUCTURE", True),
    ("EnchantmentTagKeys", "tags.", "org.bukkit.enchantments.Enchantment", "ENCHANTMENT", True),
    ("ItemTypeTagKeys", "tags.", "org.bukkit.inventory.ItemType", "ITEM", True),
]

def javap(cls):
    return subprocess.run(["javap", "-p", "-c", "-constants", "-cp", API, "io.papermc.paper.registry.keys." + cls],
                          check=True, capture_output=True, text=True).stdout

for name, sub, value, regkey, tag in CLASSES:
    text = javap(sub + name)
    # static {} 안에서 ldc 문자열 다음 putstatic 필드 이름이 온다
    clinit = text[text.index("static {};"):]
    pairs = re.findall(r'ldc(?:_w)?\s+#\d+\s+// String (\S+)\n(?:.*\n)*?\s+\d+: putstatic\s+#\d+\s+// Field (\w+):', clinit)
    entries = []
    seen = set()
    for key, field in pairs:
        if field in seen:
            continue
        seen.add(field)
        entries.append((field, key))
    if not entries:
        raise SystemExit("상수를 못 찾음: " + name)
    kind = "TagKey" if tag else "TypedKey"
    pkg = "io.papermc.paper.registry.keys" + (".tags" if sub else "")
    create_public = re.search(r'public static .* create\(', text) is not None
    dst = OUT / pkg.replace(".", "/") / (name + ".java")
    dst.parent.mkdir(parents=True, exist_ok=True)
    lines = [
        "// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.",
        "// Paper API 1.21.3 " + name + ": 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).",
        "package " + pkg + ";",
        "",
        "import io.papermc.paper.registry.RegistryKey;",
        "import io.papermc.paper.registry.TypedKey;" if not tag else "import io.papermc.paper.registry.tag.TagKey;",
        "import net.kyori.adventure.key.Key;",
        "",
        "public final class " + name + " {",
        "",
    ]
    for field, key in entries:
        lines.append("    public static final %s<%s> %s = create(Key.key(\"%s\"));" % (kind, value, field, key))
    lines += [
        "",
        "    %s static %s<%s> create(final Key key) {" % ("public" if create_public else "private", kind, value),
        ("        return TagKey.create(RegistryKey.%s, key);" if tag else "        return TypedKey.create(RegistryKey.%s, key);") % regkey,
        "    }",
        "",
        "    private " + name + "() {",
        "    }",
        "}",
        "",
    ]
    dst.write_text("\n".join(lines), encoding="utf-8")
    print(name, len(entries))
