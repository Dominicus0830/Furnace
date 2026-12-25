// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 CatVariantKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class CatVariantKeys {

    public static final TypedKey<org.bukkit.entity.Cat.Type> ALL_BLACK = create(Key.key("all_black"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> BLACK = create(Key.key("black"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> BRITISH_SHORTHAIR = create(Key.key("british_shorthair"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> CALICO = create(Key.key("calico"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> JELLIE = create(Key.key("jellie"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> PERSIAN = create(Key.key("persian"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> RAGDOLL = create(Key.key("ragdoll"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> RED = create(Key.key("red"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> SIAMESE = create(Key.key("siamese"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> TABBY = create(Key.key("tabby"));
    public static final TypedKey<org.bukkit.entity.Cat.Type> WHITE = create(Key.key("white"));

    private static TypedKey<org.bukkit.entity.Cat.Type> create(final Key key) {
        return TypedKey.create(RegistryKey.CAT_VARIANT, key);
    }

    private CatVariantKeys() {
    }
}
