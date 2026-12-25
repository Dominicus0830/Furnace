// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 WolfVariantKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class WolfVariantKeys {

    public static final TypedKey<org.bukkit.entity.Wolf.Variant> ASHEN = create(Key.key("ashen"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> BLACK = create(Key.key("black"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> CHESTNUT = create(Key.key("chestnut"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> PALE = create(Key.key("pale"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> RUSTY = create(Key.key("rusty"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> SNOWY = create(Key.key("snowy"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> SPOTTED = create(Key.key("spotted"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> STRIPED = create(Key.key("striped"));
    public static final TypedKey<org.bukkit.entity.Wolf.Variant> WOODS = create(Key.key("woods"));

    public static TypedKey<org.bukkit.entity.Wolf.Variant> create(final Key key) {
        return TypedKey.create(RegistryKey.WOLF_VARIANT, key);
    }

    private WolfVariantKeys() {
    }
}
