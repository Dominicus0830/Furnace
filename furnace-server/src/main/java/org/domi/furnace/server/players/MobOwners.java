// 바닐라 OldUsersConverter.convertMobOwnerIfNecessary: 옛 저장·명령이 글자로 적은 몹 주인(Owner)을 UUID 로 바꾼다.
package org.domi.furnace.server.players;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.players.OldUsersConverter")
public final class MobOwners {
    private MobOwners() {}

    /** 이름 → 프로필(GameProfileCache.get). 서버가 없으면(시험·단독 레벨) 오프라인 UUID 를 쓴다. */
    private static volatile Function<String, Optional<GameProfile>> byName;

    public static void install(Function<String, Optional<GameProfile>> lookup) { byName = lookup; }

    /** 끼운 그것일 때만 뗀다(시험에서 서버 여럿이 겹칠 수 있다). */
    public static void uninstall(Function<String, Optional<GameProfile>> lookup) { if (byName == lookup) byName = null; }

    /** 글자 1~16개면 이름으로 찾고, 그 밖은 UUID 글자로 읽는다(못 읽으면 null). */
    public static UUID convert(String owner) {
        if (!owner.isEmpty() && owner.length() <= 16) {
            var lookup = byName;
            if (lookup == null) return GameProfile.offlineUuid(owner);
            return lookup.apply(owner).map(GameProfile::id).orElse(null);
        }
        try {
            return UUID.fromString(owner);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 저장된 Owner 값(int 4개 또는 글자)을 UUID 로. 없거나 못 읽으면 null. */
    public static UUID read(Object tag) {
        if (tag instanceof int[] u && u.length == 4) return new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
        return tag instanceof String s ? convert(s) : null;
    }
}
