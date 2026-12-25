// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 BannerPatternTagKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;

public final class BannerPatternTagKeys {

    public static final TagKey<org.bukkit.block.banner.PatternType> NO_ITEM_REQUIRED = create(Key.key("no_item_required"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_BORDURE_INDENTED = create(Key.key("pattern_item/bordure_indented"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_CREEPER = create(Key.key("pattern_item/creeper"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_FIELD_MASONED = create(Key.key("pattern_item/field_masoned"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_FLOW = create(Key.key("pattern_item/flow"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_FLOWER = create(Key.key("pattern_item/flower"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_GLOBE = create(Key.key("pattern_item/globe"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_GUSTER = create(Key.key("pattern_item/guster"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_MOJANG = create(Key.key("pattern_item/mojang"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_PIGLIN = create(Key.key("pattern_item/piglin"));
    public static final TagKey<org.bukkit.block.banner.PatternType> PATTERN_ITEM_SKULL = create(Key.key("pattern_item/skull"));

    public static TagKey<org.bukkit.block.banner.PatternType> create(final Key key) {
        return TagKey.create(RegistryKey.BANNER_PATTERN, key);
    }

    private BannerPatternTagKeys() {
    }
}
