package org.domi.furnace.compat.nms;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.mojang.authlib.GameProfile;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.players.ProfileResolver;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.entity.ProfileData;

/**
 * {@code Services.profileResolver}(1.21.9): 이름이나 UUID 로 스킨까지 든 프로필을 찾는다. 캐시 규칙(마지막으로 쓴 뒤 10분, 256개)은 바닐라
 * {@code ProfileResolver$Cached} 와 같고 찾는 일은 Furnace 의 프로필 조회가 한다(조회가 꺼진 오프라인 서버는 인증 서버에 묻지 않는다). 부른 스레드를 막는다.
 */
public final class NmsProfileResolver implements ProfileResolver {

    public static final NmsProfileResolver INSTANCE = new NmsProfileResolver();

    private NmsProfileResolver() {}

    private static <K> LoadingCache<K, Optional<GameProfile>> cache(Function<K, Optional<GameProfile>> load) {
        return CacheBuilder.newBuilder().expireAfterAccess(Duration.ofMinutes(10L)).maximumSize(256L).build(new CacheLoader<>() {
            @Override
            public Optional<GameProfile> load(K key) { return load.apply(key); }
        });
    }

    private final LoadingCache<UUID, Optional<GameProfile>> byId = cache(NmsProfileResolver::full);
    private final LoadingCache<String, Optional<GameProfile>> byName = cache(name -> idOf(name).flatMap(byId::getUnchecked));

    @Override
    public Optional<GameProfile> fetchByName(String name) {
        return valid(name) ? byName.getUnchecked(name) : Optional.empty();
    }

    @Override
    public Optional<GameProfile> fetchById(UUID id) { return byId.getUnchecked(id); }

    /** 바닐라 StringUtil.isValidPlayerName. */
    private static boolean valid(String name) { return name.length() <= 16 && name.chars().allMatch(c -> c > 32 && c < 127); }

    private static Optional<UUID> idOf(String name) {
        var server = Furnace.server();
        Optional<ProfileData> known = server.profileByName(name);
        if (known.isEmpty() && server.profileLookups()) known = server.fetchProfileByName(name).join();
        return known.map(ProfileData::id);
    }

    /** 스킨까지 든 프로필(못 받으면 비었다). */
    private static Optional<GameProfile> full(UUID id) {
        var server = Furnace.server();
        return server.profileLookups() ? server.fetchProfile(id).join().map(NmsSessionService::profile) : Optional.empty();
    }
}
