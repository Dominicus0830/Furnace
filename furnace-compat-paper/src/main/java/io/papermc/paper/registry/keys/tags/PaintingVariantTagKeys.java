// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 PaintingVariantTagKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;

public final class PaintingVariantTagKeys {

    public static final TagKey<org.bukkit.Art> PLACEABLE = create(Key.key("placeable"));

    public static TagKey<org.bukkit.Art> create(final Key key) {
        return TagKey.create(RegistryKey.PAINTING_VARIANT, key);
    }

    private PaintingVariantTagKeys() {
    }
}
