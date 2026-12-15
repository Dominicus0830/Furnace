// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.1 VillagerTypeKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class VillagerTypeKeys {

    public static final TypedKey<org.bukkit.entity.Villager.Type> DESERT = create(Key.key("desert"));
    public static final TypedKey<org.bukkit.entity.Villager.Type> JUNGLE = create(Key.key("jungle"));
    public static final TypedKey<org.bukkit.entity.Villager.Type> PLAINS = create(Key.key("plains"));
    public static final TypedKey<org.bukkit.entity.Villager.Type> SAVANNA = create(Key.key("savanna"));
    public static final TypedKey<org.bukkit.entity.Villager.Type> SNOW = create(Key.key("snow"));
    public static final TypedKey<org.bukkit.entity.Villager.Type> SWAMP = create(Key.key("swamp"));
    public static final TypedKey<org.bukkit.entity.Villager.Type> TAIGA = create(Key.key("taiga"));

    private static TypedKey<org.bukkit.entity.Villager.Type> create(final Key key) {
        return TypedKey.create(RegistryKey.VILLAGER_TYPE, key);
    }

    private VillagerTypeKeys() {
    }
}
