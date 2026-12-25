// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 InstrumentTagKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;

public final class InstrumentTagKeys {

    public static final TagKey<org.bukkit.MusicInstrument> GOAT_HORNS = create(Key.key("goat_horns"));
    public static final TagKey<org.bukkit.MusicInstrument> REGULAR_GOAT_HORNS = create(Key.key("regular_goat_horns"));
    public static final TagKey<org.bukkit.MusicInstrument> SCREAMING_GOAT_HORNS = create(Key.key("screaming_goat_horns"));

    public static TagKey<org.bukkit.MusicInstrument> create(final Key key) {
        return TagKey.create(RegistryKey.INSTRUMENT, key);
    }

    private InstrumentTagKeys() {
    }
}
