package org.domi.furnace.compat.nms;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.entity.ProfileData;

/**
 * Paper {@code SkullBlockEntity} 의 정적 프로필 캐시 둘과 주 스레드 실행기(2026-12-22). Paper 는 서버가 켜질 때 {@code setup} 으로 채운다. 캐시 규칙(마지막으로 쓴 뒤 10분, 256개)은 Paper 와 같고,
 * 찾는 일은 Furnace 의 프로필 조회가 한다(조회가 꺼진 오프라인 서버는 인증 서버에 묻지 않는다).
 */
public final class NmsSkullProfiles {

    private NmsSkullProfiles() {}

    private static <K> LoadingCache<K, CompletableFuture<Optional<GameProfile>>> cache(Function<K, CompletableFuture<Optional<GameProfile>>> load) {
        return CacheBuilder.newBuilder().expireAfterAccess(Duration.ofMinutes(10L)).maximumSize(256L).build(new CacheLoader<>() {
            @Override
            public CompletableFuture<Optional<GameProfile>> load(K key) { return load.apply(key); }
        });
    }

    private static final LoadingCache<Pair<UUID, GameProfile>, CompletableFuture<Optional<GameProfile>>> BY_ID = cache(p -> full(p.getFirst()));

    private static final LoadingCache<String, CompletableFuture<Optional<GameProfile>>> BY_NAME = cache(name -> byName(name)
            .thenCompose(found -> found.isEmpty() ? CompletableFuture.completedFuture(Optional.<GameProfile>empty())
                    : BY_ID.getUnchecked(new Pair<>(found.get().getId(), found.get())).thenApply(f -> f.or(() -> found))));

    public static LoadingCache<String, CompletableFuture<Optional<GameProfile>>> byNameCache() { return BY_NAME; }

    public static LoadingCache<Pair<UUID, GameProfile>, CompletableFuture<Optional<GameProfile>>> byIdCache() { return BY_ID; }

    private static Optional<GameProfile> profile(Optional<ProfileData> p) { return p.map(d -> Profiles.of(d.id(), d.name(), d.properties())); }

    private static CompletableFuture<Optional<GameProfile>> byName(String name) {
        var server = Furnace.server();
        Optional<ProfileData> known = server.profileByName(name);
        if (known.isPresent() || !server.profileLookups()) return CompletableFuture.completedFuture(profile(known));
        return server.fetchProfileByName(name).thenApply(NmsSkullProfiles::profile);
    }

    /** 스킨까지 든 프로필(못 받으면 비었다). */
    private static CompletableFuture<Optional<GameProfile>> full(UUID id) {
        var server = Furnace.server();
        return server.profileLookups() ? server.fetchProfile(id).thenApply(NmsSkullProfiles::profile) : CompletableFuture.completedFuture(Optional.empty());
    }

    /** Paper {@code profileCache}: 서버 사용자 캐시. 서버가 켜지기 전이면 Paper 처럼 null(채우는 것은 {@code setup}).
     * Paper 몸통 없이 얇은 껍데기로 도는 서버(첫 기동 준비를 못 한 경우)도 null 이다 — 이 칸 때문에 머리 블록 전체가 막히지 않게. */
    public static net.minecraft.server.players.GameProfileCache profileCache() {
        var server = net.minecraft.server.MinecraftServer.getServer();
        if (server == null) return null;
        try {
            return server.getProfileCache();
        } catch (UnsupportedNmsCall noShells) {
            return null;   // 전체 껍데기 없이 뜬 서버(시험): 캐시 클래스의 몸통이 없다. 머리 클래스 초기화까지 막지 않는다
        }
    }

    /** Paper {@code sessionService}. authlib 을 참조하는 플러그인이 없으면(라이브러리가 안 실렸으면) null — Paper 도 채우기 전에는 찾기를 건너뛴다. */
    public static com.mojang.authlib.minecraft.MinecraftSessionService sessionService() { return Profiles.available() ? NmsServices.session() : null; }

    /**
     * Paper 1.20.1 {@code SkullBlockEntity.updateGameprofile}: 이름은 있는데 UUID 나 스킨이 없으면 이름으로 찾아 주 스레드에서 넘기고,
     * 아니면(조회가 꺼진 오프라인 서버 포함) 받은 것을 바로 넘긴다.
     */
    public static void updateGameprofile(GameProfile profile, java.util.function.Consumer<GameProfile> callback) {
        if (profile != null && profile.getName() != null && !profile.getName().isEmpty()
                && (profile.getId() == null || profile.getProperties().get("textures").isEmpty()) && Furnace.server().profileLookups()) {
            BY_NAME.getUnchecked(profile.getName()).thenAccept(found -> mainThread().execute(() -> callback.accept(found.orElse(profile))));
        } else {
            callback.accept(profile);
        }
    }

    /** Paper {@code mainThreadExecutor}(서버 객체 자신). */
    public static Executor mainThread() { return task -> net.minecraft.server.MinecraftServer.getServer().execute(task); }
}
