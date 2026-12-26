package org.domi.furnace.compat.nms;

import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.compat.CompatInternals;

/**
 * {@code MinecraftServer#getProfileCache} 의 서버 보기(2026-12-18): 껍데기 {@code GameProfileCache}(Paper 몸통)의 하위 클래스로 공개 메서드를 덮어
 * 서버 사용자 캐시(usercache.json)를 읽고 쓴다 — 캐시를 두 벌 두지 않는다. 서버 캐시는 아무 스레드에서 써도 된다.
 * <ul>
 * <li>{@code get(이름)}: 캐시, 없으면 오프라인 모드에서 받은 이름 그대로의 오프라인 프로필(Paper — 바닐라는 소문자). 그래도 없고 Mojang 에 물을 수 있으면
 *     (Paper {@code isProxyOnlineMode} = {@code profileLookups}) Paper 처럼 이름으로 물어 기다린다.</li>
 * <li>{@code getAsync}: Paper 처럼 실행기가 없으면 {@link IllegalStateException}, 같은 이름 요청은 하나로 묶고 결과는 그 실행기에서 끝난다.</li>
 * </ul>
 * 부모 생성자는 Paper 몸통이 파일을 제 표로 읽기만 한다(그 표는 쓰지 않는다).
 */
public final class NmsProfileCache extends net.minecraft.server.players.GameProfileCache {

    private volatile Executor executor;
    private final ConcurrentHashMap<String, CompletableFuture<Optional<GameProfile>>> requests = new ConcurrentHashMap<>();

    public NmsProfileCache(java.io.File file) { super(null, file); }

    private static Optional<GameProfile> profile(Optional<ProfileData> p) {
        return p.map(d -> Profiles.of(d.id(), d.name(), d.properties()));
    }

    @Override
    public void add(GameProfile profile) {
        CompatInternals.get().profileCacheAdd(new ProfileData(profile.getId(), profile.getName(), Profiles.properties(profile)));
    }

    @Override
    public GameProfile getProfileIfCached(String name) {
        return profile(CompatInternals.get().profileCacheTouch(name)).orElse(null);
    }

    @Override
    public Optional<GameProfile> get(String name) {
        var server = Furnace.server();
        Optional<ProfileData> found = CompatInternals.get().profileCacheGet(name);
        if (found.isEmpty() && server.profileLookups()) found = server.fetchProfileByName(name).join();   // Paper lookupGameProfile: 막고 묻는다
        return profile(found);
    }

    @Override
    public Optional<GameProfile> get(UUID id) { return profile(Furnace.server().profileById(id)); }

    @Override
    public void getAsync(String name, java.util.function.Consumer<Optional<GameProfile>> consumer) {
        Executor ex = executor;
        if (ex == null) throw new IllegalStateException("No executor");
        CompletableFuture<Optional<GameProfile>> pending = requests.get(name);
        if (pending != null) {
            requests.put(name, pending.whenCompleteAsync((r, t) -> consumer.accept(r), ex));
            return;
        }
        CompletableFuture<Optional<GameProfile>> f = CompletableFuture.supplyAsync(() -> get(name)).whenCompleteAsync((r, t) -> requests.remove(name), ex).whenCompleteAsync((r, t) -> consumer.accept(r), ex);
        requests.putIfAbsent(name, f);
        if (f.isDone()) requests.remove(name, f);   // 넣기 전에 끝났으면 지우기가 먼저 돌았다
    }

    @Override
    public void setExecutor(Executor executor) {
        this.executor = executor;
    }

    @Override
    public void clearExecutor() {
        this.executor = null;
    }

    @Override
    public void save(boolean async) { CompatInternals.get().profileCacheSave(); }
}
