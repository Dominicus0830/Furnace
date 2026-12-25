// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 GameEventTagKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;

public final class GameEventTagKeys {

    public static final TagKey<org.bukkit.GameEvent> ALLAY_CAN_LISTEN = create(Key.key("allay_can_listen"));
    public static final TagKey<org.bukkit.GameEvent> IGNORE_VIBRATIONS_SNEAKING = create(Key.key("ignore_vibrations_sneaking"));
    public static final TagKey<org.bukkit.GameEvent> SHRIEKER_CAN_LISTEN = create(Key.key("shrieker_can_listen"));
    public static final TagKey<org.bukkit.GameEvent> VIBRATIONS = create(Key.key("vibrations"));
    public static final TagKey<org.bukkit.GameEvent> WARDEN_CAN_LISTEN = create(Key.key("warden_can_listen"));

    public static TagKey<org.bukkit.GameEvent> create(final Key key) {
        return TagKey.create(RegistryKey.GAME_EVENT, key);
    }

    private GameEventTagKeys() {
    }
}
